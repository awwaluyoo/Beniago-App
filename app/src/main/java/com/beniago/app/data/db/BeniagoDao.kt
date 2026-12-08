package com.beniago.app.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// Relasi Lengkap Transaksi (Item + Pembayaran + Kategori + Pihak)
data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transaction_id"
    )
    val items: List<TransactionItemEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "transaction_id"
    )
    val payments: List<TransactionPaymentEntity>,
    @Relation(
        parentColumn = "category_id",
        entityColumn = "id"
    )
    val category: CategoryEntity?,
    @Relation(
        parentColumn = "party_id",
        entityColumn = "id"
    )
    val party: PartyEntity?
)

// Relasi Resep dengan Bahan-Bahannya
data class RecipeWithItems(
    @Embedded val recipe: RecipeEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipe_id"
    )
    val items: List<RecipeItemEntity>
)

// Relasi Utang/Piutang dengan Pihak Terkait & Riwayat Cicilan
data class DebtWithDetails(
    @Embedded val debt: DebtReceivableEntity,
    @Relation(
        parentColumn = "party_id",
        entityColumn = "id"
    )
    val party: PartyEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "debt_id"
    )
    val payments: List<DebtPaymentEntity>
)

@Dao
interface BeniagoDao {

    // ==================== PROFIL & PENGATURAN ====================
    @Query("SELECT * FROM business_profile LIMIT 1")
    fun observeBusinessProfile(): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profile LIMIT 1")
    suspend fun getBusinessProfileOnce(): BusinessProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBusinessProfile(profile: BusinessProfileEntity)

    @Update
    suspend fun updateBusinessProfile(profile: BusinessProfileEntity)

    @Query("SELECT * FROM app_settings LIMIT 1")
    fun observeAppSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings LIMIT 1")
    suspend fun getAppSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppSettings(settings: AppSettingsEntity)

    @Update
    suspend fun updateAppSettings(settings: AppSettingsEntity)

    // ==================== KATEGORI, METODE BAYAR, AKUN KAS ====================
    @Query("SELECT * FROM categories WHERE is_active = 1 ORDER BY is_default DESC, name ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Query("SELECT * FROM payment_methods WHERE is_active = 1 ORDER BY created_at ASC")
    fun observeActivePaymentMethods(): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods")
    suspend fun getAllPaymentMethodsOnce(): List<PaymentMethodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentMethods(methods: List<PaymentMethodEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentMethod(method: PaymentMethodEntity)

    @Query("SELECT * FROM cash_accounts WHERE is_active = 1 ORDER BY created_at ASC")
    fun observeActiveCashAccounts(): Flow<List<CashAccountEntity>>

    @Query("SELECT * FROM cash_accounts")
    suspend fun getAllCashAccountsOnce(): List<CashAccountEntity>

    @Query("SELECT * FROM cash_accounts WHERE id = :id")
    suspend fun getCashAccountById(id: String): CashAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashAccount(account: CashAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashAccounts(accounts: List<CashAccountEntity>)

    @Update
    suspend fun updateCashAccount(account: CashAccountEntity)

    // ==================== SHIFT ====================
    @Query("SELECT * FROM shifts WHERE status = 'OPEN' ORDER BY start_time DESC LIMIT 1")
    fun observeActiveShift(): Flow<ShiftEntity?>

    @Query("SELECT * FROM shifts WHERE status = 'OPEN' ORDER BY start_time DESC LIMIT 1")
    suspend fun getActiveShiftOnce(): ShiftEntity?

    @Query("SELECT * FROM shifts ORDER BY start_time DESC")
    fun observeAllShifts(): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts")
    suspend fun getAllShiftsOnce(): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun getShiftById(id: String): ShiftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: ShiftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShifts(shifts: List<ShiftEntity>)

    @Update
    suspend fun updateShift(shift: ShiftEntity)

    // ==================== PIHAK TERKAIT (PELANGGAN / PEMASOK) ====================
    @Query("SELECT * FROM parties ORDER BY name ASC")
    fun observeAllParties(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties")
    suspend fun getAllPartiesOnce(): List<PartyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParty(party: PartyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParties(parties: List<PartyEntity>)

    // ==================== TRANSAKSI, ITEM & PEMBAYARAN ====================
    @Transaction
    @Query("SELECT * FROM transactions WHERE deleted_at IS NULL ORDER BY transaction_date DESC, created_at DESC")
    fun observeAllTransactionsWithDetails(): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM transactions 
        WHERE deleted_at IS NULL 
        AND transaction_date BETWEEN :startTime AND :endTime 
        ORDER BY transaction_date DESC, created_at DESC
        """
    )
    fun observeTransactionsInRange(startTime: Long, endTime: Long): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionWithDetailsById(id: String): TransactionWithDetails?

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsRawOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transaction_items")
    suspend fun getAllTransactionItemsOnce(): List<TransactionItemEntity>

    @Query("SELECT * FROM transaction_payments")
    suspend fun getAllTransactionPaymentsOnce(): List<TransactionPaymentEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE deleted_at IS NULL AND transaction_date BETWEEN :startTime AND :endTime")
    suspend fun countTransactionsInRange(startTime: Long, endTime: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionItems(items: List<TransactionItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionPayments(payments: List<TransactionPaymentEntity>)

    // ==================== PRODUK, STOK, BATCH & RESEP ====================
    @Query("SELECT * FROM products WHERE is_active = 1 ORDER BY name ASC")
    fun observeActiveProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE is_active = 1 AND track_stock = 1 AND current_stock <= minimum_stock ORDER BY current_stock ASC")
    fun observeLowStockProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products")
    suspend fun getAllProductsOnce(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProductById(id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("SELECT * FROM stock_movements ORDER BY movement_date DESC, created_at DESC")
    fun observeAllStockMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE product_id = :productId ORDER BY movement_date DESC, created_at DESC")
    fun observeStockMovementsByProduct(productId: String): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements")
    suspend fun getAllStockMovementsOnce(): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovements(movements: List<StockMovementEntity>)

    @Query("SELECT * FROM stock_batches WHERE product_id = :productId ORDER BY batch_date ASC")
    suspend fun getStockBatchesByProduct(productId: String): List<StockBatchEntity>

    @Query("SELECT * FROM stock_batches")
    suspend fun getAllStockBatchesOnce(): List<StockBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockBatch(batch: StockBatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockBatches(batches: List<StockBatchEntity>)

    @Transaction
    @Query("SELECT * FROM recipes WHERE is_active = 1")
    fun observeActiveRecipesWithItems(): Flow<List<RecipeWithItems>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE product_id = :productId AND is_active = 1 LIMIT 1")
    suspend fun getActiveRecipeForProduct(productId: String): RecipeWithItems?

    @Query("SELECT * FROM recipes")
    suspend fun getAllRecipesOnce(): List<RecipeEntity>

    @Query("SELECT * FROM recipe_items")
    suspend fun getAllRecipeItemsOnce(): List<RecipeItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipes(recipes: List<RecipeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeItems(items: List<RecipeItemEntity>)

    @Query("DELETE FROM recipe_items WHERE recipe_id = :recipeId")
    suspend fun deleteRecipeItemsByRecipeId(recipeId: String)

    // ==================== UTANG & PIUTANG ====================
    @Transaction
    @Query("SELECT * FROM debts_receivables ORDER BY due_date ASC, created_at DESC")
    fun observeAllDebtsWithDetails(): Flow<List<DebtWithDetails>>

    @Query("SELECT * FROM debts_receivables WHERE id = :id")
    suspend fun getDebtById(id: String): DebtReceivableEntity?

    @Query("SELECT * FROM debts_receivables")
    suspend fun getAllDebtsOnce(): List<DebtReceivableEntity>

    @Query("SELECT * FROM debt_payments")
    suspend fun getAllDebtPaymentsOnce(): List<DebtPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtReceivableEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebts(debts: List<DebtReceivableEntity>)

    @Update
    suspend fun updateDebt(debt: DebtReceivableEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebtPayment(payment: DebtPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebtPayments(payments: List<DebtPaymentEntity>)

    // ==================== AUDIT LOG ====================
    @Query("SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT 200")
    fun observeRecentAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs")
    suspend fun getAllAuditLogsOnce(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogs(logs: List<AuditLogEntity>)
}
