package com.example.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Bikram Sambat (BS) <-> Gregorian (AD) Calendar and Nepal Fiscal Year Utility.
 * Reference anchor: 2075-01-01 BS == 2018-04-14 AD; 2083-08-17 BS == 2026-12-03 AD.
 */
object BsCalendar {

    val MONTH_NAMES_EN = listOf(
        "Baisakh", "Jestha", "Ashadh", "Shrawan",
        "Bhadra", "Ashwin", "Kartik", "Mangsir",
        "Poush", "Magh", "Falgun", "Chaitra"
    )

    val MONTH_NAMES_NP = listOf(
        "बैशाख", "जेठ", "असार", "श्रावण",
        "भदौ", "आश्विन", "कार्तिक", "मंसिर",
        "पुष", "माघ", "फाल्गुन", "चैत्र"
    )

    // Days in each BS month (Baisakh..Chaitra) for BS years 2075..2088
    private val BS_MONTH_DAYS: Map<Int, IntArray> = mapOf(
        2075 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2076 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2077 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2078 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2079 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2080 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2081 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2082 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2083 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2084 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2085 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2086 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2087 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2088 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30)
    )

    private val ANCHOR_BS_YEAR = 2075
    private val ANCHOR_AD_DATE: LocalDate = LocalDate.of(2018, 4, 14)

    data class BsDate(val year: Int, val month: Int, val day: Int) : Comparable<BsDate> {
        fun iso(): String = "%04d-%02d-%02d".format(year, month, day)
        fun pretty(): String = "$day ${MONTH_NAMES_EN[month - 1]} $year"
        fun shortMonthYear(): String = "${MONTH_NAMES_EN[month - 1]} $year"
        fun monthKey(): String = "%04d-%02d".format(year, month)

        override fun compareTo(other: BsDate): Int {
            return compareValuesBy(this, other, { it.year }, { it.month }, { it.day })
        }
    }

    fun parseBs(bsIso: String): BsDate? {
        val parts = bsIso.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        val maxD = daysInMonth(y, m)
        if (d !in 1..maxD) return null
        return BsDate(y, m, d)
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val arr = BS_MONTH_DAYS[year] ?: return 30
        return arr.getOrElse(month - 1) { 30 }
    }

    fun adToBs(adDate: LocalDate): BsDate {
        var remaining = ChronoUnit.DAYS.between(ANCHOR_AD_DATE, adDate).toInt()
        if (remaining < 0) {
            return BsDate(2075, 1, 1)
        }
        var y = ANCHOR_BS_YEAR
        while (true) {
            val yearDays = (BS_MONTH_DAYS[y] ?: intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30)).sum()
            if (remaining < yearDays) break
            remaining -= yearDays
            y++
            if (y > 2088) return BsDate(2088, 12, 30)
        }
        val months = BS_MONTH_DAYS[y] ?: intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30)
        var m = 1
        for (len in months) {
            if (remaining < len) break
            remaining -= len
            m++
        }
        return BsDate(y, m, remaining + 1)
    }

    fun bsToAd(bs: BsDate): LocalDate {
        var days = 0
        for (y in ANCHOR_BS_YEAR until bs.year) {
            days += (BS_MONTH_DAYS[y] ?: intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30)).sum()
        }
        val months = BS_MONTH_DAYS[bs.year] ?: intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30)
        for (m in 1 until bs.month) {
            days += months[m - 1]
        }
        days += (bs.day - 1)
        return ANCHOR_AD_DATE.plusDays(days.toLong())
    }

    fun bsIsoToAdIso(bsIso: String): String {
        val bs = parseBs(bsIso) ?: return LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        return bsToAd(bs).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    fun todayBs(): BsDate = adToBs(LocalDate.now())

    fun todayBsIso(): String = todayBs().iso()

    fun todayAdIso(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun formatBsPretty(bsIso: String): String = parseBs(bsIso)?.pretty() ?: bsIso

    /**
     * Fiscal year runs from 1 Shrawan (month 4) to last day of Ashadh (month 3).
     * Returns e.g. "2083/084"
     */
    fun fiscalYearForBs(bsIso: String): String {
        val bs = parseBs(bsIso) ?: todayBs()
        val startYear = if (bs.month >= 4) bs.year else bs.year - 1
        val endYearSuffix = ((startYear + 1) % 1000).toString().padStart(3, '0')
        return "$startYear/$endYearSuffix"
    }

    /**
     * Returns prefix used in IRD bill numbers, e.g. "2083-084"
     */
    fun fiscalYearPrefix(fiscalYear: String): String = fiscalYear.replace("/", "-")

    /**
     * VAT due date is 25th of the following BS month.
     */
    fun vatDueDatePretty(bsYear: Int, bsMonth: Int): String {
        val nextM = if (bsMonth == 12) 1 else bsMonth + 1
        val nextY = if (bsMonth == 12) bsYear + 1 else bsYear
        return "25 ${MONTH_NAMES_EN[nextM - 1]} $nextY"
    }

    fun vatDueDateIso(bsYear: Int, bsMonth: Int): String {
        val nextM = if (bsMonth == 12) 1 else bsMonth + 1
        val nextY = if (bsMonth == 12) bsYear + 1 else bsYear
        return BsDate(nextY, nextM, 25).iso()
    }

    fun isVatOverdue(bsYear: Int, bsMonth: Int, today: BsDate = todayBs()): Boolean {
        val nextM = if (bsMonth == 12) 1 else bsMonth + 1
        val nextY = if (bsMonth == 12) bsYear + 1 else bsYear
        return today > BsDate(nextY, nextM, 25)
    }

    fun last14BsDates(endBs: BsDate = todayBs()): List<BsDate> {
        val endAd = bsToAd(endBs)
        return (13 downTo 0).map { offset ->
            adToBs(endAd.minusDays(offset.toLong()))
        }
    }

    fun monthStartEnd(year: Int, month: Int): Pair<String, String> {
        val start = BsDate(year, month, 1).iso()
        val end = BsDate(year, month, daysInMonth(year, month)).iso()
        return start to end
    }

    fun previousMonth(year: Int, month: Int): Pair<Int, Int> {
        return if (month == 1) (year - 1) to 12 else year to (month - 1)
    }

    fun fiscalYearStartEnd(fiscalYear: String): Pair<String, String> {
        val startYear = fiscalYear.substringBefore("/").toIntOrNull() ?: todayBs().year
        val endYear = startYear + 1
        val endDay = daysInMonth(endYear, 3)
        return BsDate(startYear, 4, 1).iso() to BsDate(endYear, 3, endDay).iso()
    }
}
