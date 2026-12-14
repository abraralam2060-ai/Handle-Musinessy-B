package com.example.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UpdateChangelogItem(
    val version: String,
    val releaseDate: String,
    val isCurrent: Boolean = false,
    val highlights: List<String>
)

data class AppUpdateState(
    val isChecking: Boolean = false,
    val lastCheckedTimestamp: Long = System.currentTimeMillis(),
    val currentVersionName: String = "1.0.4",
    val currentVersionCode: Int = 104,
    val latestVersionName: String = "1.0.4",
    val latestVersionCode: Int = 104,
    val hasUpdate: Boolean = false,
    val updateSizeMb: Double = 14.2,
    val autoCheckEnabled: Boolean = true,
    val checkOnWifiOnly: Boolean = true,
    val updateChannel: String = "Stable (Production IRD)",
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadComplete: Boolean = false,
    val changelogs: List<UpdateChangelogItem> = listOf(
        UpdateChangelogItem(
            version = "1.1.0",
            releaseDate = "2081 Kartik 15 (Upcoming / Preview)",
            isCurrent = false,
            highlights = listOf(
                "Nepal IRD Annex 13 monthly VAT return automated filing export",
                "ESC/POS 80mm & 58mm thermal printer Bluetooth direct print pairing",
                "Enhanced Bikram Sambat dual calendar with public holiday markers",
                "Automated nightly SQLite backup compression & cloud export"
            )
        ),
        UpdateChangelogItem(
            version = "1.0.4",
            releaseDate = "2081 Ashwin 28",
            isCurrent = true,
            highlights = listOf(
                "Compliance with IRD Electronic Billing Directive 2081/82 Schedule 6",
                "Real-time ISO 18004 QR code generation on tax invoices",
                "Double-entry balanced accounting ledger with automatic journal postings",
                "CBMS queue retry engine with resilient offline recovery"
            )
        ),
        UpdateChangelogItem(
            version = "1.0.3",
            releaseDate = "2081 Bhadra 12",
            isCurrent = false,
            highlights = listOf(
                "Bikram Sambat (BS) to Gregorian (AD) calendar engine (2075–2088 BS)",
                "Abbreviated tax invoice limit check with Rs 10,000 threshold validation",
                "Salary TDS slab calculations matching Finance Act 2081/82 rules"
            )
        )
    )
) {
    val formattedLastChecked: String
        get() {
            val sdf = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
            return sdf.format(Date(lastCheckedTimestamp))
        }
}
