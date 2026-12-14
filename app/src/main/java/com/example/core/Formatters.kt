package com.example.core

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatters {

    /**
     * Formats numbers in South Asian / Nepali grouping (e.g. 1,73,200.00).
     */
    fun number(amount: Double): String {
        val sign = if (amount < -0.004) "-" else ""
        val absVal = abs(amount)
        val rounded = (absVal * 100.0).roundToLong()
        val integerPart = rounded / 100
        val decimalPart = (rounded % 100).toString().padStart(2, '0')
        val intStr = integerPart.toString()
        val formattedInt = if (intStr.length <= 3) {
            intStr
        } else {
            val last3 = intStr.takeLast(3)
            val rest = intStr.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$last3"
        }
        return "$sign$formattedInt.$decimalPart"
    }

    fun rs(amount: Double): String {
        val sign = if (amount < -0.004) "-" else ""
        return "${sign}Rs ${number(abs(amount))}"
    }

    fun isValidPan(pan: String): Boolean {
        val trimmed = pan.trim()
        return trimmed.length == 9 && trimmed.all { it.isDigit() }
    }

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    /**
     * Converts NPR amount to English words as required on Schedule 6 invoices.
     */
    fun amountInWords(amount: Double): String {
        val absVal = abs(amount)
        val rupees = absVal.toLong()
        val paisa = ((absVal - rupees) * 100.0).roundToLong()
        val rupeeWords = if (rupees == 0L) "Zero" else convertInteger(rupees)
        return if (paisa > 0L) {
            "$rupeeWords Rupees and ${convertInteger(paisa)} Paisa Only"
        } else {
            "$rupeeWords Rupees Only"
        }
    }

    private val ONES = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )

    private val TENS = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    private fun convertBelowThousand(n: Int): String {
        if (n == 0) return ""
        val sb = StringBuilder()
        val h = n / 100
        val rem = n % 100
        if (h > 0) {
            sb.append(ONES[h]).append(" Hundred")
            if (rem > 0) sb.append(" ")
        }
        if (rem > 0) {
            if (rem < 20) {
                sb.append(ONES[rem])
            } else {
                sb.append(TENS[rem / 10])
                if (rem % 10 > 0) sb.append(" ").append(ONES[rem % 10])
            }
        }
        return sb.toString()
    }

    private fun convertInteger(n: Long): String {
        if (n == 0L) return "Zero"
        var rem = n
        val parts = mutableListOf<String>()
        val crore = (rem / 10_000_000L).toInt()
        rem %= 10_000_000L
        val lakh = (rem / 100_000L).toInt()
        rem %= 100_000L
        val thousand = (rem / 1_000L).toInt()
        val below = (rem % 1_000L).toInt()

        if (crore > 0) parts.add("${convertBelowThousand(crore)} Crore")
        if (lakh > 0) parts.add("${convertBelowThousand(lakh)} Lakh")
        if (thousand > 0) parts.add("${convertBelowThousand(thousand)} Thousand")
        if (below > 0) parts.add(convertBelowThousand(below))
        return parts.joinToString(" ")
    }

    /**
     * Calculates Nepal annual personal income tax & monthly salary TDS.
     * Standard Nepal FY slabs (Single / Married):
     * - First 5,00,000 (Single) or 6,00,000 (Married): 1% (Social Security Tax, waived if SSF enrolled)
     * - Next 2,00,000: 10%
     * - Next 3,00,000: 20%
     * - Next 10,00,000: 30%
     * - Above 20,00,000 (Single) / 21,00,000 (Married): 36%
     */
    fun calculateMonthlySalaryTax(
        monthlyGross: Double,
        isMarried: Boolean,
        ssfEnabled: Boolean
    ): SalaryBreakdown {
        val employeeSsf = if (ssfEnabled) round2(monthlyGross * 0.11) else 0.0
        val taxableMonthly = round2(monthlyGross - employeeSsf)
        val annualTaxable = taxableMonthly * 12.0

        val slab1Limit = if (isMarried) 600_000.0 else 500_000.0
        var remaining = annualTaxable
        var annualTax = 0.0

        val s1 = minOf(remaining, slab1Limit)
        if (!ssfEnabled) {
            annualTax += s1 * 0.01
        }
        remaining -= s1

        if (remaining > 0) {
            val s2 = minOf(remaining, 200_000.0)
            annualTax += s2 * 0.10
            remaining -= s2
        }
        if (remaining > 0) {
            val s3 = minOf(remaining, 300_000.0)
            annualTax += s3 * 0.20
            remaining -= s3
        }
        if (remaining > 0) {
            val s4 = minOf(remaining, 1_000_000.0)
            annualTax += s4 * 0.30
            remaining -= s4
        }
        if (remaining > 0) {
            annualTax += remaining * 0.36
        }

        val monthlyTds = round2(annualTax / 12.0)
        val netPayable = round2(monthlyGross - employeeSsf - monthlyTds)
        return SalaryBreakdown(
            grossSalary = round2(monthlyGross),
            ssfDeduction = employeeSsf,
            taxableSalary = taxableMonthly,
            monthlyTds = monthlyTds,
            netPayable = netPayable
        )
    }

    data class SalaryBreakdown(
        val grossSalary: Double,
        val ssfDeduction: Double,
        val taxableSalary: Double,
        val monthlyTds: Double,
        val netPayable: Double
    )
}
