package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BsCalendar
import com.example.core.Formatters
import com.example.core.Formatters.round2
import com.example.data.*
import com.example.ui.OrgUiData
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlin.math.max

@Composable
fun ExpensesScreen(
    data: OrgUiData,
    onAddExpense: (
        category: String, paidTo: String, supplierPan: String, supplierBillNo: String,
        bsDate: String, paymentMethod: String, amount: Double, vatAmount: Double,
        isVatClaimable: Boolean, tdsType: String, tdsAmount: Double, notes: String
    ) -> Unit,
    onCancelExpense: (expenseId: Long, reason: String) -> Unit
) {
    val categories = listOf("Rent", "Utilities", "Travel", "Office Supplies", "Repairs", "Marketing", "Other")
    var search by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var cancelingExp by remember { mutableStateOf<ExpenseEntity?>(null) }

    val filtered = remember(data.expenses, search, catFilter) {
        val q = search.trim().lowercase()
        data.expenses.filter { e ->
            val matchQ = q.isEmpty() || e.paidTo.lowercase().contains(q) || e.category.lowercase().contains(q) || e.supplierBillNo.lowercase().contains(q)
            val matchCat = catFilter == "ALL" || e.category == catFilter
            matchQ && matchCat
        }
    }

    val totalShown = round2(filtered.filter { it.status == "SAVED" }.sumOf { it.totalAmount })

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Expenses", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Rent, utilities, travel and other running costs · Total ${Formatters.rs(totalShown)}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
            Button(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_expense_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add expense")
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search payee, category or bill no...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = catFilter == "ALL", onClick = { catFilter = "ALL" }, label = { Text("All") })
            categories.take(3).forEach { c ->
                FilterChip(selected = catFilter == c, onClick = { catFilter = c }, label = { Text(c) })
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.Wallet,
                title = "No expenses recorded",
                subtitle = "Record rent, utilities, and operating expenses with optional claimable VAT and TDS.",
                actionLabel = "Add Expense",
                onAction = { showAddDialog = true }
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { exp ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${exp.category} — ${exp.paidTo}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${BsCalendar.formatBsPretty(exp.bsDate)} · ${exp.paymentMethod}" +
                                        (if (exp.supplierBillNo.isNotBlank()) " · Bill ${exp.supplierBillNo}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                if (exp.vatAmount > 0 || exp.tdsAmount > 0) {
                                    Text(
                                        "VAT: ${Formatters.number(exp.vatAmount)}${if (exp.isVatClaimable) " (Claimable)" else ""} · TDS: ${Formatters.number(exp.tdsAmount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Formatters.rs(exp.totalAmount), fontWeight = FontWeight.Bold)
                                if (exp.status == "CANCELLED") {
                                    StatusBadge("Cancelled", NepalCrimsonLight, NepalCrimson)
                                } else {
                                    TextButton(onClick = { cancelingExp = exp }) {
                                        Text("Cancel", color = NepalCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var category by remember { mutableStateOf("Rent") }
        var paidTo by remember { mutableStateOf("") }
        var pan by remember { mutableStateOf("") }
        var billNo by remember { mutableStateOf("") }
        var bsDate by remember { mutableStateOf(BsCalendar.todayBsIso()) }
        var method by remember { mutableStateOf("Cash") }
        var amountStr by remember { mutableStateOf("") }
        var vatStr by remember { mutableStateOf("0") }
        var isClaimable by remember { mutableStateOf(false) }
        var tdsType by remember { mutableStateOf("None") }
        var tdsAmtStr by remember { mutableStateOf("0") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Expense") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Category", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.take(4).forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.drop(4).forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = paidTo, onValueChange = { paidTo = it }, label = { Text("Paid to *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = pan, onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) pan = it }, label = { Text("PAN") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = billNo, onValueChange = { billNo = it }, label = { Text("Bill no.") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    BsDatePickerField("Date (BS)", bsDate, { bsDate = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountStr,
                            onValueChange = { amountStr = it },
                            label = { Text("Amount *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vatStr,
                            onValueChange = { vatStr = it },
                            label = { Text("VAT") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isClaimable, onCheckedChange = { isClaimable = it })
                        Text("VAT is claimable as Input VAT credit")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cash", "Bank transfer", "eSewa").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = tdsType, onValueChange = { tdsType = it }, label = { Text("TDS Type") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = tdsAmtStr,
                            onValueChange = { tdsAmtStr = it },
                            label = { Text("TDS Withheld") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddExpense(
                            category, paidTo, pan, billNo, bsDate, method,
                            amountStr.toDoubleOrNull() ?: 0.0,
                            vatStr.toDoubleOrNull() ?: 0.0,
                            isClaimable, tdsType, tdsAmtStr.toDoubleOrNull() ?: 0.0, notes
                        )
                        showAddDialog = false
                    },
                    enabled = paidTo.isNotBlank() && (amountStr.toDoubleOrNull() ?: 0.0) > 0.0
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    cancelingExp?.let { exp ->
        ConfirmReasonDialog(
            title = "Cancel Expense",
            subtitle = "Expenses are cancelled with a reason, not deleted.",
            confirmLabel = "Cancel expense",
            onDismiss = { cancelingExp = null },
            onConfirm = { reason ->
                onCancelExpense(exp.id, reason)
                cancelingExp = null
            }
        )
    }
}

@Composable
fun PayrollScreen(
    data: OrgUiData,
    onSaveEmployee: (EmployeeEntity) -> Unit,
    onRunPayroll: (List<EmployeeEntity>, Int, Int) -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(0) }
    var showAddEmpDialog by remember { mutableStateOf(false) }
    var showRunSalaryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Payroll", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Monthly salary, SSF / provident fund and TDS withheld from staff", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
            Button(
                onClick = { if (tabIdx == 1) showAddEmpDialog = true else showRunSalaryDialog = true },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (tabIdx == 1) "Add employee" else "New month's salary")
            }
        }

        TabRow(selectedTabIndex = tabIdx) {
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Salary by month") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Employees (${data.employees.size})") })
            Tab(selected = tabIdx == 2, onClick = { tabIdx = 2 }, text = { Text("Tax slabs") })
        }

        when (tabIdx) {
            0 -> {
                if (data.payrollRuns.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.Badge,
                        title = "No salary recorded yet",
                        subtitle = "Add your employees, then start a month's salary. Salary TDS and SSF are calculated automatically.",
                        actionLabel = if (data.employees.isEmpty()) "Add Employee" else "Run Month's Salary",
                        onAction = { if (data.employees.isEmpty()) showAddEmpDialog = true else showRunSalaryDialog = true }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(data.payrollRuns, key = { it.id }) { run ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = PureSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${run.employeeName} — ${run.bsMonthLabel}", fontWeight = FontWeight.Bold)
                                        Text(
                                            "Gross ${Formatters.number(run.grossSalary)} · SSF ${Formatters.number(run.ssfDeduction)} · TDS ${Formatters.number(run.salaryTds)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Net ${Formatters.rs(run.netPayable)}", fontWeight = FontWeight.Bold, color = RoyalBlue)
                                        StatusBadge("Paid", EmeraldPaidLight, EmeraldPaid)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (data.employees.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.PersonAdd,
                        title = "No employees added",
                        subtitle = "Add staff members with their monthly salary, marital status, and SSF setting.",
                        actionLabel = "Add Employee",
                        onAction = { showAddEmpDialog = true }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(data.employees, key = { it.id }) { emp ->
                            val preview = Formatters.calculateMonthlySalaryTax(emp.monthlySalary, emp.isMarried, emp.ssfEnabled)
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = PureSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${emp.name} (${emp.designation})", fontWeight = FontWeight.Bold)
                                        Text(
                                            "PAN: ${emp.pan.ifBlank { "—" }} · ${if (emp.isMarried) "Married" else "Single"} · SSF: ${if (emp.ssfEnabled) "Yes (11%)" else "No"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted
                                        )
                                        Text("Monthly TDS est: ${Formatters.rs(preview.monthlyTds)}", style = MaterialTheme.typography.bodySmall, color = RoyalBlue)
                                    }
                                    Text(Formatters.rs(emp.monthlySalary), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = PureSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Nepal Annual Income Tax Slabs (Individual / Couple)", fontWeight = FontWeight.Bold)
                        HorizontalDivider()
                        SlabRow("Up to Rs 5,00,000 (Single) / Rs 6,00,000 (Couple)", "1% (waived if SSF)")
                        SlabRow("Next Rs 2,00,000", "10%")
                        SlabRow("Next Rs 3,00,000", "20%")
                        SlabRow("Next Rs 10,00,000", "30%")
                        SlabRow("Above Rs 20,00,000 (Single) / Rs 21,00,000 (Couple)", "36%")
                    }
                }
            }
        }
    }

    if (showAddEmpDialog) {
        var name by remember { mutableStateOf("") }
        var pan by remember { mutableStateOf("") }
        var desig by remember { mutableStateOf("Staff") }
        var salaryStr by remember { mutableStateOf("") }
        var ssf by remember { mutableStateOf(true) }
        var married by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddEmpDialog = false },
            title = { Text("Add Employee") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pan, onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) pan = it }, label = { Text("Employee PAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desig, onValueChange = { desig = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = salaryStr,
                        onValueChange = { salaryStr = it },
                        label = { Text("Monthly Gross Salary (Rs) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ssf, onCheckedChange = { ssf = it })
                        Text("Enrolled in Social Security Fund (SSF 11%)")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = married, onCheckedChange = { married = it })
                        Text("Married / Couple tax assessment")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveEmployee(
                            EmployeeEntity(
                                orgId = data.org.id,
                                name = name.trim(),
                                pan = pan.trim(),
                                designation = desig.ifBlank { "Staff" },
                                monthlySalary = salaryStr.toDoubleOrNull() ?: 0.0,
                                ssfEnabled = ssf,
                                isMarried = married
                            )
                        )
                        showAddEmpDialog = false
                    },
                    enabled = name.isNotBlank() && (salaryStr.toDoubleOrNull() ?: 0.0) > 0.0
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddEmpDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRunSalaryDialog) {
        val today = BsCalendar.todayBs()
        var y by remember { mutableIntStateOf(today.year) }
        var m by remember { mutableIntStateOf(today.month) }
        AlertDialog(
            onDismissRequest = { showRunSalaryDialog = false },
            title = { Text("Run Monthly Payroll") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Calculate salary, SSF and progressive salary TDS for ${data.employees.size} employee(s).")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Month (BS): ${BsCalendar.MONTH_NAMES_EN[m - 1]} $y", fontWeight = FontWeight.Bold)
                        Row {
                            IconButton(onClick = { if (m > 1) m-- else { y--; m = 12 } }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Prev") }
                            IconButton(onClick = { if (m < 12) m++ else { y++; m = 1 } }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Next") }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRunPayroll(data.employees, y, m)
                        showRunSalaryDialog = false
                    },
                    enabled = data.employees.isNotEmpty()
                ) { Text("Post Salary") }
            },
            dismissButton = { TextButton(onClick = { showRunSalaryDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SlabRow(band: String, rate: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(band, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(rate, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RoyalBlue)
    }
}

@Composable
fun TaxesScreen(
    data: OrgUiData,
    onRecordTaxDeposit: (taxType: String, bsPeriod: String, amount: Double, bsDate: String, voucherRef: String, notes: String) -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(0) }
    var showDepositDialog by remember { mutableStateOf<Triple<String, String, Double>?>(null) } // taxType, period, suggestedAmt
    var showReturnSheetMonth by remember { mutableStateOf<String?>(null) }

    val todayBs = remember { BsCalendar.todayBs() }

    // Aggregate VAT by BS Month
    data class VatMonthRow(
        val monthKey: String,
        val bsYear: Int,
        val bsMonth: Int,
        val monthLabel: String,
        val outputVat: Double,
        val inputVat: Double,
        val creditBf: Double,
        val payable: Double,
        val paid: Double,
        val toPay: Double,
        val dueDateLabel: String,
        val isOverdue: Boolean
    )

    val vatRows = remember(data.bills, data.purchases, data.expenses, data.taxDeposits, todayBs) {
        val monthKeys = mutableSetOf<String>()
        monthKeys.add(todayBs.monthKey())
        data.bills.filter { it.bill.status == BillStatus.ISSUED }.forEach { monthKeys.add(it.bill.bsDate.take(7)) }
        data.purchases.filter { it.purchase.status == "SAVED" }.forEach { monthKeys.add(it.purchase.bsDate.take(7)) }
        data.expenses.filter { it.status == "SAVED" && it.isVatClaimable }.forEach { monthKeys.add(it.bsDate.take(7)) }

        val sortedKeys = monthKeys.filter { it.length == 7 }.sorted()
        var carryCredit = 0.0
        sortedKeys.map { mk ->
            val yr = mk.substring(0, 4).toIntOrNull() ?: todayBs.year
            val mo = mk.substring(5, 7).toIntOrNull() ?: todayBs.month
            val outVat = round2(
                data.bills.filter { it.bill.status == BillStatus.ISSUED && it.bill.bsDate.startsWith(mk) }
                    .sumOf { if (it.bill.billType == BillType.CREDIT_NOTE) -it.bill.vatAmount else it.bill.vatAmount }
            )
            val inVat = round2(
                data.purchases.filter { it.purchase.status == "SAVED" && it.purchase.bsDate.startsWith(mk) }.sumOf { it.purchase.vatAmount } +
                    data.expenses.filter { it.status == "SAVED" && it.isVatClaimable && it.bsDate.startsWith(mk) }.sumOf { it.vatAmount }
            )
            val net = round2(outVat - inVat - carryCredit)
            val payable = max(0.0, net)
            val paid = round2(data.taxDeposits.filter { it.taxType == "VAT" && it.bsPeriod == mk }.sumOf { it.amount })
            val toPay = round2(max(0.0, payable - paid))
            val prevCarry = carryCredit
            carryCredit = if (net < 0) round2(-net) else 0.0
            VatMonthRow(
                monthKey = mk,
                bsYear = yr,
                bsMonth = mo,
                monthLabel = "${BsCalendar.MONTH_NAMES_EN[mo - 1]} $yr",
                outputVat = outVat,
                inputVat = inVat,
                creditBf = prevCarry,
                payable = payable,
                paid = paid,
                toPay = toPay,
                dueDateLabel = BsCalendar.vatDueDatePretty(yr, mo),
                isOverdue = toPay > 0.01 && BsCalendar.isVatOverdue(yr, mo, todayBs)
            )
        }.reversed()
    }

    val totalVatWaiting = round2(vatRows.sumOf { it.toPay })
    val totalVatOverdue = round2(vatRows.filter { it.isOverdue }.sumOf { it.toPay })
    val creditCarriedForward = remember(vatRows) {
        val latest = vatRows.firstOrNull()
        if (latest != null && latest.inputVat + latest.creditBf > latest.outputVat) {
            round2(latest.inputVat + latest.creditBf - latest.outputVat)
        } else 0.0
    }

    // TDS calculations
    val purchaseTds = round2(data.purchases.filter { it.purchase.status == "SAVED" }.sumOf { it.purchase.tdsAmount })
    val expenseTds = round2(data.expenses.filter { it.status == "SAVED" }.sumOf { it.tdsAmount })
    val payrollTds = round2(data.payrollRuns.sumOf { it.salaryTds })
    val totalTdsWithheld = round2(purchaseTds + expenseTds + payrollTds)
    val totalTdsDeposited = round2(data.taxDeposits.filter { it.taxType == "TDS" }.sumOf { it.amount })
    val tdsWaiting = round2(max(0.0, totalTdsWithheld - totalTdsDeposited))

    // Advance Income Tax estimation
    val fy = BsCalendar.fiscalYearForBs(todayBs.iso())
    val fyRevenue = round2(
        data.bills.filter { it.bill.status == BillStatus.ISSUED && it.bill.fiscalYear == fy }
            .sumOf { if (it.bill.billType == BillType.CREDIT_NOTE) -(it.bill.taxableAmount + it.bill.nonTaxableAmount) else (it.bill.taxableAmount + it.bill.nonTaxableAmount) }
    )
    val fyExpenses = round2(
        data.expenses.filter { it.status == "SAVED" && it.fiscalYear == fy }.sumOf { it.amount } +
            data.payrollRuns.sumOf { it.grossSalary }
    )
    val estProfit = max(0.0, round2(fyRevenue - fyExpenses))
    val estAnnualTax = round2(estProfit * data.org.incomeTaxRate / 100.0)
    val advTaxPaid = round2(data.taxDeposits.filter { it.taxType == "ADVANCE_INCOME_TAX" }.sumOf { it.amount })

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("Taxes", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("VAT you pay to IRD, TDS you withhold and deposit, and advance income tax", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        }

        TabRow(selectedTabIndex = tabIdx) {
            Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("VAT to pay") })
            Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("TDS to deposit") })
            Tab(selected = tabIdx == 2, onClick = { tabIdx = 2 }, text = { Text("Advance tax") })
        }

        when (tabIdx) {
            0 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("VAT waiting", Formatters.rs(totalVatWaiting), "Due 25th next month", Icons.Filled.AccountBalance, RoyalBlue, Modifier.weight(1f))
                    KpiCard("Overdue", Formatters.rs(totalVatOverdue), "Past 25th unpaid", Icons.Filled.Warning, NepalCrimson, Modifier.weight(1f))
                    KpiCard("Credit C/F", Formatters.rs(creditCarriedForward), "Input above output", Icons.Filled.Savings, EmeraldPaid, Modifier.weight(1f))
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(vatRows, key = { it.monthKey }) { row ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = PureSurface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(row.monthLabel, fontWeight = FontWeight.Bold)
                                        Text("Due by ${row.dueDateLabel}", style = MaterialTheme.typography.bodySmall, color = if (row.isOverdue) NepalCrimson else SlateMuted)
                                    }
                                    Text("To pay: ${Formatters.rs(row.toPay)}", fontWeight = FontWeight.Bold, color = if (row.toPay > 0) NepalCrimson else EmeraldPaid)
                                }
                                Text(
                                    "Output VAT: ${Formatters.number(row.outputVat)} · Input VAT: ${Formatters.number(row.inputVat)} · Paid: ${Formatters.number(row.paid)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { showReturnSheetMonth = row.monthKey }) { Text("Return sheet") }
                                    Button(onClick = { showDepositDialog = Triple("VAT", row.monthKey, row.toPay) }) { Text("Record payment") }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("TDS Summary (Withheld at Source)", fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Purchase TDS", color = SlateMuted); Text(Formatters.rs(purchaseTds))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Expense TDS", color = SlateMuted); Text(Formatters.rs(expenseTds))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Salary TDS", color = SlateMuted); Text(Formatters.rs(payrollTds))
                            }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Deposited to IRD", color = EmeraldPaid); Text(Formatters.rs(totalTdsDeposited), color = EmeraldPaid)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("TDS waiting to deposit", fontWeight = FontWeight.Bold)
                                Text(Formatters.rs(tdsWaiting), fontWeight = FontWeight.Bold, color = NepalCrimson)
                            }
                            Button(
                                onClick = { showDepositDialog = Triple("TDS", todayBs.monthKey(), tdsWaiting) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Record TDS Deposit") }
                        }
                    }
                }
            }
            2 -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Advance Income Tax — FY $fy (${data.org.incomeTaxRate}%)", fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Estimated Profit (to date)", color = SlateMuted); Text(Formatters.rs(estProfit))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Estimated Annual Tax", color = SlateMuted); Text(Formatters.rs(estAnnualTax))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Paid so far", color = EmeraldPaid); Text(Formatters.rs(advTaxPaid), color = EmeraldPaid)
                            }
                            HorizontalDivider()
                            Text("Installments: 40% by Poush · 70% by Chaitra · 100% by Ashadh", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            Button(
                                onClick = { showDepositDialog = Triple("ADVANCE_INCOME_TAX", "FY $fy", max(0.0, round2(estAnnualTax - advTaxPaid))) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Record Installment") }
                        }
                    }
                }
            }
        }
    }

    showDepositDialog?.let { (tType, period, suggested) ->
        var amtStr by remember { mutableStateOf(suggested.toString()) }
        var dDate by remember { mutableStateOf(BsCalendar.todayBsIso()) }
        var voucher by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDepositDialog = null },
            title = { Text("Record $tType Deposit ($period)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amtStr,
                        onValueChange = { amtStr = it },
                        label = { Text("Amount (Rs) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    BsDatePickerField("Deposit Date (BS)", dDate, { dDate = it })
                    OutlinedTextField(value = voucher, onValueChange = { voucher = it }, label = { Text("Bank / IRD E-Payment Voucher No.") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRecordTaxDeposit(tType, period, amtStr.toDoubleOrNull() ?: 0.0, dDate, voucher, notes)
                    showDepositDialog = null
                }) { Text("Save Deposit") }
            },
            dismissButton = { TextButton(onClick = { showDepositDialog = null }) { Text("Cancel") } }
        )
    }

    showReturnSheetMonth?.let { mk ->
        val row = vatRows.firstOrNull { it.monthKey == mk }
        if (row != null) {
            AlertDialog(
                onDismissRequest = { showReturnSheetMonth = null },
                title = { Text("IRD VAT Return Worksheet — ${row.monthLabel}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Copy these figures onto the IRD Taxpayer Portal (taxpayerportal.ird.gov.np):", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        HorizontalDivider()
                        SlabRow("1. Output VAT (Sales)", Formatters.rs(row.outputVat))
                        SlabRow("2. Input VAT (Purchases & Claims)", Formatters.rs(row.inputVat))
                        SlabRow("3. Credit Brought Forward", Formatters.rs(row.creditBf))
                        HorizontalDivider()
                        SlabRow("4. Net VAT Payable", Formatters.rs(row.payable))
                        SlabRow("5. Due Date", row.dueDateLabel)
                    }
                },
                confirmButton = { TextButton(onClick = { showReturnSheetMonth = null }) { Text("Done") } }
            )
        }
    }
}
