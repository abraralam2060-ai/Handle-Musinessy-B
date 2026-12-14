package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@Composable
fun PurchasesListScreen(
    data: OrgUiData,
    onRecordPurchase: () -> Unit,
    onOpenPurchase: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(data.purchases, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) data.purchases
        else data.purchases.filter {
            it.purchase.supplierNameSnapshot.lowercase().contains(q) ||
                it.purchase.supplierPanSnapshot.lowercase().contains(q) ||
                it.purchase.supplierBillNo.lowercase().contains(q)
        }
    }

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
                Text("Purchases", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Bills from your suppliers — add stock and input VAT credit", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
            Button(
                onClick = onRecordPurchase,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("record_purchase_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Record purchase")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search supplier, PAN or bill number...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.ShoppingCart,
                title = "No purchases recorded",
                subtitle = "Record supplier bills (local or import) to add inventory stock and claimable input VAT.",
                actionLabel = "Record Purchase",
                onAction = onRecordPurchase
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.purchase.id }) { pwl ->
                    val p = pwl.purchase
                    val due = round2((p.grandTotal - p.tdsAmount - p.paidAmount).coerceAtLeast(0.0))
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPurchase(p.id) }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.supplierNameSnapshot, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${p.supplierBillNo} · ${BsCalendar.formatBsPretty(p.bsDate)}" +
                                        (if (p.supplierPanSnapshot.isNotBlank()) " · PAN ${p.supplierPanSnapshot}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                Text("VAT: ${Formatters.number(p.vatAmount)}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Formatters.rs(p.grandTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                when {
                                    p.status == "CANCELLED" -> StatusBadge("Cancelled", NepalCrimsonLight, NepalCrimson)
                                    due > 0.01 -> StatusBadge("Due ${Formatters.number(due)}", AmberDueLight, AmberDue)
                                    else -> StatusBadge("Paid", EmeraldPaidLight, EmeraldPaid)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PurchaseEditorScreen(
    data: OrgUiData,
    onBack: () -> Unit,
    onSave: (
        supplier: PartyEntity?, supplierName: String, supplierPan: String, supplierBillNo: String,
        bsDate: String, paymentMethod: String, isImport: Boolean, customsDeclNo: String,
        customsDuty: Double, exciseDuty: Double, tdsType: String, tdsRate: Double,
        lines: List<LineDraft>, remarks: String
    ) -> Unit
) {
    BackHandler { onBack() }

    var selectedSupplier by remember { mutableStateOf<PartyEntity?>(null) }
    var supplierName by remember { mutableStateOf("") }
    var supplierPan by remember { mutableStateOf("") }
    var supplierBillNo by remember { mutableStateOf("") }
    var bsDate by remember { mutableStateOf(BsCalendar.todayBsIso()) }
    var paymentMethod by remember { mutableStateOf("Not paid yet (credit)") }
    var isImport by remember { mutableStateOf(false) }
    var customsDeclNo by remember { mutableStateOf("") }
    var customsDutyStr by remember { mutableStateOf("0") }
    var exciseDutyStr by remember { mutableStateOf("0") }
    var tdsType by remember { mutableStateOf("None") }
    var tdsRateStr by remember { mutableStateOf("0") }
    var remarks by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf(listOf(LineDraft(vatPercent = if (data.org.isVatRegistered) 13.0 else 0.0))) }

    var showSupplierPicker by remember { mutableStateOf(false) }
    var showItemPickerIdx by remember { mutableStateOf<Int?>(null) }

    val customsDuty = customsDutyStr.toDoubleOrNull() ?: 0.0
    val exciseDuty = exciseDutyStr.toDoubleOrNull() ?: 0.0
    val tdsRate = tdsRateStr.toDoubleOrNull() ?: 0.0
    val taxable = round2(lines.sumOf { it.taxableAmount } + customsDuty + exciseDuty)
    val vat = round2(lines.sumOf { it.vatAmount } + (customsDuty + exciseDuty) * if (data.org.isVatRegistered) 0.13 else 0.0)
    val total = round2(taxable + lines.sumOf { it.nonTaxableAmount } + vat)

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = PureSurface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Text("Record purchase", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        onSave(
                            selectedSupplier, supplierName, supplierPan, supplierBillNo, bsDate, paymentMethod,
                            isImport, customsDeclNo, customsDuty, exciseDuty, tdsType, tdsRate, lines, remarks
                        )
                    },
                    modifier = Modifier.testTag("save_purchase_button")
                ) {
                    Text("Save · ${Formatters.rs(total)}")
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SUPPLIER DETAILS", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                        TextButton(onClick = { showSupplierPicker = true }) { Text("Pick saved supplier") }
                    }
                    OutlinedTextField(
                        value = supplierName,
                        onValueChange = { supplierName = it; selectedSupplier = null },
                        label = { Text("Supplier name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = supplierPan,
                            onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) supplierPan = it },
                            label = { Text("Supplier PAN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = supplierBillNo,
                            onValueChange = { supplierBillNo = it },
                            label = { Text("Supplier bill no. *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    BsDatePickerField("Purchase Date (BS)", bsDate, { bsDate = it })

                    Text("Paid by", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Not paid yet (credit)", "Cash", "Bank transfer", "Cheque").forEach { m ->
                            FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m, maxLines = 1) })
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isImport, onCheckedChange = { isImport = it })
                        Column {
                            Text("Import (customs bill)", fontWeight = FontWeight.Medium)
                            Text("Adds customs and excise duty", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                    }
                    if (isImport) {
                        OutlinedTextField(
                            value = customsDeclNo,
                            onValueChange = { customsDeclNo = it },
                            label = { Text("Customs declaration number (Pragyapan Patra)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customsDutyStr,
                                onValueChange = { customsDutyStr = it },
                                label = { Text("Customs duty") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = exciseDutyStr,
                                onValueChange = { exciseDutyStr = it },
                                label = { Text("Excise duty") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Items", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { lines = lines + LineDraft(vatPercent = if (data.org.isVatRegistered) 13.0 else 0.0) }) {
                            Text("+ Add line")
                        }
                    }
                    lines.forEachIndexed { idx, line ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SoftSurfaceVariant)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Item #${idx + 1}", fontWeight = FontWeight.SemiBold)
                                Row {
                                    TextButton(onClick = { showItemPickerIdx = idx }) { Text("Pick item") }
                                    if (lines.size > 1) {
                                        IconButton(onClick = { lines = lines.filterIndexed { i, _ -> i != idx } }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove", tint = NepalCrimson)
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = line.description,
                                onValueChange = { s -> lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(description = s) else l } },
                                label = { Text("Description *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = if (line.qty == 0.0) "" else line.qty.toString().removeSuffix(".0"),
                                    onValueChange = { s -> lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(qty = s.toDoubleOrNull() ?: 0.0) else l } },
                                    label = { Text("Qty") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = if (line.rate == 0.0) "" else line.rate.toString().removeSuffix(".0"),
                                    onValueChange = { s -> lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(rate = s.toDoubleOrNull() ?: 0.0) else l } },
                                    label = { Text("Cost Rate") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = line.vatPercent > 0.0,
                                        onClick = { lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(vatPercent = 13.0) else l } },
                                        label = { Text("13% VAT") }
                                    )
                                    FilterChip(
                                        selected = line.vatPercent == 0.0,
                                        onClick = { lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(vatPercent = 0.0) else l } },
                                        label = { Text("Exempt") }
                                    )
                                }
                                Text(Formatters.rs(line.lineTotal), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    HorizontalDivider()
                    Text("TAX WITHHELD AT SOURCE (TDS)", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("None" to 0.0, "Service (1.5%)" to 1.5, "Contract (1.5%)" to 1.5, "Rent (10%)" to 10.0, "Consultancy (15%)" to 15.0).forEach { (label, rate) ->
                            FilterChip(
                                selected = tdsType == label,
                                onClick = { tdsType = label; tdsRateStr = rate.toString() },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showSupplierPicker) {
        AlertDialog(
            onDismissRequest = { showSupplierPicker = false },
            title = { Text("Select Supplier") },
            text = {
                val suppliers = data.parties.filter { it.type != PartyType.CUSTOMER }
                if (suppliers.isEmpty()) {
                    Text("No saved suppliers yet.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(suppliers, key = { it.id }) { s ->
                            ListItem(
                                headlineContent = { Text(s.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("PAN ${s.pan}") },
                                modifier = Modifier.clickable {
                                    selectedSupplier = s
                                    supplierName = s.name
                                    supplierPan = s.pan
                                    showSupplierPicker = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSupplierPicker = false }) { Text("Close") } }
        )
    }

    showItemPickerIdx?.let { targetIdx ->
        AlertDialog(
            onDismissRequest = { showItemPickerIdx = null },
            title = { Text("Select Inventory Item") },
            text = {
                if (data.items.isEmpty()) {
                    Text("No inventory items yet.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(data.items, key = { it.id }) { item ->
                            ListItem(
                                headlineContent = { Text(item.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("Purchase price: ${Formatters.rs(item.purchasePrice)} / ${item.unit}") },
                                modifier = Modifier.clickable {
                                    lines = lines.mapIndexed { i, l ->
                                        if (i == targetIdx) {
                                            l.copy(
                                                itemId = item.id,
                                                description = item.name,
                                                unit = item.unit,
                                                rate = item.purchasePrice,
                                                vatPercent = if (data.org.isVatRegistered && item.isVatApplicable) 13.0 else 0.0,
                                                isService = item.isService
                                            )
                                        } else l
                                    }
                                    showItemPickerIdx = null
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showItemPickerIdx = null }) { Text("Close") } }
        )
    }
}

@Composable
fun PurchaseDetailScreen(
    data: OrgUiData,
    purchaseId: Long,
    onBack: () -> Unit,
    onPaySupplier: (purchaseId: Long, amount: Double, method: String, ref: String, bsDate: String) -> Unit,
    onCancelPurchase: (purchaseId: Long, reason: String) -> Unit
) {
    BackHandler { onBack() }

    val pwl = remember(purchaseId, data.purchases) { data.purchases.firstOrNull { it.purchase.id == purchaseId } }
        ?: return
    val p = pwl.purchase
    val due = round2((p.grandTotal - p.tdsAmount - p.paidAmount).coerceAtLeast(0.0))

    var showPayDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = PureSurface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Column {
                        Text(p.supplierBillNo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(p.supplierNameSnapshot, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
                if (p.status == "SAVED") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (due > 0.01) {
                            Button(onClick = { showPayDialog = true }) { Text("Record payment") }
                        }
                        OutlinedButton(
                            onClick = { showCancelDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NepalCrimson)
                        ) { Text("Cancel") }
                    }
                } else {
                    StatusBadge("Cancelled", NepalCrimsonLight, NepalCrimson)
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (p.status == "CANCELLED") {
                Surface(color = NepalCrimsonLight, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelled. Reason: ${p.cancelReason}", color = NepalCrimson, modifier = Modifier.padding(12.dp))
                }
            } else if (due > 0.01) {
                Surface(color = AmberDueLight, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("${Formatters.rs(due)} still to pay", color = AmberDue, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PURCHASE BILL", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Text("Supplier: ${p.supplierNameSnapshot} (PAN: ${p.supplierPanSnapshot.ifBlank { "—" }})")
                    Text("Date: ${BsCalendar.formatBsPretty(p.bsDate)} (AD ${p.adDate})")
                    if (p.isImport) {
                        Text("Import Customs No: ${p.customsDeclarationNo} · Customs ${Formatters.rs(p.customsDuty)}", color = RoyalBlue)
                    }
                    HorizontalDivider()
                    pwl.lines.forEach { l ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${l.description} (${l.qty.toInt()} ${l.unit} × ${Formatters.number(l.rate)})", Modifier.weight(1f))
                            Text(Formatters.number(l.lineTotal), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Taxable", color = SlateMuted)
                        Text(Formatters.rs(p.taxableAmount))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Input VAT", color = SlateMuted)
                        Text(Formatters.rs(p.vatAmount))
                    }
                    if (p.tdsAmount > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("TDS withheld (${p.tdsType})", color = SlateMuted)
                            Text("− ${Formatters.rs(p.tdsAmount)}")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total", fontWeight = FontWeight.Bold)
                        Text(Formatters.rs(p.grandTotal), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }

    if (showPayDialog) {
        var amt by remember { mutableStateOf(due.toString()) }
        var method by remember { mutableStateOf("Bank transfer") }
        var ref by remember { mutableStateOf("") }
        var pDate by remember { mutableStateOf(BsCalendar.todayBsIso()) }

        AlertDialog(
            onDismissRequest = { showPayDialog = false },
            title = { Text("Pay Supplier") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amt,
                        onValueChange = { amt = it },
                        label = { Text("Amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Bank transfer", "Cash", "Cheque").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference") }, modifier = Modifier.fillMaxWidth())
                    BsDatePickerField("Payment Date (BS)", pDate, { pDate = it })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onPaySupplier(p.id, amt.toDoubleOrNull() ?: 0.0, method, ref, pDate)
                    showPayDialog = false
                }) { Text("Save Payment") }
            },
            dismissButton = { TextButton(onClick = { showPayDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCancelDialog) {
        ConfirmReasonDialog(
            title = "Cancel Purchase ${p.supplierBillNo}",
            subtitle = "A wrongly entered purchase is cancelled with a reason, not deleted. Stock and input VAT will be reversed.",
            confirmLabel = "Cancel purchase",
            onDismiss = { showCancelDialog = false },
            onConfirm = { reason ->
                onCancelPurchase(p.id, reason)
                showCancelDialog = false
            }
        )
    }
}
