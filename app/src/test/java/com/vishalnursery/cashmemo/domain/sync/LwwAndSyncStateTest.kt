package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.ScanEngine
import com.vishalnursery.cashmemo.domain.util.CustomerLedgerCalculator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LwwAndSyncStateTest {

    @Test
    fun lwwTieBreaksDeterministicallyByDeviceId() {
        assertTrue(
            LwwResolver.shouldRemoteWin(
                localUpdatedAt = 5000L,
                localDeviceId = "dev_a",
                remoteUpdatedAt = 5000L,
                remoteDeviceId = "dev_b"
            )
        )
        assertFalse(
            LwwResolver.shouldRemoteWin(
                localUpdatedAt = 5000L,
                localDeviceId = "dev_b",
                remoteUpdatedAt = 5000L,
                remoteDeviceId = "dev_a"
            )
        )
        assertTrue(
            LwwResolver.shouldRemoteWin(
                localUpdatedAt = 4000L,
                localDeviceId = "dev_z",
                remoteUpdatedAt = 5000L,
                remoteDeviceId = "dev_a"
            )
        )
    }

    @Test
    fun tombstoneDeleteWinsOverOlderEditAndLosesToNewerEdit() = runBlocking {
        val store = FakeRemoteStore()
        val coordinator = SyncNumberingCoordinator(store)

        store.notes["note_1"] = RemoteEnvelope(
            id = "note_1",
            data = NoteDto(id = "note_1", title = "Stock alert", updatedAt = 1000L),
            updatedAt = 1000L,
            deleted = false,
            deviceId = "dev_a"
        )

        // Newer delete wins
        val deleteWins = coordinator.pushDeleteTombstoneWithLww(
            entityType = SyncEntityType.NOTE,
            docId = "note_1",
            deletedAt = 2000L,
            deviceId = "dev_b"
        ) { tx ->
            tx.setNote(
                "note_1",
                RemoteEnvelope(
                    id = "note_1",
                    data = null,
                    updatedAt = 2000L,
                    deleted = true,
                    deletedAt = 2000L,
                    deviceId = "dev_b"
                )
            )
        }
        assertEquals(PushOutcome.APPLIED, deleteWins)
        assertTrue(store.notes["note_1"]?.deleted == true)

        // Older edit cannot resurrect newer tombstone
        val staleUpsert = coordinator.pushUpsertWithLww(
            entityType = SyncEntityType.NOTE,
            docId = "note_1",
            localUpdatedAt = 1500L,
            deviceId = "dev_a"
        ) { tx ->
            tx.setNote(
                "note_1",
                RemoteEnvelope(
                    id = "note_1",
                    data = NoteDto(id = "note_1", title = "Stale edit", updatedAt = 1500L),
                    updatedAt = 1500L,
                    deleted = false,
                    deviceId = "dev_a"
                )
            )
        }
        assertEquals(PushOutcome.DROPPED_REMOTE_WINS, staleUpsert)
        assertTrue(store.notes["note_1"]?.deleted == true)

        // Pull apply accepts newer tombstone over older synced local record
        assertTrue(
            LwwResolver.shouldApplyPull(
                localUpdatedAt = 1000L,
                localDeviceId = "dev_a",
                localHasPending = false,
                remoteUpdatedAt = 2000L,
                remoteDeviceId = "dev_b"
            )
        )
    }

    @Test
    fun countersMergeNeverGoesBackwards() {
        assertEquals(1025L, LwwResolver.resolveMergedCounter(localCounter = 1025L, serverCounter = 1018L))
        assertEquals(1030L, LwwResolver.resolveMergedCounter(localCounter = 1018L, serverCounter = 1030L))
    }

    @Test
    fun derivedCustomerLedgerTotalsAreStrippedOnUploadAndNeverTrustedOnPull() {
        val localOutgoing = CustomerDto(
            id = "cust_1",
            name = "Customer A",
            phoneNumber = "0000000001",
            address = "Plot 12",
            outstandingBalance = 2500.0,
            totalPurchased = 5000.0,
            totalPaid = 2500.0,
            lastPromiseNote = "Next week",
            lastTransactionAt = 5000L,
            createdAt = 1000L
        )
        val sanitized = LwwResolver.sanitizeCustomerForRemote(localOutgoing)
        assertEquals(0.0, sanitized.outstandingBalance, 0.0)
        assertEquals(0.0, sanitized.totalPurchased, 0.0)
        assertEquals(0.0, sanitized.totalPaid, 0.0)
        assertEquals("", sanitized.lastPromiseNote)
        assertEquals(0L, sanitized.lastTransactionAt)

        // Even if remote has tampered/stale totals, merge preserves local identity/derived until calculator runs
        val remoteWithBogusTotals = CustomerDto(
            id = "cust_1",
            name = "Customer A Updated",
            phoneNumber = "0000000001",
            address = "New Address",
            outstandingBalance = 999999.0,
            totalPurchased = 999999.0,
            totalPaid = 0.0,
            lastPromiseNote = "Bogus",
            lastTransactionAt = 999999L,
            createdAt = 1000L
        )
        val merged = LwwResolver.mergeRemoteCustomerPreservingDerived(
            remote = remoteWithBogusTotals,
            existingLocal = localOutgoing
        )
        assertEquals("Customer A Updated", merged.name)
        assertEquals("New Address", merged.address)
        assertEquals(2500.0, merged.outstandingBalance, 0.01)

        // Then local CustomerLedgerCalculator recomputes exact due from bills + payments
        val recomputed = CustomerLedgerCalculator.calculate(
            memos = listOf(
                CashMemo(
                    id = "m1",
                    memoNumber = "1001",
                    grandTotal = 1800.0,
                    subtotal = 1800.0,
                    paidAmount = 300.0,
                    balanceDue = 1500.0,
                    createdAt = 100L,
                    updatedAt = 100L
                )
            ),
            payments = listOf(
                CustomerPayment(id = "p1", amount = 500.0, createdAt = 200L)
            )
        )
        assertEquals(1000.0, recomputed.outstanding, 0.01)
        assertEquals(1800.0, recomputed.totalPurchased, 0.01)
        assertEquals(800.0, recomputed.totalPaid, 0.01)
    }

    @Test
    fun shopSettingsSyncExcludesDeviceLocalSecretsAndPreferences() {
        val deviceLocal = BusinessSettings(
            shopNameEnglish = "Test Shop",
            geminiApiKey = "secret-device-api-key",
            geminiModel = "gemini-2.5-flash",
            serverBaseUrl = "http://192.168.1.50:5000",
            autoSyncEnabled = true,
            nextMemoNumber = 1055,
            nextOrderNumber = 122,
            billExportLayout = BillExportLayout.MODERN_RECEIPT,
            scanEngine = ScanEngine.OTHER_AI,
            upiVpa = "local@upi"
        )
        val remoteShop = deviceLocal.copy(
            shopNameEnglish = "Test Shop Updated",
            upiVpa = "shop@upi",
            termsNote = "Updated footer greeting"
        ).toShopSettings()

        val merged = remoteShop.mergeInto(deviceLocal)
        assertEquals("Test Shop Updated", merged.shopNameEnglish)
        assertEquals("shop@upi", merged.upiVpa)
        assertEquals("Updated footer greeting", merged.termsNote)
        // Device-local keys stay completely untouched:
        assertEquals("secret-device-api-key", merged.geminiApiKey)
        assertEquals("http://192.168.1.50:5000", merged.serverBaseUrl)
        assertEquals(true, merged.autoSyncEnabled)
        assertEquals(1055, merged.nextMemoNumber)
        assertEquals(122, merged.nextOrderNumber)
        assertEquals(BillExportLayout.MODERN_RECEIPT, merged.billExportLayout)
        assertEquals(ScanEngine.OTHER_AI, merged.scanEngine)
    }

    @Test
    fun legacyRecordMatcherMatchesContentForJoinDeduplication() {
        val localBills = listOf(
            CashMemo(
                id = "local_temp_1",
                memoNumber = "1010",
                date = "29-11-2026",
                customerName = "Customer A"
            )
        )
        val matched = LegacyRecordMatcher.findMatchingBill(
            BillDto(
                id = "server_uuid_9",
                memoNumber = "1010",
                date = "29-11-2026",
                customerName = "customer a",
                memoType = "CASH"
            ),
            localBills
        )
        assertEquals("local_temp_1", matched?.id)

        val rateMatch = LegacyRecordMatcher.findMatchingPlantRate(
            PlantRateDto(id = "remote_r", name = "Sample Item"),
            listOf(com.vishalnursery.cashmemo.domain.model.PlantRate(id = "local_r", name = "sample item"))
        )
        assertEquals("local_r", rateMatch?.id)
    }
}
