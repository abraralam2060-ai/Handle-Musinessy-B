package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BsCalendar
import com.example.core.Formatters
import com.example.core.Formatters.round2
import com.example.data.*
import com.example.ui.AppDestination
import com.example.ui.OrgUiData
import com.example.ui.SubScreen
import com.example.ui.components.KpiCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import kotlin.math.max

@Composable
fun DashboardScreen(
    data: OrgUiData,
    onNewBill: () -> Unit,
    onNewPurchase: () -> Unit,
    onOpenBill: (Long) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit
) {
    val todayBs = remember { BsCalendar.todayBs() }
    val todayIso = todayBs.iso()
    val monthKey = todayBs.monthKey()
    val monthName = BsCalendar.MONTH_NAMES_EN[todayBs.month - 1]
    val fy = BsCalendar.fiscalYearForBs(todayIso)

    val issuedSalesBills = remember(data.bills) {
        data.bills.filter { it.bill.status == BillStatus.ISSUED }
    }

    fun signedBillTotal(b: BillEntity): Double =
        if (b.billType == BillType.CREDIT_NOTE) -b.grandTotal else b.grandTotal

    fun signedBillVat(b: BillEntity): Double =
        if (b.billType == BillType.CREDIT_NOTE) -b.vatAmount else b.vatAmount

    val todaySalesBills = remember(issuedSalesBills, todayIso) {
        issuedSalesBills.filter { it.bill.bsDate == todayIso }
    }
    val todaySalesSum = round2(todaySalesBills.sumOf { signedBillTotal(it.bill) })

    val monthSalesBills = remember(issuedSalesBills, monthKey) {
        issuedSalesBills.filter { it.bill.bsDate.startsWith(monthKey) }
    }
    val monthSalesSum = round2(monthSalesBills.sumOf { signedBillTotal(it.bill) })

    val customersOweYou = remember(issuedSalesBills) {
        round2(
            issuedSalesBills.sumOf { b ->
                if (b.bill.billType == BillType.CREDIT_NOTE) 0.0
                else max(0.0, b.bill.grandTotal - b.bill.paidAmount)
            }
        )
    }

    val youOweSuppliers = remember(data.purchases) {
        round2(
            data.purchases.filter { it.purchase.status == "SAVED" }
                .sumOf { max(0.0, it.purchase.grandTotal - it.purchase.tdsAmount - it.purchase.paidAmount) }
        )
    }

    val monthOutputVat = round2(monthSalesBills.sumOf { signedBillVat(it.bill) })
    val monthInputVatPurchases = round2(
        data.purchases.filter { it.purchase.status == "SAVED" && it.purchase.bsDate.startsWith(monthKey) }
            .sumOf { it.purchase.vatAmount }
    )
    val monthInputVatExpenses = round2(
        data.expenses.filter { it.status == "SAVED" && it.isVatClaimable && it.bsDate.startsWith(monthKey) }
            .sumOf { it.vatAmount }
    )
    val monthInputVat = round2(monthInputVatPurchases + monthInputVatExpenses)
    val vatPayable = round2(monthOutputVat - monthInputVat)

    val last14Days = remember(todayBs) { BsCalendar.last14BsDates(todayBs) }
    val chartData = remember(last14Days, issuedSalesBills) {
        last14Days.map { date ->
            val iso = date.iso()
            val total = issuedSalesBills.filter { it.bill.bsDate == iso }
                .sumOf { signedBillTotal(it.bill) }
            "%02d-%02d".format(date.month, date.day) to max(0.0, total)
        }
    }

    val lowStockItems = remember(data.items) {
        data.items.filter { !it.isService && it.stockQty <= it.lowStockThreshold }
    }

    val daysElapsed = ((System.currentTimeMillis() - data.org.trialStartedAt) / (1000L * 60L * 60L * 24L)).toInt()
    val daysLeft = (30 - daysElapsed).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (data.org.licenseKey.isBlank()) {
            Surface(
                color = if (daysLeft > 0) RoyalBlueLight else NepalCrimsonLight,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = if (daysLeft > 0) RoyalBlue else NepalCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (daysLeft > 0) "Free trial: $daysLeft days left." else "Trial ended (read-only mode).",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (daysLeft > 0) NavySidebar else NepalCrimson,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    TextButton(onClick = { onNavigate(AppDestination.SETTINGS) }) {
                        Text("Activate", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Top Greeting & Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "नमस्ते 🙏",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${todayBs.pretty()} · Fiscal year $fy",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onNewPurchase,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("dashboard_add_purchase_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Purchase")
                }
                Button(
                    onClick = onNewBill,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("dashboard_new_bill_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Bill")
                }
            }
        }

        // 4 KPI Cards
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = "Today's sales",
                        value = Formatters.rs(todaySalesSum),
                        subtitle = "${todaySalesBills.size} bill(s)",
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        accentColor = RoyalBlue,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.SALES_BILLS) }
                    )
                    KpiCard(
                        title = "Sales ($monthName)",
                        value = Formatters.rs(monthSalesSum),
                        subtitle = "${monthSalesBills.size} bill(s)",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = EmeraldPaid,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.SALES_BILLS) }
                    )
                    KpiCard(
                        title = "Customers owe you",
                        value = Formatters.rs(customersOweYou),
                        subtitle = "See receivables",
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = CobaltAccent,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.PARTIES) }
                    )
                    KpiCard(
                        title = "You owe suppliers",
                        value = Formatters.rs(youOweSuppliers),
                        subtitle = "Supplier payables",
                        icon = Icons.Filled.ShoppingBag,
                        accentColor = NepalCrimson,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.PURCHASES) }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiCard(
                            title = "Today's sales",
                            value = Formatters.rs(todaySalesSum),
                            subtitle = "${todaySalesBills.size} bill(s)",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            accentColor = RoyalBlue,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppDestination.SALES_BILLS) }
                        )
                        KpiCard(
                            title = "Sales ($monthName)",
                            value = Formatters.rs(monthSalesSum),
                            subtitle = "${monthSalesBills.size} bill(s)",
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = EmeraldPaid,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppDestination.SALES_BILLS) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiCard(
                            title = "Customers owe you",
                            value = Formatters.rs(customersOweYou),
                            subtitle = "See receivables",
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentColor = CobaltAccent,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppDestination.PARTIES) }
                        )
                        KpiCard(
                            title = "You owe suppliers",
                            value = Formatters.rs(youOweSuppliers),
                            subtitle = "Supplier payables",
                            icon = Icons.Filled.ShoppingBag,
                            accentColor = NepalCrimson,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppDestination.PURCHASES) }
                        )
                    }
                }
            }
        }

        // Sales 14-day Chart & VAT Summary
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 720.dp
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Sales14DayChartCard(chartData, Modifier.weight(1.4f))
                    MonthVatCard(data.org.isVatRegistered, monthName, monthOutputVat, monthInputVat, vatPayable, { onNavigate(AppDestination.TAXES) }, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Sales14DayChartCard(chartData, Modifier.fillMaxWidth())
                    MonthVatCard(data.org.isVatRegistered, monthName, monthOutputVat, monthInputVat, vatPayable, { onNavigate(AppDestination.TAXES) }, Modifier.fillMaxWidth())
                }
            }
        }

        // Recent Bills & Low Stock
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 720.dp
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    RecentBillsCard(data.bills.take(5), onOpenBill, { onNavigate(AppDestination.SALES_BILLS) }, Modifier.weight(1.4f))
                    LowStockCard(lowStockItems, { onNavigate(AppDestination.INVENTORY) }, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    RecentBillsCard(data.bills.take(5), onOpenBill, { onNavigate(AppDestination.SALES_BILLS) }, Modifier.fillMaxWidth())
                    LowStockCard(lowStockItems, { onNavigate(AppDestination.INVENTORY) }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Sales14DayChartCard(
    chartData: List<Pair<String, Double>>,
    modifier: Modifier = Modifier
) {
    val maxVal = (chartData.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1000.0)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Sales — last 14 days (BS)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val barCount = chartData.size
                val spacing = 6.dp.toPx()
                val barWidth = ((size.width - spacing * (barCount + 1)) / barCount).coerceAtLeast(6f)
                // Horizontal grid lines
                for (i in 0..3) {
                    val y = size.height * (i / 3f)
                    drawLine(
                        color = SlateBorder,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                }
                chartData.forEachIndexed { idx, (_, value) ->
                    val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                    val barH = max(ratio * (size.height - 8.dp.toPx()), if (value > 0) 4.dp.toPx() else 0f)
                    val x = spacing + idx * (barWidth + spacing)
                    val y = size.height - barH
                    if (barH > 0f) {
                        drawRoundRect(
                            color = RoyalBlue,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(chartData.firstOrNull()?.first.orEmpty(), style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                Text(chartData.getOrNull(chartData.size / 2)?.first.orEmpty(), style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                Text(chartData.lastOrNull()?.first.orEmpty(), style = MaterialTheme.typography.labelSmall, color = SlateMuted)
            }
        }
    }
}

@Composable
private fun MonthVatCard(
    isVatRegistered: Boolean,
    monthName: String,
    outputVat: Double,
    inputVat: Double,
    vatPayable: Double,
    onOpenTaxes: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isVatRegistered) "VAT — $monthName" else "Tax Status — $monthName",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onOpenTaxes, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Details")
                }
            }
            if (!isVatRegistered) {
                Text(
                    "This organization is PAN-only (not VAT registered). Bills are issued without VAT.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("VAT collected on sales", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    Text(Formatters.rs(outputVat), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("VAT paid on purchases", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    Text("− ${Formatters.rs(inputVat)}", style = MaterialTheme.typography.bodyMedium, color = EmeraldPaid)
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (vatPayable >= 0) "VAT to pay IRD" else "VAT credit carried forward",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        Formatters.rs(kotlin.math.abs(vatPayable)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (vatPayable > 0) NepalCrimson else EmeraldPaid
                    )
                }
                Text(
                    "File by the 25th of next month. View VAT Summary under Reports or Taxes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
            }
        }
    }
}

@Composable
private fun RecentBillsCard(
    recentBills: List<BillWithLines>,
    onOpenBill: (Long) -> Unit,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent bills", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onViewAll) { Text("View all") }
            }
            if (recentBills.isEmpty()) {
                Text("No bills issued yet. Tap + New Bill or open POS.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
            } else {
                recentBills.forEachIndexed { index, bwl ->
                    val b = bwl.bill
                    if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenBill(b.id) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = b.billNumber.ifBlank { "Draft" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${b.buyerNameSnapshot} · ${BsCalendar.formatBsPretty(b.bsDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Formatters.number(b.grandTotal), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            val (label, bg, fg) = when {
                                b.status == BillStatus.CANCELLED -> Triple("Cancelled", NepalCrimsonLight, NepalCrimson)
                                b.status == BillStatus.DRAFT -> Triple("Draft", SoftSurfaceVariant, SlateMuted)
                                b.billType == BillType.CREDIT_NOTE -> Triple("Credit Note", RoyalBlueLight, RoyalBlue)
                                b.paidAmount >= b.grandTotal - 0.01 -> Triple("Paid", EmeraldPaidLight, EmeraldPaid)
                                else -> Triple("Due ${Formatters.number(b.grandTotal - b.paidAmount)}", AmberDueLight, AmberDue)
                            }
                            StatusBadge(label, bg, fg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LowStockCard(
    lowStockItems: List<ItemEntity>,
    onViewInventory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Low stock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onViewInventory) { Text("View all") }
            }
            if (lowStockItems.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldPaid, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Stock levels look fine.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                }
            } else {
                lowStockItems.take(6).forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Threshold: ${item.lowStockThreshold} ${item.unit}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        StatusBadge(
                            text = "${Formatters.number(item.stockQty).removeSuffix(".00")} ${item.unit}",
                            containerColor = NepalCrimsonLight,
                            contentColor = NepalCrimson
                        )
                    }
                }
            }
        }
    }
}
