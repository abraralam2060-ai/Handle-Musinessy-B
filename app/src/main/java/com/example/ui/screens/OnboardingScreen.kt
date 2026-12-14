package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.data.OrganizationEntity
import com.example.ui.components.DhakaAccentStrip
import com.example.ui.theme.*

@Composable
fun OnboardingAndSwitcherScreen(
    organizations: List<OrganizationEntity>,
    onSelectOrg: (Long) -> Unit,
    onCreateOrg: (
        name: String,
        nameNepali: String,
        panVat: String,
        phone: String,
        email: String,
        address: String,
        isVatRegistered: Boolean
    ) -> Unit
) {
    var showCreateForm by remember(organizations.size) { mutableStateOf(organizations.isEmpty()) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SnowCanvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isWide = maxWidth >= 720.dp
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                HeroBrandPanel(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OrgCardPanel(
                        organizations = organizations,
                        showCreateForm = showCreateForm,
                        onToggleCreate = { showCreateForm = it },
                        onSelectOrg = onSelectOrg,
                        onCreateOrg = onCreateOrg,
                        modifier = Modifier.widthIn(max = 500.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                HeroBrandPanel(modifier = Modifier.fillMaxWidth())
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    OrgCardPanel(
                        organizations = organizations,
                        showCreateForm = showCreateForm,
                        onToggleCreate = { showCreateForm = it },
                        onSelectOrg = onSelectOrg,
                        onCreateOrg = onCreateOrg,
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBrandPanel(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(NavySidebar, Color(0xFF172B54), Color(0xFF281A3E))
                )
            )
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RoyalBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Description, contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Handle my Business", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("व्यवसाय र कर व्यवस्थापन", color = Color(0xFF93C5FD), style = MaterialTheme.typography.labelSmall)
            }
        }

        Text("नमस्ते 🙏", color = Color(0xFFFBBF24), style = MaterialTheme.typography.titleSmall)
        Text(
            text = "Billing you can trust,\nthe way Nepal does business.",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        HeroFeatureRow(Icons.Filled.Verified, "IRD-compliant bills", "Sequential numbering, VAT & PAN invoices, CBMS-ready.")
        HeroFeatureRow(Icons.Filled.WifiOff, "Works without internet", "Keep billing offline during outages. Sync CBMS later.")
        HeroFeatureRow(Icons.Filled.CalendarMonth, "Bikram Sambat first", "Dates, fiscal year and reports in the Nepal calendar.")
        HeroFeatureRow(Icons.Filled.Lock, "Your data stays with you", "Stored locally in SQLite on this device, never on external servers.")
    }
}

@Composable
private fun HeroFeatureRow(icon: ImageVector, title: String, desc: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF93C5FD), modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Color.White, style = MaterialTheme.typography.labelLarge)
            Text(desc, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun OrgCardPanel(
    organizations: List<OrganizationEntity>,
    showCreateForm: Boolean,
    onToggleCreate: (Boolean) -> Unit,
    onSelectOrg: (Long) -> Unit,
    onCreateOrg: (String, String, String, String, String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        DhakaAccentStrip()
        Column(modifier = Modifier.padding(20.dp)) {
            if (!showCreateForm && organizations.isNotEmpty()) {
                Text("स्वागत छ · Welcome", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Choose the organization you want to work in.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
                Spacer(Modifier.height(16.dp))

                organizations.forEach { org ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = SoftSurfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onSelectOrg(org.id) }
                            .testTag("select_org_${org.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(NavySidebar),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = org.name.firstOrNull()?.uppercase() ?: "B",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(org.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${if (org.isVatRegistered) "VAT" else "PAN"} ${org.panVatNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                            }
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = SlateMuted)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { onToggleCreate(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_new_org_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("New organization")
                }
            } else {
                CreateOrganizationForm(
                    canCancel = organizations.isNotEmpty(),
                    onCancel = { onToggleCreate(false) },
                    onSubmit = onCreateOrg
                )
            }
        }
    }
}

@Composable
private fun CreateOrganizationForm(
    canCancel: Boolean,
    onCancel: () -> Unit,
    onSubmit: (String, String, String, String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var nameNepali by remember { mutableStateOf("") }
    var pan by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var isVat by remember { mutableStateOf(true) }

    val panValid = Formatters.isValidPan(pan)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("नमस्ते · Welcome", color = NepalCrimson, style = MaterialTheme.typography.labelLarge)
                Text("New organization", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            if (canCancel) {
                TextButton(onClick = onCancel) { Text("Back") }
            }
        }
        Text(
            "Enter your business details exactly as registered with IRD. No password needed — data stays on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = SlateMuted
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Business name (as registered with IRD) *") },
            placeholder = { Text("e.g. Sagarmatha Traders Pvt. Ltd.") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("org_name_input")
        )

        OutlinedTextField(
            value = nameNepali,
            onValueChange = { nameNepali = it },
            label = { Text("Business name in Nepali (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = pan,
                onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) pan = it },
                label = { Text("PAN / VAT number *") },
                supportingText = { Text("9 digits (${pan.length}/9)") },
                isError = pan.isNotEmpty() && !panValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("org_pan_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone") },
                placeholder = { Text("01-4412345") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Address") },
            placeholder = { Text("New Road, Kathmandu-22") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Are you registered for VAT?", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            VatChoiceCard(
                selected = isVat,
                title = "Yes, VAT registered",
                subtitle = "Tax invoices with 13% VAT",
                onClick = { isVat = true },
                modifier = Modifier.weight(1f)
            )
            VatChoiceCard(
                selected = !isVat,
                title = "No, PAN only",
                subtitle = "Plain bills without VAT",
                onClick = { isVat = false },
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = { onSubmit(name, nameNepali, pan, phone, email, address, isVat) },
            enabled = name.isNotBlank() && panValid,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("create_org_button")
        ) {
            Text("Create organization", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun VatChoiceCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) RoyalBlueLight else SoftSurfaceVariant)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) RoyalBlue else SlateBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = if (selected) RoyalBlue else InkDark)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
    }
}
