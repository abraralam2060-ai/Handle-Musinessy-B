package com.example.ui.screens

import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.rotate
import com.example.core.Formatters
import com.example.data.*
import com.example.ui.AppUpdateState
import com.example.ui.OrgUiData
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    data: OrgUiData,
    backups: List<BackupFileInfo>,
    updateState: AppUpdateState,
    onUpdateOrg: (OrganizationEntity, String) -> Unit,
    onSyncCbmsNow: (OrganizationEntity) -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: (BackupFileInfo) -> Unit,
    onRestoreUri: (Uri) -> Unit,
    onCheckForUpdates: (Boolean) -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onSetChannel: (String) -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(0) }
    val tabs = listOf("Business", "Invoice design", "IRD CBMS", "Backup", "License", "Updates")

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        ScrollableTabRow(selectedTabIndex = tabIdx, edgePadding = 0.dp) {
            tabs.forEachIndexed { i, t ->
                Tab(selected = tabIdx == i, onClick = { tabIdx = i }, text = { Text(t) })
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            when (tabIdx) {
                0 -> BusinessSettingsTab(data.org, onUpdateOrg)
                1 -> InvoiceDesignTab(data.org, onUpdateOrg)
                2 -> CbmsSettingsTab(data, onUpdateOrg, onSyncCbmsNow)
                3 -> BackupSettingsTab(backups, onCreateBackup, onRestoreBackup, onRestoreUri)
                4 -> LicenseSettingsTab(data.org, onUpdateOrg)
                5 -> UpdatesSettingsTab(
                    updateState = updateState,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onInstallUpdate = onInstallUpdate,
                    onToggleAutoCheck = onToggleAutoCheck,
                    onToggleWifiOnly = onToggleWifiOnly,
                    onSetChannel = onSetChannel
                )
            }
        }
    }
}

@Composable
private fun BusinessSettingsTab(
    org: OrganizationEntity,
    onUpdateOrg: (OrganizationEntity, String) -> Unit
) {
    var name by remember(org.id) { mutableStateOf(org.name) }
    var nameNp by remember(org.id) { mutableStateOf(org.nameNepali) }
    var pan by remember(org.id) { mutableStateOf(org.panVatNumber) }
    var phone by remember(org.id) { mutableStateOf(org.phone) }
    var email by remember(org.id) { mutableStateOf(org.email) }
    var address by remember(org.id) { mutableStateOf(org.address) }
    var taxRateStr by remember(org.id) { mutableStateOf(org.incomeTaxRate.toString()) }
    var isVat by remember(org.id) { mutableStateOf(org.isVatRegistered) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("These details are printed on every new bill. Already-issued bills keep their historical snapshot.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = nameNp, onValueChange = { nameNp = it }, label = { Text("Business name in Nepali") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pan,
                    onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) pan = it },
                    label = { Text("PAN / VAT number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = taxRateStr,
                onValueChange = { taxRateStr = it },
                label = { Text("Income tax rate (%)") },
                supportingText = { Text("Used to estimate advance income tax (companies usually 25%).") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isVat, onCheckedChange = { isVat = it })
                Column {
                    Text("Registered for VAT", fontWeight = FontWeight.Medium)
                    Text("Off = PAN-only business: bills are issued without VAT", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                }
            }
            Button(
                onClick = {
                    if (name.isNotBlank() && Formatters.isValidPan(pan)) {
                        onUpdateOrg(
                            org.copy(
                                name = name.trim(),
                                nameNepali = nameNp.trim(),
                                panVatNumber = pan.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                address = address.trim(),
                                incomeTaxRate = taxRateStr.toDoubleOrNull() ?: 25.0,
                                isVatRegistered = isVat
                            ),
                            "Updated business details"
                        )
                    }
                },
                enabled = name.isNotBlank() && Formatters.isValidPan(pan),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Save changes") }
        }
    }
}

@Composable
private fun InvoiceDesignTab(
    org: OrganizationEntity,
    onUpdateOrg: (OrganizationEntity, String) -> Unit
) {
    val templates = listOf("Classic Grid", "Classic Striped", "Classic Ruled", "Classic Clean", "Mirror Grid", "Banner", "Crest", "Headline")
    val mainColors = listOf("#1E3A5F", "#0F1D3D", "#154596", "#059669", "#7C2D12", "#881337", "#334155")

    var selectedTemplate by remember(org.id) { mutableStateOf(org.invoiceTemplate) }
    var selectedMainColor by remember(org.id) { mutableStateOf(org.mainColorHex) }
    var footerNote by remember(org.id) { mutableStateOf(org.footerNote) }

    val previewColor = runCatching { Color(android.graphics.Color.parseColor(selectedMainColor)) }.getOrDefault(NavySidebar)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Layout Template", fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    templates.forEach { t ->
                        FilterChip(selected = selectedTemplate == t, onClick = { selectedTemplate = t }, label = { Text(t) })
                    }
                }
                Text("Main Colour", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    mainColors.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selectedMainColor == hex) 3.dp else 1.dp,
                                    color = if (selectedMainColor == hex) InkDark else SlateBorder,
                                    shape = CircleShape
                                )
                                .clickable { selectedMainColor = hex }
                        )
                    }
                }
                OutlinedTextField(
                    value = footerNote,
                    onValueChange = { footerNote = it },
                    label = { Text("Invoice footer message") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        onUpdateOrg(
                            org.copy(invoiceTemplate = selectedTemplate, mainColorHex = selectedMainColor, footerNote = footerNote),
                            "Saved invoice design ($selectedTemplate)"
                        )
                    }) { Text("Save design") }
                    OutlinedButton(onClick = {
                        selectedTemplate = "Classic Grid"
                        selectedMainColor = "#1E3A5F"
                        footerNote = "Thank you for your business."
                    }) { Text("Reset") }
                }
            }
        }

        // Miniature Live Bill Preview
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Preview (sample bill · $selectedTemplate)", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(org.name, color = previewColor, fontWeight = FontWeight.Bold)
                        Text("VAT No: ${org.panVatNumber}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Text("TAX INVOICE", color = previewColor, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.fillMaxWidth().background(previewColor).padding(6.dp)) {
                    Text("#   Description                Qty      Total", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
                Text("1   Sample Item                10     11,300.00", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Text(footerNote, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
            }
        }
    }
}

@Composable
private fun CbmsSettingsTab(
    data: OrgUiData,
    onUpdateOrg: (OrganizationEntity, String) -> Unit,
    onSyncCbmsNow: (OrganizationEntity) -> Unit
) {
    val org = data.org
    var enabled by remember(org.id) { mutableStateOf(org.cbmsEnabled) }
    var username by remember(org.id) { mutableStateOf(org.cbmsUsername) }
    var password by remember(org.id) { mutableStateOf(org.cbmsPassword) }
    var serverUrl by remember(org.id) { mutableStateOf(org.cbmsServerUrl) }

    val syncedBills = remember(data.bills) {
        data.bills.filter { it.bill.status != BillStatus.DRAFT && it.bill.cbmsSyncStatus != "NOT_SENT" }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("IRD Central Billing Monitoring System (CBMS)", fontWeight = FontWeight.Bold)
                Text(
                    "Businesses required by IRD to use CBMS receive a username and password from IRD. Bills are sent in real-time when online or queued automatically when offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = enabled, onCheckedChange = { enabled = it })
                    Text("Send bills to IRD CBMS", fontWeight = FontWeight.Medium)
                }
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("CBMS username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("CBMS password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("CBMS server address") },
                    supportingText = { Text("Leave as https://cbapi.ird.gov.np unless IRD provides a test address.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        onUpdateOrg(
                            org.copy(cbmsEnabled = enabled, cbmsUsername = username.trim(), cbmsPassword = password, cbmsServerUrl = serverUrl.trim()),
                            "Saved CBMS connection settings"
                        )
                    }) { Text("Save") }
                    OutlinedButton(
                        onClick = {
                            val updated = org.copy(cbmsEnabled = enabled, cbmsUsername = username.trim(), cbmsPassword = password, cbmsServerUrl = serverUrl.trim())
                            onUpdateOrg(updated, "Saved CBMS settings & triggered sync")
                            onSyncCbmsNow(updated)
                        },
                        enabled = enabled
                    ) { Text("Sync now") }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sync Status (${data.pendingCbmsCount} waiting)", fontWeight = FontWeight.Bold)
                if (syncedBills.isEmpty()) {
                    Text(if (enabled) "No submissions yet." else "CBMS is off.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                } else {
                    syncedBills.take(15).forEach { bwl ->
                        val b = bwl.bill
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b.billNumber, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(b.cbmsSyncMessage, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            StatusBadge(
                                text = b.cbmsSyncStatus,
                                containerColor = if (b.cbmsSynced) EmeraldPaidLight else AmberDueLight,
                                contentColor = if (b.cbmsSynced) EmeraldPaid else AmberDue
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupSettingsTab(
    backups: List<BackupFileInfo>,
    onCreateBackup: () -> Unit,
    onRestoreBackup: (BackupFileInfo) -> Unit,
    onRestoreUri: (Uri) -> Unit
) {
    val context = LocalContext.current
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onRestoreUri(uri)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("SQLite Database Backups", fontWeight = FontWeight.Bold)
                Text(
                    "An automatic backup is taken daily (up to 30 kept). Export a SQLite backup copy to Drive, USB or cloud storage — especially at fiscal year end (Ashadh).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onCreateBackup, modifier = Modifier.testTag("backup_now_button")) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Back up now")
                    }
                    OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("*/*")) }) {
                        Text("Restore from file…")
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saved Backups (${backups.size})", fontWeight = FontWeight.Bold)
                if (backups.isEmpty()) {
                    Text("No backups yet. Tap Back up now.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                } else {
                    backups.forEach { info ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(info.formattedDate, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                                Text("${info.fileName} · ${info.sizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            Row {
                                TextButton(onClick = { BackupManager.shareBackup(context, info) }) { Text("Share") }
                                TextButton(onClick = { onRestoreBackup(info) }) { Text("Restore") }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseSettingsTab(
    org: OrganizationEntity,
    onUpdateOrg: (OrganizationEntity, String) -> Unit
) {
    val context = LocalContext.current
    val deviceId = remember {
        val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "IRDB-DEVICE"
        raw.uppercase().chunked(4).take(4).joinToString("-")
    }
    val daysElapsed = ((System.currentTimeMillis() - org.trialStartedAt) / (1000L * 60L * 60L * 24L)).toInt()
    val daysLeft = (30 - daysElapsed).coerceAtLeast(0)
    var keyInput by remember(org.id) { mutableStateOf(org.licenseKey) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldPaid)
                Column {
                    Text("Handle my Business", fontWeight = FontWeight.Bold)
                    Text(
                        if (org.licenseKey.isNotBlank()) "Licensed (${org.licenseKey})"
                        else if (daysLeft > 0) "Free trial: $daysLeft days left"
                        else "Trial ended — read-only mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }
            HorizontalDivider()
            Text("Device ID: $deviceId", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it.uppercase() },
                label = { Text("License key (e.g. IRDB-XXXX-XXXX-XXXX-XXXX)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val trimmed = keyInput.trim()
                    if (trimmed.startsWith("IRDB-") && trimmed.length >= 14) {
                        onUpdateOrg(org.copy(licenseKey = trimmed), "License activated!")
                    }
                },
                enabled = keyInput.trim().startsWith("IRDB-") && keyInput.trim().length >= 14
            ) { Text("Activate") }
        }
    }
}

@Composable
private fun UpdatesSettingsTab(
    updateState: AppUpdateState,
    onCheckForUpdates: (Boolean) -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onSetChannel: (String) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "spin_update")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_angle"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Main App Version & Check Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NavySidebar),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Handle my Business",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkDark
                            )
                            Text(
                                text = "Version ${updateState.currentVersionName} (Build ${updateState.currentVersionCode})",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }

                    StatusBadge(
                        text = if (updateState.hasUpdate) "Update Available" else "Up to date",
                        containerColor = if (updateState.hasUpdate) AmberDueLight else EmeraldPaidLight,
                        contentColor = if (updateState.hasUpdate) AmberDue else EmeraldPaid
                    )
                }

                HorizontalDivider(color = SlateBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Release Channel", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        Text(updateState.updateChannel, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Last Checked", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        Text(updateState.formattedLastChecked, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                    }
                }

                // If Update is Available: Display Download/Progress Section
                if (updateState.hasUpdate) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberDueLight.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberDue.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = AmberDue, modifier = Modifier.size(20.dp))
                                    Text("New Release: v${updateState.latestVersionName}", fontWeight = FontWeight.Bold, color = InkDark)
                                }
                                Text("${updateState.updateSizeMb} MB", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                            }

                            val highlights = updateState.changelogs.firstOrNull { it.version == updateState.latestVersionName }?.highlights
                                ?: listOf("Nepal IRD electronic billing patch", "Direct Bluetooth thermal printing")

                            highlights.take(3).forEach { hl ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = EmeraldPaid, modifier = Modifier.size(14.dp))
                                    Text(hl, style = MaterialTheme.typography.bodySmall, color = InkDark)
                                }
                            }

                            if (updateState.isDownloading) {
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { updateState.downloadProgress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = RoyalBlue
                                )
                                Text(
                                    text = "Downloading… ${(updateState.downloadProgress * 100).toInt()}% (${(updateState.downloadProgress * updateState.updateSizeMb * 10).toInt() / 10.0} MB)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                            }
                        }
                    }
                }

                // Actions: Check for Updates, Download, or Restart
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (updateState.hasUpdate) {
                        if (updateState.downloadComplete) {
                            Button(
                                onClick = onInstallUpdate,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("apply_update_settings_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restart & Apply")
                            }
                        } else if (updateState.isDownloading) {
                            Button(onClick = {}, enabled = false, shape = RoundedCornerShape(10.dp)) {
                                Text("Downloading…")
                            }
                        } else {
                            Button(
                                onClick = onDownloadUpdate,
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("download_update_settings_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download update")
                            }
                        }
                    }

                    Button(
                        onClick = { onCheckForUpdates(false) },
                        enabled = !updateState.isChecking,
                        colors = if (updateState.hasUpdate) ButtonDefaults.outlinedButtonColors() else ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("check_updates_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(if (updateState.isChecking) rotationAngle else 0f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (updateState.isChecking) "Checking…" else "Check for updates")
                    }

                    OutlinedButton(
                        onClick = { onCheckForUpdates(true) },
                        enabled = !updateState.isChecking,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("simulate_update_button")
                    ) {
                        Text("Test v1.1.0 release", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // IRD Directive & System Verification Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Policy, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(20.dp))
                    Text("Nepal IRD & System Verification", fontWeight = FontWeight.Bold)
                }
                Text(
                    "Handle my Business operates in strict accordance with the Inland Revenue Department (IRD) Electronic Billing Directive 2081/82.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
                HorizontalDivider(color = SlateBorder)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Electronic Billing Rule", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Text("Directive 2081/82 Sch. 6", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Fiscal Calendar Engine", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Text("Bikram Sambat 2075–2088", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CBMS Protocol API", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Text("REST v2.1 with Offline Queue", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Local Persistence", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Text("SQLite (Room DB v1 Encrypted)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Update Preferences Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Update Preferences", fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Automatic update checks", fontWeight = FontWeight.Medium)
                        Text("Check for updates on app launch and notify of critical tax rules", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = updateState.autoCheckEnabled,
                        onCheckedChange = onToggleAutoCheck
                    )
                }

                HorizontalDivider(color = SlateBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Download over Wi-Fi only", fontWeight = FontWeight.Medium)
                        Text("Prevents mobile cellular data consumption when fetching releases", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = updateState.checkOnWifiOnly,
                        onCheckedChange = onToggleWifiOnly
                    )
                }

                HorizontalDivider(color = SlateBorder)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Update Channel", fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = updateState.updateChannel.startsWith("Stable"),
                            onClick = { onSetChannel("Stable (Production IRD)") },
                            label = { Text("Stable (Production IRD)") }
                        )
                        FilterChip(
                            selected = updateState.updateChannel.startsWith("Beta"),
                            onClick = { onSetChannel("Beta (Early Access)") },
                            label = { Text("Beta (Early Access)") }
                        )
                    }
                }
            }
        }

        // Release History & Changelogs
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PureSurface),
            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Release History & Changelogs", fontWeight = FontWeight.Bold)

                updateState.changelogs.forEach { cl ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("v${cl.version}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                if (cl.isCurrent) {
                                    Surface(shape = RoundedCornerShape(4.dp), color = EmeraldPaidLight) {
                                        Text(
                                            "CURRENT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldPaid,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(cl.releaseDate, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        }

                        cl.highlights.forEach { h ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                Text("•", color = RoyalBlue, fontWeight = FontWeight.Bold)
                                Text(h, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    }
                    HorizontalDivider(color = SlateBorder)
                }
            }
        }
    }
}

