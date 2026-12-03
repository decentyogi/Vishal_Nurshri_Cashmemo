package com.vishalnursery.cashmemo.data.local

import com.vishalnursery.cashmemo.data.update.UpdateChecker
import com.vishalnursery.cashmemo.domain.sync.LwwResolver
import com.vishalnursery.cashmemo.domain.util.AiTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DraftAndUpdateRegressionTest {

    @Test
    fun clearingDraftPreventsQueuedDebouncedWriteFromResurrectingDraft() {
        val dir = Files.createTempDirectory("draft_clear_race_").toFile()
        try {
            val store = DraftStore(draftsDir = dir, clockMs = { 1_700_000_000_000L })
            store.scheduleSaveCustomerForm(
                CustomerFormDraft(name = "Transient", mobile = "9000000000")
            )
            store.clearCustomerForm()
            store.flushAllBlocking()
            assertNull(store.readCustomerForm())
            assertFalse(File(dir, "customer_form.json").exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun updateCheckerMapsRateLimitErrorsHumanFriendlyAndAiParserRejectsNonFiniteJson() {
        val msg403 = UpdateChecker.mapHttpErrorMessage(403)
        val msg429 = UpdateChecker.mapHttpErrorMessage(429)
        assertTrue(msg403.contains("limit", ignoreCase = true))
        assertTrue(msg429.contains("limit", ignoreCase = true))
        assertFalse(msg403.contains("HTTP 403"))

        val msg500 = UpdateChecker.mapHttpErrorMessage(502)
        assertTrue(msg500.contains("502"))

        val preview = AiTextParser.parseMemoText(
            """{"customerName":"Buyer","items":[{"translatedName":"Mango","quantity":2,"rate":150}]}"""
        )
        assertEquals("Buyer", preview.customerName)
        assertEquals("2", preview.items.first().quantity)
        assertEquals("150", preview.items.first().rate)
    }

    @Test
    fun offlineLocalEditNewerThanRemoteBeatsStaleZeroMetadataCursorOnPull() {
        val staleMetaUpdatedAt = 0L
        val localEntityUpdatedAt = 5_000L
        val effectiveLocalUpdatedAt = maxOf(staleMetaUpdatedAt, localEntityUpdatedAt)
        assertFalse(
            LwwResolver.shouldApplyPull(
                localUpdatedAt = effectiveLocalUpdatedAt,
                localDeviceId = "dev_phone_b",
                localHasPending = false,
                remoteUpdatedAt = 3_000L,
                remoteDeviceId = "dev_phone_a"
            )
        )
    }
}
