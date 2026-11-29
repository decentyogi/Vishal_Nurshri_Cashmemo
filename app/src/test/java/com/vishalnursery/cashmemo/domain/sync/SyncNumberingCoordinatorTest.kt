package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncNumberingCoordinatorTest {

    private fun testBill(id: String, number: String = ""): BillDto = BillDto(
        id = id,
        memoNumber = number,
        date = "2026-11-29",
        customerName = "Walk-in Buyer",
        grandTotal = 500.0,
        paidAmount = 500.0,
        balanceDue = 0.0,
        memoType = "CASH"
    )

    @Test
    fun autoClaimInitializesCounterAndCreatesClaimDoc() = runBlocking {
        val store = FakeRemoteStore()
        val coordinator = SyncNumberingCoordinator(store)

        val result = coordinator.claimNumberAndSave(
            bill = testBill("bill_a"),
            series = NumberSeries.CASH,
            mode = NumberMode.Auto,
            deviceId = "dev_1",
            localUpdatedAt = 1000L,
            initialLocalCounters = RemoteCounters(nextMemoNo = 1017L, nextOrderNo = 101L),
            expectedUiNumber = 1017L
        )

        assertEquals(ClaimResult.Saved(number = 1017L, wasBumped = false), result)
        assertEquals(1018L, store.counters?.nextMemoNo)
        assertEquals("bill_a", store.claims["cash_1017"]?.billId)
        assertEquals("1017", store.bills["bill_a"]?.data?.memoNumber)
    }

    @Test
    fun autoClaimBumpsWhenAnotherDeviceClaimedPreviousNumberFirst() = runBlocking {
        val store = FakeRemoteStore().apply {
            counters = RemoteCounters(nextMemoNo = 1017L, nextOrderNo = 101L)
        }
        val coordinator = SyncNumberingCoordinator(store)

        val resA = coordinator.claimNumberAndSave(
            bill = testBill("bill_a"),
            series = NumberSeries.CASH,
            mode = NumberMode.Auto,
            deviceId = "dev_a",
            localUpdatedAt = 1000L,
            initialLocalCounters = RemoteCounters(),
            expectedUiNumber = 1017L
        )
        val resB = coordinator.claimNumberAndSave(
            bill = testBill("bill_b"),
            series = NumberSeries.CASH,
            mode = NumberMode.Auto,
            deviceId = "dev_b",
            localUpdatedAt = 1005L,
            initialLocalCounters = RemoteCounters(),
            expectedUiNumber = 1017L
        )

        assertEquals(ClaimResult.Saved(number = 1017L, wasBumped = false), resA)
        assertEquals(ClaimResult.Saved(number = 1018L, wasBumped = true), resB)
        assertEquals(1019L, store.counters?.nextMemoNo)
        assertEquals("bill_a", store.claims["cash_1017"]?.billId)
        assertEquals("bill_b", store.claims["cash_1018"]?.billId)
    }

    @Test
    fun exactClaimReturnsTakenWithoutOverwritingExistingOwner() = runBlocking {
        val store = FakeRemoteStore().apply {
            counters = RemoteCounters(nextMemoNo = 1017L)
        }
        val coordinator = SyncNumberingCoordinator(store)

        coordinator.claimNumberAndSave(
            bill = testBill("bill_a"),
            series = NumberSeries.CASH,
            mode = NumberMode.Exact(1017L),
            deviceId = "dev_a",
            localUpdatedAt = 1000L,
            initialLocalCounters = RemoteCounters()
        )

        val resB = coordinator.claimNumberAndSave(
            bill = testBill("bill_b"),
            series = NumberSeries.CASH,
            mode = NumberMode.Exact(1017L),
            deviceId = "dev_b",
            localUpdatedAt = 2000L,
            initialLocalCounters = RemoteCounters()
        )

        assertTrue(resB is ClaimResult.Taken)
        val taken = resB as ClaimResult.Taken
        assertEquals(1017L, taken.requested)
        assertEquals(1018L, taken.suggestion)
        assertEquals("dev_a", taken.claimedByDeviceId)
        assertEquals("bill_a", store.claims["cash_1017"]?.billId)
        assertFalse(store.bills.containsKey("bill_b"))
    }

    @Test
    fun idempotentRetryOnAutoAndExactNeverBurnsSecondNumber() = runBlocking {
        val store = FakeRemoteStore().apply {
            counters = RemoteCounters(nextMemoNo = 1017L)
        }
        val coordinator = SyncNumberingCoordinator(store)

        val first = coordinator.claimNumberAndSave(
            bill = testBill("bill_retry"),
            series = NumberSeries.CASH,
            mode = NumberMode.Auto,
            deviceId = "dev_a",
            localUpdatedAt = 1000L,
            initialLocalCounters = RemoteCounters(),
            expectedUiNumber = 1017L
        )
        val retryAuto = coordinator.claimNumberAndSave(
            bill = testBill("bill_retry"),
            series = NumberSeries.CASH,
            mode = NumberMode.Auto,
            deviceId = "dev_a",
            localUpdatedAt = 1001L,
            initialLocalCounters = RemoteCounters(),
            expectedUiNumber = 1017L
        )
        val retryExact = coordinator.claimNumberAndSave(
            bill = testBill("bill_retry", number = "1017"),
            series = NumberSeries.CASH,
            mode = NumberMode.Exact(1017L),
            deviceId = "dev_a",
            localUpdatedAt = 1002L,
            initialLocalCounters = RemoteCounters()
        )

        assertEquals(ClaimResult.Saved(1017L, false), first)
        assertEquals(ClaimResult.Saved(1017L, false), retryAuto)
        assertEquals(ClaimResult.Saved(1017L, false), retryExact)
        assertEquals(1018L, store.counters?.nextMemoNo)
        assertEquals(1, store.claims.size)
    }

    @Test
    fun offlineProvisionalExactFlushDetectsConflictWhenTakenRemotely() = runBlocking {
        val store = FakeRemoteStore().apply {
            counters = RemoteCounters(nextMemoNo = 1017L)
        }
        val coordinator = SyncNumberingCoordinator(store)

        // Device A saves online at 1017
        val resA = coordinator.claimNumberAndSave(
            bill = testBill("bill_online"),
            series = NumberSeries.CASH,
            mode = NumberMode.Auto,
            deviceId = "dev_a",
            localUpdatedAt = 1000L,
            initialLocalCounters = RemoteCounters()
        )
        assertEquals(ClaimResult.Saved(1017L, false), resA)

        // Device B had saved offline bill_offline as provisional #1017; outbox flushes using Exact(1017)
        val flushResult = coordinator.claimNumberAndSave(
            bill = testBill("bill_offline", number = "1017"),
            series = NumberSeries.CASH,
            mode = NumberMode.Exact(1017L),
            deviceId = "dev_b",
            localUpdatedAt = 1010L,
            initialLocalCounters = RemoteCounters(),
            expectedUiNumber = 1017L
        )

        assertTrue(flushResult is ClaimResult.Taken)
        assertEquals(1018L, (flushResult as ClaimResult.Taken).suggestion)
        // Resolving conflict using suggested 1018 claims cleanly
        val resolved = coordinator.claimNumberAndSave(
            bill = testBill("bill_offline", number = "1018"),
            series = NumberSeries.CASH,
            mode = NumberMode.Exact(1018L),
            deviceId = "dev_b",
            localUpdatedAt = 1020L,
            initialLocalCounters = RemoteCounters()
        )
        assertEquals(ClaimResult.Saved(1018L, false), resolved)
        assertNotNull(store.bills["bill_offline"])
        assertEquals(1019L, store.counters?.nextMemoNo)
    }

    @Test
    fun cashAndOrderNumberSeriesStayIndependent() = runBlocking {
        val store = FakeRemoteStore().apply {
            counters = RemoteCounters(nextMemoNo = 1005L, nextOrderNo = 105L)
        }
        val coordinator = SyncNumberingCoordinator(store)

        val orderRes = coordinator.claimNumberAndSave(
            bill = testBill("ord_1").copy(memoType = "ORDER"),
            series = NumberSeries.ORDER,
            mode = NumberMode.Auto,
            deviceId = "dev_a",
            localUpdatedAt = 1000L,
            initialLocalCounters = RemoteCounters()
        )

        assertEquals(ClaimResult.Saved(105L, false), orderRes)
        assertEquals(1005L, store.counters?.nextMemoNo)
        assertEquals(106L, store.counters?.nextOrderNo)
        assertEquals("ord_1", store.claims["order_105"]?.billId)
    }
}
