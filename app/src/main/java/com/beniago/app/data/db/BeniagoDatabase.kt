package com.beniago.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BusinessProfileEntity::class,
        AppSettingsEntity::class,
        CategoryEntity::class,
        PaymentMethodEntity::class,
        CashAccountEntity::class,
        ShiftEntity::class,
        PartyEntity::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        TransactionPaymentEntity::class,
        ProductEntity::class,
        StockMovementEntity::class,
        StockBatchEntity::class,
        RecipeEntity::class,
        RecipeItemEntity::class,
        DebtReceivableEntity::class,
        DebtPaymentEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class BeniagoDatabase : RoomDatabase() {

    abstract fun beniagoDao(): BeniagoDao

    companion object {
        const val DATABASE_NAME = "beniago_offline.db"

        @Volatile
        private var INSTANCE: BeniagoDatabase? = null

        fun getInstance(context: Context): BeniagoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BeniagoDatabase::class.java,
                    DATABASE_NAME
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
