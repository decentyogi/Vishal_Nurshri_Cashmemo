package com.vishalnursery.cashmemo.data.repository

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.vishalnursery.cashmemo.data.local.DraftStore
import com.vishalnursery.cashmemo.data.local.SettingsDataStore
import com.vishalnursery.cashmemo.data.local.SettingsFormDraft
import com.vishalnursery.cashmemo.data.remote.dto.BackupPayloadDto
import com.vishalnursery.cashmemo.data.remote.dto.SettingsDto
import com.vishalnursery.cashmemo.data.sync.FirestoreMapConverter
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.sync.RemoteEnvelope
import com.vishalnursery.cashmemo.domain.sync.ShopSettings
import com.vishalnursery.cashmemo.domain.sync.toShopSettings
import com.vishalnursery.cashmemo.domain.util.BillPagination
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PaginationSettingsAndSyncTest {

    private val gson = Gson()

    @Test
    fun settingsDataStorePersistsClampsAndClearsItemsPerPage() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)

        val initial = store.getSettingsOnce()
        assertNull(initial.itemsPerPage)
        assertTrue(initial.askItemsPerPageOnExport)

        store.saveSettings(
            initial.copy(
                billExportLayout = BillExportLayout.CLASSIC_NURSERY,
                itemsPerPage = 999,
                askItemsPerPageOnExport = false
            )
        )
        val afterSet = store.getSettingsOnce()
        assertEquals(BillPagination.MAX_ITEMS_PER_PAGE, afterSet.itemsPerPage)
        assertFalse(afterSet.askItemsPerPageOnExport)

        // Resetting to null must clear the stored override cleanly
        store.saveSettings(afterSet.copy(itemsPerPage = null, askItemsPerPageOnExport = true))
        val afterReset = store.getSettingsOnce()
        assertNull(afterReset.itemsPerPage)
        assertTrue(afterReset.askItemsPerPageOnExport)
    }

    @Test
    fun settingsFormDraftPreservesResetToNullAndAskFlagAcrossLegacyPayloads() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = DraftStore(context)
        val base = BusinessSettings(itemsPerPage = 17, askItemsPerPageOnExport = true)

        val draftWithResetAndToggle = SettingsFormDraft.fromSettings(
            s = base.copy(itemsPerPage = null, askItemsPerPageOnExport = false),
            nextMemoText = "1001",
            savedAtMs = System.currentTimeMillis()
        )
        store.scheduleSaveSettingsForm(draftWithResetAndToggle)
        store.flushAllBlocking()

        val restored = store.readSettingsForm()
        val overlaid = restored!!.overlayOn(base)
        assertNull(overlaid.itemsPerPage)
        assertFalse(overlaid.askItemsPerPageOnExport)

        // Legacy SettingsFormDraft JSON lacking askItemsPerPageOnExport must NOT flip default true -> false
        val legacyJson = """{"shopNameEnglish":"Vishal Nursery","savedAtMs":${System.currentTimeMillis()}}"""
        val legacyDraft = gson.fromJson(legacyJson, SettingsFormDraft::class.java)
        val mergedLegacy = legacyDraft.overlayOn(BusinessSettings(askItemsPerPageOnExport = true))
        assertTrue(mergedLegacy.askItemsPerPageOnExport)
        assertNull(mergedLegacy.itemsPerPage)

        store.clearSettingsForm()
    }

    @Test
    fun shopSettingsAndFirestoreMapConverterRoundTripOptionalPaginationFields() {
        val converter = FirestoreMapConverter(gson)

        val withValue = BusinessSettings(itemsPerPage = 16, askItemsPerPageOnExport = false)
        val mapWith = converter.shopSettingsToMap(
            RemoteEnvelope(id = "shop", data = withValue.toShopSettings(), updatedAt = 100L, deviceId = "dev1")
        )
        assertEquals(16L, mapWith["itemsPerPage"])
        assertEquals(false, mapWith["askItemsPerPageOnExport"])

        // When null, Firestore map omits itemsPerPage so old app versions ignore or unset cleans doc
        val withoutValue = BusinessSettings(itemsPerPage = null, askItemsPerPageOnExport = true)
        val mapWithout = converter.shopSettingsToMap(
            RemoteEnvelope(id = "shop", data = withoutValue.toShopSettings(), updatedAt = 200L, deviceId = "dev1")
        )
        assertFalse(mapWithout.containsKey("itemsPerPage"))

        // Remote merge sets explicit value, and remote null clears it back to layout default
        val local = BusinessSettings(itemsPerPage = 16, askItemsPerPageOnExport = true)
        val remoteWith = ShopSettings(itemsPerPage = 18, askItemsPerPageOnExport = false)
        val mergedWith = remoteWith.mergeInto(local)
        assertEquals(18, mergedWith.itemsPerPage)
        assertFalse(mergedWith.askItemsPerPageOnExport)

        val legacyRemoteMissing = gson.fromJson("""{"shopNameEnglish":"Shop"}""", ShopSettings::class.java)
        val mergedMissing = legacyRemoteMissing.mergeInto(mergedWith)
        assertNull(mergedMissing.itemsPerPage)
        assertFalse(mergedMissing.askItemsPerPageOnExport)
    }

    @Test
    fun backupImportTolerantlyClampsOrIgnoresInvalidItemsPerPage() {
        val base = BusinessSettings(itemsPerPage = 16, askItemsPerPageOnExport = true)

        val tooHigh = parseValidatedBackupJson(
            gson,
            """{"version":7,"settings":{"shopNameEnglish":"S","itemsPerPage":999,"askItemsPerPageOnExport":false},"bills":[]}"""
        )
        val mergedHigh = tooHigh.settings!!.mergeInto(base)
        assertEquals(BillPagination.MAX_ITEMS_PER_PAGE, mergedHigh.itemsPerPage)
        assertFalse(mergedHigh.askItemsPerPageOnExport)

        val tooLow = parseValidatedBackupJson(
            gson,
            """{"version":7,"settings":{"shopNameEnglish":"S","itemsPerPage":-4},"bills":[]}"""
        )
        assertEquals(BillPagination.MIN_ITEMS_PER_PAGE, tooLow.settings!!.mergeInto(base).itemsPerPage)

        // Malformed string / huge scientific notation / object must never crash
        val corruptJson = """
            {
              "version": 7,
              "settings": {
                "shopNameEnglish": "S",
                "itemsPerPage": "not-a-number",
                "askItemsPerPageOnExport": "not-a-bool"
              },
              "bills": []
            }
        """.trimIndent()
        val parsedCorrupt = parseValidatedBackupJson(gson, corruptJson)
        val mergedCorrupt = parsedCorrupt.settings!!.mergeInto(base)
        assertNull(mergedCorrupt.itemsPerPage)
        assertTrue(mergedCorrupt.askItemsPerPageOnExport)

        val overflowJson = """{"version":7,"settings":{"itemsPerPage":1e30},"bills":[]}"""
        val parsedOverflow = parseValidatedBackupJson(gson, overflowJson)
        assertEquals(BillPagination.MAX_ITEMS_PER_PAGE, parsedOverflow.settings!!.mergeInto(base).itemsPerPage)
    }

    @Test
    fun dtoRoundTripCarriesItemsPerPageWithoutBreakingLegacyDefaults() {
        val dto = BusinessSettings(itemsPerPage = 17, askItemsPerPageOnExport = false).toDto()
        val merged = dto.mergeInto(BusinessSettings())
        assertEquals(17, merged.itemsPerPage)
        assertFalse(merged.askItemsPerPageOnExport)

        val legacyDto = gson.fromJson("""{"shopNameEnglish":"S"}""", SettingsDto::class.java)
        val mergedFromLegacy = legacyDto.mergeInto(BusinessSettings(itemsPerPage = 16, askItemsPerPageOnExport = true))
        assertNull(mergedFromLegacy.itemsPerPage)
        assertTrue(mergedFromLegacy.askItemsPerPageOnExport)
    }
}
