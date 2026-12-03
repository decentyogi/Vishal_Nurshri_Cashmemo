package com.vishalnursery.cashmemo.domain.model

import com.vishalnursery.cashmemo.domain.util.IndianCurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoMathAndCurrencyRegressionTest {

    @Test
    fun round2HandlesLargeTotalsNegativeSymmetryNaNAndNegativeZero() {
        assertEquals(1.01, round2(1.005), 0.0001)
        assertEquals(10.01, round2(10.005), 0.0001)
        assertEquals(0.30, round2(0.1 + 0.2), 0.0001)

        // Symmetric away-from-zero half-up rounding for negative values
        assertEquals(-1.01, round2(-1.005), 0.0001)
        assertEquals(-1.00, round2(-1.004), 0.0001)

        // Exceeds old Int.MAX_VALUE / 100.0 (~2.14 crore) without clamping
        assertEquals(25_000_000.75, round2(25_000_000.75), 0.001)
        assertEquals(-30_000_000.56, round2(-30_000_000.555), 0.001)

        // Non-finite and -0.0 normalization
        assertEquals(0.0, round2(Double.NaN), 0.0)
        assertEquals(0.0, round2(Double.POSITIVE_INFINITY), 0.0)
        assertEquals(0.0, round2(Double.NEGATIVE_INFINITY), 0.0)
        assertEquals(
            java.lang.Double.doubleToRawLongBits(0.0),
            java.lang.Double.doubleToRawLongBits(round2(-0.001))
        )
    }

    @Test
    fun indianCurrencyFormatterGuardsNonFiniteAndNegativeZeroAndRoundsUpiHalfUp() {
        val nanFormatted = IndianCurrencyFormatter.formatInr(Double.NaN)
        assertFalse(nanFormatted.contains("NaN"))
        assertTrue(nanFormatted.contains("0.00"))

        val negZeroFormatted = IndianCurrencyFormatter.formatInr(-0.0)
        assertFalse(negZeroFormatted.contains("-"))
        assertEquals("₹ 0.00", negZeroFormatted)

        val upiUri = IndianCurrencyFormatter.buildUpiUri(
            upiVpa = "shop@okaxis",
            payeeName = "Vishal Nursery",
            amount = 10.005,
            note = "Bill 1"
        )
        assertTrue(upiUri.contains("am=10.01"))
    }

    @Test
    fun memoCalculationHandlesMultiCroreOrdersWithoutOverflowAndRoundsPrevDues() {
        val calc = MemoCalculationResult.compute(
            items = listOf(MemoItem(description = "Bulk Grafts", quantity = 10_000.0, rate = 3_000.0)),
            discount = 0.0,
            discountType = DiscountType.AMOUNT,
            taxPercentage = 0.0,
            previousDues = 123.456,
            paidAmount = 0.0,
            hasCustomPayment = false
        )
        assertEquals(30_000_000.0, calc.subtotal, 0.01)
        assertEquals(30_000_000.0, calc.grandTotal, 0.01)
        assertEquals(123.46, calc.previousDues, 0.001)
        assertEquals(30_000_123.46, calc.totalPayable, 0.01)
    }
}
