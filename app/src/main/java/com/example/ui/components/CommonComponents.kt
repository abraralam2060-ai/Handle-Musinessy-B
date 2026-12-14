package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BsCalendar
import com.example.core.QrCodeGenerator
import com.example.data.OrganizationEntity
import com.example.ui.AppDestination
import com.example.ui.theme.*

@Composable
fun DhakaAccentStrip(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
    ) {
        val w = 14.dp.toPx()
        var x = 0f
        var toggle = false
        while (x < size.width) {
            val color = if (toggle) NepalCrimson else RoyalBlue
            drawRect(color = color, topLeft = Offset(x, 0f), size = Size(w * 0.7f, size.height))
            val tri = Path().apply {
                moveTo(x + w * 0.7f, 0f)
                lineTo(x + w, size.height / 2f)
                lineTo(x + w * 0.7f, size.height)
                close()
            }
            drawPath(tri, color = AmberDue)
            x += w
            toggle = !toggle
        }
    }
}

fun destinationIcon(dest: AppDestination, selected: Boolean): ImageVector {
    return when (dest) {
        AppDestination.POS_COUNTER -> if (selected) Icons.Filled.PointOfSale else Icons.Outlined.PointOfSale
        AppDestination.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
        AppDestination.SALES_BILLS -> if (selected) Icons.AutoMirrored.Filled.ReceiptLong else Icons.Outlined.ReceiptLong
        AppDestination.PURCHASES -> if (selected) Icons.Filled.ShoppingCart else Icons.Outlined.ShoppingCart
        AppDestination.PARTIES -> if (selected) Icons.Filled.People else Icons.Outlined.People
        AppDestination.INVENTORY -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
        AppDestination.EXPENSES -> if (selected) Icons.Filled.Wallet else Icons.Outlined.Wallet
        AppDestination.PAYROLL -> if (selected) Icons.Filled.Badge else Icons.Outlined.Badge
        AppDestination.TAXES -> if (selected) Icons.Filled.AccountBalance else Icons.Outlined.AccountBalance
        AppDestination.REPORTS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
        AppDestination.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
}

@Composable
fun SidebarDrawerContent(
    org: OrganizationEntity,
    currentDestination: AppDestination,
    pendingCbmsCount: Int,
    currentVersion: String = "1.0.4",
    hasUpdate: Boolean = false,
    onSelectDestination: (AppDestination) -> Unit,
    onSwitchOrganization: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 250.dp, max = 280.dp)
            .background(NavySidebar)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
    ) {
        DhakaAccentStrip()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RoyalBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Handle my Business",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "व्यवसाय र कर व्यवस्थापन",
                        color = Color(0xFF93C5FD),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                color = NavySidebarSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = org.name,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (org.isVatRegistered) AmberDue else RoyalBlue)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (org.isVatRegistered) "VAT" else "PAN",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = org.panVatNumber,
                            color = Color(0xFFCBD5E1),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = NavySidebarBorder, thickness = 1.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            AppDestination.entries.forEach { dest ->
                val selected = dest == currentDestination
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NavySidebarActive else Color.Transparent)
                        .clickable { onSelectDestination(dest) }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("nav_${dest.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = destinationIcon(dest, selected),
                        contentDescription = dest.title,
                        tint = if (selected) Color.White else Color(0xFF94A3B8),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = dest.title,
                        color = if (selected) Color.White else Color(0xFFCBD5E1),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(color = NavySidebarBorder, thickness = 1.dp)

        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (pendingCbmsCount > 0) Icons.Filled.CloudQueue else Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = if (pendingCbmsCount > 0) AmberDue else Color(0xFF34D399),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        !org.cbmsEnabled -> "IRD-compliant offline SQLite"
                        pendingCbmsCount > 0 -> "$pendingCbmsCount bill(s) waiting for IRD"
                        else -> "IRD CBMS synced"
                    },
                    color = Color(0xFFCBD5E1),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSwitchOrganization,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, NavySidebarBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("switch_org_button")
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Switch organization", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onCheckForUpdates() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("drawer_check_updates_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Update,
                        contentDescription = "Check for updates",
                        tint = if (hasUpdate) AmberDue else Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "v$currentVersion · Check for updates",
                        color = Color(0xFFCBD5E1),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (hasUpdate) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AmberDue)
                    )
                }
            }
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QrCodeView(
    payload: String,
    size: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val matrix = remember(payload) { QrCodeGenerator.encode(payload) }
    Canvas(
        modifier = modifier
            .size(size)
            .background(Color.White)
            .padding(4.dp)
    ) {
        val n = matrix.size
        val cellW = this.size.width / n
        val cellH = this.size.height / n
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c]) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(c * cellW, r * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(RoyalBlueLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun BsDatePickerField(
    label: String,
    bsIso: String,
    onBsIsoChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    val parsed = BsCalendar.parseBs(bsIso) ?: BsCalendar.todayBs()
    val adStr = BsCalendar.bsIsoToAdIso(parsed.iso())

    Column(modifier = modifier) {
        OutlinedTextField(
            value = bsIso,
            onValueChange = { onBsIsoChange(it) },
            label = { Text(label) },
            supportingText = { Text("${parsed.pretty()} · AD $adStr") },
            trailingIcon = {
                IconButton(onClick = { showDialog = true }) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick BS date")
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showDialog) {
        var y by remember { mutableIntStateOf(parsed.year) }
        var m by remember { mutableIntStateOf(parsed.month) }
        var d by remember { mutableIntStateOf(parsed.day) }
        val maxD = BsCalendar.daysInMonth(y, m)
        if (d > maxD) d = maxD

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Select Bikram Sambat Date") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${BsCalendar.BsDate(y, m, d).pretty()} (AD ${BsCalendar.bsIsoToAdIso(BsCalendar.BsDate(y, m, d).iso())})",
                        style = MaterialTheme.typography.titleSmall,
                        color = RoyalBlue
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Year (BS)")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (y > 2075) y-- }) {
                                Icon(Icons.Filled.Remove, contentDescription = "Previous year")
                            }
                            Text("$y", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (y < 2088) y++ }) {
                                Icon(Icons.Filled.Add, contentDescription = "Next year")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Month")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (m > 1) m-- else { if (y > 2075) { y--; m = 12 } } }) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month")
                            }
                            Text(BsCalendar.MONTH_NAMES_EN[m - 1], fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (m < 12) m++ else { if (y < 2088) { y++; m = 1 } } }) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next month")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Day (1–$maxD)")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (d > 1) d-- }) {
                                Icon(Icons.Filled.Remove, contentDescription = "Previous day")
                            }
                            Text("$d", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (d < maxD) d++ }) {
                                Icon(Icons.Filled.Add, contentDescription = "Next day")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onBsIsoChange(BsCalendar.BsDate(y, m, d).iso())
                    showDialog = false
                }) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ConfirmReasonDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason * (mandatory)") },
                    placeholder = { Text("Enter written reason...") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mandatory_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                enabled = reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) NepalCrimson else RoyalBlue
                ),
                modifier = Modifier.testTag("confirm_reason_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Go back") }
        }
    )
}
