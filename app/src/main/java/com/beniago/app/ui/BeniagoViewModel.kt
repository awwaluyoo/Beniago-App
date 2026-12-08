package com.beniago.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.beniago.app.data.db.*
import com.beniago.app.data.repository.*
import com.beniago.app.domain.calculator.FinancialCalculator
import com.beniago.app.domain.calculator.FinancialSummary
import com.beniago.app.ui.components.DateUtil
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class BeniagoUiState(
    val isLoading: Boolean = true,
    val isOnboarded: Boolean = false,
    val profile: BusinessProfileEntity? = null,
    val settings: AppSettingsEntity = AppSettingsEntity(businessId = ""),
    val categories: List<CategoryEntity> = emptyList(),
    val paymentMethods: List<PaymentMethodEntity> = emptyList(),
    val cashAccounts: List<CashAccountEntity> = emptyList(),
    val accountBalances: Map<String, Long> = emptyMap(),
    val activeShift: ShiftEntity? = null,
    val activeShiftExpectedCash: Long = 0L,
    val allShifts: List<ShiftEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val transactions: List<TransactionWithDetails> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val lowStockProducts: List<ProductEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val recipes: List<RecipeWithItems> = emptyList(),
    val debts: List<DebtWithDetails> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val todaySummary: FinancialSummary = FinancialSummary(
        totalCashBalance = 0L,
        salesRevenue = 0L,
        otherIncome = 0L,
        totalHpp = 0L,
        grossProfit = 0L,
        operatingExpense = 0L,
        netProfit = 0L,
        ownerCapitalIn = 0L,
        ownerDrawingsOut = 0L,
        stockPurchases = 0L,
        totalCashIn = 0L,
        totalCashOut = 0L,
        transactionCount = 0,
        totalInventoryValue = 0L,
        totalReceivablesRemaining = 0L,
        totalPayablesRemaining = 0L
    ),
    val feedbackMessage: String? = null
)

class BeniagoViewModel(val repository: BeniagoRepository) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private val coreBundle = combine(
        repository.observeBusinessProfile(),
        repository.observeAppSettings(),
        repository.observeActiveCategories(),
        repository.observeActivePaymentMethods(),
        repository.observeActiveCashAccounts()
    ) { profile, settings, categories, methods, accounts ->
        CoreBundle(profile, settings, categories, methods, accounts)
    }

    private val operationalBundle = combine(
        repository.observeActiveShift(),
        repository.observeAllShifts(),
        repository.observeAllParties(),
        repository.observeAllTransactions(),
        repository.observeActiveProducts()
    ) { activeShift, allShifts, parties, transactions, products ->
        OperationalBundle(activeShift, allShifts, parties, transactions, products)
    }

    private val inventoryDebtBundle = combine(
        repository.observeLowStockProducts(),
        repository.observeAllStockMovements(),
        repository.observeActiveRecipes(),
        repository.observeAllDebts(),
        repository.observeAuditLogs()
    ) { lowStock, movements, recipes, debts, logs ->
        InventoryDebtBundle(lowStock, movements, recipes, debts, logs)
    }

    val uiState: StateFlow<BeniagoUiState> = combine(
        coreBundle,
        operationalBundle,
        inventoryDebtBundle,
        _feedbackMessage
    ) { core, ops, invDebt, msg ->
        val rawTransactions = ops.transactions.map { it.transaction }
        val allPayments = ops.transactions.flatMap { it.payments }
        val rawDebts = invDebt.debts.map { it.debt }
        val allDebtPayments = invDebt.debts.flatMap { it.payments }

        val validTxMap = rawTransactions
            .filter { it.status == TransactionStatus.COMPLETED.name && it.deletedAt == null }
            .associateBy { it.id }
        val debtMap = rawDebts.associateBy { it.id }

        val accountBalances = core.accounts.associate { acc ->
            acc.id to FinancialCalculator.calculateAccountBalance(
                account = acc,
                completedTransactions = validTxMap,
                allPayments = allPayments,
                debtMap = debtMap,
                debtPayments = allDebtPayments
            )
        }

        val todayStart = DateUtil.startOfToday()
        val todayEnd = DateUtil.endOfToday()
        val todayTx = rawTransactions.filter { it.transactionDate in todayStart..todayEnd }

        val todaySummary = FinancialCalculator.calculateFinancialSummary(
            accounts = core.accounts,
            allTransactions = rawTransactions,
            periodTransactions = todayTx,
            allPayments = allPayments,
            products = ops.products,
            debts = rawDebts,
            debtPayments = allDebtPayments,
            periodStart = todayStart,
            periodEnd = todayEnd
        )

        val activeShiftExpected = ops.activeShift?.let { shift ->
            val shiftTxs = rawTransactions.filter { it.shiftId == shift.id }
            val payByTx = allPayments.groupBy { it.transactionId }
            FinancialCalculator.calculateShiftExpectedCash(shift, shiftTxs, payByTx)
        } ?: 0L

        BeniagoUiState(
            isLoading = false,
            isOnboarded = core.profile != null,
            profile = core.profile,
            settings = core.settings ?: AppSettingsEntity(businessId = core.profile?.id ?: ""),
            categories = core.categories,
            paymentMethods = core.methods,
            cashAccounts = core.accounts,
            accountBalances = accountBalances,
            activeShift = ops.activeShift,
            activeShiftExpectedCash = activeShiftExpected,
            allShifts = ops.allShifts,
            parties = ops.parties,
            transactions = ops.transactions,
            products = ops.products,
            lowStockProducts = invDebt.lowStock,
            stockMovements = invDebt.movements,
            recipes = invDebt.recipes,
            debts = invDebt.debts,
            auditLogs = invDebt.logs,
            todaySummary = todaySummary,
            feedbackMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BeniagoUiState(isLoading = true)
    )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun completeOnboarding(
        ownerName: String,
        businessName: String,
        businessType: String,
        phone: String,
        address: String,
        logoPath: String?,
        accountName: String,
        accountType: String,
        openingCash: Long,
        openingDate: Long,
        defaultHppMethod: HppMethod,
        initialProducts: List<InitialProductDraft>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.setupInitialBusiness(
                    ownerName = ownerName,
                    businessName = businessName,
                    businessType = businessType,
                    phone = phone,
                    address = address,
                    logoPath = logoPath,
                    initialAccountName = accountName,
                    initialAccountType = accountType,
                    openingCashBalance = openingCash,
                    openingDate = openingDate,
                    defaultHppMethod = defaultHppMethod,
                    initialProducts = initialProducts
                )
                onSuccess()
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal menyimpan pengaturan awal."
            }
        }
    }

    fun recordTransaction(
        type: TransactionType,
        transactionDate: Long,
        categoryId: String?,
        partyId: String?,
        simpleAmount: Long?,
        items: List<TransactionItemDraft>,
        discountTotal: Long,
        taxTotal: Long,
        payments: List<PaymentSplitDraft>,
        destinationAccountIdForTransfer: String?,
        debtDraft: DebtCreationDraft?,
        notes: String,
        attachToActiveShift: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.recordTransaction(
                    type = type,
                    transactionDate = transactionDate,
                    categoryId = categoryId,
                    partyId = partyId,
                    simpleAmount = simpleAmount,
                    items = items,
                    discountTotal = discountTotal,
                    taxTotal = taxTotal,
                    payments = payments,
                    destinationAccountIdForTransfer = destinationAccountIdForTransfer,
                    debtDraft = debtDraft,
                    notes = notes,
                    attachToActiveShift = attachToActiveShift
                )
                _feedbackMessage.value = "${type.label} berhasil dicatat."
                onSuccess()
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal menyimpan transaksi."
            }
        }
    }

    fun voidTransaction(txId: String, reason: String) {
        viewModelScope.launch {
            try {
                repository.voidTransaction(txId, reason.ifBlank { "Dibatalkan pengguna" })
                _feedbackMessage.value = "Transaksi dibatalkan dan saldo/stok dipulihkan."
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal membatalkan transaksi."
            }
        }
    }

    fun openShift(shiftName: String, openingCash: Long, notes: String) {
        viewModelScope.launch {
            try {
                repository.openShift(shiftName, openingCash, notes)
                _feedbackMessage.value = "Shift berhasil dibuka."
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal membuka shift."
            }
        }
    }

    fun closeShift(shiftId: String, actualCash: Long, notes: String) {
        viewModelScope.launch {
            try {
                repository.closeShift(shiftId, actualCash, notes)
                _feedbackMessage.value = "Shift berhasil ditutup."
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal menutup shift."
            }
        }
    }

    fun saveProduct(product: ProductEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.saveProduct(product)
                _feedbackMessage.value = "Data produk/jasa tersimpan."
                onSuccess()
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal menyimpan produk."
            }
        }
    }

    fun saveRecipe(
        productId: String,
        recipeName: String,
        outputQuantity: Double,
        outputUnit: String,
        ingredients: List<RecipeIngredientDraft>,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.saveRecipeForProduct(
                    productId = productId,
                    recipeName = recipeName,
                    outputQuantity = outputQuantity,
                    outputUnit = outputUnit,
                    ingredients = ingredients,
                    notes = notes
                )
                _feedbackMessage.value = "Resep dan perhitungan HPP diperbarui."
                onSuccess()
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal menyimpan resep."
            }
        }
    }

    fun saveParty(name: String, type: PartyType, phone: String, address: String, onCreated: (PartyEntity) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val businessId = uiState.value.profile?.id ?: return@launch
                val entity = PartyEntity(
                    businessId = businessId,
                    name = name.trim(),
                    partyType = type.name,
                    phone = phone.trim(),
                    address = address.trim()
                )
                repository.saveParty(entity)
                _feedbackMessage.value = "Kontak ${entity.name} ditambahkan."
                onCreated(entity)
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal menambahkan kontak."
            }
        }
    }

    fun saveCategory(name: String, type: TransactionType) {
        viewModelScope.launch {
            try {
                val businessId = uiState.value.profile?.id ?: return@launch
                repository.saveCategory(
                    CategoryEntity(
                        businessId = businessId,
                        name = name.trim(),
                        categoryType = type.name
                    )
                )
                _feedbackMessage.value = "Kategori baru ditambahkan."
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal menyimpan kategori."
            }
        }
    }

    fun createStandaloneDebt(
        partyId: String,
        debtType: DebtType,
        totalAmount: Long,
        dueType: DueType,
        dueDate: Long,
        dueTime: String?,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.createStandaloneDebt(partyId, debtType, totalAmount, dueType, dueDate, dueTime, notes)
                _feedbackMessage.value = "${debtType.label} berhasil dicatat."
                onSuccess()
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal mencatat utang/piutang."
            }
        }
    }

    fun recordDebtInstallment(
        debtId: String,
        cashAccountId: String,
        amount: Long,
        paymentDate: Long,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.recordDebtInstallment(debtId, cashAccountId, amount, paymentDate, notes)
                _feedbackMessage.value = "Pembayaran cicilan berhasil dicatat."
                onSuccess()
            } catch (e: Exception) {
                _feedbackMessage.value = e.message ?: "Gagal mencatat cicilan."
            }
        }
    }

    private data class CoreBundle(
        val profile: BusinessProfileEntity?,
        val settings: AppSettingsEntity?,
        val categories: List<CategoryEntity>,
        val methods: List<PaymentMethodEntity>,
        val accounts: List<CashAccountEntity>
    )

    private data class OperationalBundle(
        val activeShift: ShiftEntity?,
        val allShifts: List<ShiftEntity>,
        val parties: List<PartyEntity>,
        val transactions: List<TransactionWithDetails>,
        val products: List<ProductEntity>
    )

    private data class InventoryDebtBundle(
        val lowStock: List<ProductEntity>,
        val movements: List<StockMovementEntity>,
        val recipes: List<RecipeWithItems>,
        val debts: List<DebtWithDetails>,
        val logs: List<AuditLogEntity>
    )

    companion object {
        fun provideFactory(repository: BeniagoRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BeniagoViewModel(repository) as T
                }
            }
    }
}
