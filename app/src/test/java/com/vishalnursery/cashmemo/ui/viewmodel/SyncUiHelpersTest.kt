package com.vishalnursery.cashmemo.ui.viewmodel

import com.vishalnursery.cashmemo.domain.sync.BillSyncBadge
import com.vishalnursery.cashmemo.domain.sync.BillSyncMetaUi
import com.vishalnursery.cashmemo.domain.sync.ConflictBillInfo
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.NumberState
import com.vishalnursery.cashmemo.domain.sync.SyncAuthState
import com.vishalnursery.cashmemo.domain.sync.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncUiHelpersTest {

    @Test
    fun syncIsOffAndFieldsStartEmptyByDefault() {
        val state = CashmemoUiState()
        assertFalse(state.centralSync.syncEnabled)
        assertEquals(SyncAuthState.SignedOut, state.centralSync.authState)
        assertEquals(SyncStatus.Off, state.centralSync.status)
        assertEquals(0, state.centralSync.pendingCount)
        assertTrue(state.centralSync.conflicts.isEmpty())
        assertFalse(state.editor.numberTouchedByUser)
        assertFalse(state.editor.isSavingMemo)
    }

    @Test
    fun conflictBillInfoAndBadgeModelsRetainOtherOwnerMetadata() {
        val badge = BillSyncMetaUi(
            billId = "bill_1",
            badge = BillSyncBadge.DUPLICATE,
            claimOwner = "dev_2",
            numberState = NumberState.CONFLICT
        )
        val conflict = ConflictBillInfo(
            billId = "bill_1",
            memoNumber = "1020",
            series = NumberSeries.CASH,
            customerName = "Customer Two",
            date = "29/11/2026",
            grandTotal = 900.0,
            numberState = badge.numberState,
            claimedBy = badge.claimOwner,
            suggestedNumber = 1021L,
            otherCustomerName = "Customer One",
            otherDate = "28/11/2026"
        )
        assertEquals(BillSyncBadge.DUPLICATE, badge.badge)
        assertEquals("Customer One", conflict.otherCustomerName)
        assertEquals("28/11/2026", conflict.otherDate)
        assertEquals(1021L, conflict.suggestedNumber)
    }
}
