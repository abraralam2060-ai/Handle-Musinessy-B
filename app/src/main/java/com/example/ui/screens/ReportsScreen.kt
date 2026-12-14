package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.BsCalendar
import com.example.core.ExportAndPrint
import com.example.core.Formatters
import com.example.core.Formatters.round2
import com.example.data.*
import com.example.ui.OrgUiData
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs

enum class ReportType(val group: String, val label: String) {
    SALES_BOOK("IRD / VAT", "Sales book (बिक्री खाता)"),
    PURCHASE_BOOK("IRD / VAT", "Purchase book (खरिद खाता)"),
    VAT_SUMMARY("IRD / VAT", "VAT summary"),
    MATERIALIZED_VIEW("IRD / VAT", "Materialized view (Sch. 5)"),
    ANNEX_13("INCOME TAX", "Annex 13 (अनुसूची १३)"),
    TDS_REGISTER("INCOME TAX", "TDS register"),
    TDS_FROM_CUSTOMERS("INCOME TAX", "TDS from customers"),
    PROFIT_LOSS("ACCOUNTS", "Profit & loss"),
    BALANCE_SHEET("ACCOUNTS", "Balance sheet"),
    TRIAL_BALANCE("ACCOUNTS", "Trial balance"),
    GENERAL_LEDGER("ACCOUNTS", "General ledger"),
    RECEIVABLES_PAYABLES("BUSINESS", "Receivables & payables"),
    SALES_BY_ITEM("BUSINESS", "Sales by item"),
    ACTIVITY_LOG("BUSINESS", "Activity log")
}

enum class ReportPeriod(val label: String) {
    THIS_MONTH("This month"),
    LAST_MONTH("Last month"),
    THIS_FY("This fiscal year"),
    ALL_TIME("All dates")
}

@Composable
fun ReportsScreen(data: OrgUiData) {
    val context = LocalContext.current
    var selectedReport by remember { mutableStateOf(ReportType.SALES_BOOK) }
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.THIS_MONTH) }
    var selectedLedgerAccount by remember { mutableStateOf("ALL") }

    val todayBs = remember { BsCalendar.todayBs() }
    val (startBs, endBs, periodSubtitle) = remember(selectedPeriod, todayBs) {
        when (selectedPeriod) {
            ReportPeriod.THIS_MONTH -> {
                val (s, e) = BsCalendar.monthStartEnd(todayBs.year, todayBs.month)
                Triple(s, e, "${BsCalendar.MONTH_NAMES_EN[todayBs.month - 1]} ${todayBs.year} ($s to $e BS)")
            }
            ReportPeriod.LAST_MONTH -> {
                val (py, pm) = BsCalendar.previousMonth(todayBs.year, todayBs.month)
                val (s, e) = BsCalendar.monthStartEnd(py, pm)
                Triple(s, e, "${BsCalendar.MONTH_NAMES_EN[pm - 1]} $py ($s to $e BS)")
            }
            ReportPeriod.THIS_FY -> {
                val fy = BsCalendar.fiscalYearForBs(todayBs.iso())
                val (s, e) = BsCalendar.fiscalYearStartEnd(fy)
                Triple(s, e, "FY $fy ($s to $e BS)")
            }
            ReportPeriod.ALL_TIME -> Triple("0000-00-00", "9999-99-99", "All dates")
        }
    }

    fun inPeriod(bsDate: String): Boolean = bsDate >= startBs && bsDate <= endBs

    data class TableModel(
        val title: String,
        val headers: List<String>,
        val colWidths: List<Dp>,
        val rows: List<List<String>>,
        val footer: List<String>? = null
    )

    val tableModel: TableModel = remember(selectedReport, data, startBs, endBs, selectedLedgerAccount) {
        val billsInPeriod = data.bills.filter { it.bill.status != BillStatus.DRAFT && inPeriod(it.bill.bsDate) }.sortedBy { it.bill.bsDate }
        val purchasesInPeriod = data.purchases.filter { it.purchase.status == "SAVED" && inPeriod(it.purchase.bsDate) }.sortedBy { it.purchase.bsDate }
        val journalsInPeriod = data.journals.filter { inPeriod(it.entry.bsDate) }
        val journalsUpToEnd = data.journals.filter { it.entry.bsDate <= endBs }

        when (selectedReport) {
            ReportType.SALES_BOOK -> {
                var sumTot = 0.0
                var sumNonTax = 0.0
                var sumDisc = 0.0
                var sumTaxable = 0.0
                var sumVat = 0.0
                val rows = billsInPeriod.map { bwl ->
                    val b = bwl.bill
                    val cancelled = b.status == BillStatus.CANCELLED
                    val sign = if (b.billType == BillType.CREDIT_NOTE) -1.0 else 1.0
                    val tot = if (cancelled) 0.0 else round2(b.grandTotal * sign)
                    val nonTax = if (cancelled) 0.0 else round2(b.nonTaxableAmount * sign)
                    val disc = if (cancelled) 0.0 else round2(b.discountTotal * sign)
                    val taxable = if (cancelled) 0.0 else round2(b.taxableAmount * sign)
                    val vat = if (cancelled) 0.0 else round2(b.vatAmount * sign)
                    sumTot = round2(sumTot + tot)
                    sumNonTax = round2(sumNonTax + nonTax)
                    sumDisc = round2(sumDisc + disc)
                    sumTaxable = round2(sumTaxable + taxable)
                    sumVat = round2(sumVat + vat)
                    val typeText = BillType.displayName(b.billType) + if (cancelled) " (CANCELLED)" else ""
                    listOf(
                        b.bsDate, b.billNumber, b.buyerNameSnapshot, b.buyerPanSnapshot,
                        typeText, Formatters.number(tot), Formatters.number(nonTax),
                        Formatters.number(disc), Formatters.number(taxable), Formatters.number(vat)
                    )
                }
                TableModel(
                    title = "Sales Book (बिक्री खाता)",
                    headers = listOf("Date (BS)", "Bill No", "Buyer Name", "Buyer PAN", "Type", "Total Sales", "Non-Taxable", "Discount", "Taxable", "VAT"),
                    colWidths = listOf(92.dp, 130.dp, 140.dp, 95.dp, 145.dp, 90.dp, 90.dp, 80.dp, 90.dp, 80.dp),
                    rows = rows,
                    footer = listOf("Total", "", "", "", "", Formatters.number(sumTot), Formatters.number(sumNonTax), Formatters.number(sumDisc), Formatters.number(sumTaxable), Formatters.number(sumVat))
                )
            }

            ReportType.PURCHASE_BOOK -> {
                var sTot = 0.0; var sNon = 0.0; var sTax = 0.0; var sVat = 0.0
                val rows = purchasesInPeriod.map { pwl ->
                    val p = pwl.purchase
                    sTot = round2(sTot + p.grandTotal)
                    sNon = round2(sNon + p.nonTaxableAmount)
                    sTax = round2(sTax + p.taxableAmount)
                    sVat = round2(sVat + p.vatAmount)
                    listOf(
                        p.bsDate, p.supplierBillNo, p.supplierNameSnapshot, p.supplierPanSnapshot,
                        Formatters.number(p.grandTotal), Formatters.number(p.nonTaxableAmount),
                        Formatters.number(p.taxableAmount), Formatters.number(p.vatAmount)
                    )
                }
                TableModel(
                    title = "Purchase Book (खरिद खाता)",
                    headers = listOf("Date (BS)", "Bill No", "Supplier Name", "Supplier PAN", "Total Purchase", "Non-Taxable", "Taxable", "VAT"),
                    colWidths = listOf(92.dp, 120.dp, 150.dp, 95.dp, 100.dp, 95.dp, 95.dp, 85.dp),
                    rows = rows,
                    footer = listOf("Total", "", "", "", Formatters.number(sTot), Formatters.number(sNon), Formatters.number(sTax), Formatters.number(sVat))
                )
            }

            ReportType.VAT_SUMMARY -> {
                val months = (billsInPeriod.map { it.bill.bsDate.take(7) } + purchasesInPeriod.map { it.purchase.bsDate.take(7) })
                    .distinct().sorted()
                var tSales = 0.0; var tTaxSales = 0.0; var tOutVat = 0.0
                var tPurch = 0.0; var tTaxPurch = 0.0; var tInVat = 0.0
                val rows = months.map { mk ->
                    val mb = billsInPeriod.filter { it.bill.status == BillStatus.ISSUED && it.bill.bsDate.startsWith(mk) }
                    val mp = purchasesInPeriod.filter { it.purchase.bsDate.startsWith(mk) }
                    val s = round2(mb.sumOf { (if (it.bill.billType == BillType.CREDIT_NOTE) -1 else 1) * it.bill.grandTotal })
                    val ts = round2(mb.sumOf { (if (it.bill.billType == BillType.CREDIT_NOTE) -1 else 1) * it.bill.taxableAmount })
                    val ov = round2(mb.sumOf { (if (it.bill.billType == BillType.CREDIT_NOTE) -1 else 1) * it.bill.vatAmount })
                    val p = round2(mp.sumOf { it.purchase.grandTotal })
                    val tp = round2(mp.sumOf { it.purchase.taxableAmount })
                    val iv = round2(mp.sumOf { it.purchase.vatAmount })
                    val net = round2(ov - iv)
                    tSales += s; tTaxSales += ts; tOutVat += ov
                    tPurch += p; tTaxPurch += tp; tInVat += iv
                    val mIdx = mk.substring(5, 7).toIntOrNull()?.minus(1) ?: 0
                    val mLabel = "${BsCalendar.MONTH_NAMES_EN.getOrElse(mIdx) { mk }} ${mk.take(4)}"
                    listOf(
                        mLabel, Formatters.number(s), Formatters.number(ts), Formatters.number(ov),
                        Formatters.number(p), Formatters.number(tp), Formatters.number(iv), Formatters.number(net)
                    )
                }
                TableModel(
                    title = "VAT Summary",
                    headers = listOf("Month (BS)", "Total Sales", "Taxable Sales", "Output VAT", "Total Purch.", "Taxable Purch.", "Input VAT", "VAT Payable"),
                    colWidths = listOf(115.dp, 95.dp, 95.dp, 90.dp, 95.dp, 100.dp, 90.dp, 95.dp),
                    rows = rows,
                    footer = listOf(
                        "Total", Formatters.number(tSales), Formatters.number(tTaxSales), Formatters.number(tOutVat),
                        Formatters.number(tPurch), Formatters.number(tTaxPurch), Formatters.number(tInVat), Formatters.number(tOutVat - tInVat)
                    )
                )
            }

            ReportType.MATERIALIZED_VIEW -> {
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                val rows = billsInPeriod.map { bwl ->
                    val b = bwl.bill
                    val active = b.status == BillStatus.ISSUED
                    val printed = b.printCount > 0
                    val printedTime = b.firstPrintedAt?.let { fmt.format(Date(it)) } ?: "—"
                    listOf(
                        b.fiscalYear, b.billNumber, b.buyerNameSnapshot, b.buyerPanSnapshot, b.bsDate,
                        Formatters.number(b.subtotal), Formatters.number(b.discountTotal),
                        Formatters.number(b.taxableAmount), Formatters.number(b.vatAmount),
                        Formatters.number(b.grandTotal),
                        if (b.cbmsSynced) "Yes" else "No",
                        if (printed) "Yes (${b.printCount})" else "No",
                        if (active) "Yes" else "No",
                        printedTime, b.issuedBy, b.firstPrintedBy.ifBlank { "—" },
                        if (b.isRealtimeSync) "Yes" else "No"
                    )
                }
                TableModel(
                    title = "Materialized View (Schedule 5)",
                    headers = listOf(
                        "Fiscal Year", "Bill No", "Customer Name", "Customer PAN", "Bill Date",
                        "Amount", "Discount", "Taxable", "Tax", "Total", "Sync IRD",
                        "Is Printed", "Is Active", "Printed Time", "Entered By", "Printed By", "Is Real-time"
                    ),
                    colWidths = listOf(80.dp, 125.dp, 130.dp, 95.dp, 90.dp, 80.dp, 75.dp, 85.dp, 75.dp, 85.dp, 70.dp, 80.dp, 70.dp, 120.dp, 80.dp, 80.dp, 80.dp),
                    rows = rows
                )
            }

            ReportType.ANNEX_13 -> {
                val byParty = mutableMapOf<String, Triple<String, Double, Double>>() // key -> (pan, sales, purchases)
                billsInPeriod.filter { it.bill.status == BillStatus.ISSUED && it.bill.buyerPanSnapshot.isNotBlank() }.forEach { bwl ->
                    val b = bwl.bill
                    val prev = byParty[b.buyerNameSnapshot] ?: Triple(b.buyerPanSnapshot, 0.0, 0.0)
                    val amt = (if (b.billType == BillType.CREDIT_NOTE) -1 else 1) * (b.taxableAmount + b.nonTaxableAmount)
                    byParty[b.buyerNameSnapshot] = prev.copy(second = round2(prev.second + amt))
                }
                purchasesInPeriod.filter { it.purchase.supplierPanSnapshot.isNotBlank() }.forEach { pwl ->
                    val p = pwl.purchase
                    val prev = byParty[p.supplierNameSnapshot] ?: Triple(p.supplierPanSnapshot, 0.0, 0.0)
                    byParty[p.supplierNameSnapshot] = prev.copy(third = round2(prev.third + p.taxableAmount + p.nonTaxableAmount))
                }
                val rows = byParty.entries.map { (name, info) ->
                    listOf(name, info.first, Formatters.number(info.second), Formatters.number(info.third))
                }
                TableModel(
                    title = "Annex 13 (अनुसूची १३) — Party Summary",
                    headers = listOf("Party Name", "PAN", "Taxable Sales", "Taxable Purchases"),
                    colWidths = listOf(180.dp, 100.dp, 120.dp, 130.dp),
                    rows = rows
                )
            }

            ReportType.TDS_REGISTER -> {
                val rows = mutableListOf<List<String>>()
                purchasesInPeriod.filter { it.purchase.tdsAmount > 0 }.forEach { pwl ->
                    val p = pwl.purchase
                    rows.add(listOf(p.bsDate, p.supplierNameSnapshot, p.supplierPanSnapshot, p.tdsType, Formatters.number(p.taxableAmount + p.nonTaxableAmount), Formatters.number(p.tdsAmount)))
                }
                data.expenses.filter { it.status == "SAVED" && it.tdsAmount > 0 && inPeriod(it.bsDate) }.forEach { e ->
                    rows.add(listOf(e.bsDate, e.paidTo, e.supplierPan, e.tdsType, Formatters.number(e.amount), Formatters.number(e.tdsAmount)))
                }
                data.payrollRuns.filter { it.salaryTds > 0 && inPeriod(it.bsDate) }.forEach { pr ->
                    rows.add(listOf(pr.bsDate, pr.employeeName, "Salary", "Salary TDS", Formatters.number(pr.grossSalary), Formatters.number(pr.salaryTds)))
                }
                TableModel(
                    title = "TDS Register (Withheld)",
                    headers = listOf("Date (BS)", "Payee / Party", "PAN", "TDS Heading", "Base Amount", "TDS Amount"),
                    colWidths = listOf(95.dp, 150.dp, 95.dp, 120.dp, 105.dp, 95.dp),
                    rows = rows
                )
            }

            ReportType.TDS_FROM_CUSTOMERS -> {
                val rows = data.payments.filter { !it.isCancelled && it.direction == "IN_FROM_CUSTOMER" && it.tdsDeducted > 0 && inPeriod(it.bsDate) }
                    .map { listOf(it.bsDate, it.partyName, it.reference, Formatters.number(it.amount), Formatters.number(it.tdsDeducted)) }
                TableModel(
                    title = "TDS Deducted by Customers",
                    headers = listOf("Date (BS)", "Customer", "Reference", "Cash Received", "TDS Deducted"),
                    colWidths = listOf(95.dp, 160.dp, 120.dp, 110.dp, 110.dp),
                    rows = rows
                )
            }

            ReportType.PROFIT_LOSS -> {
                val acctTotals = aggregateAccounts(journalsInPeriod)
                val incomeRows = acctTotals.filter { it.type == "Revenue" }.map {
                    listOf("INCOME", it.name, Formatters.number(it.credit - it.debit))
                }
                val totalIncome = round2(acctTotals.filter { it.type == "Revenue" }.sumOf { it.credit - it.debit })
                val expRows = acctTotals.filter { it.type == "Expense" }.map {
                    listOf("EXPENSE", it.name, Formatters.number(it.debit - it.credit))
                }
                val totalExp = round2(acctTotals.filter { it.type == "Expense" }.sumOf { it.debit - it.credit })
                val net = round2(totalIncome - totalExp)
                val rows = incomeRows +
                    listOf(listOf("", "Total income", Formatters.number(totalIncome))) +
                    expRows +
                    listOf(listOf("", "Total expenses", Formatters.number(totalExp)))
                TableModel(
                    title = "Profit & Loss",
                    headers = listOf("Section", "Account", "Amount (NPR)"),
                    colWidths = listOf(100.dp, 220.dp, 130.dp),
                    rows = rows,
                    footer = listOf("", if (net >= 0) "Net Profit" else "Net Loss", Formatters.rs(abs(net)))
                )
            }

            ReportType.BALANCE_SHEET -> {
                val acctTotals = aggregateAccounts(journalsUpToEnd)
                val assets = acctTotals.filter { it.type == "Asset" }.map { listOf("ASSET", it.name, Formatters.number(it.debit - it.credit)) }
                val totAssets = round2(acctTotals.filter { it.type == "Asset" }.sumOf { it.debit - it.credit })
                val liabs = acctTotals.filter { it.type == "Liability" }.map { listOf("LIABILITY", it.name, Formatters.number(it.credit - it.debit)) }
                val totLiab = round2(acctTotals.filter { it.type == "Liability" }.sumOf { it.credit - it.debit })
                val netProfit = round2(
                    acctTotals.filter { it.type == "Revenue" }.sumOf { it.credit - it.debit } -
                        acctTotals.filter { it.type == "Expense" }.sumOf { it.debit - it.credit }
                )
                val totEquity = round2(acctTotals.filter { it.type == "Equity" }.sumOf { it.credit - it.debit } + netProfit)
                val rows = assets +
                    listOf(listOf("", "Total assets", Formatters.number(totAssets))) +
                    liabs +
                    listOf(listOf("", "Total liabilities", Formatters.number(totLiab))) +
                    listOf(listOf("EQUITY", "Profit / (Loss) to date", Formatters.number(netProfit))) +
                    listOf(listOf("", "Total equity", Formatters.number(totEquity)))
                val balanced = abs(totAssets - (totLiab + totEquity)) < 0.05
                TableModel(
                    title = "Balance Sheet (As of $endBs BS)",
                    headers = listOf("Section", "Account", "Amount (NPR)"),
                    colWidths = listOf(100.dp, 220.dp, 130.dp),
                    rows = rows,
                    footer = listOf("", if (balanced) "✓ Assets equal liabilities plus equity" else "Liabilities + Equity", Formatters.rs(totLiab + totEquity))
                )
            }

            ReportType.TRIAL_BALANCE -> {
                val acctTotals = aggregateAccounts(journalsInPeriod)
                val rows = acctTotals.map {
                    listOf(it.code, it.name, it.type, Formatters.number(it.debit), Formatters.number(it.credit))
                }
                val sumDr = round2(acctTotals.sumOf { it.debit })
                val sumCr = round2(acctTotals.sumOf { it.credit })
                TableModel(
                    title = "Trial Balance",
                    headers = listOf("Code", "Account", "Type", "Debit", "Credit"),
                    colWidths = listOf(70.dp, 190.dp, 90.dp, 105.dp, 105.dp),
                    rows = rows,
                    footer = listOf("", "Total", "", Formatters.number(sumDr), Formatters.number(sumCr))
                )
            }

            ReportType.GENERAL_LEDGER -> {
                val rows = mutableListOf<List<String>>()
                journalsInPeriod.forEach { jwl ->
                    jwl.lines.filter { selectedLedgerAccount == "ALL" || it.accountCode == selectedLedgerAccount }.forEach { l ->
                        rows.add(listOf(jwl.entry.bsDate, "${l.accountCode} ${l.accountName}", jwl.entry.narration, Formatters.number(l.debit), Formatters.number(l.credit)))
                    }
                }
                TableModel(
                    title = "General Ledger",
                    headers = listOf("Date (BS)", "Account", "Narration", "Debit", "Credit"),
                    colWidths = listOf(92.dp, 160.dp, 210.dp, 95.dp, 95.dp),
                    rows = rows
                )
            }

            ReportType.RECEIVABLES_PAYABLES -> {
                val rows = data.parties.mapNotNull { p ->
                    val bal = data.partyBalance(p.id, p.openingBalance)
                    if (abs(bal) < 0.01) null
                    else listOf(p.name, p.pan, if (bal > 0) "Receivable (owes you)" else "Payable (you owe)", Formatters.rs(abs(bal)))
                }
                TableModel(
                    title = "Receivables & Payables",
                    headers = listOf("Party", "PAN", "Type", "Balance"),
                    colWidths = listOf(160.dp, 95.dp, 155.dp, 115.dp),
                    rows = rows
                )
            }

            ReportType.SALES_BY_ITEM -> {
                val grouped = mutableMapOf<String, Pair<Double, Double>>() // item -> (qty, total)
                billsInPeriod.filter { it.bill.status == BillStatus.ISSUED }.forEach { bwl ->
                    val sign = if (bwl.bill.billType == BillType.CREDIT_NOTE) -1.0 else 1.0
                    bwl.lines.forEach { l ->
                        val prev = grouped[l.description] ?: (0.0 to 0.0)
                        grouped[l.description] = round2(prev.first + l.qty * sign) to round2(prev.second + l.lineTotal * sign)
                    }
                }
                val rows = grouped.entries.sortedByDescending { it.value.second }.map { (name, qt) ->
                    listOf(name, Formatters.number(qt.first).removeSuffix(".00"), Formatters.rs(qt.second))
                }
                TableModel(
                    title = "Sales by Item",
                    headers = listOf("Item Description", "Qty Sold", "Total (incl. VAT)"),
                    colWidths = listOf(220.dp, 95.dp, 130.dp),
                    rows = rows
                )
            }

            ReportType.ACTIVITY_LOG -> {
                val fmt = SimpleDateFormat("dd/MM/yyyy, h:mm:ss a", Locale.US)
                val rows = data.activityLogs.map { log ->
                    listOf(fmt.format(Date(log.timestampMs)), log.user, log.action, log.recordLabel, log.details)
                }
                TableModel(
                    title = "Activity Log (Audit Trail)",
                    headers = listOf("When", "User", "Action", "Record", "Details"),
                    colWidths = listOf(145.dp, 75.dp, 100.dp, 120.dp, 240.dp),
                    rows = rows
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Report & Period Selectors
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tableModel.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${data.org.name} · PAN ${data.org.panVatNumber} · $periodSubtitle", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {
                    ExportAndPrint.printReportPdf(context, tableModel.title, "${data.org.name} · $periodSubtitle", tableModel.headers, tableModel.rows)
                }) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Print")
                }
                Button(onClick = {
                    val allRows = if (tableModel.footer != null) tableModel.rows + listOf(tableModel.footer) else tableModel.rows
                    ExportAndPrint.exportCsvAndShare(context, selectedReport.name, tableModel.headers, allRows)
                }) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel")
                }
            }
        }

        // Report Chips horizontal scroll
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReportType.entries.forEach { rt ->
                FilterChip(
                    selected = selectedReport == rt,
                    onClick = { selectedReport = rt },
                    label = { Text(rt.label) }
                )
            }
        }

        // Period Chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReportPeriod.entries.forEach { p ->
                FilterChip(
                    selected = selectedPeriod == p,
                    onClick = { selectedPeriod = p },
                    label = { Text(p.label) }
                )
            }
        }

        if (selectedReport == ReportType.GENERAL_LEDGER) {
            val codes = remember(data.journals) {
                listOf("ALL" to "All accounts") + data.journals.flatMap { it.lines }.map { it.accountCode to "${it.accountCode} ${it.accountName}" }.distinct().sortedBy { it.first }
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                codes.forEach { (code, label) ->
                    FilterChip(selected = selectedLedgerAccount == code, onClick = { selectedLedgerAccount = code }, label = { Text(label) })
                }
            }
        }

        // Scrollable Data Table
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            val hScroll = rememberScrollState()
            Column(modifier = Modifier.fillMaxSize().horizontalScroll(hScroll)) {
                // Header Row
                Row(
                    modifier = Modifier.background(SoftSurfaceVariant).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tableModel.headers.forEachIndexed { idx, h ->
                        Text(
                            text = h.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(tableModel.colWidths.getOrElse(idx) { 100.dp })
                        )
                    }
                }
                HorizontalDivider()

                if (tableModel.rows.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.CenterStart) {
                        Text("No entries for the selected period.", color = SlateMuted)
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(tableModel.rows) { row ->
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.forEachIndexed { idx, cell ->
                                    Text(
                                        text = cell,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (cell.contains("CANCELLED")) NepalCrimson else InkDark,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(tableModel.colWidths.getOrElse(idx) { 100.dp })
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }

                tableModel.footer?.let { fRow ->
                    HorizontalDivider(thickness = 1.5.dp)
                    Row(
                        modifier = Modifier.background(RoyalBlueLight).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        fRow.forEachIndexed { idx, cell ->
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = NavySidebar,
                                modifier = Modifier.width(tableModel.colWidths.getOrElse(idx) { 100.dp })
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class AccountAggregate(val code: String, val name: String, val type: String, val debit: Double, val credit: Double)

private fun aggregateAccounts(journals: List<JournalWithLines>): List<AccountAggregate> {
    val map = linkedMapOf<String, AccountAggregate>()
    journals.forEach { jwl ->
        jwl.lines.forEach { l ->
            val cur = map[l.accountCode] ?: AccountAggregate(l.accountCode, l.accountName, l.accountType, 0.0, 0.0)
            map[l.accountCode] = cur.copy(
                debit = round2(cur.debit + l.debit),
                credit = round2(cur.credit + l.credit)
            )
        }
    }
    return map.values.sortedBy { it.code }
}
