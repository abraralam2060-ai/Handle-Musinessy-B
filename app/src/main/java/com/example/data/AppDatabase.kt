package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        OrganizationEntity::class,
        PartyEntity::class,
        ItemEntity::class,
        StockMovementEntity::class,
        BillEntity::class,
        BillLineEntity::class,
        PurchaseEntity::class,
        PurchaseLineEntity::class,
        PaymentEntity::class,
        ExpenseEntity::class,
        EmployeeEntity::class,
        PayrollRunEntity::class,
        TaxDepositEntity::class,
        JournalEntryEntity::class,
        JournalLineEntity::class,
        ActivityLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun organizationDao(): OrganizationDao
    abstract fun partyDao(): PartyDao
    abstract fun itemDao(): ItemDao
    abstract fun billDao(): BillDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun paymentDao(): PaymentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun payrollDao(): PayrollDao
    abstract fun taxDepositDao(): TaxDepositDao
    abstract fun journalDao(): JournalDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        const val DB_NAME = "ird_billing.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
        }

        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}
