package com.vishalnursery.cashmemo.data.local

import com.google.gson.Gson
import com.vishalnursery.cashmemo.domain.model.AiExtractedItem
import com.vishalnursery.cashmemo.domain.model.AiScanPreview
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.DiscountType
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import com.vishalnursery.cashmemo.domain.model.TodoPriority
import com.vishalnursery.cashmemo.domain.util.ParsedRateRow
import com.vishalnursery.cashmemo.ui.viewmodel.AppDestination
import com.vishalnursery.cashmemo.ui.viewmodel.EditorUiState
import com.vishalnursery.cashmemo.ui.viewmodel.RateLink
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DraftStoreTest {

    private lateinit var tempDir: File
    private var nowMs: Long = 1_700_000_000_000L
    private lateinit var store: DraftStore

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("draft_store_test_").toFile()
        nowMs = 1_700_000_000_000L
        store = DraftStore(draftsDir = tempDir, clockMs = { nowMs })
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun editorDraftRoundTripsAllFieldsAndClearsCleanly() {
        val original = EditorUiState(
            editingMemoId = "memo_1",
            memoType = MemoType.ORDER,
            orderStatus = OrderStatus.PENDING,
            memoNumber = "42",
            date = "12/12/2026",
            dueDate = "18/12/2026",
            customerName = "Sample Customer",
            customerMobile = "9000000000",
            customerAddress = "Sample Village",
            items = listOf(
                MemoItem(id = "i1", serialNo = 1, description = "Mango / आम", quantity = 5.0, rate = 120.0)
            ),
            discountText = "50",
            discountType = DiscountType.AMOUNT,
            taxPercentageText = "5",
            previousDuesText = "100",
            paidAmountText = "300",
            hasCustomPayment = true,
            paymentMethod = "Online",
            paymentStatusNote = "Advance Received",
            isWholesaleMode = true,
            tierTouchedByUser = true,
            rateLinks = mapOf("i1" to RateLink(plantRateId = "p1", customRate = true)),
            numberTouchedByUser = true,
            originalSavedMemoNumber = "42"
        )

        val draft = EditorDraft.fromEditorUiState(original, savedAtMs = nowMs)
        assertTrue(draft.hasUserContent())
        store.saveEditorNow(draft)

        val restored = store.readEditor()
        assertNotNull(restored)
        val restoredUi = restored!!.toEditorUiState()
        assertEquals("memo_1", restoredUi.editingMemoId)
        assertEquals(MemoType.ORDER, restoredUi.memoType)
        assertEquals("42", restoredUi.memoNumber)
        assertTrue(restoredUi.numberTouchedByUser)
        assertEquals("Sample Customer", restoredUi.customerName)
        assertEquals(1, restoredUi.items.size)
        assertEquals("Mango / आम", restoredUi.items.first().description)
        assertEquals(600.0, restoredUi.items.first().amount, 0.001)
        assertEquals("p1", restoredUi.rateLinks["i1"]?.plantRateId)
        assertTrue(restoredUi.rateLinks["i1"]?.customRate == true)

        store.clearEditor()
        assertNull(store.readEditor())
    }

    @Test
    fun blankEditorDraftIsNotPersistedAsPhantomDraft() {
        val blank = EditorDraft.fromEditorUiState(
            EditorUiState(memoNumber = "1001", numberTouchedByUser = false),
            savedAtMs = nowMs
        )
        assertFalse(blank.hasUserContent())
        store.saveEditorNow(blank)
        assertNull(store.readEditor())
        assertFalse(File(tempDir, "editor.json").exists())
    }

    @Test
    fun navigationAndDialogDraftsFlushAndRoundTripSynchronously() {
        store.scheduleSaveNavigation(
            NavigationDraft(
                activeDestinationName = AppDestination.LEDGER.name,
                historyTab = 1,
                ledgerTab = 1,
                notesTab = 1,
                selectedCustomerId = "cust_7"
            )
        )
        store.scheduleSaveCustomerForm(CustomerFormDraft(name = "Sample Nursery", mobile = "9111111111", address = "District Road"))
        store.scheduleSavePlantRateForm(PlantRateFormDraft(name = "Ashoka", category = "Timber", wholesalePrice = "60", retailPrice = "90"))
        store.scheduleSaveSettleDue(SettleDueDraft(customerId = "cust_7", amountText = "250", method = "Online", selectedBillIds = listOf("b1", "b2")))
        store.scheduleSaveBillPaymentDraft(
            BillPaymentConfirmDraft(
                customerId = "cust_7",
                billId = "b2",
                billNumber = "1039",
                amountText = "580",
                pendingPaymentId = "pay_draft_1"
            )
        )
        store.scheduleSaveNoteForm(NoteFormDraft(title = "Stock Check", body = "Check grafts", isPinned = true))
        store.scheduleSaveTodoForm(TodoFormDraft(title = "Dispatch Order", dueDate = "20/12/2026", priorityName = TodoPriority.HIGH.name))
        store.scheduleSaveScannerDialog(
            ScannerDialogDraft(
                isAiPasteOpen = false,
                pendingAiReview = AiScanPreview(items = listOf(AiExtractedItem(translatedName = "Guava", quantity = "3", rate = "80")))
            )
        )
        store.scheduleSaveRateImportDialog(
            RateImportDialogDraft(
                isPasteOpen = false,
                pendingRows = listOf(ParsedRateRow(id = "r1", name = "Neem", retailPrice = 50.0, wholesalePrice = 30.0)),
                selectedRowIds = listOf("r1"),
                policyName = "ADD_NEW_ONLY"
            )
        )

        store.flushAllBlocking()

        assertEquals(AppDestination.LEDGER.name, store.readNavigation()?.activeDestinationName)
        assertEquals("cust_7", store.readNavigation()?.selectedCustomerId)
        assertEquals(1, store.readNavigation()?.notesTab)
        assertEquals("Sample Nursery", store.readCustomerForm()?.name)
        assertEquals("Ashoka", store.readPlantRateForm()?.name)
        assertNull(store.readSettleDue())
        assertEquals("580", store.readBillPaymentDraft()?.amountText)
        assertEquals("pay_draft_1", store.readBillPaymentDraft()?.pendingPaymentId)
        assertEquals("Stock Check", store.readNoteForm()?.title)
        assertEquals(TodoPriority.HIGH.name, store.readTodoForm()?.priorityName)
        assertEquals("Guava", store.readScannerDialog()?.pendingAiReview?.items?.firstOrNull()?.translatedName)
        assertEquals("ADD_NEW_ONLY", store.readRateImportDialog()?.policyName)

        store.clearCustomerForm()
        assertNull(store.readCustomerForm())
    }

    @Test
    fun expiredAndCorruptDraftsAreIgnoredAndDeleted() {
        store.saveNavigationNow(NavigationDraft(activeDestinationName = AppDestination.NOTES.name))
        store.saveEditorNow(EditorDraft(customerName = "Sample Party", memoNumber = "15", savedAtMs = nowMs))
        assertNotNull(store.readNavigation())
        assertNotNull(store.readEditor())

        // Write corrupt JSON into customer_form.json
        tempDir.mkdirs()
        val corruptFile = File(tempDir, "customer_form.json")
        corruptFile.writeText("{broken-json")
        assertNull(store.readCustomerForm())
        assertFalse(corruptFile.exists())

        // Advance fake clock past 30 days expiry
        nowMs += DraftStore.EXPIRY_MS + 1_000L
        store.purgeExpiredAndCorrupt()
        assertNull(store.readNavigation())
        assertNull(store.readEditor())
        assertFalse(File(tempDir, "navigation.json").exists())
        assertFalse(File(tempDir, "editor.json").exists())
    }

    @Test
    fun settingsFormDraftExcludesSecretsAndOverlaysNonSecretFields() {
        val original = BusinessSettings(
            shopNameEnglish = "Green Nursery",
            geminiApiKey = "secret_key_should_not_persist",
            geminiModel = "gemini-2.5-flash"
        )
        val draft = SettingsFormDraft.fromSettings(
            s = original.copy(shopNameEnglish = "Edited Nursery", tagline = "Fresh Saplings"),
            nextMemoText = "205",
            savedAtMs = nowMs
        )
        val json = Gson().toJson(draft).lowercase()
        assertFalse(json.contains("apikey"))
        assertFalse(json.contains("secret_key"))
        assertFalse(json.contains("password"))

        store.scheduleSaveSettingsForm(draft)
        store.flushAllBlocking()

        val restored = store.readSettingsForm()
        assertNotNull(restored)
        val merged = restored!!.overlayOn(original)
        assertEquals("Edited Nursery", merged.shopNameEnglish)
        assertEquals("Fresh Saplings", merged.tagline)
        assertEquals(205, merged.nextMemoNumber)
        assertEquals("secret_key_should_not_persist", merged.geminiApiKey)
    }
}
