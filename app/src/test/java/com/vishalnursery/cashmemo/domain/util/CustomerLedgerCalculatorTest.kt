package com.vishalnursery.cashmemo.domain.util

import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerLedgerCalculatorTest {

    private fun memo(
        id: String,
        grandTotal: Double,
        previousDues: Double = 0.0,
        paidAmount: Double,
        createdAt: Long
    ): CashMemo {
        val totalPayable = grandTotal + previousDues
        val balanceDue = maxOf(0.0, totalPayable - paidAmount)
        return CashMemo(
            id = id,
            memoNumber = id,
            grandTotal = grandTotal,
            subtotal = grandTotal,
            previousDues = previousDues,
            paidAmount = paidAmount,
            balanceDue = balanceDue,
            createdAt = createdAt,
            updatedAt = createdAt
        )
    }

    @Test
    fun scannedBillWithPreviousDuesAndPartialNetPaymentGivesCorrectDue() {
        val m = memo(
            id = "1001",
            grandTotal = 2060.0,
            previousDues = 900.0,
            paidAmount = 2360.0,
            createdAt = 100L
        )
        val result = CustomerLedgerCalculator.calculate(listOf(m), emptyList())
        assertEquals(600.0, result.outstanding, 0.01)
        assertEquals(2060.0, result.totalPurchased, 0.01)
        assertEquals(1460.0, result.totalPaid, 0.01)
    }

    @Test
    fun statusNoteNeverSaysFullyPaidWhileOutstandingRemains() {
        val b1 = CashMemo(
            id = "b1",
            memoNumber = "1001",
            grandTotal = 2059.0,
            previousDues = 0.0,
            paidAmount = 1350.0,
            balanceDue = 709.0,
            paymentStatusNote = "Fully Paid",
            createdAt = 100L
        )
        val b2 = CashMemo(
            id = "b2",
            memoNumber = "1002",
            grandTotal = 2180.0,
            previousDues = 709.0,
            paidAmount = 2309.0,
            balanceDue = 580.0,
            paymentStatusNote = "Fully Paid",
            createdAt = 200L
        )
        val result = CustomerLedgerCalculator.calculate(listOf(b1, b2), emptyList())
        assertEquals(580.0, result.outstanding, 0.01)
        assertEquals(4239.0, result.totalPurchased, 0.01)
        assertEquals(3659.0, result.totalPaid, 0.01)
        assertEquals("Carry Forward", result.lastStatusNote)
    }

    @Test
    fun billedMinusPaidEqualsOutstandingAcrossGeneratedBillAndPaymentSequences() {
        val random = java.util.Random(42L)
        for (trial in 1..40) {
            val memos = mutableListOf<CashMemo>()
            val payments = mutableListOf<CustomerPayment>()
            var runningOutstanding = 0.0
            var t = 1_000_000L
            for (step in 1..8) {
                t += 10_000L
                val carryPrevious = runningOutstanding > 0.009 && random.nextBoolean()
                val prevDues = if (carryPrevious) runningOutstanding else 0.0
                val grandTotal = roundTo2(100.0 + random.nextInt(3000))
                val totalPayable = roundTo2(grandTotal + prevDues)
                val paidNow = when (random.nextInt(3)) {
                    0 -> 0.0
                    1 -> roundTo2(totalPayable * (0.2 + random.nextDouble() * 0.6))
                    else -> totalPayable
                }
                val dueNow = roundTo2(maxOf(0.0, totalPayable - paidNow))
                memos += CashMemo(
                    id = "m_${trial}_$step",
                    memoNumber = "${1000 + trial * 10 + step}",
                    grandTotal = grandTotal,
                    subtotal = grandTotal,
                    previousDues = prevDues,
                    paidAmount = paidNow,
                    balanceDue = dueNow,
                    createdAt = t,
                    updatedAt = t
                )
                runningOutstanding = if (carryPrevious) {
                    dueNow
                } else {
                    roundTo2(maxOf(0.0, runningOutstanding + grandTotal - paidNow))
                }

                if (runningOutstanding > 10.0 && random.nextBoolean()) {
                    t += 2_000L
                    val payAmt = if (random.nextBoolean()) {
                        runningOutstanding
                    } else {
                        roundTo2(runningOutstanding * 0.4)
                    }
                    payments += CustomerPayment(
                        id = "p_${trial}_$step",
                        customerId = "c1",
                        amount = payAmt,
                        createdAt = t
                    )
                    runningOutstanding = roundTo2(maxOf(0.0, runningOutstanding - payAmt))
                }
            }

            val summary = CustomerLedgerCalculator.calculate(memos, payments)
            assertEquals(runningOutstanding, summary.outstanding, 0.02)
            assertEquals(
                "Trial $trial invariant Billed - Paid == Outstanding violated",
                summary.outstanding,
                roundTo2(summary.totalPurchased - summary.totalPaid),
                0.02
            )
            assertTrue(summary.totalPaid <= summary.totalPurchased + 0.009)
        }
    }

    private fun roundTo2(v: Double): Double = kotlin.math.round(v * 100.0) / 100.0

    @Test
    fun plainBillPaidInFullGivesZeroOutstanding() {
        val m = memo(
            id = "1002",
            grandTotal = 1500.0,
            previousDues = 0.0,
            paidAmount = 1500.0,
            createdAt = 100L
        )
        val result = CustomerLedgerCalculator.calculate(listOf(m), emptyList())
        assertEquals(0.0, result.outstanding, 0.01)
        assertEquals(1500.0, result.totalPurchased, 0.01)
        assertEquals(1500.0, result.totalPaid, 0.01)
        assertEquals("Fully Paid", result.lastStatusNote)
    }

    @Test
    fun twoBillsWhereSecondCarriesPreviousDuesDoesNotDoubleCount() {
        val m1 = memo("1", grandTotal = 1000.0, previousDues = 0.0, paidAmount = 400.0, createdAt = 100L)
        val m2 = memo("2", grandTotal = 500.0, previousDues = 600.0, paidAmount = 200.0, createdAt = 200L)
        val result = CustomerLedgerCalculator.calculate(listOf(m1, m2), emptyList())
        assertEquals(900.0, result.outstanding, 0.01)
        assertEquals(1500.0, result.totalPurchased, 0.01)
        assertEquals(600.0, result.totalPaid, 0.01)
    }

    @Test
    fun paymentBetweenTwoBillsReducesRunningBalance() {
        val m1 = memo("1", grandTotal = 4300.0, previousDues = 0.0, paidAmount = 0.0, createdAt = 100L)
        val p1 = CustomerPayment(id = "p1", amount = 4000.0, createdAt = 150L)
        val m2 = memo("2", grandTotal = 175.0, previousDues = 0.0, paidAmount = 0.0, createdAt = 200L)
        val result = CustomerLedgerCalculator.calculate(listOf(m1, m2), listOf(p1))
        assertEquals(475.0, result.outstanding, 0.01)
        assertEquals(4475.0, result.totalPurchased, 0.01)
        assertEquals(4000.0, result.totalPaid, 0.01)
    }

    @Test
    fun overpaymentNeverGoesBelowZero() {
        val m1 = memo("1", grandTotal = 500.0, previousDues = 0.0, paidAmount = 600.0, createdAt = 100L)
        val p1 = CustomerPayment(id = "p1", amount = 200.0, createdAt = 200L)
        val result = CustomerLedgerCalculator.calculate(listOf(m1), listOf(p1))
        assertEquals(0.0, result.outstanding, 0.01)
    }

    @Test
    fun editingBillAndRecomputingMatchesScratchComputation() {
        val m1 = memo("1", grandTotal = 4300.0, paidAmount = 0.0, createdAt = 100L)
        val m2 = memo("2", grandTotal = 175.0, paidAmount = 0.0, createdAt = 200L)
        val m3 = memo("3", grandTotal = 560.0, paidAmount = 0.0, createdAt = 300L)
        val p1 = CustomerPayment(id = "p1", amount = 4000.0, createdAt = 400L)

        // Simulate editing bill #2 note without changing amounts
        val editedM2 = m2.copy(notes = "updated note", updatedAt = 500L)
        val afterEdit = CustomerLedgerCalculator.calculate(listOf(m1, editedM2, m3), listOf(p1))
        val fromScratch = CustomerLedgerCalculator.calculate(listOf(m1, editedM2, m3), listOf(p1))
        assertEquals(1035.0, afterEdit.outstanding, 0.01)
        assertEquals(fromScratch.outstanding, afterEdit.outstanding, 0.01)
        assertEquals(fromScratch.totalPurchased, afterEdit.totalPurchased, 0.01)
        assertEquals(fromScratch.totalPaid, afterEdit.totalPaid, 0.01)
    }
}
