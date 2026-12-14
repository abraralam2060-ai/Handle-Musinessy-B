package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BsCalendar
import com.example.core.Formatters
import com.example.core.Formatters.round2
import com.example.data.*
import com.example.ui.HeldPosCart
import com.example.ui.OrgUiData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import kotlin.math.max

@Composable
fun PosScreen(
    data: OrgUiData,
    heldCarts: List<HeldPosCart>,
    onHoldCart: (HeldPosCart) -> Unit,
    onPopHeldCart: (Long) -> HeldPosCart?,
    onCharge: (
        billType: String,
        party: PartyEntity?,
        buyerName: String,
        buyerPan: String,
        buyerAddress: String,
        paymentMethod: String,
        lines: List<LineDraft>,
        onSuccess: () -> Unit
    ) -> Unit,
    onQuickAddItem: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var cartLines by remember { mutableStateOf<List<LineDraft>>(emptyList()) }
    var selectedParty by remember { mutableStateOf<PartyEntity?>(null) }
    var buyerName by remember { mutableStateOf("") }
    var buyerPan by remember { mutableStateOf("") }
    var buyerAddress by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("Cash") }
    var cashTendered by remember { mutableStateOf("") }
    var showBuyerDialog by remember { mutableStateOf(false) }
    var showHeldDialog by remember { mutableStateOf(false) }
    var mobileTab by remember { mutableIntStateOf(0) } // 0 = Items, 1 = Cart

    val filteredItems = remember(data.items, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) data.items
        else data.items.filter {
            it.name.lowercase().contains(q) ||
                it.skuBarcode.lowercase().contains(q) ||
                it.hsCode.lowercase().contains(q)
        }
    }

    val taxable = round2(cartLines.sumOf { it.taxableAmount })
    val vat = round2(cartLines.sumOf { it.vatAmount })
    val grandTotal = round2(cartLines.sumOf { it.lineTotal })
    val effectiveBillType = when {
        !data.org.isVatRegistered -> BillType.PAN_INVOICE
        grandTotal > 10_000.0 -> BillType.TAX_INVOICE
        else -> BillType.ABBREVIATED_TAX_INVOICE
    }

    fun addItemToCart(item: ItemEntity) {
        val vatPct = if (data.org.isVatRegistered && item.isVatApplicable) 13.0 else 0.0
        val existingIdx = cartLines.indexOfFirst { it.itemId == item.id }
        cartLines = if (existingIdx >= 0) {
            cartLines.mapIndexed { idx, l -> if (idx == existingIdx) l.copy(qty = l.qty + 1.0) else l }
        } else {
            cartLines + LineDraft(
                itemId = item.id,
                description = item.name,
                hsCode = item.hsCode,
                qty = 1.0,
                unit = item.unit,
                rate = item.salePrice,
                vatPercent = vatPct,
                isService = item.isService,
                purchasePrice = item.purchasePrice
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left: Item Tiles
                Column(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                        .padding(16.dp)
                ) {
                    PosSearchBar(
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        heldCount = heldCarts.size,
                        onOpenHeld = { showHeldDialog = true }
                    )
                    Spacer(Modifier.height(12.dp))
                    PosItemsGrid(
                        items = filteredItems,
                        isVatOrg = data.org.isVatRegistered,
                        onAddItem = ::addItemToCart,
                        onQuickAddItem = onQuickAddItem,
                        modifier = Modifier.weight(1f)
                    )
                }

                VerticalDivider()

                // Right: Current Sale Cart
                PosCartPanel(
                    org = data.org,
                    cartLines = cartLines,
                    effectiveBillType = effectiveBillType,
                    buyerLabel = buyerName.ifBlank { selectedParty?.name ?: "" },
                    buyerPan = buyerPan.ifBlank { selectedParty?.pan ?: "" },
                    taxable = taxable,
                    vat = vat,
                    grandTotal = grandTotal,
                    paymentMethod = paymentMethod,
                    cashTendered = cashTendered,
                    onUpdateQty = { idx, newQty ->
                        cartLines = if (newQty <= 0.0) cartLines.filterIndexed { i, _ -> i != idx }
                        else cartLines.mapIndexed { i, l -> if (i == idx) l.copy(qty = newQty) else l }
                    },
                    onSelectPayment = { paymentMethod = it },
                    onCashTenderedChange = { cashTendered = it },
                    onOpenBuyer = { showBuyerDialog = true },
                    onHold = {
                        onHoldCart(
                            HeldPosCart(
                                id = System.currentTimeMillis(),
                                label = buyerName.ifBlank { selectedParty?.name ?: "Counter #${heldCarts.size + 1}" },
                                lines = cartLines,
                                buyerName = buyerName,
                                buyerPan = buyerPan,
                                buyerAddress = buyerAddress,
                                partyId = selectedParty?.id
                            )
                        )
                        cartLines = emptyList()
                        selectedParty = null
                        buyerName = ""
                        buyerPan = ""
                        buyerAddress = ""
                        cashTendered = ""
                    },
                    onCharge = {
                        if (effectiveBillType == BillType.TAX_INVOICE && buyerName.isBlank() && selectedParty == null) {
                            showBuyerDialog = true
                        } else {
                            onCharge(
                                effectiveBillType,
                                selectedParty,
                                buyerName,
                                buyerPan,
                                buyerAddress,
                                paymentMethod,
                                cartLines
                            ) {
                                cartLines = emptyList()
                                selectedParty = null
                                buyerName = ""
                                buyerPan = ""
                                buyerAddress = ""
                                cashTendered = ""
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            // Compact Phone Layout: Tab toggle between Items and Cart + sticky bottom bar
            Column(modifier = Modifier.fillMaxSize()) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    SegmentedButton(
                        selected = mobileTab == 0,
                        onClick = { mobileTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Items (${filteredItems.size})") }
                    SegmentedButton(
                        selected = mobileTab == 1,
                        onClick = { mobileTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Current Sale (${cartLines.sumOf { it.qty }.toInt()})") }
                }

                if (mobileTab == 0) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp)
                    ) {
                        PosSearchBar(
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            heldCount = heldCarts.size,
                            onOpenHeld = { showHeldDialog = true }
                        )
                        Spacer(Modifier.height(10.dp))
                        PosItemsGrid(
                            items = filteredItems,
                            isVatOrg = data.org.isVatRegistered,
                            onAddItem = ::addItemToCart,
                            onQuickAddItem = onQuickAddItem,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (cartLines.isNotEmpty()) {
                        Surface(
                            color = NavySidebar,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { mobileTab = 1 }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${cartLines.size} item(s) · ${BillType.displayName(effectiveBillType)}", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
                                    Text(Formatters.rs(grandTotal), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { mobileTab = 1 },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                                ) {
                                    Text("View Cart & Charge")
                                }
                            }
                        }
                    }
                } else {
                    PosCartPanel(
                        org = data.org,
                        cartLines = cartLines,
                        effectiveBillType = effectiveBillType,
                        buyerLabel = buyerName.ifBlank { selectedParty?.name ?: "" },
                        buyerPan = buyerPan.ifBlank { selectedParty?.pan ?: "" },
                        taxable = taxable,
                        vat = vat,
                        grandTotal = grandTotal,
                        paymentMethod = paymentMethod,
                        cashTendered = cashTendered,
                        onUpdateQty = { idx, newQty ->
                            cartLines = if (newQty <= 0.0) cartLines.filterIndexed { i, _ -> i != idx }
                            else cartLines.mapIndexed { i, l -> if (i == idx) l.copy(qty = newQty) else l }
                        },
                        onSelectPayment = { paymentMethod = it },
                        onCashTenderedChange = { cashTendered = it },
                        onOpenBuyer = { showBuyerDialog = true },
                        onHold = {
                            onHoldCart(
                                HeldPosCart(
                                    id = System.currentTimeMillis(),
                                    label = buyerName.ifBlank { selectedParty?.name ?: "Counter #${heldCarts.size + 1}" },
                                    lines = cartLines,
                                    buyerName = buyerName,
                                    buyerPan = buyerPan,
                                    buyerAddress = buyerAddress,
                                    partyId = selectedParty?.id
                                )
                            )
                            cartLines = emptyList()
                            selectedParty = null
                            buyerName = ""
                            buyerPan = ""
                            buyerAddress = ""
                            cashTendered = ""
                            mobileTab = 0
                        },
                        onCharge = {
                            if (effectiveBillType == BillType.TAX_INVOICE && buyerName.isBlank() && selectedParty == null) {
                                showBuyerDialog = true
                            } else {
                                onCharge(
                                    effectiveBillType,
                                    selectedParty,
                                    buyerName,
                                    buyerPan,
                                    buyerAddress,
                                    paymentMethod,
                                    cartLines
                                ) {
                                    cartLines = emptyList()
                                    selectedParty = null
                                    buyerName = ""
                                    buyerPan = ""
                                    buyerAddress = ""
                                    cashTendered = ""
                                    mobileTab = 0
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showBuyerDialog) {
        PosBuyerDialog(
            parties = data.parties.filter { it.type != PartyType.SUPPLIER },
            initialParty = selectedParty,
            initialName = buyerName,
            initialPan = buyerPan,
            initialAddress = buyerAddress,
            requireBuyer = effectiveBillType == BillType.TAX_INVOICE,
            onDismiss = { showBuyerDialog = false },
            onConfirm = { p, n, pan, addr ->
                selectedParty = p
                buyerName = n
                buyerPan = pan
                buyerAddress = addr
                showBuyerDialog = false
            }
        )
    }

    if (showHeldDialog) {
        AlertDialog(
            onDismissRequest = { showHeldDialog = false },
            title = { Text("Held / Parked Sales") },
            text = {
                if (heldCarts.isEmpty()) {
                    Text("No held sales right now.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        heldCarts.forEach { hc ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val popped = onPopHeldCart(hc.id)
                                        if (popped != null) {
                                            cartLines = popped.lines
                                            buyerName = popped.buyerName
                                            buyerPan = popped.buyerPan
                                            buyerAddress = popped.buyerAddress
                                            selectedParty = data.parties.firstOrNull { it.id == popped.partyId }
                                        }
                                        showHeldDialog = false
                                    }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(hc.label, fontWeight = FontWeight.SemiBold)
                                        Text("${hc.lines.size} item(s)", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    Text(Formatters.rs(hc.lines.sumOf { it.lineTotal }), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHeldDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun PosSearchBar(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    heldCount: Int,
    onOpenHeld: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search item, SKU or barcode...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("pos_search_input")
        )
        OutlinedButton(
            onClick = onOpenHeld,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.height(52.dp)
        ) {
            Icon(Icons.Filled.PauseCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Held ($heldCount)")
        }
    }
}

@Composable
private fun PosItemsGrid(
    items: List<ItemEntity>,
    isVatOrg: Boolean,
    onAddItem: (ItemEntity) -> Unit,
    onQuickAddItem: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        EmptyStateView(
            icon = Icons.Filled.Inventory2,
            title = "No items in inventory",
            subtitle = "Add products or services to Inventory to sell quickly from the POS counter.",
            actionLabel = "Go to Inventory",
            onAction = onQuickAddItem,
            modifier = modifier
        )
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier
        ) {
            items(items, key = { it.id }) { item ->
                val priceWithVat = if (isVatOrg && item.isVatApplicable) round2(item.salePrice * 1.13) else item.salePrice
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAddItem(item) }
                        .testTag("pos_item_tile_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Formatters.rs(priceWithVat),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RoyalBlue
                        )
                        Text(
                            text = if (item.isService) "Service · ${item.skuBarcode.ifBlank { item.unit }}" else "${Formatters.number(item.stockQty).removeSuffix(".00")} ${item.unit} left · ${item.skuBarcode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!item.isService && item.stockQty <= item.lowStockThreshold) NepalCrimson else SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosCartPanel(
    org: OrganizationEntity,
    cartLines: List<LineDraft>,
    effectiveBillType: String,
    buyerLabel: String,
    buyerPan: String,
    taxable: Double,
    vat: Double,
    grandTotal: Double,
    paymentMethod: String,
    cashTendered: String,
    onUpdateQty: (Int, Double) -> Unit,
    onSelectPayment: (String) -> Unit,
    onCashTenderedChange: (String) -> Unit,
    onOpenBuyer: () -> Unit,
    onHold: () -> Unit,
    onCharge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tenderedVal = cashTendered.toDoubleOrNull() ?: 0.0
    val change = if (paymentMethod == "Cash" && tenderedVal >= grandTotal && grandTotal > 0.0) {
        round2(tenderedVal - grandTotal)
    } else null

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Current sale", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = BillType.displayName(effectiveBillType),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (effectiveBillType == BillType.TAX_INVOICE) NepalCrimson else RoyalBlue
                )
            }
            OutlinedButton(
                onClick = onOpenBuyer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (buyerLabel.isBlank()) "Add buyer" else buyerLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (buyerPan.isNotBlank()) {
            Text("Buyer PAN: $buyerPan", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()

        if (cartLines.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Tap an item tile to start a sale.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                itemsIndexed(cartLines) { idx, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(line.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${Formatters.rs(line.rate)} × ${line.qty} (${line.vatPercent.toInt()}% VAT)", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onUpdateQty(idx, line.qty - 1.0) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Decrease quantity")
                            }
                            Text("${line.qty.toInt()}", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onUpdateQty(idx, line.qty + 1.0) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = "Increase quantity")
                            }
                        }
                        Text(
                            Formatters.number(line.lineTotal),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.widthIn(min = 64.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Taxable / Net", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            Text(Formatters.number(round2(cartLines.sumOf { it.netAmount })), style = MaterialTheme.typography.bodySmall)
        }
        if (org.isVatRegistered) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("VAT 13%", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                Text(Formatters.number(vat), style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(Formatters.rs(grandTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = RoyalBlue)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PaymentMethods.POS.forEach { method ->
                val sel = method == paymentMethod
                FilterChip(
                    selected = sel,
                    onClick = { onSelectPayment(method) },
                    label = { Text(method, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (paymentMethod == "Cash") {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = cashTendered,
                    onValueChange = onCashTenderedChange,
                    label = { Text("Cash received") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text("Change", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    Text(
                        text = if (change != null) Formatters.rs(change) else "—",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPaid
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onHold,
                enabled = cartLines.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Hold")
            }
            Button(
                onClick = onCharge,
                enabled = cartLines.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("pos_charge_button")
            ) {
                Text("Charge ${Formatters.rs(grandTotal)}", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PosBuyerDialog(
    parties: List<PartyEntity>,
    initialParty: PartyEntity?,
    initialName: String,
    initialPan: String,
    initialAddress: String,
    requireBuyer: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (PartyEntity?, String, String, String) -> Unit
) {
    var selectedParty by remember { mutableStateOf(initialParty) }
    var name by remember { mutableStateOf(initialName.ifBlank { initialParty?.name ?: "" }) }
    var pan by remember { mutableStateOf(initialPan.ifBlank { initialParty?.pan ?: "" }) }
    var address by remember { mutableStateOf(initialAddress.ifBlank { initialParty?.address ?: "" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (requireBuyer) "Buyer Details Required (> Rs 10,000)" else "Add Buyer (Optional)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (parties.isNotEmpty()) {
                    Text("Pick saved customer:", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        parties.take(3).forEach { p ->
                            AssistChip(
                                onClick = {
                                    selectedParty = p
                                    name = p.name
                                    pan = p.pan
                                    address = p.address
                                },
                                label = { Text(p.name, maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; selectedParty = null },
                    label = { Text("Buyer Name${if (requireBuyer) " *" else ""}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pan,
                    onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) pan = it },
                    label = { Text("Buyer PAN (9 digits, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedParty, name.trim(), pan.trim(), address.trim()) },
                enabled = !requireBuyer || name.isNotBlank()
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
