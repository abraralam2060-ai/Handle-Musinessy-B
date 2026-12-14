package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.BsCalendar
import com.example.core.ExportAndPrint
import com.example.core.Formatters
import com.example.core.Formatters.round2
import com.example.data.*
import com.example.ui.OrgUiData
import com.example.ui.SubScreen
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SalesBillsListScreen(
    data: OrgUiData,
    onNewBill: () -> Unit,
    onOpenBill: (Long) -> Unit,
    onEditDraft: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(data.bills, searchQuery, typeFilter, statusFilter) {
        val q = searchQuery.trim().lowercase()
        data.bills.filter { bwl ->
            val b = bwl.bill
            val matchQuery = q.isEmpty() ||
                b.billNumber.lowercase().contains(q) ||
                b.buyerNameSnapshot.lowercase().contains(q) ||
                b.buyerPanSnapshot.lowercase().contains(q)
            val matchType = typeFilter == "ALL" || b.billType == typeFilter
            val matchStatus = when (statusFilter) {
                "ALL" -> true
                "DRAFT" -> b.status == BillStatus.DRAFT
                "PAID" -> b.status == BillStatus.ISSUED && (b.billType == BillType.CREDIT_NOTE || b.paidAmount >= b.grandTotal - 0.01)
                "DUE" -> b.status == BillStatus.ISSUED && b.billType != BillType.CREDIT_NOTE && b.paidAmount < b.grandTotal - 0.01
                "CANCELLED" -> b.status == BillStatus.CANCELLED
                else -> true
            }
            matchQuery && matchType && matchStatus
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Sales & Bills", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${data.bills.size} bill(s)", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
            Button(
                onClick = onNewBill,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("new_bill_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New bill")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search bill number, customer or PAN...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Status filter chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL" to "All", "DRAFT" to "Draft", "PAID" to "Paid", "DUE" to "Due", "CANCELLED" to "Cancelled").forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label, maxLines = 1) }
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                title = "No bills found",
                subtitle = "Issue a Tax Invoice, Abbreviated Tax Invoice, or PAN Bill to see it here.",
                actionLabel = "Create New Bill",
                onAction = onNewBill
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.bill.id }) { bwl ->
                    val b = bwl.bill
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (b.status == BillStatus.DRAFT) onEditDraft(b.id) else onOpenBill(b.id)
                            }
                            .testTag("bill_row_${b.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (b.status == BillStatus.DRAFT) "Draft" else b.billNumber,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (b.status == BillStatus.CANCELLED) SlateMuted else NavySidebar
                                )
                                Text(
                                    text = "${BillType.displayName(b.billType)} · ${BsCalendar.formatBsPretty(b.bsDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                Text(
                                    text = b.buyerNameSnapshot + if (b.buyerPanSnapshot.isNotBlank()) " · PAN ${b.buyerPanSnapshot}" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                val signedTotal = if (b.billType == BillType.CREDIT_NOTE) -b.grandTotal else b.grandTotal
                                Text(
                                    text = Formatters.rs(signedTotal),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                val (badgeText, bg, fg) = when {
                                    b.status == BillStatus.CANCELLED -> Triple("Cancelled", NepalCrimsonLight, NepalCrimson)
                                    b.status == BillStatus.DRAFT -> Triple("Draft — not issued", SoftSurfaceVariant, SlateMuted)
                                    b.billType == BillType.CREDIT_NOTE -> Triple("Issued", RoyalBlueLight, RoyalBlue)
                                    b.paidAmount >= b.grandTotal - 0.01 -> Triple("Paid", EmeraldPaidLight, EmeraldPaid)
                                    else -> Triple("Due ${Formatters.number(b.grandTotal - b.paidAmount)}", AmberDueLight, AmberDue)
                                }
                                StatusBadge(badgeText, bg, fg)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillEditorScreen(
    data: OrgUiData,
    draftBillId: Long?,
    forcedBillType: String?,
    originalBillId: Long?,
    preselectedPartyId: Long? = null,
    onBack: () -> Unit,
    onSaveDraft: (
        existingId: Long?, billType: String, party: PartyEntity?, buyerName: String,
        buyerPan: String, buyerAddress: String, bsDate: String, paymentMethod: String,
        lines: List<LineDraft>, notes: String, origId: Long?, origNo: String
    ) -> Unit,
    onDiscardDraft: (Long) -> Unit,
    onIssue: (
        existingDraftId: Long?, billType: String, party: PartyEntity?, buyerName: String,
        buyerPan: String, buyerAddress: String, bsDate: String, paymentMethod: String,
        lines: List<LineDraft>, notes: String, origId: Long?, origNo: String
    ) -> Unit
) {
    BackHandler { onBack() }

    val existingDraft = remember(draftBillId, data.bills) {
        draftBillId?.let { id -> data.bills.firstOrNull { it.bill.id == id } }
    }
    val originalBill = remember(originalBillId, data.bills) {
        originalBillId?.let { id -> data.bills.firstOrNull { it.bill.id == id } }
    }
    val preParty = remember(preselectedPartyId, data.parties) {
        preselectedPartyId?.let { pid -> data.parties.firstOrNull { it.id == pid } }
    }

    val defaultType = forcedBillType
        ?: existingDraft?.bill?.billType
        ?: if (data.org.isVatRegistered) BillType.TAX_INVOICE else BillType.PAN_INVOICE

    var billType by remember(defaultType) { mutableStateOf(defaultType) }
    var selectedParty by remember(existingDraft, originalBill, preParty) {
        mutableStateOf(
            preParty ?: (existingDraft?.bill?.partyId ?: originalBill?.bill?.partyId)?.let { pid ->
                data.parties.firstOrNull { it.id == pid }
            }
        )
    }
    var buyerName by remember(existingDraft, originalBill, preParty) {
        mutableStateOf(existingDraft?.bill?.buyerNameSnapshot ?: originalBill?.bill?.buyerNameSnapshot ?: preParty?.name ?: "")
    }
    var buyerPan by remember(existingDraft, originalBill, preParty) {
        mutableStateOf(existingDraft?.bill?.buyerPanSnapshot ?: originalBill?.bill?.buyerPanSnapshot ?: preParty?.pan ?: "")
    }
    var buyerAddress by remember(existingDraft, originalBill, preParty) {
        mutableStateOf(existingDraft?.bill?.buyerAddressSnapshot ?: originalBill?.bill?.buyerAddressSnapshot ?: preParty?.address ?: "")
    }
    var bsDate by remember(existingDraft) {
        mutableStateOf(existingDraft?.bill?.bsDate ?: BsCalendar.todayBsIso())
    }
    var paymentMethod by remember(existingDraft) {
        mutableStateOf(existingDraft?.bill?.paymentMethod ?: "Cash")
    }
    var notes by remember(existingDraft) {
        mutableStateOf(existingDraft?.bill?.notes ?: data.org.footerNote)
    }
    var lines by remember(existingDraft, originalBill) {
        mutableStateOf(
            when {
                existingDraft != null -> existingDraft.lines.map {
                    LineDraft(
                        itemId = it.itemId,
                        description = it.description,
                        hsCode = it.hsCode,
                        qty = it.qty,
                        unit = it.unit,
                        rate = it.rate,
                        discountPercent = it.discountPercent,
                        vatPercent = it.vatPercent,
                        purchasePrice = it.purchasePriceAtSale
                    )
                }
                originalBill != null -> originalBill.lines.map {
                    LineDraft(
                        itemId = it.itemId,
                        description = it.description,
                        hsCode = it.hsCode,
                        qty = it.qty,
                        unit = it.unit,
                        rate = it.rate,
                        discountPercent = it.discountPercent,
                        vatPercent = it.vatPercent,
                        purchasePrice = it.purchasePriceAtSale
                    )
                }
                else -> listOf(LineDraft(vatPercent = if (data.org.isVatRegistered) 13.0 else 0.0))
            }
        )
    }

    var showPartyPicker by remember { mutableStateOf(false) }
    var showItemPickerForIndex by remember { mutableStateOf<Int?>(null) }

    val subtotal = round2(lines.sumOf { it.gross })
    val discountTotal = round2(lines.sumOf { it.discountAmount })
    val taxable = round2(lines.sumOf { it.taxableAmount })
    val vat = round2(lines.sumOf { it.vatAmount })
    val grandTotal = round2(lines.sumOf { it.lineTotal })

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Action Bar
        Surface(
            color = PureSurface,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = when (billType) {
                                BillType.CREDIT_NOTE -> "Credit Note"
                                BillType.DEBIT_NOTE -> "Debit Note"
                                else -> if (existingDraft != null) "Edit Draft" else "New Bill"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (originalBill != null) "Against ${originalBill.bill.billNumber}" else "No. assigned when issued",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (existingDraft != null) {
                        TextButton(onClick = { onDiscardDraft(existingDraft.bill.id) }) {
                            Text("Discard", color = NepalCrimson)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveDraft(
                                existingDraft?.bill?.id, billType, selectedParty, buyerName, buyerPan,
                                buyerAddress, bsDate, paymentMethod, lines, notes,
                                originalBill?.bill?.id ?: existingDraft?.bill?.originalBillId,
                                originalBill?.bill?.billNumber ?: existingDraft?.bill?.originalBillNumber ?: ""
                            )
                        }
                    ) { Text("Draft") }
                    Button(
                        onClick = {
                            onIssue(
                                existingDraft?.bill?.id, billType, selectedParty, buyerName, buyerPan,
                                buyerAddress, bsDate, paymentMethod, lines, notes,
                                originalBill?.bill?.id ?: existingDraft?.bill?.originalBillId,
                                originalBill?.bill?.billNumber ?: existingDraft?.bill?.originalBillNumber ?: ""
                            )
                        },
                        modifier = Modifier.testTag("issue_bill_button")
                    ) {
                        Text("Issue · ${Formatters.rs(grandTotal)}")
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Seller & Bill Header Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(data.org.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("${if (data.org.isVatRegistered) "VAT" else "PAN"} No. ${data.org.panVatNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        Text(
                            BillType.displayName(billType).uppercase(),
                            color = RoyalBlue,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    HorizontalDivider()

                    // Bill Type selector (if not CN/DN)
                    if (billType != BillType.CREDIT_NOTE && billType != BillType.DEBIT_NOTE) {
                        val options = if (data.org.isVatRegistered) {
                            listOf(BillType.TAX_INVOICE, BillType.ABBREVIATED_TAX_INVOICE)
                        } else {
                            listOf(BillType.PAN_INVOICE)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            options.forEach { t ->
                                FilterChip(
                                    selected = billType == t,
                                    onClick = { billType = t },
                                    label = { Text(BillType.displayName(t)) }
                                )
                            }
                        }
                    }

                    // Customer selection
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("BILLED TO", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                        TextButton(onClick = { showPartyPicker = true }) {
                            Icon(Icons.Filled.People, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pick saved customer")
                        }
                    }

                    OutlinedTextField(
                        value = buyerName,
                        onValueChange = { buyerName = it; selectedParty = null },
                        label = { Text("Customer name *") },
                        placeholder = { Text("Pick a saved customer or type a name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_buyer_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = buyerPan,
                            onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) buyerPan = it },
                            label = { Text("Buyer PAN (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = buyerAddress,
                            onValueChange = { buyerAddress = it },
                            label = { Text("Address (optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    BsDatePickerField(
                        label = "Date (BS)",
                        bsIso = bsDate,
                        onBsIsoChange = { bsDate = it }
                    )

                    Text("Payment method", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethods.ALL.take(4).forEach { m ->
                            FilterChip(
                                selected = paymentMethod == m,
                                onClick = { paymentMethod = m },
                                label = { Text(m, maxLines = 1) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentMethods.ALL.drop(4).forEach { m ->
                            FilterChip(
                                selected = paymentMethod == m,
                                onClick = { paymentMethod = m },
                                label = { Text(m, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            // Lines Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Items", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = {
                                lines = lines + LineDraft(vatPercent = if (data.org.isVatRegistered) 13.0 else 0.0)
                            }
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add line")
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Line #${idx + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Row {
                                    TextButton(onClick = { showItemPickerForIndex = idx }) {
                                        Text("Pick item")
                                    }
                                    if (lines.size > 1) {
                                        IconButton(onClick = { lines = lines.filterIndexed { i, _ -> i != idx } }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove line", tint = NepalCrimson)
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = line.description,
                                onValueChange = { desc -> lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(description = desc) else l } },
                                label = { Text("Description *") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bill_line_desc_$idx")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = if (line.qty == 0.0) "" else line.qty.toString().removeSuffix(".0"),
                                    onValueChange = { s ->
                                        val q = s.toDoubleOrNull() ?: 0.0
                                        lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(qty = q) else l }
                                    },
                                    label = { Text("Qty") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = if (line.rate == 0.0) "" else line.rate.toString().removeSuffix(".0"),
                                    onValueChange = { s ->
                                        val r = s.toDoubleOrNull() ?: 0.0
                                        lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(rate = r) else l }
                                    },
                                    label = { Text("Rate") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1.3f)
                                )
                                OutlinedTextField(
                                    value = if (line.discountPercent == 0.0) "0" else line.discountPercent.toString().removeSuffix(".0"),
                                    onValueChange = { s ->
                                        val d = (s.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                                        lines = lines.mapIndexed { i, l -> if (i == idx) l.copy(discountPercent = d) else l }
                                    },
                                    label = { Text("Disc %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (data.org.isVatRegistered) {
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
                                } else {
                                    Text("No VAT (PAN-only)", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                                Text(
                                    text = "Amount: ${Formatters.rs(line.lineTotal)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider()
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(if (billType == BillType.CREDIT_NOTE) "Reason for credit note" else "Notes (printed on bill)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SummaryRow("Subtotal", Formatters.rs(subtotal))
                        if (discountTotal > 0.0) SummaryRow("Discount", "− ${Formatters.rs(discountTotal)}")
                        SummaryRow("Taxable amount", Formatters.rs(taxable))
                        if (data.org.isVatRegistered) SummaryRow("VAT 13%", Formatters.rs(vat))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(Formatters.rs(grandTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = RoyalBlue)
                        }
                    }
                }
            }
        }
    }

    if (showPartyPicker) {
        AlertDialog(
            onDismissRequest = { showPartyPicker = false },
            title = { Text("Select Customer") },
            text = {
                val customers = data.parties.filter { it.type != PartyType.SUPPLIER }
                if (customers.isEmpty()) {
                    Text("No saved customers yet. Add one under Parties or type directly.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(customers, key = { it.id }) { p ->
                            ListItem(
                                headlineContent = { Text(p.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("${if (p.pan.isNotBlank()) "PAN ${p.pan} · " else ""}${p.address}") },
                                modifier = Modifier.clickable {
                                    selectedParty = p
                                    buyerName = p.name
                                    buyerPan = p.pan
                                    buyerAddress = p.address
                                    showPartyPicker = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPartyPicker = false }) { Text("Close") } }
        )
    }

    showItemPickerForIndex?.let { targetIdx ->
        AlertDialog(
            onDismissRequest = { showItemPickerForIndex = null },
            title = { Text("Pick Item from Inventory") },
            text = {
                if (data.items.isEmpty()) {
                    Text("No inventory items yet. Type description manually or add items in Inventory.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                        items(data.items, key = { it.id }) { item ->
                            ListItem(
                                headlineContent = { Text(item.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = {
                                    Text("Rate ${Formatters.rs(item.salePrice)} / ${item.unit} · " +
                                        if (item.isService) "Service" else "In stock: ${item.stockQty}")
                                },
                                modifier = Modifier.clickable {
                                    val vatPct = if (data.org.isVatRegistered && item.isVatApplicable) 13.0 else 0.0
                                    lines = lines.mapIndexed { i, l ->
                                        if (i == targetIdx) {
                                            l.copy(
                                                itemId = item.id,
                                                description = item.name,
                                                hsCode = item.hsCode,
                                                unit = item.unit,
                                                rate = item.salePrice,
                                                vatPercent = vatPct,
                                                isService = item.isService,
                                                purchasePrice = item.purchasePrice
                                            )
                                        } else l
                                    }
                                    showItemPickerForIndex = null
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showItemPickerForIndex = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun BillDetailScreen(
    data: OrgUiData,
    billId: Long,
    onBack: () -> Unit,
    onPrintBill: (Long) -> Unit,
    onCreateNote: (noteType: String, originalBillId: Long) -> Unit,
    onReceivePayment: (billId: Long, amount: Double, tds: Double, method: String, ref: String, bsDate: String) -> Unit,
    onCancelBill: (billId: Long, reason: String) -> Unit,
    onOpenCbmsSettings: () -> Unit
) {
    BackHandler { onBack() }

    val billWithLines = remember(billId, data.bills) {
        data.bills.firstOrNull { it.bill.id == billId }
    } ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Bill not found.")
        }
        return
    }

    val bill = billWithLines.bill
    val billPayments = remember(billId, data.payments) {
        data.payments.filter { it.billId == billId && !it.isCancelled }
    }
    val dueAmount = round2((bill.grandTotal - bill.paidAmount).coerceAtLeast(0.0))

    var showPaymentDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Action Bar
        Surface(color = PureSurface, shadowElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "All bills")
                        }
                        Column {
                            Text(bill.billNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("FY ${bill.fiscalYear}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                    }
                    when {
                        bill.status == BillStatus.CANCELLED -> StatusBadge("Cancelled", NepalCrimsonLight, NepalCrimson)
                        bill.billType == BillType.CREDIT_NOTE -> StatusBadge("Issued", RoyalBlueLight, RoyalBlue)
                        dueAmount > 0.01 -> StatusBadge("${Formatters.rs(dueAmount)} due", AmberDueLight, AmberDue)
                        else -> StatusBadge("Paid", EmeraldPaidLight, EmeraldPaid)
                    }
                }

                if (bill.status == BillStatus.ISSUED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { onPrintBill(bill.id) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("print_bill_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bill.printCount == 0) "Print bill" else "Reprint (copy)")
                        }
                        if (dueAmount > 0.01 && bill.billType != BillType.CREDIT_NOTE) {
                            OutlinedButton(
                                onClick = { showPaymentDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("Receive payment") }
                        }
                        if (bill.billType !in listOf(BillType.CREDIT_NOTE, BillType.DEBIT_NOTE)) {
                            OutlinedButton(
                                onClick = { onCreateNote(BillType.CREDIT_NOTE, bill.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("Credit note") }
                            OutlinedButton(
                                onClick = { onCreateNote(BillType.DEBIT_NOTE, bill.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("Debit note") }
                        }
                        OutlinedButton(
                            onClick = { showCancelDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NepalCrimson),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("cancel_bill_button")
                        ) { Text("Cancel") }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (bill.status == BillStatus.CANCELLED) {
                Surface(color = NepalCrimsonLight, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    val fmt = SimpleDateFormat("dd/MM/yyyy, h:mm:ss a", Locale.US)
                    val dt = bill.cancelledAt?.let { fmt.format(Date(it)) } ?: ""
                    Text(
                        text = "Cancelled on $dt by ${bill.cancelledBy}. Reason: ${bill.cancelReason}",
                        color = NepalCrimson,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(data.org.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (data.org.address.isNotBlank()) Text(data.org.address, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            if (data.org.phone.isNotBlank()) Text(data.org.phone, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            Text("${if (data.org.isVatRegistered) "VAT" else "PAN"} No. ${data.org.panVatNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(BillType.displayName(bill.billType).uppercase(), style = MaterialTheme.typography.titleSmall, color = SlateMuted, fontWeight = FontWeight.Bold)
                            Text("${bill.billNumber} · FY ${bill.fiscalYear}", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    HorizontalDivider()

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (bill.billType == BillType.CREDIT_NOTE) "ISSUED TO" else "BILLED TO",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                            Text(bill.buyerNameSnapshot, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (bill.buyerPanSnapshot.isNotBlank()) Text("PAN ${bill.buyerPanSnapshot}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            if (bill.buyerAddressSnapshot.isNotBlank()) Text(bill.buyerAddressSnapshot, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            if (bill.originalBillNumber.isNotBlank()) Text("Against ${bill.originalBillNumber}", style = MaterialTheme.typography.bodySmall, color = RoyalBlue)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Date: ${BsCalendar.formatBsPretty(bill.bsDate)}", style = MaterialTheme.typography.bodySmall)
                            Text("AD ${bill.adDate}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            Text("Payment: ${bill.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                            Text("Issued by: ${bill.issuedBy}", style = MaterialTheme.typography.bodySmall)
                            Text("Printed: ${bill.printCount} time(s)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        }
                    }

                    HorizontalDivider()

                    // Lines
                    billWithLines.lines.forEachIndexed { i, line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${i + 1}. ${line.description}", fontWeight = FontWeight.Medium)
                                Text(
                                    "${line.qty} ${line.unit} × ${Formatters.number(line.rate)}" +
                                        (if (line.discountPercent > 0) " (−${line.discountPercent}%)" else "") +
                                        " · VAT ${Formatters.number(line.vatAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                            }
                            Text(Formatters.number(line.lineTotal), fontWeight = FontWeight.SemiBold)
                        }
                    }

                    HorizontalDivider()
                    SummaryRow("Subtotal", Formatters.rs(bill.subtotal))
                    if (bill.discountTotal > 0) SummaryRow("Discount", "− ${Formatters.rs(bill.discountTotal)}")
                    SummaryRow("Taxable amount", Formatters.rs(bill.taxableAmount))
                    if (bill.vatAmount > 0 || data.org.isVatRegistered) SummaryRow("VAT 13%", Formatters.rs(bill.vatAmount))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(Formatters.rs(bill.grandTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }

                    if (bill.notes.isNotBlank()) {
                        Text("Notes: ${bill.notes}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }

                    if (billPayments.isNotEmpty()) {
                        HorizontalDivider()
                        Text("PAYMENTS RECEIVED", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        billPayments.forEach { pay ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${BsCalendar.formatBsPretty(pay.bsDate)} · ${pay.method}" +
                                        (if (pay.reference.isNotBlank()) " · ${pay.reference}" else "") +
                                        (if (pay.tdsDeducted > 0) " (TDS ${Formatters.number(pay.tdsDeducted)})" else ""),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(Formatters.number(pay.amount + pay.tdsDeducted), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // CBMS status footer
            Surface(
                color = SoftSurfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (!data.org.cbmsEnabled) "IRD CBMS: Not enabled."
                        else "IRD CBMS: ${bill.cbmsSyncStatus} — ${bill.cbmsSyncMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                        modifier = Modifier.weight(1f)
                    )
                    if (!data.org.cbmsEnabled) {
                        TextButton(onClick = onOpenCbmsSettings) { Text("Set up") }
                    }
                }
            }
        }
    }

    if (showPaymentDialog) {
        var payAmt by remember { mutableStateOf(dueAmount.toString()) }
        var tdsAmt by remember { mutableStateOf("0") }
        var method by remember { mutableStateOf("eSewa") }
        var ref by remember { mutableStateOf("") }
        var pDate by remember { mutableStateOf(BsCalendar.todayBsIso()) }

        AlertDialog(
            onDismissRequest = { showPaymentDialog = false },
            title = { Text("Receive Payment (${bill.billNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Amount due: ${Formatters.rs(dueAmount)}", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = payAmt,
                        onValueChange = { payAmt = it },
                        label = { Text("Amount received *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tdsAmt,
                        onValueChange = { tdsAmt = it },
                        label = { Text("TDS deducted by customer (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cash", "eSewa", "Khalti", "Bank transfer", "Cheque").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(
                        value = ref,
                        onValueChange = { ref = it },
                        label = { Text("Reference (Cheque / eSewa ID)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    BsDatePickerField("Payment Date (BS)", pDate, { pDate = it })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReceivePayment(
                        bill.id,
                        payAmt.toDoubleOrNull() ?: 0.0,
                        tdsAmt.toDoubleOrNull() ?: 0.0,
                        method,
                        ref,
                        pDate
                    )
                    showPaymentDialog = false
                }) { Text("Save Payment") }
            },
            dismissButton = { TextButton(onClick = { showPaymentDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCancelDialog) {
        ConfirmReasonDialog(
            title = "Cancel ${bill.billNumber}",
            subtitle = "The bill number stays used and the bill is kept on record as cancelled (IRD rule). Stock, sales, VAT and payments are reversed.",
            confirmLabel = "Cancel bill",
            onDismiss = { showCancelDialog = false },
            onConfirm = { reason ->
                onCancelBill(bill.id, reason)
                showCancelDialog = false
            }
        )
    }
}

@Composable
fun InvoicePrintPreviewDialog(
    org: OrganizationEntity,
    billWithLines: BillWithLines,
    reprintLabel: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bill = billWithLines.bill
    var thermalMode by remember(bill.billType) {
        mutableStateOf(bill.billType == BillType.ABBREVIATED_TAX_INVOICE)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            color = SnowCanvas
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !thermalMode, onClick = { thermalMode = false }, label = { Text("A4 Schedule 6") })
                        FilterChip(selected = thermalMode, onClick = { thermalMode = true }, label = { Text("80mm Thermal") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            ExportAndPrint.printBillPdf(context, org, billWithLines, reprintLabel)
                        }) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Print / PDF")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close preview")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (thermalMode) {
                        // 80mm Thermal Receipt Layout (matching Figure 9.3)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier.widthIn(max = 340.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(org.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                if (org.address.isNotBlank()) Text(org.address, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                                Text("${if (org.isVatRegistered) "VAT" else "PAN"} No: ${org.panVatNumber} · Ph: ${org.phone}", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                                if (reprintLabel.isNotBlank()) {
                                    Text(reprintLabel, color = NepalCrimson, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                }
                                Text(BillType.displayName(bill.billType).uppercase(), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                HorizontalDivider()
                                SummaryRow("Bill No:", bill.billNumber)
                                SummaryRow("Date:", "${bill.bsDate} BS (${bill.adDate})")
                                if (bill.buyerNameSnapshot.isNotBlank()) SummaryRow("Buyer:", bill.buyerNameSnapshot)
                                HorizontalDivider()
                                billWithLines.lines.forEach { l ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${l.description} ×${l.qty.toInt()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Text(Formatters.number(l.lineTotal), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                HorizontalDivider()
                                SummaryRow("Subtotal", Formatters.number(bill.subtotal))
                                SummaryRow("Taxable amount", Formatters.number(bill.taxableAmount))
                                if (bill.vatAmount > 0 || org.isVatRegistered) SummaryRow("VAT 13%", Formatters.number(bill.vatAmount))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("TOTAL (NPR)", fontWeight = FontWeight.Bold)
                                    Text(Formatters.number(bill.grandTotal), fontWeight = FontWeight.Bold)
                                }
                                Text(Formatters.amountInWords(bill.grandTotal), style = MaterialTheme.typography.bodySmall)
                                Text("Paid by: ${bill.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(6.dp))
                                QrCodeView(payload = "${org.panVatNumber}|${bill.billNumber}|${bill.bsDate}|${bill.grandTotal}", size = 96.dp)
                                Text("Cashier: ${bill.issuedBy}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                Text(org.footerNote, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        // A4 Schedule 6 Preview (matching Fig 9.1 / 9.2)
                        val mainColor = runCatching { Color(android.graphics.Color.parseColor(org.mainColorHex)) }.getOrDefault(NavySidebar)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.widthIn(max = 600.dp)
                        ) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(org.name, color = mainColor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        if (org.address.isNotBlank()) Text(org.address, style = MaterialTheme.typography.bodySmall)
                                        Text("${if (org.isVatRegistered) "VAT" else "PAN"} No: ${org.panVatNumber}", style = MaterialTheme.typography.bodySmall)
                                        if (org.phone.isNotBlank()) Text("Phone: ${org.phone}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(BillType.displayName(bill.billType).uppercase(), color = mainColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("No. ${bill.billNumber}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (reprintLabel.isNotBlank()) {
                                    Text(
                                        text = reprintLabel,
                                        color = NepalCrimson,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Surface(color = SoftSurfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text("BILL TO", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                            Text(bill.buyerNameSnapshot, fontWeight = FontWeight.Bold)
                                            if (bill.buyerPanSnapshot.isNotBlank()) Text("PAN/VAT No: ${bill.buyerPanSnapshot}", style = MaterialTheme.typography.bodySmall)
                                            if (bill.buyerAddressSnapshot.isNotBlank()) Text(bill.buyerAddressSnapshot, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("INVOICE DETAILS", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                            Text("Date (BS): ${bill.bsDate}", style = MaterialTheme.typography.bodySmall)
                                            Text("Date (AD): ${bill.adDate}", style = MaterialTheme.typography.bodySmall)
                                            Text("Fiscal year: ${bill.fiscalYear}", style = MaterialTheme.typography.bodySmall)
                                            Text("Payment: ${bill.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                Surface(color = mainColor, shape = RoundedCornerShape(4.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        Text("#", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(22.dp))
                                        Text("Description", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.6f))
                                        Text("Qty", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.6f))
                                        Text("Rate", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.8f))
                                        Text("Amount", color = Color.White, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                                    }
                                }
                                billWithLines.lines.forEachIndexed { idx, l ->
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${idx + 1}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(22.dp))
                                        Text(l.description, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.6f))
                                        Text("${l.qty.toInt()} ${l.unit}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f))
                                        Text(Formatters.number(l.rate), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.8f))
                                        Text(Formatters.number(l.lineTotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                                    }
                                    HorizontalDivider()
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        QrCodeView(payload = "${org.panVatNumber}|${bill.billNumber}|${bill.bsDate}|${bill.grandTotal}", size = 84.dp)
                                        Spacer(Modifier.height(6.dp))
                                        Text("In words: ${Formatters.amountInWords(bill.grandTotal)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Column(Modifier.width(190.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        SummaryRow("Subtotal", Formatters.number(bill.subtotal))
                                        SummaryRow("Discount", Formatters.number(bill.discountTotal))
                                        SummaryRow("Taxable", Formatters.number(bill.taxableAmount))
                                        if (bill.vatAmount > 0 || org.isVatRegistered) SummaryRow("VAT (13%)", Formatters.number(bill.vatAmount))
                                        Surface(color = mainColor, shape = RoundedCornerShape(4.dp)) {
                                            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Total (NPR)", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                                Text(Formatters.number(bill.grandTotal), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                                Text("Issued by: ${bill.issuedBy} · This is a computer-generated bill. ${org.footerNote}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
