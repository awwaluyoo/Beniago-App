package com.beniago.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

// 1. Profil Usaha
@Entity(tableName = "business_profile")
data class BusinessProfileEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_name") val businessName: String,
    @ColumnInfo(name = "business_type") val businessType: String,
    @ColumnInfo(name = "description") val description: String = "",
    @ColumnInfo(name = "owner_name") val ownerName: String = "",
    @ColumnInfo(name = "phone") val phone: String = "",
    @ColumnInfo(name = "address") val address: String = "",
    @ColumnInfo(name = "logo_path") val logoPath: String? = null,
    @ColumnInfo(name = "currency") val currency: String = "IDR",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

// 2. Pengaturan Aplikasi
@Entity(
    tableName = "app_settings",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["business_id"])]
)
data class AppSettingsEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "date_format") val dateFormat: String = "dd/MM/yyyy",
    @ColumnInfo(name = "week_start_day") val weekStartDay: Int = 1, // 1 = Senin, 7 = Minggu
    @ColumnInfo(name = "default_period") val defaultPeriod: String = ReportPeriodType.MONTHLY.name,
    @ColumnInfo(name = "default_hpp_method") val defaultHppMethod: String = HppMethod.AUTO_AVERAGE.name,
    @ColumnInfo(name = "allow_negative_stock") val allowNegativeStock: Boolean = false,
    @ColumnInfo(name = "theme_mode") val themeMode: String = ThemeMode.SYSTEM.name,
    @ColumnInfo(name = "font_size") val fontSize: String = FontScaleMode.NORMAL.name,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

// 3. Kategori Transaksi
@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["business_id"]), Index(value = ["category_type"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "category_type") val categoryType: String, // SALE, EXPENSE, OTHER_INCOME, dll
    @ColumnInfo(name = "description") val description: String = "",
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

// 4. Metode Pembayaran
@Entity(
    tableName = "payment_methods",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["business_id"])]
)
data class PaymentMethodEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "name") val name: String, // Tunai, Transfer Bank, QRIS, E-Wallet
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

// 5. Akun Kas & Rekening
@Entity(
    tableName = "cash_accounts",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["business_id"])]
)
data class CashAccountEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "name") val name: String, // Kas Laci, Rekening BCA, Dana Usaha
    @ColumnInfo(name = "account_type") val accountType: String, // CASH, BANK, EWALLET
    @ColumnInfo(name = "opening_balance") val openingBalance: Long = 0L,
    @ColumnInfo(name = "opening_date") val openingDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

// 6. Shift Kasir / Operasional
@Entity(
    tableName = "shifts",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["business_id"]), Index(value = ["status"])]
)
data class ShiftEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "shift_name") val shiftName: String,
    @ColumnInfo(name = "start_time") val startTime: Long,
    @ColumnInfo(name = "end_time") val endTime: Long? = null,
    @ColumnInfo(name = "opening_cash") val openingCash: Long = 0L,
    @ColumnInfo(name = "expected_cash") val expectedCash: Long = 0L,
    @ColumnInfo(name = "actual_cash") val actualCash: Long? = null,
    @ColumnInfo(name = "cash_difference") val cashDifference: Long? = null,
    @ColumnInfo(name = "status") val status: String = ShiftStatus.OPEN.name,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

// 7. Pihak Terkait (Pelanggan / Pemasok)
@Entity(
    tableName = "parties",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["business_id"]), Index(value = ["party_type"])]
)
data class PartyEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "party_type") val partyType: String = PartyType.CUSTOMER.name,
    @ColumnInfo(name = "phone") val phone: String = "",
    @ColumnInfo(name = "address") val address: String = "",
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

// 8. Transaksi Utama
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ShiftEntity::class,
            parentColumns = ["id"],
            childColumns = ["shift_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["party_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["business_id"]),
        Index(value = ["shift_id"]),
        Index(value = ["category_id"]),
        Index(value = ["party_id"]),
        Index(value = ["transaction_date"]),
        Index(value = ["transaction_type"]),
        Index(value = ["status"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "shift_id") val shiftId: String? = null,
    @ColumnInfo(name = "category_id") val categoryId: String? = null,
    @ColumnInfo(name = "party_id") val partyId: String? = null,
    @ColumnInfo(name = "transaction_number") val transactionNumber: String,
    @ColumnInfo(name = "transaction_type") val transactionType: String,
    @ColumnInfo(name = "transaction_date") val transactionDate: Long,
    @ColumnInfo(name = "subtotal") val subtotal: Long = 0L,
    @ColumnInfo(name = "discount_total") val discountTotal: Long = 0L,
    @ColumnInfo(name = "tax_total") val taxTotal: Long = 0L,
    @ColumnInfo(name = "grand_total") val grandTotal: Long = 0L,
    @ColumnInfo(name = "total_hpp") val totalHpp: Long = 0L,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "status") val status: String = TransactionStatus.COMPLETED.name,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null
)

// 9. Produk & Jasa
@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["business_id"]),
        Index(value = ["sku"]),
        Index(value = ["barcode"]),
        Index(value = ["is_active"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "sku") val sku: String = "",
    @ColumnInfo(name = "barcode") val barcode: String = "",
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "product_type") val productType: String = ProductType.GOODS.name,
    @ColumnInfo(name = "unit") val unit: String = "pcs",
    @ColumnInfo(name = "track_stock") val trackStock: Boolean = true,
    @ColumnInfo(name = "hpp_method") val hppMethod: String = HppMethod.AUTO_AVERAGE.name,
    @ColumnInfo(name = "manual_hpp") val manualHpp: Long = 0L,
    @ColumnInfo(name = "average_cost") val averageCost: Long = 0L,
    @ColumnInfo(name = "selling_price") val sellingPrice: Long = 0L,
    @ColumnInfo(name = "minimum_stock") val minimumStock: Double = 0.0,
    @ColumnInfo(name = "current_stock") val currentStock: Double = 0.0,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

// 10. Rincian Item Transaksi (Menyimpan Snapshot HPP saat transaksi terjadi)
@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["transaction_id"]), Index(value = ["product_id"])]
)
data class TransactionItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "product_id") val productId: String? = null,
    @ColumnInfo(name = "item_name_snapshot") val itemNameSnapshot: String,
    @ColumnInfo(name = "quantity") val quantity: Double,
    @ColumnInfo(name = "unit") val unit: String = "pcs",
    @ColumnInfo(name = "unit_price") val unitPrice: Long = 0L,
    @ColumnInfo(name = "discount") val discount: Long = 0L,
    @ColumnInfo(name = "line_total") val lineTotal: Long = 0L,
    @ColumnInfo(name = "hpp_method") val hppMethod: String = HppMethod.AUTO_AVERAGE.name,
    @ColumnInfo(name = "hpp_unit") val hppUnit: Long = 0L,
    @ColumnInfo(name = "hpp_total") val hppTotal: Long = 0L,
    @ColumnInfo(name = "notes") val notes: String = ""
)

// 11. Pembayaran Transaksi (Mendukung Multi-Metode Pembayaran dalam 1 Transaksi)
@Entity(
    tableName = "transaction_payments",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CashAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["cash_account_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PaymentMethodEntity::class,
            parentColumns = ["id"],
            childColumns = ["payment_method_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["transaction_id"]),
        Index(value = ["cash_account_id"]),
        Index(value = ["payment_method_id"]),
        Index(value = ["payment_date"])
    ]
)
data class TransactionPaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "cash_account_id") val cashAccountId: String,
    @ColumnInfo(name = "payment_method_id") val paymentMethodId: String? = null,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "payment_date") val paymentDate: Long,
    @ColumnInfo(name = "notes") val notes: String = "" // "TRANSFER_OUT", "TRANSFER_IN", atau catatan umum
)

// 12. Riwayat Pergerakan Stok
@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["business_id"]),
        Index(value = ["product_id"]),
        Index(value = ["transaction_id"]),
        Index(value = ["movement_date"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String? = null,
    @ColumnInfo(name = "movement_type") val movementType: String,
    @ColumnInfo(name = "quantity_in") val quantityIn: Double = 0.0,
    @ColumnInfo(name = "quantity_out") val quantityOut: Double = 0.0,
    @ColumnInfo(name = "unit_cost") val unitCost: Long = 0L,
    @ColumnInfo(name = "total_cost") val totalCost: Long = 0L,
    @ColumnInfo(name = "movement_date") val movementDate: Long,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

// 13. Batch Stok Masuk (Pelacakan Biaya & Lapisan Stok)
@Entity(
    tableName = "stock_batches",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["product_id"]), Index(value = ["transaction_id"]), Index(value = ["batch_date"])]
)
data class StockBatchEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String? = null,
    @ColumnInfo(name = "batch_date") val batchDate: Long,
    @ColumnInfo(name = "quantity_in") val quantityIn: Double,
    @ColumnInfo(name = "remaining_quantity") val remainingQuantity: Double,
    @ColumnInfo(name = "unit_cost") val unitCost: Long,
    @ColumnInfo(name = "total_cost") val totalCost: Long,
    @ColumnInfo(name = "notes") val notes: String = ""
)

// 14. Resep / Komposisi Produk Produksi
@Entity(
    tableName = "recipes",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["product_id"])]
)
data class RecipeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "recipe_name") val recipeName: String,
    @ColumnInfo(name = "output_quantity") val outputQuantity: Double = 1.0,
    @ColumnInfo(name = "output_unit") val outputUnit: String = "porsi",
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

// 15. Rincian Bahan Resep (Mendukung Persentase Susut)
@Entity(
    tableName = "recipe_items",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipe_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["component_product_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["recipe_id"]), Index(value = ["component_product_id"])]
)
data class RecipeItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "recipe_id") val recipeId: String,
    @ColumnInfo(name = "component_product_id") val componentProductId: String,
    @ColumnInfo(name = "quantity") val quantity: Double,
    @ColumnInfo(name = "unit") val unit: String = "gram",
    @ColumnInfo(name = "waste_percentage") val wastePercentage: Double = 0.0, // Persentase susut (0.0 - 99.0)
    @ColumnInfo(name = "notes") val notes: String = ""
)

// 16. Utang & Piutang
@Entity(
    tableName = "debts_receivables",
    foreignKeys = [
        ForeignKey(
            entity = BusinessProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["business_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["party_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["business_id"]),
        Index(value = ["party_id"]),
        Index(value = ["transaction_id"]),
        Index(value = ["debt_type"]),
        Index(value = ["status"]),
        Index(value = ["due_date"])
    ]
)
data class DebtReceivableEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "business_id") val businessId: String,
    @ColumnInfo(name = "party_id") val partyId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String? = null,
    @ColumnInfo(name = "debt_type") val debtType: String, // PAYABLE (Utang) atau RECEIVABLE (Piutang)
    @ColumnInfo(name = "total_amount") val totalAmount: Long,
    @ColumnInfo(name = "paid_amount") val paidAmount: Long = 0L,
    @ColumnInfo(name = "remaining_amount") val remainingAmount: Long,
    @ColumnInfo(name = "due_type") val dueType: String = DueType.MONTHLY.name, // DAILY atau MONTHLY
    @ColumnInfo(name = "due_date") val dueDate: Long,
    @ColumnInfo(name = "due_time") val dueTime: String? = null, // Format "HH:mm" untuk tempo harian
    @ColumnInfo(name = "status") val status: String = DebtStatus.UNPAID.name,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

// 17. Pembayaran Cicilan Utang / Piutang
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtReceivableEntity::class,
            parentColumns = ["id"],
            childColumns = ["debt_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CashAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["cash_account_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["debt_id"]), Index(value = ["cash_account_id"]), Index(value = ["payment_date"])]
)
data class DebtPaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "debt_id") val debtId: String,
    @ColumnInfo(name = "cash_account_id") val cashAccountId: String,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "payment_date") val paymentDate: Long,
    @ColumnInfo(name = "notes") val notes: String = ""
)

// 18. Riwayat Perubahan (Audit Log)
@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["table_name"]), Index(value = ["record_id"]), Index(value = ["created_at"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "table_name") val tableName: String,
    @ColumnInfo(name = "record_id") val recordId: String,
    @ColumnInfo(name = "action") val action: String, // INSERT, UPDATE, VOID, DELETE, RESTORE
    @ColumnInfo(name = "old_value") val oldValue: String? = null,
    @ColumnInfo(name = "new_value") val newValue: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
