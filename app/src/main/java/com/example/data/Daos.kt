package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OrganizationDao {
    @Query("SELECT * FROM organizations ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<OrganizationEntity>>

    @Query("SELECT * FROM organizations WHERE id = :id")
    suspend fun getById(id: Long): OrganizationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(org: OrganizationEntity): Long

    @Update
    suspend fun update(org: OrganizationEntity)
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties WHERE orgId = :orgId AND isArchived = 0 ORDER BY name ASC")
    fun observeActive(orgId: Long): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE orgId = :orgId ORDER BY name ASC")
    fun observeAll(orgId: Long): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE id = :id")
    suspend fun getById(id: Long): PartyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(party: PartyEntity): Long

    @Update
    suspend fun update(party: PartyEntity)

    @Query("UPDATE parties SET isArchived = 1 WHERE id = :id")
    suspend fun archive(id: Long)
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM items WHERE orgId = :orgId AND isArchived = 0 ORDER BY name ASC")
    fun observeActive(orgId: Long): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE orgId = :orgId ORDER BY name ASC")
    fun observeAll(orgId: Long): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun getById(id: Long): ItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ItemEntity): Long

    @Update
    suspend fun update(item: ItemEntity)

    @Query("UPDATE items SET stockQty = stockQty + :delta WHERE id = :itemId AND isService = 0")
    suspend fun adjustStock(itemId: Long, delta: Double)

    @Query("SELECT * FROM stock_movements WHERE orgId = :orgId ORDER BY createdAt DESC")
    fun observeMovements(orgId: Long): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE itemId = :itemId ORDER BY createdAt DESC")
    fun observeMovementsForItem(itemId: Long): Flow<List<StockMovementEntity>>

    @Insert
    suspend fun insertMovement(movement: StockMovementEntity): Long
}

@Dao
interface BillDao {
    @Transaction
    @Query("SELECT * FROM bills WHERE orgId = :orgId ORDER BY createdAt DESC, id DESC")
    fun observeAllWithLines(orgId: Long): Flow<List<BillWithLines>>

    @Transaction
    @Query("SELECT * FROM bills WHERE id = :billId")
    suspend fun getWithLines(billId: Long): BillWithLines?

    @Query("SELECT * FROM bills WHERE id = :billId")
    suspend fun getById(billId: Long): BillEntity?

    @Query("SELECT COUNT(*) FROM bills WHERE orgId = :orgId AND fiscalYear = :fiscalYear AND billType IN ('TAX_INVOICE', 'ABBREVIATED_TAX_INVOICE', 'PAN_INVOICE') AND billNumber != ''")
    suspend fun countIssuedMainBills(orgId: Long, fiscalYear: String): Int

    @Query("SELECT COUNT(*) FROM bills WHERE orgId = :orgId AND fiscalYear = :fiscalYear AND billType = :noteType AND billNumber != ''")
    suspend fun countIssuedNotes(orgId: Long, fiscalYear: String, noteType: String): Int

    @Query("SELECT COUNT(*) FROM bills WHERE originalBillId = :billId AND status = 'ISSUED'")
    suspend fun countActiveNotesForBill(billId: Long): Int

    @Query("SELECT * FROM bills WHERE orgId = :orgId AND status != 'DRAFT' AND cbmsSynced = 0")
    suspend fun getPendingCbmsBills(orgId: Long): List<BillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity): Long

    @Update
    suspend fun updateBill(bill: BillEntity)

    @Insert
    suspend fun insertLines(lines: List<BillLineEntity>)

    @Query("DELETE FROM bill_lines WHERE billId = :billId")
    suspend fun deleteLinesForBill(billId: Long)

    @Query("DELETE FROM bills WHERE id = :billId AND status = 'DRAFT'")
    suspend fun deleteDraft(billId: Long)
}

@Dao
interface PurchaseDao {
    @Transaction
    @Query("SELECT * FROM purchases WHERE orgId = :orgId ORDER BY bsDate DESC, id DESC")
    fun observeAllWithLines(orgId: Long): Flow<List<PurchaseWithLines>>

    @Transaction
    @Query("SELECT * FROM purchases WHERE id = :purchaseId")
    suspend fun getWithLines(purchaseId: Long): PurchaseWithLines?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: PurchaseEntity): Long

    @Update
    suspend fun updatePurchase(purchase: PurchaseEntity)

    @Insert
    suspend fun insertLines(lines: List<PurchaseLineEntity>)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE orgId = :orgId ORDER BY createdAt DESC, id DESC")
    fun observeAll(orgId: Long): Flow<List<PaymentEntity>>

    @Insert
    suspend fun insert(payment: PaymentEntity): Long

    @Query("UPDATE payments SET isCancelled = 1, cancelReason = :reason WHERE billId = :billId AND isCancelled = 0")
    suspend fun cancelPaymentsForBill(billId: Long, reason: String)

    @Query("UPDATE payments SET isCancelled = 1, cancelReason = :reason WHERE purchaseId = :purchaseId AND isCancelled = 0")
    suspend fun cancelPaymentsForPurchase(purchaseId: Long, reason: String)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE orgId = :orgId ORDER BY bsDate DESC, id DESC")
    fun observeAll(orgId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): ExpenseEntity?

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)
}

@Dao
interface PayrollDao {
    @Query("SELECT * FROM employees WHERE orgId = :orgId AND isArchived = 0 ORDER BY name ASC")
    fun observeEmployees(orgId: Long): Flow<List<EmployeeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployee(employee: EmployeeEntity): Long

    @Update
    suspend fun updateEmployee(employee: EmployeeEntity)

    @Query("SELECT * FROM payroll_runs WHERE orgId = :orgId ORDER BY bsMonthKey DESC, id DESC")
    fun observePayrollRuns(orgId: Long): Flow<List<PayrollRunEntity>>

    @Insert
    suspend fun insertPayrollRun(run: PayrollRunEntity): Long
}

@Dao
interface TaxDepositDao {
    @Query("SELECT * FROM tax_deposits WHERE orgId = :orgId ORDER BY bsDate DESC, id DESC")
    fun observeAll(orgId: Long): Flow<List<TaxDepositEntity>>

    @Insert
    suspend fun insert(deposit: TaxDepositEntity): Long
}

@Dao
interface JournalDao {
    @Transaction
    @Query("SELECT * FROM journal_entries WHERE orgId = :orgId ORDER BY bsDate ASC, id ASC")
    fun observeAllWithLines(orgId: Long): Flow<List<JournalWithLines>>

    @Insert
    suspend fun insertEntry(entry: JournalEntryEntity): Long

    @Insert
    suspend fun insertLines(lines: List<JournalLineEntity>)
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs WHERE orgId = :orgId ORDER BY timestampMs DESC, id DESC")
    fun observeAll(orgId: Long): Flow<List<ActivityLogEntity>>

    @Insert
    suspend fun insert(log: ActivityLogEntity): Long
}
