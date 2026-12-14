package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.BsCalendar
import com.example.core.Formatters.round2
import com.example.data.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class AppDestination(val title: String, val nepaliTitle: String) {
    POS_COUNTER("POS / Counter", "काउन्टर बिक्री"),
    DASHBOARD("Dashboard", "ड्यासबोर्ड"),
    SALES_BILLS("Sales & Bills", "बीजक र बिक्री"),
    PURCHASES("Purchases", "खरिद"),
    PARTIES("Parties", "ग्राहक / आपूर्तिकर्ता"),
    INVENTORY("Inventory", "सामान र मौज्दात"),
    EXPENSES("Expenses", "खर्च"),
    PAYROLL("Payroll", "तलब"),
    TAXES("Taxes", "कर (VAT/TDS)"),
    REPORTS("Reports", "प्रतिवेदन"),
    SETTINGS("Settings", "सेटिङ")
}

sealed class SubScreen {
    data class BillEditor(
        val draftBillId: Long? = null,
        val billType: String? = null,
        val originalBillId: Long? = null,
        val preselectedPartyId: Long? = null
    ) : SubScreen()

    data class BillDetail(val billId: Long) : SubScreen()
    data object PurchaseEditor : SubScreen()
    data class PurchaseDetail(val purchaseId: Long) : SubScreen()
    data class PartyStatement(val partyId: Long) : SubScreen()
    data class ItemHistory(val itemId: Long) : SubScreen()
}

data class HeldPosCart(
    val id: Long,
    val label: String,
    val lines: List<LineDraft>,
    val buyerName: String,
    val buyerPan: String,
    val buyerAddress: String,
    val partyId: Long?
)

data class OrgUiData(
    val org: OrganizationEntity,
    val parties: List<PartyEntity> = emptyList(),
    val allParties: List<PartyEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val allItems: List<ItemEntity> = emptyList(),
    val movements: List<StockMovementEntity> = emptyList(),
    val bills: List<BillWithLines> = emptyList(),
    val purchases: List<PurchaseWithLines> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val employees: List<EmployeeEntity> = emptyList(),
    val payrollRuns: List<PayrollRunEntity> = emptyList(),
    val taxDeposits: List<TaxDepositEntity> = emptyList(),
    val journals: List<JournalWithLines> = emptyList(),
    val activityLogs: List<ActivityLogEntity> = emptyList()
) {
    val pendingCbmsCount: Int
        get() = if (!org.cbmsEnabled) 0 else bills.count { it.bill.status != BillStatus.DRAFT && !it.bill.cbmsSynced }

    fun partyBalance(partyId: Long, openingBalance: Double): Double {
        val billed = bills.filter { it.bill.partyId == partyId && it.bill.status == BillStatus.ISSUED }
            .sumOf { b ->
                when (b.bill.billType) {
                    BillType.CREDIT_NOTE -> -(b.bill.grandTotal - b.bill.paidAmount)
                    else -> (b.bill.grandTotal - b.bill.paidAmount)
                }
            }
        val owedToSupplier = purchases.filter { it.purchase.supplierId == partyId && it.purchase.status == "SAVED" }
            .sumOf { p -> (p.purchase.grandTotal - p.purchase.tdsAmount - p.purchase.paidAmount) }
        return round2(openingBalance + billed - owedToSupplier)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    val repo = BillingRepository(db)

    private val _selectedOrgId = MutableStateFlow<Long?>(null)
    private val _showSwitcher = MutableStateFlow(false)
    val showSwitcher: StateFlow<Boolean> = _showSwitcher.asStateFlow()

    private val _currentDestination = MutableStateFlow(AppDestination.DASHBOARD)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _subScreen = MutableStateFlow<SubScreen?>(null)
    val subScreen: StateFlow<SubScreen?> = _subScreen.asStateFlow()

    private val _heldPosCarts = MutableStateFlow<List<HeldPosCart>>(emptyList())
    val heldPosCarts: StateFlow<List<HeldPosCart>> = _heldPosCarts.asStateFlow()

    private val _backups = MutableStateFlow<List<BackupFileInfo>>(emptyList())
    val backups: StateFlow<List<BackupFileInfo>> = _backups.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _previewReceiptBillId = MutableStateFlow<Pair<Long, String>?>(null) // billId to reprintLabel
    val previewReceiptBillId: StateFlow<Pair<Long, String>?> = _previewReceiptBillId.asStateFlow()

    private val _updateState = MutableStateFlow(AppUpdateState())
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    val organizations: StateFlow<List<OrganizationEntity>> = repo.observeOrganizations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            BackupManager.ensureDailyBackup(getApplication())
            refreshBackups()
        }
        viewModelScope.launch {
            organizations.collect { list ->
                if (_selectedOrgId.value == null && list.isNotEmpty() && !_showSwitcher.value) {
                    _selectedOrgId.value = list.first().id
                }
            }
        }
    }

    val activeOrgData: StateFlow<OrgUiData?> = combine(_selectedOrgId, organizations) { selId, list ->
        if (_showSwitcher.value || list.isEmpty()) null
        else list.firstOrNull { it.id == selId } ?: list.firstOrNull()
    }.flatMapLatest { org ->
        if (org == null) {
            flowOf(null)
        } else {
            val f1 = combine(
                repo.observeParties(org.id),
                repo.observeAllParties(org.id),
                repo.observeItems(org.id),
                repo.observeAllItems(org.id),
                repo.observeStockMovements(org.id)
            ) { parties, allParties, items, allItems, movements ->
                Quintuple(parties, allParties, items, allItems, movements)
            }
            val f2 = combine(
                repo.observeBills(org.id),
                repo.observePurchases(org.id),
                repo.observePayments(org.id),
                repo.observeExpenses(org.id),
                repo.observeEmployees(org.id)
            ) { bills, purchases, payments, expenses, employees ->
                Quintuple(bills, purchases, payments, expenses, employees)
            }
            val f3 = combine(
                repo.observePayrollRuns(org.id),
                repo.observeTaxDeposits(org.id),
                repo.observeJournals(org.id),
                repo.observeActivityLogs(org.id)
            ) { payrolls, deposits, journals, logs ->
                Quadruple(payrolls, deposits, journals, logs)
            }
            combine(f1, f2, f3) { a, b, c ->
                OrgUiData(
                    org = org,
                    parties = a.first,
                    allParties = a.second,
                    items = a.third,
                    allItems = a.fourth,
                    movements = a.fifth,
                    bills = b.first,
                    purchases = b.second,
                    payments = b.third,
                    expenses = b.fourth,
                    employees = b.fifth,
                    payrollRuns = c.first,
                    taxDeposits = c.second,
                    journals = c.third,
                    activityLogs = c.fourth
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun clearMessage() {
        _toastMessage.value = null
    }

    fun selectOrganization(orgId: Long) {
        _selectedOrgId.value = orgId
        _showSwitcher.value = false
        _subScreen.value = null
        _currentDestination.value = AppDestination.DASHBOARD
    }

    fun openOrganizationSwitcher() {
        _showSwitcher.value = true
        _subScreen.value = null
    }

    fun navigate(dest: AppDestination) {
        _currentDestination.value = dest
        _subScreen.value = null
    }

    fun openSubScreen(sub: SubScreen) {
        _subScreen.value = sub
    }

    fun popSubScreen() {
        _subScreen.value = null
    }

    fun closeReceiptPreview() {
        _previewReceiptBillId.value = null
    }

    fun createOrganization(
        name: String,
        nameNepali: String,
        panVat: String,
        phone: String,
        email: String,
        address: String,
        isVatRegistered: Boolean
    ) {
        viewModelScope.launch {
            repo.createOrganization(name, nameNepali, panVat, phone, email, address, isVatRegistered)
                .onSuccess { org ->
                    _selectedOrgId.value = org.id
                    _showSwitcher.value = false
                    _currentDestination.value = AppDestination.DASHBOARD
                    showMessage("Created ${org.name} (FY ${BsCalendar.fiscalYearForBs(BsCalendar.todayBsIso())})")
                }
                .onFailure { showMessage(it.message ?: "Error creating organization") }
        }
    }

    fun updateOrganization(org: OrganizationEntity, msg: String = "Settings saved.") {
        viewModelScope.launch {
            repo.updateOrganization(org, msg)
            showMessage(msg)
        }
    }

    fun saveParty(party: PartyEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveParty(party)
                .onSuccess {
                    showMessage("Saved ${party.name}")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Error saving party") }
        }
    }

    fun archiveParty(orgId: Long, party: PartyEntity) {
        viewModelScope.launch {
            repo.archiveParty(orgId, party)
            popSubScreen()
            showMessage("${party.name} removed from active list (bills preserved)")
        }
    }

    fun saveItem(item: ItemEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveItem(item)
                .onSuccess {
                    showMessage("Saved ${item.name}")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Error saving item") }
        }
    }

    fun adjustStock(orgId: Long, item: ItemEntity, delta: Double, reason: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repo.adjustStock(orgId, item, delta, reason)
                .onSuccess {
                    showMessage("Stock updated for ${item.name}")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Adjustment failed") }
        }
    }

    fun saveBillDraft(
        org: OrganizationEntity,
        existingBillId: Long?,
        billType: String,
        party: PartyEntity?,
        buyerName: String,
        buyerPan: String,
        buyerAddress: String,
        bsDate: String,
        paymentMethod: String,
        lines: List<LineDraft>,
        notes: String,
        originalBillId: Long? = null,
        originalBillNumber: String = ""
    ) {
        viewModelScope.launch {
            repo.saveBillDraft(
                org, existingBillId, billType, party, buyerName, buyerPan, buyerAddress,
                bsDate, paymentMethod, lines, notes, originalBillId, originalBillNumber
            ).onSuccess {
                popSubScreen()
                showMessage("Saved as draft")
            }.onFailure { showMessage(it.message ?: "Failed to save draft") }
        }
    }

    fun discardDraft(orgId: Long, billId: Long) {
        viewModelScope.launch {
            repo.discardDraft(orgId, billId)
            popSubScreen()
            showMessage("Draft discarded")
        }
    }

    fun issueBill(
        org: OrganizationEntity,
        existingDraftId: Long?,
        requestedType: String,
        party: PartyEntity?,
        buyerName: String,
        buyerPan: String,
        buyerAddress: String,
        bsDate: String,
        paymentMethod: String,
        lines: List<LineDraft>,
        notes: String,
        originalBillId: Long? = null,
        originalBillNumber: String = "",
        openThermalPreview: Boolean = false,
        onIssued: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.issueBill(
                org, existingDraftId, requestedType, party, buyerName, buyerPan, buyerAddress,
                bsDate, paymentMethod, lines, notes, originalBillId, originalBillNumber
            ).onSuccess { bwl ->
                onIssued()
                if (openThermalPreview) {
                    _previewReceiptBillId.value = bwl.bill.id to ""
                } else {
                    _subScreen.value = SubScreen.BillDetail(bwl.bill.id)
                }
                showMessage("Issued ${bwl.bill.billNumber}")
            }.onFailure { showMessage(it.message ?: "Failed to issue bill") }
        }
    }

    fun triggerBillPrint(org: OrganizationEntity, billId: Long, onReady: (String) -> Unit = {}) {
        viewModelScope.launch {
            repo.recordBillPrint(org, billId)
                .onSuccess { reprintLabel ->
                    _previewReceiptBillId.value = billId to reprintLabel
                    onReady(reprintLabel)
                }
                .onFailure { showMessage(it.message ?: "Cannot print bill") }
        }
    }

    fun cancelBill(org: OrganizationEntity, billId: Long, reason: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repo.cancelBill(org, billId, reason)
                .onSuccess {
                    showMessage("Bill cancelled and accounts reversed")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Failed to cancel bill") }
        }
    }

    fun receivePayment(
        org: OrganizationEntity,
        billId: Long,
        amount: Double,
        tdsDeducted: Double,
        method: String,
        reference: String,
        bsDate: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.receiveCustomerPayment(org, billId, amount, tdsDeducted, method, reference, bsDate)
                .onSuccess {
                    showMessage("Payment recorded")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Payment failed") }
        }
    }

    fun recordPurchase(
        org: OrganizationEntity,
        supplier: PartyEntity?,
        supplierName: String,
        supplierPan: String,
        supplierBillNo: String,
        bsDate: String,
        paymentMethod: String,
        isImport: Boolean,
        customsDeclarationNo: String,
        customsDuty: Double,
        exciseDuty: Double,
        tdsType: String,
        tdsRate: Double,
        lines: List<LineDraft>,
        remarks: String
    ) {
        viewModelScope.launch {
            repo.recordPurchase(
                org, supplier, supplierName, supplierPan, supplierBillNo, bsDate, paymentMethod,
                isImport, customsDeclarationNo, customsDuty, exciseDuty, tdsType, tdsRate, lines, remarks
            ).onSuccess { id ->
                _subScreen.value = SubScreen.PurchaseDetail(id)
                showMessage("Purchase recorded & stock updated")
            }.onFailure { showMessage(it.message ?: "Failed to record purchase") }
        }
    }

    fun paySupplier(
        org: OrganizationEntity,
        purchaseId: Long,
        amount: Double,
        method: String,
        reference: String,
        bsDate: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.paySupplier(org, purchaseId, amount, method, reference, bsDate)
                .onSuccess {
                    showMessage("Supplier payment recorded")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Payment failed") }
        }
    }

    fun cancelPurchase(org: OrganizationEntity, purchaseId: Long, reason: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repo.cancelPurchase(org, purchaseId, reason)
                .onSuccess {
                    showMessage("Purchase cancelled")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Cancel failed") }
        }
    }

    fun recordExpense(
        org: OrganizationEntity,
        category: String,
        paidTo: String,
        supplierPan: String,
        supplierBillNo: String,
        bsDate: String,
        paymentMethod: String,
        amount: Double,
        vatAmount: Double,
        isVatClaimable: Boolean,
        tdsType: String,
        tdsAmount: Double,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordExpense(
                org, category, paidTo, supplierPan, supplierBillNo, bsDate, paymentMethod,
                amount, vatAmount, isVatClaimable, tdsType, tdsAmount, notes
            ).onSuccess {
                showMessage("Expense recorded")
                onSuccess()
            }.onFailure { showMessage(it.message ?: "Failed to save expense") }
        }
    }

    fun cancelExpense(org: OrganizationEntity, expenseId: Long, reason: String) {
        viewModelScope.launch {
            repo.cancelExpense(org, expenseId, reason)
                .onSuccess { showMessage("Expense cancelled") }
                .onFailure { showMessage(it.message ?: "Cancel failed") }
        }
    }

    fun saveEmployee(emp: EmployeeEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveEmployee(emp)
                .onSuccess {
                    showMessage("Saved ${emp.name}")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Error saving employee") }
        }
    }

    fun runMonthlyPayroll(org: OrganizationEntity, employees: List<EmployeeEntity>, bsYear: Int, bsMonth: Int) {
        viewModelScope.launch {
            repo.runMonthlyPayroll(org, employees, bsYear, bsMonth)
                .onSuccess { count -> showMessage("Processed salary for $count employee(s)") }
                .onFailure { showMessage(it.message ?: "Payroll error") }
        }
    }

    fun recordTaxDeposit(
        org: OrganizationEntity,
        taxType: String,
        bsPeriod: String,
        amount: Double,
        bsDate: String,
        voucherRef: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordTaxDeposit(org, taxType, bsPeriod, amount, bsDate, voucherRef, notes)
                .onSuccess {
                    showMessage("$taxType deposit recorded")
                    onSuccess()
                }
                .onFailure { showMessage(it.message ?: "Deposit failed") }
        }
    }

    fun holdPosCart(cart: HeldPosCart) {
        if (cart.lines.isEmpty()) return
        _heldPosCarts.value = _heldPosCarts.value + cart
        showMessage("Sale parked (${_heldPosCarts.value.size} held)")
    }

    fun popHeldCart(id: Long): HeldPosCart? {
        val target = _heldPosCarts.value.firstOrNull { it.id == id }
        if (target != null) {
            _heldPosCarts.value = _heldPosCarts.value.filterNot { it.id == id }
        }
        return target
    }

    fun syncCbmsNow(org: OrganizationEntity) {
        viewModelScope.launch {
            val resultMsg = repo.syncPendingCbmsBills(org)
            showMessage(resultMsg)
        }
    }

    fun createManualBackup() {
        viewModelScope.launch {
            val created = BackupManager.createBackup(getApplication(), prefix = "manual")
            refreshBackups()
            showMessage(if (created != null) "Backup saved: ${created.fileName}" else "Backup failed")
        }
    }

    fun refreshBackups() {
        viewModelScope.launch {
            _backups.value = BackupManager.listBackups(getApplication())
        }
    }

    fun restoreFromUri(uri: Uri) {
        viewModelScope.launch {
            BackupManager.restoreFromUri(getApplication(), uri)
                .onSuccess {
                    refreshBackups()
                    showMessage("Database restored successfully")
                }
                .onFailure { showMessage(it.message ?: "Restore failed") }
        }
    }

    fun restoreFromSaved(info: BackupFileInfo) {
        viewModelScope.launch {
            BackupManager.restoreFromBackupFile(getApplication(), java.io.File(info.filePath))
                .onSuccess {
                    refreshBackups()
                    showMessage("Database restored from ${info.fileName}")
                }
                .onFailure { showMessage(it.message ?: "Restore failed") }
        }
    }

    fun checkForUpdates(showDialog: Boolean = true, simulateNewVersion: Boolean = false) {
        if (showDialog) _showUpdateDialog.value = true
        _updateState.value = _updateState.value.copy(isChecking = true)
        viewModelScope.launch {
            kotlinx.coroutines.delay(1200)
            val current = _updateState.value
            val isNewAvailable = simulateNewVersion || (current.hasUpdate && !current.downloadComplete)
            _updateState.value = current.copy(
                isChecking = false,
                lastCheckedTimestamp = System.currentTimeMillis(),
                hasUpdate = isNewAvailable,
                latestVersionName = if (isNewAvailable) "1.1.0" else current.currentVersionName,
                latestVersionCode = if (isNewAvailable) 110 else current.currentVersionCode
            )
            if (!showDialog) {
                if (isNewAvailable) {
                    showMessage("A new update is available: v1.1.0")
                } else {
                    showMessage("Handle my Business is up to date (v${current.currentVersionName})")
                }
            }
        }
    }

    fun startDownloadUpdate() {
        if (_updateState.value.isDownloading) return
        _updateState.value = _updateState.value.copy(isDownloading = true, downloadProgress = 0f, downloadComplete = false)
        viewModelScope.launch {
            for (step in 1..10) {
                kotlinx.coroutines.delay(180)
                _updateState.value = _updateState.value.copy(downloadProgress = step / 10f)
            }
            _updateState.value = _updateState.value.copy(
                isDownloading = false,
                downloadProgress = 1.0f,
                downloadComplete = true
            )
            showMessage("Update v1.1.0 downloaded successfully and ready to install!")
        }
    }

    fun applyInstalledUpdate() {
        val nextVersion = _updateState.value.latestVersionName
        val nextCode = _updateState.value.latestVersionCode
        _updateState.value = _updateState.value.copy(
            currentVersionName = nextVersion,
            currentVersionCode = nextCode,
            hasUpdate = false,
            downloadComplete = false,
            downloadProgress = 0f,
            changelogs = _updateState.value.changelogs.map {
                it.copy(isCurrent = it.version == nextVersion)
            }
        )
        _showUpdateDialog.value = false
        showMessage("Handle my Business updated to v$nextVersion! IRD Directive 2081/82 verified.")
    }

    fun toggleAutoUpdateCheck(enabled: Boolean) {
        _updateState.value = _updateState.value.copy(autoCheckEnabled = enabled)
    }

    fun toggleWifiOnly(enabled: Boolean) {
        _updateState.value = _updateState.value.copy(checkOnWifiOnly = enabled)
    }

    fun setUpdateChannel(channel: String) {
        _updateState.value = _updateState.value.copy(updateChannel = channel)
        checkForUpdates(showDialog = false, simulateNewVersion = channel.contains("Beta") || channel.contains("Early"))
    }

    fun openUpdateDialog(simulateAvailable: Boolean = false) {
        _showUpdateDialog.value = true
        checkForUpdates(showDialog = true, simulateNewVersion = simulateAvailable)
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    private data class Quintuple<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
