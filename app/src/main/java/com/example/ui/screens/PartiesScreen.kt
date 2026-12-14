package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BsCalendar
import com.example.core.ExportAndPrint
import com.example.core.Formatters
import com.example.core.Formatters.round2
import com.example.data.*
import com.example.ui.OrgUiData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import kotlin.math.abs

@Composable
fun PartiesScreen(
    data: OrgUiData,
    onSaveParty: (PartyEntity) -> Unit,
    onOpenStatement: (Long) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") }
    var editingParty by remember { mutableStateOf<PartyEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    val filtered = remember(data.parties, search, filterType) {
        val q = search.trim().lowercase()
        data.parties.filter { p ->
            val matchQ = q.isEmpty() || p.name.lowercase().contains(q) || p.pan.lowercase().contains(q) || p.phone.lowercase().contains(q)
            val matchType = filterType == "ALL" || p.type == filterType || p.type == PartyType.BOTH
            matchQ && matchType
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
                Text("Parties", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Customers you sell to and suppliers you buy from", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
            Button(
                onClick = { editingParty = null; showDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_party_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add party")
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search name, PAN or phone...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All parties", PartyType.CUSTOMER to "Customers", PartyType.SUPPLIER to "Suppliers").forEach { (k, label) ->
                FilterChip(selected = filterType == k, onClick = { filterType = k }, label = { Text(label) })
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.People,
                title = "No parties yet",
                subtitle = "Add your customers and suppliers with their 9-digit PAN for IRD sales and purchase books.",
                actionLabel = "Add Party",
                onAction = { editingParty = null; showDialog = true }
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { party ->
                    val balance = data.partyBalance(party.id, party.openingBalance)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenStatement(party.id) }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(party.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${party.type.lowercase().replaceFirstChar { it.uppercase() }}" +
                                        (if (party.pan.isNotBlank()) " · PAN ${party.pan}" else "") +
                                        (if (party.phone.isNotBlank()) " · ${party.phone}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                if (party.address.isNotBlank()) {
                                    Text(party.address, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (abs(balance) < 0.01) {
                                    Text("—", color = SlateMuted)
                                } else {
                                    Text(Formatters.number(abs(balance)), fontWeight = FontWeight.Bold)
                                    StatusBadge(
                                        text = if (balance > 0) "owes you" else "you owe",
                                        containerColor = if (balance > 0) EmeraldPaidLight else NepalCrimsonLight,
                                        contentColor = if (balance > 0) EmeraldPaid else NepalCrimson
                                    )
                                }
                                TextButton(
                                    onClick = { editingParty = party; showDialog = true },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) { Text("Edit") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        PartyEditorDialog(
            orgId = data.org.id,
            existing = editingParty,
            onDismiss = { showDialog = false },
            onSave = { p ->
                onSaveParty(p)
                showDialog = false
            }
        )
    }
}

@Composable
private fun PartyEditorDialog(
    orgId: Long,
    existing: PartyEntity?,
    onDismiss: () -> Unit,
    onSave: (PartyEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: PartyType.CUSTOMER) }
    var pan by remember { mutableStateOf(existing?.pan ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var openingBalStr by remember { mutableStateOf(existing?.openingBalance?.toString() ?: "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Party" else "Edit Party") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PartyType.CUSTOMER to "Customer", PartyType.SUPPLIER to "Supplier", PartyType.BOTH to "Both").forEach { (k, label) ->
                        FilterChip(selected = type == k, onClick = { type = k }, label = { Text(label) })
                    }
                }
                OutlinedTextField(
                    value = pan,
                    onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) pan = it },
                    label = { Text("PAN (9 digits, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = openingBalStr,
                    onValueChange = { openingBalStr = it },
                    label = { Text("Opening Balance (+ owes you / - you owe)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        PartyEntity(
                            id = existing?.id ?: 0L,
                            orgId = orgId,
                            name = name.trim(),
                            type = type,
                            pan = pan.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            address = address.trim(),
                            openingBalance = openingBalStr.toDoubleOrNull() ?: 0.0
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PartyStatementScreen(
    data: OrgUiData,
    partyId: Long,
    onBack: () -> Unit,
    onNewBillForParty: () -> Unit,
    onSaveParty: (PartyEntity) -> Unit,
    onArchiveParty: (PartyEntity) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val party = remember(partyId, data.allParties) { data.allParties.firstOrNull { it.id == partyId } } ?: return
    var showEditDialog by remember { mutableStateOf(false) }

    data class LedgerRow(val bsDate: String, val particulars: String, val debit: Double, val credit: Double, val runningBalance: Double)

    val rows = remember(party, data.bills, data.purchases, data.payments) {
        val raw = mutableListOf<Triple<String, String, Pair<Double, Double>>>()
        data.bills.filter { it.bill.partyId == party.id && it.bill.status == BillStatus.ISSUED }.forEach { bwl ->
            val b = bwl.bill
            if (b.billType == BillType.CREDIT_NOTE) {
                raw.add(Triple(b.bsDate, "Credit Note ${b.billNumber}", 0.0 to b.grandTotal))
            } else {
                raw.add(Triple(b.bsDate, "${BillType.displayName(b.billType)} ${b.billNumber}", b.grandTotal to 0.0))
            }
        }
        data.purchases.filter { it.purchase.supplierId == party.id && it.purchase.status == "SAVED" }.forEach { pwl ->
            val p = pwl.purchase
            raw.add(Triple(p.bsDate, "Purchase Bill ${p.supplierBillNo}", 0.0 to (p.grandTotal - p.tdsAmount)))
        }
        data.payments.filter { it.partyId == party.id && !it.isCancelled }.forEach { pay ->
            if (pay.direction == "IN_FROM_CUSTOMER") {
                raw.add(Triple(pay.bsDate, "Payment received (${pay.method}) ${pay.reference}", 0.0 to (pay.amount + pay.tdsDeducted)))
            } else {
                raw.add(Triple(pay.bsDate, "Payment made (${pay.method}) ${pay.reference}", pay.amount to 0.0))
            }
        }
        raw.sortBy { it.first }
        var running = party.openingBalance
        raw.map { (date, part, dc) ->
            running = round2(running + dc.first - dc.second)
            LedgerRow(date, part, dc.first, dc.second, running)
        }
    }

    val currentBal = rows.lastOrNull()?.runningBalance ?: party.openingBalance

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = PureSurface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Column {
                        Text(party.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "PAN ${party.pan.ifBlank { "—" }} · ${party.phone} · ${party.address}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onNewBillForParty) { Text("+ Bill") }
                    OutlinedButton(onClick = { showEditDialog = true }) { Text("Edit") }
                    OutlinedButton(
                        onClick = { onArchiveParty(party) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NepalCrimson)
                    ) { Text("Remove") }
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
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Balance", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Text(
                        text = Formatters.rs(abs(currentBal)),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (currentBal >= 0) RoyalBlue else NepalCrimson
                    )
                    Text(
                        text = when {
                            abs(currentBal) < 0.01 -> "Settled"
                            currentBal > 0 -> "${party.name} owes you"
                            else -> "You owe ${party.name}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PureSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Statement — ${party.name}", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = {
                                ExportAndPrint.printReportPdf(
                                    context,
                                    "Statement - ${party.name}",
                                    "${data.org.name} · PAN ${party.pan}",
                                    listOf("Date (BS)", "Particulars", "Debit", "Credit", "Balance"),
                                    rows.map { listOf(it.bsDate, it.particulars, Formatters.number(it.debit), Formatters.number(it.credit), Formatters.number(it.runningBalance)) }
                                )
                            }) { Text("Print") }
                            OutlinedButton(onClick = {
                                ExportAndPrint.exportCsvAndShare(
                                    context,
                                    "Statement_${party.name}",
                                    listOf("Date (BS)", "Particulars", "Debit", "Credit", "Balance"),
                                    rows.map { listOf(it.bsDate, it.particulars, Formatters.number(it.debit), Formatters.number(it.credit), Formatters.number(it.runningBalance)) }
                                )
                            }) { Text("Excel") }
                        }
                    }

                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Opening balance", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        Text(Formatters.number(party.openingBalance), style = MaterialTheme.typography.bodySmall)
                    }
                    rows.forEach { r ->
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1.4f)) {
                                Text(r.bsDate, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                Text(r.particulars, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                                if (r.debit > 0) Text("Dr ${Formatters.number(r.debit)}", style = MaterialTheme.typography.bodySmall)
                                if (r.credit > 0) Text("Cr ${Formatters.number(r.credit)}", style = MaterialTheme.typography.bodySmall, color = EmeraldPaid)
                                Text("Bal ${Formatters.number(r.runningBalance)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        PartyEditorDialog(
            orgId = data.org.id,
            existing = party,
            onDismiss = { showEditDialog = false },
            onSave = { p ->
                onSaveParty(p)
                showEditDialog = false
            }
        )
    }
}
