package com.beniago.app.data.repository

import androidx.room.withTransaction
import com.beniago.app.data.db.*
import com.beniago.app.domain.calculator.FinancialCalculator
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

data class InitialProductDraft(
    val name: String,
    val productType: ProductType = ProductType.GOODS,
    val unit: String = "pcs",
    val initialStock: Double = 0.0,
    val unitCost: Long = 0L,
    val sellingPrice: Long = 0L,
    val minimumStock: Double = 0.0
)

data class TransactionItemDraft(
    val productId: String?,
    val itemName: String,
    val quantity: Double,
    val unit: String = "pcs",
    val unitPrice: Long,
    val discount: Long = 0L,
    val manualHppOverride: Long? = null,
    val notes: String = ""
)

data class PaymentSplitDraft(
    val cashAccountId: String,
    val paymentMethodId: String?,
    val amount: Long,
    val notes: String = ""
)

data class DebtCreationDraft(
    val partyId: String,
    val dueType: DueType,
    val dueDate: Long,
    val dueTime: String? = null,
    val notes: String = ""
)

data class RecipeIngredientDraft(
    val componentProductId: String,
    val quantity: Double,
    val unit: String,
    val wastePercentage: Double = 0.0,
    val notes: String = ""
)

data class BeniagoBackupPayload(
    val appName: String = "Beniago",
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val businessProfile: BusinessProfileEntity,
    val appSettings: AppSettingsEntity,
    val categories: List<CategoryEntity>,
    val paymentMethods: List<PaymentMethodEntity>,
    val cashAccounts: List<CashAccountEntity>,
    val shifts: List<ShiftEntity>,
    val parties: List<PartyEntity>,
    val transactions: List<TransactionEntity>,
    val transactionItems: List<TransactionItemEntity>,
    val transactionPayments: List<TransactionPaymentEntity>,
    val products: List<ProductEntity>,
    val stockMovements: List<StockMovementEntity>,
    val stockBatches: List<StockBatchEntity>,
    val recipes: List<RecipeEntity>,
    val recipeItems: List<RecipeItemEntity>,
    val debtsReceivables: List<DebtReceivableEntity>,
    val debtPayments: List<DebtPaymentEntity>,
    val auditLogs: List<AuditLogEntity>
)

class BeniagoRepository(private val db: BeniagoDatabase) {

    private val dao = db.beniagoDao()
    private val gson = Gson()

    // ==================== STREAM DATA REAL-TIME ====================
    fun observeBusinessProfile(): Flow<BusinessProfileEntity?> = dao.observeBusinessProfile()
    fun observeAppSettings(): Flow<AppSettingsEntity?> = dao.observeAppSettings()
    fun observeActiveCategories(): Flow<List<CategoryEntity>> = dao.observeActiveCategories()
    fun observeActivePaymentMethods(): Flow<List<PaymentMethodEntity>> = dao.observeActivePaymentMethods()
    fun observeActiveCashAccounts(): Flow<List<CashAccountEntity>> = dao.observeActiveCashAccounts()
    fun observeActiveShift(): Flow<ShiftEntity?> = dao.observeActiveShift()
    fun observeAllShifts(): Flow<List<ShiftEntity>> = dao.observeAllShifts()
    fun observeAllParties(): Flow<List<PartyEntity>> = dao.observeAllParties()
    fun observeAllTransactions(): Flow<List<TransactionWithDetails>> = dao.observeAllTransactionsWithDetails()
    fun observeTransactionsInRange(start: Long, end: Long): Flow<List<TransactionWithDetails>> =
        dao.observeTransactionsInRange(start, end)
    fun observeActiveProducts(): Flow<List<ProductEntity>> = dao.observeActiveProducts()
    fun observeLowStockProducts(): Flow<List<ProductEntity>> = dao.observeLowStockProducts()
    fun observeAllStockMovements(): Flow<List<StockMovementEntity>> = dao.observeAllStockMovements()
    fun observeStockMovementsByProduct(productId: String): Flow<List<StockMovementEntity>> =
        dao.observeStockMovementsByProduct(productId)
    fun observeActiveRecipes(): Flow<List<RecipeWithItems>> = dao.observeActiveRecipesWithItems()
    fun observeAllDebts(): Flow<List<DebtWithDetails>> = dao.observeAllDebtsWithDetails()
    fun observeAuditLogs(): Flow<List<AuditLogEntity>> = dao.observeRecentAuditLogs()

    suspend fun getSnapshotData() = SnapshotData(
        profile = dao.getBusinessProfileOnce(),
        settings = dao.getAppSettingsOnce(),
        accounts = dao.getAllCashAccountsOnce(),
        transactions = dao.getAllTransactionsRawOnce(),
        payments = dao.getAllTransactionPaymentsOnce(),
        products = dao.getAllProductsOnce(),
        debts = dao.getAllDebtsOnce(),
        debtPayments = dao.getAllDebtPaymentsOnce()
    )

    data class SnapshotData(
        val profile: BusinessProfileEntity?,
        val settings: AppSettingsEntity?,
        val accounts: List<CashAccountEntity>,
        val transactions: List<TransactionEntity>,
        val payments: List<TransactionPaymentEntity>,
        val products: List<ProductEntity>,
        val debts: List<DebtReceivableEntity>,
        val debtPayments: List<DebtPaymentEntity>
    )

    // ==================== 1. PENGATURAN AWAL USAHA ====================
    suspend fun setupInitialBusiness(
        ownerName: String,
        businessName: String,
        businessType: String,
        phone: String = "",
        address: String = "",
        logoPath: String? = null,
        initialAccountName: String = "Kas Utama",
        initialAccountType: String = "CASH",
        openingCashBalance: Long = 0L,
        openingDate: Long = System.currentTimeMillis(),
        defaultHppMethod: HppMethod = HppMethod.AUTO_AVERAGE,
        initialProducts: List<InitialProductDraft> = emptyList()
    ) {
        require(businessName.isNotBlank()) { "Nama usaha wajib diisi." }
        require(openingCashBalance >= 0L) { "Saldo awal kas tidak boleh negatif." }

        db.withTransaction {
            val now = System.currentTimeMillis()
            val businessId = UUID.randomUUID().toString()

            val profile = BusinessProfileEntity(
                id = businessId,
                businessName = businessName.trim(),
                businessType = businessType.trim(),
                ownerName = ownerName.trim(),
                phone = phone.trim(),
                address = address.trim(),
                logoPath = logoPath,
                currency = "IDR",
                createdAt = now,
                updatedAt = now
            )
            dao.insertBusinessProfile(profile)

            val settings = AppSettingsEntity(
                businessId = businessId,
                defaultHppMethod = defaultHppMethod.name,
                updatedAt = now
            )
            dao.insertAppSettings(settings)

            // Saldo awal masuk sebagai saldo pembuka akun kas, BUKAN pendapatan/pembelian baru
            val primaryAccount = CashAccountEntity(
                businessId = businessId,
                name = initialAccountName.ifBlank { "Kas Utama" },
                accountType = initialAccountType,
                openingBalance = openingCashBalance,
                openingDate = openingDate,
                createdAt = now,
                updatedAt = now
            )
            dao.insertCashAccount(primaryAccount)

            // Metode pembayaran bawaan
            val defaultMethods = listOf("Tunai", "Transfer Bank", "QRIS", "E-Wallet").map { methodName ->
                PaymentMethodEntity(
                    businessId = businessId,
                    name = methodName,
                    createdAt = now
                )
            }
            dao.insertPaymentMethods(defaultMethods)

            // Kategori transaksi bawaan
            val defaultCategories = listOf(
                CategoryEntity(businessId = businessId, name = "Penjualan Produk / Jasa", categoryType = TransactionType.SALE.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Pembelian Stok / Bahan", categoryType = TransactionType.PURCHASE.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Gaji & Upah", categoryType = TransactionType.EXPENSE.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Listrik, Air & Internet", categoryType = TransactionType.EXPENSE.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Sewa & Perawatan", categoryType = TransactionType.EXPENSE.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Kemasan & Perlengkapan", categoryType = TransactionType.EXPENSE.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Pendapatan Lain-lain", categoryType = TransactionType.OTHER_INCOME.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Setoran Modal Pemilik", categoryType = TransactionType.OWNER_IN.name, isDefault = true),
                CategoryEntity(businessId = businessId, name = "Prive / Ambil Uang Pemilik", categoryType = TransactionType.OWNER_OUT.name, isDefault = true)
            )
            dao.insertCategories(defaultCategories)

            // Stok awal (opsional, dilewati jika pengguna tidak mengisi persediaan)
            for (draft in initialProducts) {
                if (draft.name.isBlank()) continue
                val trackStock = draft.productType != ProductType.SERVICE
                val safeStock = if (trackStock) max(0.0, draft.initialStock) else 0.0
                val product = ProductEntity(
                    businessId = businessId,
                    name = draft.name.trim(),
                    productType = draft.productType.name,
                    unit = draft.unit.ifBlank { "pcs" },
                    trackStock = trackStock,
                    hppMethod = defaultHppMethod.name,
                    manualHpp = draft.unitCost,
                    averageCost = draft.unitCost,
                    sellingPrice = draft.sellingPrice,
                    minimumStock = max(0.0, draft.minimumStock),
                    currentStock = safeStock,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertProduct(product)

                if (trackStock && safeStock > 0.0) {
                    val totalCost = (safeStock * draft.unitCost.toDouble()).roundToLong()
                    dao.insertStockMovement(
                        StockMovementEntity(
                            businessId = businessId,
                            productId = product.id,
                            movementType = StockMovementType.OPENING.name,
                            quantityIn = safeStock,
                            unitCost = draft.unitCost,
                            totalCost = totalCost,
                            movementDate = openingDate,
                            notes = "Saldo stok awal",
                            createdAt = now
                        )
                    )
                    dao.insertStockBatch(
                        StockBatchEntity(
                            productId = product.id,
                            batchDate = openingDate,
                            quantityIn = safeStock,
                            remainingQuantity = safeStock,
                            unitCost = draft.unitCost,
                            totalCost = totalCost,
                            notes = "Batch stok awal"
                        )
                    )
                }
            }

            logAudit("business_profile", businessId, "INSERT", null, gson.toJson(profile))
        }
    }

    // ==================== 2. PROFIL, PENGATURAN & MASTER DATA ====================
    suspend fun updateBusinessProfile(updated: BusinessProfileEntity) {
        require(updated.businessName.isNotBlank()) { "Nama usaha tidak boleh kosong." }
        db.withTransaction {
            val old = dao.getBusinessProfileOnce()
            val stamped = updated.copy(updatedAt = System.currentTimeMillis())
            dao.updateBusinessProfile(stamped)
            logAudit("business_profile", stamped.id, "UPDATE", gson.toJson(old), gson.toJson(stamped))
        }
    }

    suspend fun updateAppSettings(updated: AppSettingsEntity) {
        db.withTransaction {
            val old = dao.getAppSettingsOnce()
            val stamped = updated.copy(updatedAt = System.currentTimeMillis())
            dao.updateAppSettings(stamped)
            logAudit("app_settings", stamped.id, "UPDATE", gson.toJson(old), gson.toJson(stamped))
        }
    }

    suspend fun saveCashAccount(account: CashAccountEntity) {
        require(account.name.isNotBlank()) { "Nama akun kas wajib diisi." }
        db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = dao.getCashAccountById(account.id)
            val entity = account.copy(updatedAt = now)
            dao.insertCashAccount(entity)
            logAudit(
                "cash_accounts",
                entity.id,
                if (existing == null) "INSERT" else "UPDATE",
                existing?.let { gson.toJson(it) },
                gson.toJson(entity)
            )
        }
    }

    suspend fun saveCategory(category: CategoryEntity) {
        require(category.name.isNotBlank()) { "Nama kategori wajib diisi." }
        dao.insertCategory(category)
    }

    suspend fun savePaymentMethod(method: PaymentMethodEntity) {
        require(method.name.isNotBlank()) { "Nama metode pembayaran wajib diisi." }
        dao.insertPaymentMethod(method)
    }

    suspend fun saveParty(party: PartyEntity) {
        require(party.name.isNotBlank()) { "Nama pihak terkait wajib diisi." }
        dao.insertParty(party)
    }

    // ==================== 3. PRODUK, RESEP & STOK ====================
    suspend fun saveProduct(product: ProductEntity) {
        require(product.name.isNotBlank()) { "Nama produk/jasa wajib diisi." }
        require(product.sellingPrice >= 0L && product.manualHpp >= 0L) { "Harga dan HPP tidak boleh negatif." }
        db.withTransaction {
            val existing = dao.getProductById(product.id)
            val now = System.currentTimeMillis()
            val entity = product.copy(updatedAt = now)
            dao.insertProduct(entity)
            logAudit(
                "products",
                entity.id,
                if (existing == null) "INSERT" else "UPDATE",
                existing?.let { gson.toJson(it) },
                gson.toJson(entity)
            )
        }
    }

    suspend fun saveRecipeForProduct(
        productId: String,
        recipeName: String,
        outputQuantity: Double,
        outputUnit: String,
        ingredients: List<RecipeIngredientDraft>,
        notes: String = ""
    ) {
        require(outputQuantity > 0.0) { "Hasil produksi resep harus lebih dari 0." }
        require(ingredients.isNotEmpty()) { "Resep minimal memiliki 1 bahan." }

        db.withTransaction {
            val now = System.currentTimeMillis()
            val existingRecipe = dao.getActiveRecipeForProduct(productId)?.recipe
            val recipeId = existingRecipe?.id ?: UUID.randomUUID().toString()

            val recipeEntity = RecipeEntity(
                id = recipeId,
                productId = productId,
                recipeName = recipeName.ifBlank { "Resep Standar" },
                outputQuantity = outputQuantity,
                outputUnit = outputUnit.ifBlank { "porsi" },
                isActive = true,
                notes = notes,
                createdAt = existingRecipe?.createdAt ?: now,
                updatedAt = now
            )
            dao.insertRecipe(recipeEntity)
            dao.deleteRecipeItemsByRecipeId(recipeId)

            val itemEntities = ingredients.map { draft ->
                require(draft.quantity > 0.0) { "Jumlah takaran bahan harus lebih dari 0." }
                RecipeItemEntity(
                    recipeId = recipeId,
                    componentProductId = draft.componentProductId,
                    quantity = draft.quantity,
                    unit = draft.unit,
                    wastePercentage = draft.wastePercentage.coerceIn(0.0, 99.0),
                    notes = draft.notes
                )
            }
            dao.insertRecipeItems(itemEntities)

            // Hitung ulang HPP unit produk berdasarkan resep terbaru
            val product = dao.getProductById(productId)
            if (product != null) {
                val productMap = dao.getAllProductsOnce().associateBy { it.id }
                val calculatedUnitHpp = FinancialCalculator.calculateRecipeUnitHpp(
                    recipe = recipeEntity,
                    recipeItems = itemEntities,
                    productMap = productMap
                )
                dao.updateProduct(
                    product.copy(
                        hppMethod = HppMethod.AUTO_RECIPE.name,
                        averageCost = calculatedUnitHpp,
                        updatedAt = now
                    )
                )
            }
        }
    }

    // ==================== 4. PENCATATAN TRANSAKSI (RINGKAS, TERPERINCI & MULTI-BAYAR) ====================
    suspend fun recordTransaction(
        type: TransactionType,
        transactionDate: Long = System.currentTimeMillis(),
        categoryId: String? = null,
        partyId: String? = null,
        simpleAmount: Long? = null,
        items: List<TransactionItemDraft> = emptyList(),
        discountTotal: Long = 0L,
        taxTotal: Long = 0L,
        payments: List<PaymentSplitDraft> = emptyList(),
        destinationAccountIdForTransfer: String? = null,
        debtDraft: DebtCreationDraft? = null,
        notes: String = "",
        attachToActiveShift: Boolean = true
    ): TransactionEntity {
        db.withTransaction {
            val profile = dao.getBusinessProfileOnce()
                ?: throw IllegalStateException("Profil usaha belum diatur.")
            val settings = dao.getAppSettingsOnce()
            val allowNegativeStock = settings?.allowNegativeStock ?: false
            val now = System.currentTimeMillis()

            val activeShiftId = if (attachToActiveShift) dao.getActiveShiftOnce()?.id else null
            val txId = UUID.randomUUID().toString()
            val txNumber = generateTransactionNumber(type, transactionDate)

            val allProductsMap = dao.getAllProductsOnce().associateBy { it.id }.toMutableMap()

            // Hitung subtotal, item snapshot, dan HPP
            val itemEntities = mutableListOf<TransactionItemEntity>()
            var subtotal = 0L
            var totalHpp = 0L

            if (items.isNotEmpty()) {
                for (draft in items) {
                    require(draft.quantity > 0.0) { "Jumlah item '${draft.itemName}' harus lebih dari 0." }
                    require(draft.unitPrice >= 0L && draft.discount >= 0L) { "Harga dan diskon tidak boleh negatif." }

                    val lineTotal = max(0L, (draft.quantity * draft.unitPrice.toDouble()).roundToLong() - draft.discount)
                    subtotal += lineTotal

                    val product = draft.productId?.let { allProductsMap[it] }
                    val resolvedHppMethod = product?.hppMethod ?: HppMethod.MANUAL.name
                    val hppUnit: Long = when {
                        draft.manualHppOverride != null -> draft.manualHppOverride
                        type == TransactionType.PURCHASE -> draft.unitPrice
                        product == null -> 0L
                        product.hppMethod == HppMethod.MANUAL.name -> product.manualHpp
                        product.hppMethod == HppMethod.AUTO_RECIPE.name -> {
                            val recipeWithItems = dao.getActiveRecipeForProduct(product.id)
                            if (recipeWithItems != null) {
                                FinancialCalculator.calculateRecipeUnitHpp(
                                    recipeWithItems.recipe,
                                    recipeWithItems.items,
                                    allProductsMap
                                )
                            } else {
                                product.averageCost
                            }
                        }
                        else -> product.averageCost
                    }
                    val hppTotal = (draft.quantity * hppUnit.toDouble()).roundToLong()
                    if (type == TransactionType.SALE || type == TransactionType.REFUND || type == TransactionType.WASTE) {
                        totalHpp += hppTotal
                    }

                    itemEntities.add(
                        TransactionItemEntity(
                            transactionId = txId,
                            productId = draft.productId,
                            itemNameSnapshot = draft.itemName.ifBlank { product?.name ?: "Item" },
                            quantity = draft.quantity,
                            unit = draft.unit.ifBlank { product?.unit ?: "pcs" },
                            unitPrice = draft.unitPrice,
                            discount = draft.discount,
                            lineTotal = lineTotal,
                            hppMethod = resolvedHppMethod,
                            hppUnit = hppUnit,
                            hppTotal = hppTotal,
                            notes = draft.notes
                        )
                    )
                }
            } else {
                val baseAmount = simpleAmount ?: 0L
                require(baseAmount >= 0L) { "Nominal transaksi tidak boleh negatif." }
                subtotal = baseAmount
            }

            val grandTotal = max(0L, subtotal - discountTotal + taxTotal)
            val totalPaidNow = payments.sumOf {
                require(it.amount > 0L) { "Nominal pembayaran harus lebih dari 0." }
                it.amount
            }

            if (type != TransactionType.STOCK_ADJUSTMENT && type != TransactionType.WASTE) {
                if (debtDraft == null) {
                    require(totalPaidNow == grandTotal) {
                        "Total pembayaran ($totalPaidNow) harus sama dengan total transaksi ($grandTotal), atau aktifkan pencatatan utang/piutang untuk sisa belum dibayar."
                    }
                } else {
                    require(totalPaidNow < grandTotal) {
                        "Jika transaksi sudah dibayar penuh, tidak perlu dicatat sebagai utang/piutang."
                    }
                }
            }

            val transactionEntity = TransactionEntity(
                id = txId,
                businessId = profile.id,
                shiftId = activeShiftId,
                categoryId = categoryId,
                partyId = partyId ?: debtDraft?.partyId,
                transactionNumber = txNumber,
                transactionType = type.name,
                transactionDate = transactionDate,
                subtotal = subtotal,
                discountTotal = discountTotal,
                taxTotal = taxTotal,
                grandTotal = grandTotal,
                totalHpp = totalHpp,
                notes = notes,
                status = TransactionStatus.COMPLETED.name,
                createdAt = now,
                updatedAt = now
            )
            dao.insertTransaction(transactionEntity)

            if (itemEntities.isNotEmpty()) {
                dao.insertTransactionItems(itemEntities)
            }

            // Simpan pembayaran (termasuk split multi-metode & transfer antar akun)
            val paymentEntities = mutableListOf<TransactionPaymentEntity>()
            if (type == TransactionType.TRANSFER) {
                val sourcePayment = payments.firstOrNull()
                    ?: throw IllegalArgumentException("Pilih akun sumber pemindahan kas.")
                val destAccountId = destinationAccountIdForTransfer
                    ?: throw IllegalArgumentException("Pilih akun tujuan pemindahan kas.")
                require(sourcePayment.cashAccountId != destAccountId) {
                    "Akun asal dan akun tujuan pemindahan kas tidak boleh sama."
                }

                paymentEntities.add(
                    TransactionPaymentEntity(
                        transactionId = txId,
                        cashAccountId = sourcePayment.cashAccountId,
                        paymentMethodId = sourcePayment.paymentMethodId,
                        amount = grandTotal,
                        paymentDate = transactionDate,
                        notes = "TRANSFER_OUT"
                    )
                )
                paymentEntities.add(
                    TransactionPaymentEntity(
                        transactionId = txId,
                        cashAccountId = destAccountId,
                        paymentMethodId = sourcePayment.paymentMethodId,
                        amount = grandTotal,
                        paymentDate = transactionDate,
                        notes = "TRANSFER_IN"
                    )
                )
            } else {
                for (pay in payments) {
                    paymentEntities.add(
                        TransactionPaymentEntity(
                            transactionId = txId,
                            cashAccountId = pay.cashAccountId,
                            paymentMethodId = pay.paymentMethodId,
                            amount = pay.amount,
                            paymentDate = transactionDate,
                            notes = pay.notes
                        )
                    )
                }
            }
            if (paymentEntities.isNotEmpty()) {
                dao.insertTransactionPayments(paymentEntities)
            }

            // Proses mutasi stok & pembaruan HPP berdasarkan jenis transaksi
            for (item in itemEntities) {
                val prodId = item.productId ?: continue
                val product = allProductsMap[prodId] ?: continue

                when (type) {
                    TransactionType.PURCHASE -> {
                        if (product.trackStock) {
                            val newAvgCost = FinancialCalculator.calculateWeightedAverageCost(
                                currentStock = product.currentStock,
                                currentAvgCost = product.averageCost,
                                incomingQty = item.quantity,
                                incomingUnitCost = item.unitPrice
                            )
                            val updatedProduct = product.copy(
                                currentStock = product.currentStock + item.quantity,
                                averageCost = if (product.hppMethod == HppMethod.AUTO_AVERAGE.name) newAvgCost else product.averageCost,
                                updatedAt = now
                            )
                            dao.updateProduct(updatedProduct)
                            allProductsMap[prodId] = updatedProduct

                            dao.insertStockMovement(
                                StockMovementEntity(
                                    businessId = profile.id,
                                    productId = prodId,
                                    transactionId = txId,
                                    movementType = StockMovementType.PURCHASE_IN.name,
                                    quantityIn = item.quantity,
                                    unitCost = item.unitPrice,
                                    totalCost = item.lineTotal,
                                    movementDate = transactionDate,
                                    notes = notes,
                                    createdAt = now
                                )
                            )
                            dao.insertStockBatch(
                                StockBatchEntity(
                                    productId = prodId,
                                    transactionId = txId,
                                    batchDate = transactionDate,
                                    quantityIn = item.quantity,
                                    remainingQuantity = item.quantity,
                                    unitCost = item.unitPrice,
                                    totalCost = item.lineTotal,
                                    notes = "Pembelian $txNumber"
                                )
                            )
                        }
                    }

                    TransactionType.SALE -> {
                        if (product.hppMethod == HppMethod.AUTO_RECIPE.name) {
                            // Kurangi stok bahan baku penyusun resep
                            val recipeWithItems = dao.getActiveRecipeForProduct(prodId)
                            if (recipeWithItems != null && recipeWithItems.recipe.outputQuantity > 0.0) {
                                val batchMultiplier = item.quantity / recipeWithItems.recipe.outputQuantity
                                for (comp in recipeWithItems.items) {
                                    val compProd = allProductsMap[comp.componentProductId] ?: continue
                                    if (!compProd.trackStock) continue
                                    val safeWaste = comp.wastePercentage.coerceIn(0.0, 99.0)
                                    val usedQty = comp.quantity * (1.0 + safeWaste / 100.0) * batchMultiplier
                                    applyStockDeduction(
                                        businessId = profile.id,
                                        product = compProd,
                                        qtyOut = usedQty,
                                        unitCost = compProd.averageCost,
                                        transactionId = txId,
                                        movementType = StockMovementType.RECIPE_OUT,
                                        movementDate = transactionDate,
                                        allowNegativeStock = allowNegativeStock,
                                        notes = "Bahan untuk ${product.name} ($txNumber)",
                                        productMap = allProductsMap
                                    )
                                }
                            }
                        } else if (product.trackStock) {
                            applyStockDeduction(
                                businessId = profile.id,
                                product = product,
                                qtyOut = item.quantity,
                                unitCost = item.hppUnit,
                                transactionId = txId,
                                movementType = StockMovementType.SALE_OUT,
                                movementDate = transactionDate,
                                allowNegativeStock = allowNegativeStock,
                                notes = "Penjualan $txNumber",
                                productMap = allProductsMap
                            )
                        }
                    }

                    TransactionType.WASTE -> {
                        if (product.trackStock) {
                            applyStockDeduction(
                                businessId = profile.id,
                                product = product,
                                qtyOut = item.quantity,
                                unitCost = item.hppUnit,
                                transactionId = txId,
                                movementType = StockMovementType.WASTE_OUT,
                                movementDate = transactionDate,
                                allowNegativeStock = allowNegativeStock,
                                notes = "Barang rusak/terbuang: ${item.notes}",
                                productMap = allProductsMap
                            )
                        }
                    }

                    TransactionType.REFUND -> {
                        if (product.trackStock) {
                            val updatedProduct = product.copy(
                                currentStock = product.currentStock + item.quantity,
                                updatedAt = now
                            )
                            dao.updateProduct(updatedProduct)
                            allProductsMap[prodId] = updatedProduct

                            dao.insertStockMovement(
                                StockMovementEntity(
                                    businessId = profile.id,
                                    productId = prodId,
                                    transactionId = txId,
                                    movementType = StockMovementType.REFUND_IN.name,
                                    quantityIn = item.quantity,
                                    unitCost = item.hppUnit,
                                    totalCost = item.hppTotal,
                                    movementDate = transactionDate,
                                    notes = "Retur penjualan $txNumber",
                                    createdAt = now
                                )
                            )
                        }
                    }

                    TransactionType.STOCK_ADJUSTMENT -> {
                        if (product.trackStock) {
                            // item.quantity adalah stok fisik baru yang dihitung pengguna
                            val diff = item.quantity - product.currentStock
                            if (diff != 0.0) {
                                val updatedProduct = product.copy(
                                    currentStock = item.quantity,
                                    updatedAt = now
                                )
                                dao.updateProduct(updatedProduct)
                                allProductsMap[prodId] = updatedProduct

                                dao.insertStockMovement(
                                    StockMovementEntity(
                                        businessId = profile.id,
                                        productId = prodId,
                                        transactionId = txId,
                                        movementType = if (diff > 0) StockMovementType.ADJUSTMENT_IN.name else StockMovementType.ADJUSTMENT_OUT.name,
                                        quantityIn = if (diff > 0) diff else 0.0,
                                        quantityOut = if (diff < 0) abs(diff) else 0.0,
                                        unitCost = product.averageCost,
                                        totalCost = (abs(diff) * product.averageCost.toDouble()).roundToLong(),
                                        movementDate = transactionDate,
                                        notes = item.notes.ifBlank { "Penyesuaian stok opname" },
                                        createdAt = now
                                    )
                                )
                            }
                        }
                    }

                    else -> Unit
                }
            }

            // Buat catatan utang/piutang jika terdapat sisa belum dibayar
            val remainingUnpaid = grandTotal - totalPaidNow
            if (debtDraft != null && remainingUnpaid > 0L) {
                val debtType = when (type) {
                    TransactionType.SALE -> DebtType.RECEIVABLE
                    TransactionType.PURCHASE, TransactionType.EXPENSE -> DebtType.PAYABLE
                    else -> throw IllegalArgumentException("Jenis transaksi ini tidak mendukung pencatatan utang/piutang otomatis.")
                }
                val initialStatus = if (totalPaidNow > 0L) DebtStatus.PARTIAL else DebtStatus.UNPAID
                dao.insertDebt(
                    DebtReceivableEntity(
                        businessId = profile.id,
                        partyId = debtDraft.partyId,
                        transactionId = txId,
                        debtType = debtType.name,
                        totalAmount = grandTotal,
                        paidAmount = totalPaidNow,
                        remainingAmount = remainingUnpaid,
                        dueType = debtDraft.dueType.name,
                        dueDate = debtDraft.dueDate,
                        dueTime = debtDraft.dueTime,
                        status = initialStatus.name,
                        notes = debtDraft.notes,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }

            logAudit("transactions", txId, "INSERT", null, gson.toJson(transactionEntity))
            transactionEntity
        }
    }

    private suspend fun applyStockDeduction(
        businessId: String,
        product: ProductEntity,
        qtyOut: Double,
        unitCost: Long,
        transactionId: String,
        movementType: StockMovementType,
        movementDate: Long,
        allowNegativeStock: Boolean,
        notes: String,
        productMap: MutableMap<String, ProductEntity>
    ) {
        val nextStock = product.currentStock - qtyOut
        if (!allowNegativeStock && nextStock < -0.0001) {
            throw IllegalStateException(
                "Stok '${product.name}' tidak mencukupi (tersedia: ${product.currentStock} ${product.unit}, dibutuhkan: $qtyOut ${product.unit})."
            )
        }
        val updated = product.copy(
            currentStock = nextStock,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateProduct(updated)
        productMap[product.id] = updated

        dao.insertStockMovement(
            StockMovementEntity(
                businessId = businessId,
                productId = product.id,
                transactionId = transactionId,
                movementType = movementType.name,
                quantityOut = qtyOut,
                unitCost = unitCost,
                totalCost = (qtyOut * unitCost.toDouble()).roundToLong(),
                movementDate = movementDate,
                notes = notes
            )
        )
    }

    // ==================== 5. PEMBATALAN TRANSAKSI (VOID DENGAN AUDIT LOG) ====================
    suspend fun voidTransaction(transactionId: String, reason: String) {
        db.withTransaction {
            val details = dao.getTransactionWithDetailsById(transactionId)
                ?: throw IllegalArgumentException("Transaksi tidak ditemukan.")
            val tx = details.transaction
            if (tx.status == TransactionStatus.VOIDED.name) return@withTransaction

            val now = System.currentTimeMillis()
            val allMovements = dao.getAllStockMovementsOnce().filter { it.transactionId == transactionId }

            // Balikkan seluruh pergerakan stok yang ditimbulkan transaksi ini
            for (mov in allMovements) {
                val prod = dao.getProductById(mov.productId) ?: continue
                val reversedStock = prod.currentStock - mov.quantityIn + mov.quantityOut
                dao.updateProduct(prod.copy(currentStock = reversedStock, updatedAt = now))

                dao.insertStockMovement(
                    StockMovementEntity(
                        businessId = tx.businessId,
                        productId = prod.id,
                        transactionId = tx.id,
                        movementType = StockMovementType.VOID_REVERSAL.name,
                        quantityIn = mov.quantityOut,
                        quantityOut = mov.quantityIn,
                        unitCost = mov.unitCost,
                        totalCost = mov.totalCost,
                        movementDate = now,
                        notes = "Pembatalan ${tx.transactionNumber}: $reason",
                        createdAt = now
                    )
                )
            }

            val voidedTx = tx.copy(
                status = TransactionStatus.VOIDED.name,
                notes = "${tx.notes} [DIBATALKAN: $reason]".trim(),
                updatedAt = now,
                deletedAt = now
            )
            dao.updateTransaction(voidedTx)
            logAudit("transactions", tx.id, "VOID", gson.toJson(tx), gson.toJson(voidedTx))
        }
    }

    // ==================== 6. PENGELOLAAN SHIFT ====================
    suspend fun openShift(shiftName: String, openingCash: Long, notes: String = ""): ShiftEntity {
        require(openingCash >= 0L) { "Uang awal shift tidak boleh negatif." }
        return db.withTransaction {
            val existingOpen = dao.getActiveShiftOnce()
            require(existingOpen == null) { "Masih ada shift aktif (${existingOpen?.shiftName}). Tutup shift tersebut terlebih dahulu." }

            val profile = dao.getBusinessProfileOnce()
                ?: throw IllegalStateException("Profil usaha belum diatur.")
            val now = System.currentTimeMillis()

            val shift = ShiftEntity(
                businessId = profile.id,
                shiftName = shiftName.ifBlank { "Shift Kasir" },
                startTime = now,
                openingCash = openingCash,
                expectedCash = openingCash,
                status = ShiftStatus.OPEN.name,
                notes = notes,
                createdAt = now,
                updatedAt = now
            )
            dao.insertShift(shift)
            logAudit("shifts", shift.id, "INSERT", null, gson.toJson(shift))
            shift
        }
    }

    suspend fun closeShift(shiftId: String, actualCash: Long, notes: String = ""): ShiftEntity {
        require(actualCash >= 0L) { "Uang aktual kasir tidak boleh negatif." }
        return db.withTransaction {
            val shift = dao.getShiftById(shiftId)
                ?: throw IllegalArgumentException("Data shift tidak ditemukan.")
            require(shift.status == ShiftStatus.OPEN.name) { "Shift ini sudah ditutup." }

            val allTx = dao.getAllTransactionsRawOnce().filter { it.shiftId == shiftId }
            val paymentsByTx = dao.getAllTransactionPaymentsOnce().groupBy { it.transactionId }

            val expectedCash = FinancialCalculator.calculateShiftExpectedCash(shift, allTx, paymentsByTx)
            // Selisih kas dipertahankan apa adanya tanpa dihapus otomatis
            val difference = actualCash - expectedCash
            val now = System.currentTimeMillis()

            val closedShift = shift.copy(
                endTime = now,
                expectedCash = expectedCash,
                actualCash = actualCash,
                cashDifference = difference,
                status = ShiftStatus.CLOSED.name,
                notes = if (notes.isNotBlank()) "${shift.notes}\n$notes".trim() else shift.notes,
                updatedAt = now
            )
            dao.updateShift(closedShift)
            logAudit("shifts", shift.id, "UPDATE", gson.toJson(shift), gson.toJson(closedShift))
            closedShift
        }
    }

    // ==================== 7. UTANG, PIUTANG & CICILAN ====================
    suspend fun createStandaloneDebt(
        partyId: String,
        debtType: DebtType,
        totalAmount: Long,
        dueType: DueType,
        dueDate: Long,
        dueTime: String? = null,
        notes: String = ""
    ): DebtReceivableEntity {
        require(totalAmount > 0L) { "Nominal utang/piutang harus lebih dari 0." }
        return db.withTransaction {
            val profile = dao.getBusinessProfileOnce()
                ?: throw IllegalStateException("Profil usaha belum diatur.")
            val now = System.currentTimeMillis()
            val entity = DebtReceivableEntity(
                businessId = profile.id,
                partyId = partyId,
                debtType = debtType.name,
                totalAmount = totalAmount,
                paidAmount = 0L,
                remainingAmount = totalAmount,
                dueType = dueType.name,
                dueDate = dueDate,
                dueTime = dueTime,
                status = DebtStatus.UNPAID.name,
                notes = notes,
                createdAt = now,
                updatedAt = now
            )
            dao.insertDebt(entity)
            logAudit("debts_receivables", entity.id, "INSERT", null, gson.toJson(entity))
            entity
        }
    }

    suspend fun recordDebtInstallment(
        debtId: String,
        cashAccountId: String,
        amount: Long,
        paymentDate: Long = System.currentTimeMillis(),
        notes: String = ""
    ) {
        require(amount > 0L) { "Nominal pembayaran cicilan harus lebih dari 0." }
        db.withTransaction {
            val debt = dao.getDebtById(debtId)
                ?: throw IllegalArgumentException("Data utang/piutang tidak ditemukan.")
            require(amount <= debt.remainingAmount) {
                "Nominal cicilan ($amount) melebihi sisa tagihan (${debt.remainingAmount})."
            }

            val now = System.currentTimeMillis()
            val payment = DebtPaymentEntity(
                debtId = debtId,
                cashAccountId = cashAccountId,
                amount = amount,
                paymentDate = paymentDate,
                notes = notes
            )
            dao.insertDebtPayment(payment)

            val newPaid = debt.paidAmount + amount
            val newRemaining = debt.totalAmount - newPaid
            val newStatus = if (newRemaining == 0L) DebtStatus.PAID else DebtStatus.PARTIAL

            val updatedDebt = debt.copy(
                paidAmount = newPaid,
                remainingAmount = newRemaining,
                status = newStatus.name,
                updatedAt = now
            )
            dao.updateDebt(updatedDebt)
            logAudit("debts_receivables", debt.id, "UPDATE", gson.toJson(debt), gson.toJson(updatedDebt))
        }
    }

    // ==================== 8. CADANGKAN, PULIHKAN & RESET LOKAL ====================
    suspend fun exportFullBackupJson(): String {
        val profile = dao.getBusinessProfileOnce()
            ?: throw IllegalStateException("Belum ada data usaha untuk dicadangkan.")
        val settings = dao.getAppSettingsOnce() ?: AppSettingsEntity(businessId = profile.id)

        val payload = BeniagoBackupPayload(
            businessProfile = profile,
            appSettings = settings,
            categories = dao.getAllCategoriesOnce(),
            paymentMethods = dao.getAllPaymentMethodsOnce(),
            cashAccounts = dao.getAllCashAccountsOnce(),
            shifts = dao.getAllShiftsOnce(),
            parties = dao.getAllPartiesOnce(),
            transactions = dao.getAllTransactionsRawOnce(),
            transactionItems = dao.getAllTransactionItemsOnce(),
            transactionPayments = dao.getAllTransactionPaymentsOnce(),
            products = dao.getAllProductsOnce(),
            stockMovements = dao.getAllStockMovementsOnce(),
            stockBatches = dao.getAllStockBatchesOnce(),
            recipes = dao.getAllRecipesOnce(),
            recipeItems = dao.getAllRecipeItemsOnce(),
            debtsReceivables = dao.getAllDebtsOnce(),
            debtPayments = dao.getAllDebtPaymentsOnce(),
            auditLogs = dao.getAllAuditLogsOnce()
        )
        return gson.toJson(payload)
    }

    suspend fun restoreFromBackupJson(rawJson: String) {
        val payload = try {
            gson.fromJson(rawJson, BeniagoBackupPayload::class.java)
        } catch (e: Exception) {
            throw IllegalArgumentException("Format file cadangan tidak valid atau rusak.")
        }

        require(payload != null && payload.appName == "Beniago" && payload.businessProfile.businessName.isNotBlank()) {
            "File ini bukan file cadangan Beniago yang sah."
        }

        // Pemulihan atomik: jika gagal di tengah jalan, seluruh transaksi dibatalkan otomatis (tidak setengah jadi)
        db.withTransaction {
            db.clearAllTables()

            dao.insertBusinessProfile(payload.businessProfile)
            dao.insertAppSettings(payload.appSettings)
            dao.insertCategories(payload.categories)
            dao.insertPaymentMethods(payload.paymentMethods)
            dao.insertCashAccounts(payload.cashAccounts)
            dao.insertShifts(payload.shifts)
            dao.insertParties(payload.parties)
            dao.insertProducts(payload.products)
            dao.insertTransactions(payload.transactions)
            dao.insertTransactionItems(payload.transactionItems)
            dao.insertTransactionPayments(payload.transactionPayments)
            dao.insertStockMovements(payload.stockMovements)
            dao.insertStockBatches(payload.stockBatches)
            dao.insertRecipes(payload.recipes)
            dao.insertRecipeItems(payload.recipeItems)
            dao.insertDebts(payload.debtsReceivables)
            dao.insertDebtPayments(payload.debtPayments)
            dao.insertAuditLogs(payload.auditLogs)

            logAudit("system", payload.businessProfile.id, "RESTORE", null, "Pemulihan cadangan lokal berhasil")
        }
    }

    suspend fun resetAllApplicationData() {
        db.withTransaction {
            db.clearAllTables()
        }
    }

    private suspend fun generateTransactionNumber(type: TransactionType, dateMillis: Long): String {
        val prefix = when (type) {
            TransactionType.SALE -> "JUAL"
            TransactionType.PURCHASE -> "BELI"
            TransactionType.EXPENSE -> "BIAYA"
            TransactionType.OTHER_INCOME -> "MASUK"
            TransactionType.OWNER_IN -> "MODAL"
            TransactionType.OWNER_OUT -> "PRIVE"
            TransactionType.STOCK_ADJUSTMENT -> "STOK"
            TransactionType.WASTE -> "RUSAK"
            TransactionType.TRANSFER -> "PINDAH"
            TransactionType.REFUND -> "RETUR"
        }
        val datePart = SimpleDateFormat("yyMMdd", Locale.US).format(Date(dateMillis))
        val randomSuffix = (1000..9999).random()
        return "$prefix-$datePart-$randomSuffix"
    }

    private suspend fun logAudit(
        tableName: String,
        recordId: String,
        action: String,
        oldValue: String?,
        newValue: String?
    ) {
        dao.insertAuditLog(
            AuditLogEntity(
                tableName = tableName,
                recordId = recordId,
                action = action,
                oldValue = oldValue,
                newValue = newValue
            )
        )
    }
}
