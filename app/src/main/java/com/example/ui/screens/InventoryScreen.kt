package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BsCalendar
import com.example.core.Formatters
import com.example.core.Formatters.round2
import com.example.data.ItemEntity
import com.example.ui.OrgUiData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun InventoryScreen(
    data: OrgUiData,
    onSaveItem: (ItemEntity) -> Unit,
    onAdjustStock: (item: ItemEntity, delta: Double, reason: String) -> Unit,
    onOpenHistory: (Long) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, LOW_STOCK, SERVICES
    var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
    var showItemDialog by remember { mutableStateOf(false) }
    var adjustingItem by remember { mutableStateOf<ItemEntity?>(null) }

    val totalStockValue = remember(data.items) {
        round2(data.items.filter { !it.isService }.sumOf { it.stockQty * it.purchasePrice })
    }

    val filtered = remember(data.items, search, filterMode) {
        val q = search.trim().lowercase()
        data.items.filter { item ->
            val matchQ = q.isEmpty() || item.name.lowercase().contains(q) || item.skuBarcode.lowercase().contains(q) || item.hsCode.lowercase().contains(q)
            val matchMode = when (filterMode) {
                "LOW_STOCK" -> !item.isService && item.stockQty <= item.lowStockThreshold
                "SERVICES" -> item.isService
                else -> true
            }
            matchQ && matchMode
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
                Text("Inventory", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${data.items.size} item(s) · stock value ${Formatters.rs(totalStockValue)} (at purchase price)",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
            }
            Button(
                onClick = { editingItem = null; showItemDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_item_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add item")
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search name, SKU/barcode or HS code...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All items", "LOW_STOCK" to "Low stock", "SERVICES" to "Services").forEach { (k, label) ->
                FilterChip(selected = filterMode == k, onClick = { filterMode = k }, label = { Text(label) })
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.Inventory2,
                title = "No items in inventory",
                subtitle = "Add goods or services with SKU, HS code, VAT rate, and opening stock.",
                actionLabel = "Add Item",
                onAction = { editingItem = null; showItemDialog = true }
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { item ->
                    val stockVal = round2(item.stockQty * item.purchasePrice)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${item.skuBarcode.ifBlank { "No SKU" }} · ${item.unit}" +
                                            (if (item.hsCode.isNotBlank()) " · HS ${item.hsCode}" else "") +
                                            (if (!item.isVatApplicable) " · VAT Exempt" else ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }
                                if (item.isService) {
                                    StatusBadge("Service", RoyalBlueLight, RoyalBlue)
                                } else {
                                    val isLow = item.stockQty <= item.lowStockThreshold
                                    StatusBadge(
                                        text = "${Formatters.number(item.stockQty).removeSuffix(".00")} ${item.unit}",
                                        containerColor = if (isLow) NepalCrimsonLight else EmeraldPaidLight,
                                        contentColor = if (isLow) NepalCrimson else EmeraldPaid
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Sale: ${Formatters.number(item.salePrice)} · Cost: ${Formatters.number(item.purchasePrice)}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                if (!item.isService) Text("Value: ${Formatters.number(stockVal)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                if (!item.isService) {
                                    TextButton(onClick = { onOpenHistory(item.id) }) { Text("History") }
                                    TextButton(onClick = { adjustingItem = item }) { Text("Adjust") }
                                }
                                TextButton(onClick = { editingItem = item; showItemDialog = true }) { Text("Edit") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showItemDialog) {
        ItemEditorDialog(
            orgId = data.org.id,
            existing = editingItem,
            onDismiss = { showItemDialog = false },
            onSave = { item ->
                onSaveItem(item)
                showItemDialog = false
            }
        )
    }

    adjustingItem?.let { item ->
        var deltaStr by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adjustingItem = null },
            title = { Text("Adjust Stock — ${item.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current stock: ${item.stockQty} ${item.unit}. Use negative for loss/damage, positive for surplus.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = deltaStr,
                        onValueChange = { deltaStr = it },
                        label = { Text("Quantity change (e.g. -2 or +5) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Written reason * (logged in audit trail)") },
                        placeholder = { Text("e.g. Damaged in warehouse / physical count difference") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdjustStock(item, deltaStr.toDoubleOrNull() ?: 0.0, reason)
                        adjustingItem = null
                    },
                    enabled = (deltaStr.toDoubleOrNull() ?: 0.0) != 0.0 && reason.isNotBlank()
                ) { Text("Save Adjustment") }
            },
            dismissButton = { TextButton(onClick = { adjustingItem = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ItemEditorDialog(
    orgId: Long,
    existing: ItemEntity?,
    onDismiss: () -> Unit,
    onSave: (ItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var sku by remember { mutableStateOf(existing?.skuBarcode ?: "") }
    var hsCode by remember { mutableStateOf(existing?.hsCode ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: "Pcs") }
    var salePriceStr by remember { mutableStateOf(existing?.salePrice?.toString() ?: "") }
    var purchasePriceStr by remember { mutableStateOf(existing?.purchasePrice?.toString() ?: "0") }
    var openingStockStr by remember { mutableStateOf(existing?.stockQty?.toString() ?: "0") }
    var lowThreshStr by remember { mutableStateOf(existing?.lowStockThreshold?.toString() ?: "5") }
    var isVat by remember { mutableStateOf(existing?.isVatApplicable ?: true) }
    var isService by remember { mutableStateOf(existing?.isService ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Item" else "Edit Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU / Barcode") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = hsCode, onValueChange = { hsCode = it }, label = { Text("HS Code") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (Pcs/Kg/Bag)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = salePriceStr,
                        onValueChange = { salePriceStr = it },
                        label = { Text("Sale Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePriceStr,
                        onValueChange = { purchasePriceStr = it },
                        label = { Text("Purchase Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isService) {
                        OutlinedTextField(
                            value = openingStockStr,
                            onValueChange = { if (existing == null) openingStockStr = it },
                            enabled = existing == null,
                            label = { Text(if (existing == null) "Opening Stock" else "Stock") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (!isService) {
                    OutlinedTextField(
                        value = lowThreshStr,
                        onValueChange = { lowThreshStr = it },
                        label = { Text("Low-stock alert threshold") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isService, onCheckedChange = { isService = it })
                    Text("Service (no stock tracking, e.g. Installation)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isVat, onCheckedChange = { isVat = it })
                    Text("13% VAT applicable")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ItemEntity(
                            id = existing?.id ?: 0L,
                            orgId = orgId,
                            name = name.trim(),
                            skuBarcode = sku.trim(),
                            hsCode = hsCode.trim(),
                            unit = unit.ifBlank { "Pcs" },
                            salePrice = salePriceStr.toDoubleOrNull() ?: 0.0,
                            purchasePrice = purchasePriceStr.toDoubleOrNull() ?: 0.0,
                            isVatApplicable = isVat,
                            stockQty = if (isService) 0.0 else (existing?.stockQty ?: (openingStockStr.toDoubleOrNull() ?: 0.0)),
                            lowStockThreshold = lowThreshStr.toDoubleOrNull() ?: 5.0,
                            isService = isService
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
fun StockHistoryScreen(
    data: OrgUiData,
    itemId: Long,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val item = remember(itemId, data.allItems) { data.allItems.firstOrNull { it.id == itemId } } ?: return
    val movements = remember(itemId, data.movements) { data.movements.filter { it.itemId == itemId } }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = PureSurface, shadowElevation = 2.dp) {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text("Stock History — ${item.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Current stock: ${item.stockQty} ${item.unit}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                }
            }
        }

        if (movements.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStateView(Icons.Filled.History, "No stock movements yet", "Sales, purchases, cancellations and adjustments appear here.")
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(movements, key = { it.id }) { m ->
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = PureSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.reason, fontWeight = FontWeight.SemiBold)
                                Text("${BsCalendar.formatBsPretty(m.bsDate)} · Ref ${m.referenceNo}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = (if (m.deltaQty > 0) "+" else "") + Formatters.number(m.deltaQty).removeSuffix(".00") + " ${item.unit}",
                                    color = if (m.deltaQty >= 0) EmeraldPaid else NepalCrimson,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Bal: ${Formatters.number(m.balanceAfter).removeSuffix(".00")}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
