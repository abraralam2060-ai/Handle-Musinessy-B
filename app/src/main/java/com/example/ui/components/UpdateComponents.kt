package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AppUpdateState
import com.example.ui.theme.*

@Composable
fun CheckForUpdateDialog(
    state: AppUpdateState,
    onDismiss: () -> Unit,
    onCheckAgain: () -> Unit,
    onSimulateUpdate: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "rotation")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    AlertDialog(
        onDismissRequest = {
            if (!state.isDownloading) onDismiss()
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = PureSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                state.isChecking -> RoyalBlue.copy(alpha = 0.12f)
                                state.hasUpdate -> AmberDueLight
                                else -> EmeraldPaidLight
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        state.isChecking -> {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Checking",
                                tint = RoyalBlue,
                                modifier = Modifier
                                    .size(24.dp)
                                    .rotate(rotationAngle)
                            )
                        }
                        state.hasUpdate -> {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = "Update Available",
                                tint = AmberDue,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Up to date",
                                tint = EmeraldPaid,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = when {
                            state.isChecking -> "Checking for Updates…"
                            state.hasUpdate -> "Update Available: v${state.latestVersionName}"
                            else -> "You're All Up to Date!"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = InkDark
                    )
                    Text(
                        text = when {
                            state.isChecking -> "Querying IRD Release Registry"
                            state.hasUpdate -> "${state.updateSizeMb} MB · Release 2081/82"
                            else -> "Handle my Business v${state.currentVersionName} (Build ${state.currentVersionCode})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when {
                    state.isChecking -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = RoyalBlue
                            )
                            Text(
                                text = "Verifying IRD compliance directives, tax engine schemas, and CBMS sync protocols…",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }

                    state.hasUpdate -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SnowCanvas,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "What's New in v${state.latestVersionName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = RoyalBlue
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = AmberDueLight,
                                        modifier = Modifier.padding(2.dp)
                                    ) {
                                        Text(
                                            text = "Recommended",
                                            color = AmberDue,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                val highlights = state.changelogs.firstOrNull { it.version == state.latestVersionName }?.highlights
                                    ?: listOf(
                                        "Automated IRD Annex 13 VAT return worksheet export",
                                        "Direct Bluetooth ESC/POS thermal printing (80mm & 58mm)",
                                        "Bikram Sambat dual calendar holiday engine",
                                        "Resilient offline CBMS queue recovery"
                                    )

                                highlights.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = EmeraldPaid,
                                            modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                        )
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkDark
                                        )
                                    }
                                }
                            }
                        }

                        if (state.isDownloading) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Downloading update…",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${(state.downloadProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = RoyalBlue
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { state.downloadProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = RoyalBlue
                                )
                                Text(
                                    text = "${(state.downloadProgress * state.updateSizeMb * 10).toInt() / 10.0} MB of ${state.updateSizeMb} MB · 2.4 MB/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                            }
                        } else if (state.downloadComplete) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldPaidLight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = EmeraldPaid)
                                    Text(
                                        text = "Package ready to apply. Tap 'Restart & Apply' to complete update.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EmeraldPaid,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // Up to date details
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SnowCanvas,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Installed Release:", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                                    Text("v${state.currentVersionName} (Build ${state.currentVersionCode})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Release Channel:", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                                    Text(state.updateChannel, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("IRD Specification:", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                                    Text("Directive 2081/82 Sch. 6", fontWeight = FontWeight.Medium, color = EmeraldPaid, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Last Checked:", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                                    Text(state.formattedLastChecked, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                            }
                        }

                        Text(
                            text = "Your billing rules, QR code format, and tax calculations match the latest regulations from the Inland Revenue Department of Nepal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                state.isChecking -> {
                    // In progress
                }
                state.hasUpdate -> {
                    if (state.downloadComplete) {
                        Button(
                            onClick = onInstall,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("apply_update_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restart & Apply")
                        }
                    } else if (state.isDownloading) {
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Downloading…")
                        }
                    } else {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("download_update_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download (${state.updateSizeMb} MB)")
                        }
                    }
                }
                else -> {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        },
        dismissButton = {
            if (!state.isChecking) {
                if (state.hasUpdate && !state.isDownloading) {
                    TextButton(onClick = onDismiss) {
                        Text("Later")
                    }
                } else if (!state.hasUpdate) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onSimulateUpdate) {
                            Text("Test New Update", style = MaterialTheme.typography.labelSmall, color = RoyalBlue)
                        }
                        TextButton(onClick = onCheckAgain) {
                            Text("Check again")
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun SidebarUpdateRow(
    currentVersion: String,
    hasUpdate: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("sidebar_check_update"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Update,
                contentDescription = "Check for updates",
                tint = if (hasUpdate) AmberDue else Color(0xFF94A3B8),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "v$currentVersion · Check updates",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1)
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
