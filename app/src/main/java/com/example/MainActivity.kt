package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.BsCalendar
import com.example.data.BillType
import com.example.ui.*
import com.example.ui.components.CheckForUpdateDialog
import com.example.ui.components.SidebarDrawerContent
import com.example.ui.components.destinationIcon
import com.example.ui.screens.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IrdBillingTheme {
                IrdBillingApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IrdBillingApp(vm: AppViewModel = viewModel()) {
    val organizations by vm.organizations.collectAsStateWithLifecycle()
    val showSwitcher by vm.showSwitcher.collectAsStateWithLifecycle()
    val orgData by vm.activeOrgData.collectAsStateWithLifecycle()
    val currentDest by vm.currentDestination.collectAsStateWithLifecycle()
    val subScreen by vm.subScreen.collectAsStateWithLifecycle()
    val heldCarts by vm.heldPosCarts.collectAsStateWithLifecycle()
    val backups by vm.backups.collectAsStateWithLifecycle()
    val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()
    val previewReceipt by vm.previewReceiptBillId.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val showUpdateDialog by vm.showUpdateDialog.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    val currentOrgData = orgData
    if (showSwitcher || currentOrgData == null) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                OnboardingAndSwitcherScreen(
                    organizations = organizations,
                    onSelectOrg = { vm.selectOrganization(it) },
                    onCreateOrg = { n, nn, p, ph, em, addr, vat ->
                        vm.createOrganization(n, nn, p, ph, em, addr, vat)
                    }
                )
            }
        }
        return
    }

    // Active organization workspace
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedTablet = maxWidth >= 840.dp

        val mainContent: @Composable (Modifier) -> Unit = { containerMod ->
            Scaffold(
                modifier = containerMod,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (subScreen == null && !isExpandedTablet) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = NavySidebar,
                                titleContentColor = PureSurface,
                                navigationIconContentColor = PureSurface,
                                actionIconContentColor = PureSurface
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open menu")
                                }
                            },
                            title = {
                                Column {
                                    Text(currentDest.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${currentOrgData.org.name} · ${BsCalendar.todayBs().pretty()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
                                    )
                                }
                            },
                            actions = {
                                if (updateState.hasUpdate) {
                                    IconButton(onClick = { vm.openUpdateDialog() }) {
                                        Icon(Icons.Filled.SystemUpdate, contentDescription = "Update available", tint = AmberDue)
                                    }
                                }
                                if (currentOrgData.pendingCbmsCount > 0) {
                                    IconButton(onClick = { vm.syncCbmsNow(currentOrgData.org) }) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = "Sync CBMS")
                                    }
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (subScreen == null && !isExpandedTablet) {
                        val quickTabs = listOf(
                            AppDestination.DASHBOARD,
                            AppDestination.POS_COUNTER,
                            AppDestination.SALES_BILLS,
                            AppDestination.PURCHASES,
                            AppDestination.REPORTS
                        )
                        NavigationBar(containerColor = PureSurface) {
                            quickTabs.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.navigate(dest) },
                                    icon = { Icon(destinationIcon(dest, selected), contentDescription = dest.title) },
                                    label = {
                                        Text(
                                            when (dest) {
                                                AppDestination.POS_COUNTER -> "POS"
                                                AppDestination.SALES_BILLS -> "Bills"
                                                else -> dest.title
                                            },
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val activeSub = subScreen
                    if (activeSub != null) {
                        when (activeSub) {
                            is SubScreen.BillEditor -> {
                                BillEditorScreen(
                                    data = currentOrgData,
                                    draftBillId = activeSub.draftBillId,
                                    forcedBillType = activeSub.billType,
                                    originalBillId = activeSub.originalBillId,
                                    preselectedPartyId = activeSub.preselectedPartyId,
                                    onBack = { vm.popSubScreen() },
                                    onSaveDraft = { eid, bt, party, bn, bp, ba, bsDate, pm, lines, notes, oid, ono ->
                                        vm.saveBillDraft(currentOrgData.org, eid, bt, party, bn, bp, ba, bsDate, pm, lines, notes, oid, ono)
                                    },
                                    onDiscardDraft = { vm.discardDraft(currentOrgData.org.id, it) },
                                    onIssue = { eid, bt, party, bn, bp, ba, bsDate, pm, lines, notes, oid, ono ->
                                        vm.issueBill(currentOrgData.org, eid, bt, party, bn, bp, ba, bsDate, pm, lines, notes, oid, ono)
                                    }
                                )
                            }
                            is SubScreen.BillDetail -> {
                                BillDetailScreen(
                                    data = currentOrgData,
                                    billId = activeSub.billId,
                                    onBack = { vm.popSubScreen() },
                                    onPrintBill = { billId ->
                                        vm.triggerBillPrint(currentOrgData.org, billId)
                                    },
                                    onCreateNote = { noteType, origId ->
                                        vm.openSubScreen(SubScreen.BillEditor(billType = noteType, originalBillId = origId))
                                    },
                                    onReceivePayment = { bid, amt, tds, method, ref, date ->
                                        vm.receivePayment(currentOrgData.org, bid, amt, tds, method, ref, date)
                                    },
                                    onCancelBill = { bid, reason ->
                                        vm.cancelBill(currentOrgData.org, bid, reason)
                                    },
                                    onOpenCbmsSettings = {
                                        vm.navigate(AppDestination.SETTINGS)
                                    }
                                )
                            }
                            is SubScreen.PurchaseEditor -> {
                                PurchaseEditorScreen(
                                    data = currentOrgData,
                                    onBack = { vm.popSubScreen() },
                                    onSave = { sup, sn, sp, sb, date, pm, imp, cdn, cd, ed, tt, tr, lines, rem ->
                                        vm.recordPurchase(currentOrgData.org, sup, sn, sp, sb, date, pm, imp, cdn, cd, ed, tt, tr, lines, rem)
                                    }
                                )
                            }
                            is SubScreen.PurchaseDetail -> {
                                PurchaseDetailScreen(
                                    data = currentOrgData,
                                    purchaseId = activeSub.purchaseId,
                                    onBack = { vm.popSubScreen() },
                                    onPaySupplier = { pid, amt, method, ref, date ->
                                        vm.paySupplier(currentOrgData.org, pid, amt, method, ref, date)
                                    },
                                    onCancelPurchase = { pid, reason ->
                                        vm.cancelPurchase(currentOrgData.org, pid, reason)
                                    }
                                )
                            }
                            is SubScreen.PartyStatement -> {
                                PartyStatementScreen(
                                    data = currentOrgData,
                                    partyId = activeSub.partyId,
                                    onBack = { vm.popSubScreen() },
                                    onNewBillForParty = {
                                        vm.openSubScreen(SubScreen.BillEditor(preselectedPartyId = activeSub.partyId))
                                    },
                                    onSaveParty = { vm.saveParty(it) },
                                    onArchiveParty = { vm.archiveParty(currentOrgData.org.id, it) }
                                )
                            }
                            is SubScreen.ItemHistory -> {
                                StockHistoryScreen(
                                    data = currentOrgData,
                                    itemId = activeSub.itemId,
                                    onBack = { vm.popSubScreen() }
                                )
                            }
                        }
                    } else {
                        when (currentDest) {
                            AppDestination.POS_COUNTER -> PosScreen(
                                data = currentOrgData,
                                heldCarts = heldCarts,
                                onHoldCart = { vm.holdPosCart(it) },
                                onPopHeldCart = { vm.popHeldCart(it) },
                                onCharge = { bt, party, bn, bp, ba, pm, lines, onDone ->
                                    vm.issueBill(
                                        org = currentOrgData.org,
                                        existingDraftId = null,
                                        requestedType = bt,
                                        party = party,
                                        buyerName = bn,
                                        buyerPan = bp,
                                        buyerAddress = ba,
                                        bsDate = BsCalendar.todayBsIso(),
                                        paymentMethod = pm,
                                        lines = lines,
                                        notes = currentOrgData.org.footerNote,
                                        openThermalPreview = true,
                                        onIssued = onDone
                                    )
                                },
                                onQuickAddItem = { vm.navigate(AppDestination.INVENTORY) }
                            )
                            AppDestination.DASHBOARD -> DashboardScreen(
                                data = currentOrgData,
                                onNewBill = { vm.openSubScreen(SubScreen.BillEditor()) },
                                onNewPurchase = { vm.openSubScreen(SubScreen.PurchaseEditor) },
                                onOpenBill = { vm.openSubScreen(SubScreen.BillDetail(it)) },
                                onNavigate = { vm.navigate(it) },
                                onOpenSubScreen = { vm.openSubScreen(it) }
                            )
                            AppDestination.SALES_BILLS -> SalesBillsListScreen(
                                data = currentOrgData,
                                onNewBill = { vm.openSubScreen(SubScreen.BillEditor()) },
                                onOpenBill = { vm.openSubScreen(SubScreen.BillDetail(it)) },
                                onEditDraft = { vm.openSubScreen(SubScreen.BillEditor(draftBillId = it)) }
                            )
                            AppDestination.PURCHASES -> PurchasesListScreen(
                                data = currentOrgData,
                                onRecordPurchase = { vm.openSubScreen(SubScreen.PurchaseEditor) },
                                onOpenPurchase = { vm.openSubScreen(SubScreen.PurchaseDetail(it)) }
                            )
                            AppDestination.PARTIES -> PartiesScreen(
                                data = currentOrgData,
                                onSaveParty = { vm.saveParty(it) },
                                onOpenStatement = { vm.openSubScreen(SubScreen.PartyStatement(it)) }
                            )
                            AppDestination.INVENTORY -> InventoryScreen(
                                data = currentOrgData,
                                onSaveItem = { vm.saveItem(it) },
                                onAdjustStock = { item, delta, reason -> vm.adjustStock(currentOrgData.org.id, item, delta, reason) },
                                onOpenHistory = { vm.openSubScreen(SubScreen.ItemHistory(it)) }
                            )
                            AppDestination.EXPENSES -> ExpensesScreen(
                                data = currentOrgData,
                                onAddExpense = { cat, paidTo, pan, billNo, date, pm, amt, vat, claim, tdsType, tdsAmt, notes ->
                                    vm.recordExpense(currentOrgData.org, cat, paidTo, pan, billNo, date, pm, amt, vat, claim, tdsType, tdsAmt, notes)
                                },
                                onCancelExpense = { id, reason -> vm.cancelExpense(currentOrgData.org, id, reason) }
                            )
                            AppDestination.PAYROLL -> PayrollScreen(
                                data = currentOrgData,
                                onSaveEmployee = { vm.saveEmployee(it) },
                                onRunPayroll = { emps, y, m -> vm.runMonthlyPayroll(currentOrgData.org, emps, y, m) }
                            )
                            AppDestination.TAXES -> TaxesScreen(
                                data = currentOrgData,
                                onRecordTaxDeposit = { tt, per, amt, dt, ref, notes ->
                                    vm.recordTaxDeposit(currentOrgData.org, tt, per, amt, dt, ref, notes)
                                }
                            )
                            AppDestination.REPORTS -> ReportsScreen(data = currentOrgData)
                            AppDestination.SETTINGS -> SettingsScreen(
                                data = currentOrgData,
                                backups = backups,
                                updateState = updateState,
                                onUpdateOrg = { o, msg -> vm.updateOrganization(o, msg) },
                                onSyncCbmsNow = { vm.syncCbmsNow(it) },
                                onCreateBackup = { vm.createManualBackup() },
                                onRestoreBackup = { vm.restoreFromSaved(it) },
                                onRestoreUri = { vm.restoreFromUri(it) },
                                onCheckForUpdates = { vm.checkForUpdates(showDialog = false, simulateNewVersion = it) },
                                onDownloadUpdate = { vm.startDownloadUpdate() },
                                onInstallUpdate = { vm.applyInstalledUpdate() },
                                onToggleAutoCheck = { vm.toggleAutoUpdateCheck(it) },
                                onToggleWifiOnly = { vm.toggleWifiOnly(it) },
                                onSetChannel = { vm.setUpdateChannel(it) }
                            )
                        }
                    }
                }
            }
        }

        if (isExpandedTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                SidebarDrawerContent(
                    org = currentOrgData.org,
                    currentDestination = currentDest,
                    pendingCbmsCount = currentOrgData.pendingCbmsCount,
                    currentVersion = updateState.currentVersionName,
                    hasUpdate = updateState.hasUpdate,
                    onSelectDestination = { vm.navigate(it) },
                    onSwitchOrganization = { vm.openOrganizationSwitcher() },
                    onCheckForUpdates = { vm.openUpdateDialog() }
                )
                mainContent(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    SidebarDrawerContent(
                        org = currentOrgData.org,
                        currentDestination = currentDest,
                        pendingCbmsCount = currentOrgData.pendingCbmsCount,
                        currentVersion = updateState.currentVersionName,
                        hasUpdate = updateState.hasUpdate,
                        onSelectDestination = {
                            vm.navigate(it)
                            scope.launch { drawerState.close() }
                        },
                        onSwitchOrganization = {
                            scope.launch { drawerState.close() }
                            vm.openOrganizationSwitcher()
                        },
                        onCheckForUpdates = {
                            scope.launch { drawerState.close() }
                            vm.openUpdateDialog()
                        }
                    )
                }
            ) {
                mainContent(Modifier.fillMaxSize())
            }
        }
    }

    // Invoice / Thermal Receipt Print Preview Dialog
    previewReceipt?.let { (billId, label) ->
        val bwl = currentOrgData.bills.firstOrNull { it.bill.id == billId }
        if (bwl != null) {
            InvoicePrintPreviewDialog(
                org = currentOrgData.org,
                billWithLines = bwl,
                reprintLabel = label,
                onDismiss = { vm.closeReceiptPreview() }
            )
        }
    }

    // App Update Dialog (Triggered from Settings, Sidebar Drawer, or Top Bar)
    if (showUpdateDialog) {
        CheckForUpdateDialog(
            state = updateState,
            onDismiss = { vm.dismissUpdateDialog() },
            onCheckAgain = { vm.checkForUpdates(showDialog = true, simulateNewVersion = false) },
            onSimulateUpdate = { vm.checkForUpdates(showDialog = true, simulateNewVersion = true) },
            onDownload = { vm.startDownloadUpdate() },
            onInstall = { vm.applyInstalledUpdate() }
        )
    }
}
