package com.example

import com.example.core.BsCalendar
import com.example.core.Formatters
import com.example.core.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IrdComplianceUnitTest {

    @Test
    fun bsCalendarMatchesPdfManualDate() {
        val bs = BsCalendar.adToBs(LocalDate.of(2026, 12, 3))
        assertEquals("2083-08-17", bs.iso())
        assertEquals("17 Mangsir 2083", bs.pretty())
        assertEquals("2083/084", BsCalendar.fiscalYearForBs(bs.iso()))
        assertEquals("2026-12-03", BsCalendar.bsIsoToAdIso("2083-08-17"))
        assertEquals("25 Poush 2083", BsCalendar.vatDueDatePretty(2083, 8))
    }

    @Test
    fun fiscalYearBoundaryAtShrawan1() {
        assertEquals("2082/083", BsCalendar.fiscalYearForBs("2083-03-32"))
        assertEquals("2083/084", BsCalendar.fiscalYearForBs("2083-04-01"))
    }

    @Test
    fun nepaliFormattingAndWords() {
        assertEquals("Rs 1,73,200.00", Formatters.rs(173200.0))
        assertEquals("Fourteen Thousand Six Hundred Ninety Rupees Only", Formatters.amountInWords(14690.0))
        assertTrue(Formatters.isValidPan("609876543"))
        assertFalse(Formatters.isValidPan("12345"))
    }

    @Test
    fun salaryTaxCalculationWorks() {
        val s = Formatters.calculateMonthlySalaryTax(monthlyGross = 60000.0, isMarried = false, ssfEnabled = true)
        assertEquals(6600.0, s.ssfDeduction, 0.01)
        assertEquals(53400.0, s.taxableSalary, 0.01)
        assertTrue(s.monthlyTds > 0.0)
        assertEquals(60000.0 - s.ssfDeduction - s.monthlyTds, s.netPayable, 0.01)
    }

    @Test
    fun qrCodeMatrixIsValidSquare() {
        val matrix = QrCodeGenerator.encode("609876543|2083-084-000001|2083-08-17|14690.00")
        assertTrue(matrix.isNotEmpty())
        assertEquals(matrix.size, matrix[0].size)
        assertTrue(matrix[0][0])
    }
}
