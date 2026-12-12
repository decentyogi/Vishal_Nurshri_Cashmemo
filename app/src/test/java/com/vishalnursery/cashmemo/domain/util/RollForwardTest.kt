package com.vishalnursery.cashmemo.domain.util

import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.round2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RollForwardTest {

    private fun cashMemo(
        id: String,
        memoNumber: String = id,
        customerName: String = "Sample Buyer",
        customerMobile: String = "9000000001",
        grandTotal: Double,
        previousDues: Double = 0.0,
        paidAmount: Double = 0.0,
        laterPaid: Double = 0.0,
        createdAt: Long,
        memoType: MemoType = MemoType.CASH
    ): CashMemo {
        val balanceDue = round2(maxOf(0.0, grandTotal + previousDues - paidAmount))
        return CashMemo(
            id = id,
            memoNumber = memoNumber,
            customerName = customerName,
            customerMobile = customerMobile,
            grandTotal = grandTotal,
            subtotal = grandTotal,
            previousDues = previousDues,
            paidAmount = paidAmount,
            balanceDue = balanceDue,
            laterPaid = laterPaid,
            createdAt = createdAt,
            memoType = memoType
        )
    }

    @Test
    fun noLaterBillReturnsEmptyMap() {
        val b1 = cashMemo("101", grandTotal = 2059.0, paidAmount = 1350.0, createdAt = 100L)
        assertTrue(RollForward.computeForCustomer(listOf(b1)).isEmpty())
    }

    @Test
    fun laterBillWithoutPreviousDuesDoesNotRollForwardEarlierBill() {
        val b1 = cashMemo("101", grandTotal = 2059.0, paidAmount = 1350.0, createdAt = 100L)
        val b2 = cashMemo("102", grandTotal = 500.0, previousDues = 0.0, paidAmount = 0.0, createdAt = 200L)
        assertTrue(RollForward.computeForCustomer(listOf(b1, b2)).isEmpty())
        assertEquals(listOf("101", "102"), PaymentAllocator.findOpenBills(listOf(b1, b2)).map { it.id })
    }

    @Test
    fun laterBillWithPreviousDuesRollsForwardEarlierDueBillAndMapsToTarget() {
        val a = cashMemo("id_a", memoNumber = "1038", grandTotal = 2059.0, paidAmount = 1350.0, createdAt = 100L)
        val b = cashMemo("id_b", memoNumber = "1039", grandTotal = 2180.0, previousDues = 709.0, paidAmount = 2309.0, createdAt = 200L)
        val alreadyPaid = cashMemo("id_paid", memoNumber = "1035", grandTotal = 500.0, paidAmount = 500.0, createdAt = 50L)

        val targets = RollForward.computeForCustomer(listOf(a, b, alreadyPaid))
        assertEquals(RollForwardTarget("id_b", "1039"), targets["id_a"])
        assertNull(targets["id_b"])
        assertNull(targets["id_paid"])

        // PaymentAllocator never offers a rolled-forward bill
        assertEquals(listOf("id_b"), PaymentAllocator.findOpenBills(listOf(a, b, alreadyPaid)).map { it.id })
    }

    @Test
    fun chainAtoBtoCMapsEachToEarliestSubsequentCarryForwardBill() {
        val a = cashMemo("A", memoNumber = "1001", grandTotal = 1000.0, paidAmount = 0.0, createdAt = 100L)
        val b = cashMemo("B", memoNumber = "1002", grandTotal = 500.0, previousDues = 1000.0, paidAmount = 0.0, createdAt = 200L)
        val c = cashMemo("C", memoNumber = "1003", grandTotal = 200.0, previousDues = 1500.0, paidAmount = 1200.0, createdAt = 300L)

        val targets = RollForward.computeForCustomer(listOf(a, b, c))
        assertEquals(RollForwardTarget("B", "1002"), targets["A"])
        assertEquals(RollForwardTarget("C", "1003"), targets["B"])
        assertNull(targets["C"])
        assertEquals(listOf("C"), PaymentAllocator.findOpenBills(listOf(a, b, c)).map { it.id })
    }

    @Test
    fun backdatedBillOrEqualTimestampUsesNumericMemoNumberTieBreak() {
        // Equal timestamps: #999 before #1000 even under numeric vs string comparison
        val older = cashMemo("m999", memoNumber = "999", grandTotal = 800.0, paidAmount = 300.0, createdAt = 500L)
        val newer = cashMemo("m1000", memoNumber = "1000", grandTotal = 400.0, previousDues = 500.0, paidAmount = 0.0, createdAt = 500L)

        val targets = RollForward.computeForCustomer(listOf(newer, older))
        assertEquals(RollForwardTarget("m1000", "1000"), targets["m999"])
        assertNull(targets["m1000"])
    }

    @Test
    fun deletingOrRemovingPreviousDuesFromLaterBillRestoresEarlierDueAutomatically() {
        val a = cashMemo("A", memoNumber = "1038", grandTotal = 2059.0, paidAmount = 1350.0, createdAt = 100L)
        val b = cashMemo("B", memoNumber = "1039", grandTotal = 2180.0, previousDues = 709.0, paidAmount = 2309.0, createdAt = 200L)

        assertTrue("A" in RollForward.computeForCustomer(listOf(a, b)))

        // Simulating deletion of B
        assertTrue(RollForward.computeForCustomer(listOf(a)).isEmpty())
        assertEquals(listOf("A"), PaymentAllocator.findOpenBills(listOf(a)).map { it.id })

        // Simulating editing B to remove its previousDues
        val bEdited = b.copy(previousDues = 0.0, balanceDue = 0.0)
        assertTrue(RollForward.computeForCustomer(listOf(a, bEdited)).isEmpty())
        assertEquals(listOf("A"), PaymentAllocator.findOpenBills(listOf(a, bEdited)).map { it.id })
    }

    @Test
    fun ordersAreIgnoredAndNeitherCarriedNorCarryTargets() {
        val cash = cashMemo("C1", memoNumber = "1010", grandTotal = 1000.0, paidAmount = 200.0, createdAt = 100L)
        val order = cashMemo(
            "O1",
            memoNumber = "O-55",
            grandTotal = 500.0,
            previousDues = 800.0,
            paidAmount = 0.0,
            createdAt = 200L,
            memoType = MemoType.ORDER
        )
        val laterCash = cashMemo("C2", memoNumber = "1011", grandTotal = 300.0, previousDues = 800.0, paidAmount = 500.0, createdAt = 300L)

        val targets = RollForward.computeForCustomer(listOf(cash, order, laterCash))
        assertEquals(RollForwardTarget("C2", "1011"), targets["C1"])
        assertNull(targets["O1"])
        assertFalse(RollForward.isBillPendingDue(order, targets))
    }

    @Test
    fun historyPendingStatsEqualSumOfPerCustomerOutstandingWhenMatchingCustomerProfiles() {
        val custA = CustomerProfile(id = "cA", name = "Buyer One", phoneNumber = "9000000001")
        val custB = CustomerProfile(id = "cB", name = "Buyer Two", phoneNumber = "9000000002")

        // CustA: bill 1 due 709, bill 2 carries 709 -> bill 2 due 580
        val a1 = cashMemo("a1", "1038", "Buyer One", "9000000001", grandTotal = 2059.0, paidAmount = 1350.0, createdAt = 100L)
        val a2 = cashMemo("a2", "1039", "Buyer One Alt", "9000000001", grandTotal = 2180.0, previousDues = 709.0, paidAmount = 2309.0, createdAt = 200L)
        // CustB: bill 1 due 400 (not carried forward), matched by name without phone on memo 1
        val b1 = cashMemo("b1", "1040", "buyer two", "", grandTotal = 900.0, paidAmount = 500.0, createdAt = 150L)
        val b2 = cashMemo("b2", "1041", "Buyer Two", "9000000002", grandTotal = 300.0, previousDues = 400.0, paidAmount = 450.0, createdAt = 250L)

        val allMemos = listOf(a1, a2, b1, b2)
        val customers = listOf(custA, custB)
        val across = RollForward.computeAcrossMemos(allMemos, customers)

        // Profile identity matching must produce identical carry targets in History
        assertEquals(RollForwardTarget("a2", "1039"), across["a1"])
        assertEquals(RollForwardTarget("b2", "1041"), across["b1"])

        val historyPendingSum = round2(allMemos.sumOf { RollForward.effectiveDueOf(it, across) })
        val customerAOut = CustomerLedgerCalculator.calculate(listOf(a1, a2), emptyList()).outstanding
        val customerBOut = CustomerLedgerCalculator.calculate(listOf(b1, b2), emptyList()).outstanding
        assertEquals(round2(customerAOut + customerBOut), historyPendingSum, 0.01)
        assertEquals(830.0, historyPendingSum, 0.01) // 580 + 250
    }
}
