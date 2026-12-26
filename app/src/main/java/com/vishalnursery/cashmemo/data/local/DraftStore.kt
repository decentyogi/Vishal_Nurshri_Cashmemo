package com.vishalnursery.cashmemo.data.local

import android.content.Context
import androidx.annotation.Keep
import com.google.gson.Gson
import com.vishalnursery.cashmemo.domain.model.AiScanPreview
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.DiscountType
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import com.vishalnursery.cashmemo.domain.model.RateNameStyle
import com.vishalnursery.cashmemo.domain.model.ScanEngine
import com.vishalnursery.cashmemo.domain.model.TodoPriority
import com.vishalnursery.cashmemo.domain.model.TranslationMode
import com.vishalnursery.cashmemo.domain.util.ParsedRateRow
import com.vishalnursery.cashmemo.ui.viewmodel.AppDestination
import com.vishalnursery.cashmemo.ui.viewmodel.EditorUiState
import com.vishalnursery.cashmemo.ui.viewmodel.RateLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

@Keep
data class NavigationDraft(
    val activeDestinationName: String = AppDestination.EDITOR.name,
    val historyTab: Int = 0,
    val ledgerTab: Int = 0,
    val notesTab: Int = 0,
    val selectedCustomerId: String? = null,
    val savedAtMs: Long = 0L
)

@Keep
data class EditorDraft(
    val editingMemoId: String? = null,
    val memoTypeName: String = MemoType.CASH.name,
    val orderStatusName: String = OrderStatus.PENDING.name,
    val linkedMemoId: String = "",
    val deliveringOrderId: String? = null,
    val memoNumber: String = "1001",
    val date: String = "",
    val dueDate: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val customerAddress: String = "",
    val items: List<MemoItem> = listOf(MemoItem(serialNo = 1)),
    val discountText: String = "",
    val discountTypeName: String = DiscountType.AMOUNT.name,
    val taxPercentageText: String = "",
    val previousDuesText: String = "",
    val paidAmountText: String = "",
    val hasCustomPayment: Boolean = false,
    val paymentMethod: String = "Cash",
    val paymentStatusNote: String = "Carry Forward",
    val notes: String = "",
    val isWholesaleMode: Boolean = false,
    val tierTouchedByUser: Boolean = false,
    val rateLinks: Map<String, RateLink> = emptyMap(),
    val rawOcrText: String = "",
    val sourceImageUri: String = "",
    val createdAt: Long = 0L,
    val numberTouchedByUser: Boolean = false,
    val originalSavedMemoNumber: String? = null,
    val savedAtMs: Long = 0L
) {
    fun hasUserContent(): Boolean {
        return editingMemoId != null ||
            deliveringOrderId != null ||
            customerName.isNotBlank() ||
            customerMobile.isNotBlank() ||
            customerAddress.isNotBlank() ||
            dueDate.isNotBlank() ||
            items.any { it.description.isNotBlank() || it.rate > 0.0 || it.quantity != 1.0 } ||
            discountText.isNotBlank() ||
            taxPercentageText.isNotBlank() ||
            previousDuesText.isNotBlank() ||
            paidAmountText.isNotBlank() ||
            hasCustomPayment ||
            notes.isNotBlank() ||
            numberTouchedByUser ||
            memoTypeName == MemoType.ORDER.name ||
            isWholesaleMode ||
            sourceImageUri.isNotBlank()
    }

    fun toEditorUiState(): EditorUiState {
        val type = MemoType.entries.firstOrNull { it.name == memoTypeName } ?: MemoType.CASH
        val orderSt = OrderStatus.entries.firstOrNull { it.name == orderStatusName } ?: OrderStatus.PENDING
        val discType = DiscountType.entries.firstOrNull { it.name == discountTypeName } ?: DiscountType.AMOUNT
        return EditorUiState(
            editingMemoId = editingMemoId,
            memoType = type,
            orderStatus = orderSt,
            linkedMemoId = linkedMemoId,
            deliveringOrderId = deliveringOrderId,
            memoNumber = memoNumber,
            date = date.ifBlank { EditorUiState().date },
            dueDate = dueDate,
            customerName = customerName,
            customerMobile = customerMobile,
            customerAddress = customerAddress,
            items = if (items.isNotEmpty()) items else listOf(MemoItem(serialNo = 1)),
            discountText = discountText,
            discountType = discType,
            taxPercentageText = taxPercentageText,
            previousDuesText = previousDuesText,
            paidAmountText = paidAmountText,
            hasCustomPayment = hasCustomPayment,
            paymentMethod = paymentMethod,
            paymentStatusNote = paymentStatusNote,
            notes = notes,
            isWholesaleMode = isWholesaleMode,
            tierTouchedByUser = tierTouchedByUser,
            rateLinks = rateLinks,
            rawOcrText = rawOcrText,
            sourceImageUri = sourceImageUri,
            createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis(),
            numberTouchedByUser = numberTouchedByUser,
            originalSavedMemoNumber = originalSavedMemoNumber
        )
    }

    companion object {
        fun fromEditorUiState(state: EditorUiState, savedAtMs: Long): EditorDraft = EditorDraft(
            editingMemoId = state.editingMemoId,
            memoTypeName = state.memoType.name,
            orderStatusName = state.orderStatus.name,
            linkedMemoId = state.linkedMemoId,
            deliveringOrderId = state.deliveringOrderId,
            memoNumber = state.memoNumber,
            date = state.date,
            dueDate = state.dueDate,
            customerName = state.customerName,
            customerMobile = state.customerMobile,
            customerAddress = state.customerAddress,
            items = state.items,
            discountText = state.discountText,
            discountTypeName = state.discountType.name,
            taxPercentageText = state.taxPercentageText,
            previousDuesText = state.previousDuesText,
            paidAmountText = state.paidAmountText,
            hasCustomPayment = state.hasCustomPayment,
            paymentMethod = state.paymentMethod,
            paymentStatusNote = state.paymentStatusNote,
            notes = state.notes,
            isWholesaleMode = state.isWholesaleMode,
            tierTouchedByUser = state.tierTouchedByUser,
            rateLinks = state.rateLinks,
            rawOcrText = state.rawOcrText,
            sourceImageUri = state.sourceImageUri,
            createdAt = state.createdAt,
            numberTouchedByUser = state.numberTouchedByUser,
            originalSavedMemoNumber = state.originalSavedMemoNumber,
            savedAtMs = savedAtMs
        )
    }
}

@Keep
data class CustomerFormDraft(
    val editingCustomerId: String? = null,
    val name: String = "",
    val mobile: String = "",
    val address: String = "",
    val savedAtMs: Long = 0L
)

@Keep
data class PlantRateFormDraft(
    val editingRateId: String? = null,
    val name: String = "",
    val category: String = "",
    val retailPrice: String = "",
    val wholesalePrice: String = "",
    val savedAtMs: Long = 0L
)

@Keep
data class SettleDueDraft(
    val customerId: String = "",
    val amountText: String = "",
    val method: String = "Cash",
    val date: String = "",
    val note: String = "",
    val selectedBillIds: List<String> = emptyList(),
    val savedAtMs: Long = 0L
)

@Keep
data class PendingCustomerPhotoDraft(
    val customerId: String = "",
    val captureFilePath: String = "",
    val previewFilePath: String = "",
    val showRemoveConfirm: Boolean = false,
    val savedAtMs: Long = 0L
)

@Keep
data class BillPaymentConfirmDraft(
    val customerId: String = "",
    val billId: String = "",
    val billNumber: String = "",
    val amountText: String = "",
    val pendingPaymentId: String = "",
    val savedAtMs: Long = 0L
)

@Keep
data class NoteFormDraft(
    val editingNoteId: String? = null,
    val title: String = "",
    val body: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val isPinned: Boolean = false,
    val savedAtMs: Long = 0L
)

@Keep
data class TodoFormDraft(
    val editingTodoId: String? = null,
    val title: String = "",
    val dueDate: String = "",
    val priorityName: String = TodoPriority.MEDIUM.name,
    val customerId: String = "",
    val customerName: String = "",
    val savedAtMs: Long = 0L
)

@Keep
data class ScannerDialogDraft(
    val isAiPasteOpen: Boolean = false,
    val aiPasteText: String = "",
    val aiPasteImageUri: String? = null,
    val pendingAiReview: AiScanPreview? = null,
    val savedAtMs: Long = 0L
)

@Keep
data class RateImportDialogDraft(
    val isPasteOpen: Boolean = false,
    val pasteText: String = "",
    val imageUri: String? = null,
    val pendingSourceName: String = "FILE",
    val pendingRows: List<ParsedRateRow>? = null,
    val selectedRowIds: List<String>? = null,
    val policyName: String? = null,
    val savedAtMs: Long = 0L
)

/**
 * Device-local non-secret draft of Settings screen fields (explicitly omits API keys/passwords).
 */
@Keep
data class SettingsFormDraft(
    val shopNameHindi: String = "",
    val shopNameEnglish: String = "",
    val tagline: String = "",
    val phone: String = "",
    val email: String = "",
    val addressLine1: String = "",
    val addressLine2: String = "",
    val gstin: String = "",
    val currencySymbol: String = "",
    val memoPrefix: String = "",
    val nextMemoText: String = "",
    val nextOrderNumber: Int = 101,
    val defaultTaxPercentage: Double = 0.0,
    val enableTax: Boolean = false,
    val taxType: String = "GST",
    val upiVpa: String = "",
    val upiDefaultNote: String = "",
    val signerName: String = "",
    val termsNote: String = "",
    val serverBaseUrl: String = "",
    val autoSyncEnabled: Boolean = false,
    val geminiModel: String = "gemini-3.5-flash",
    val translationModeName: String = TranslationMode.ENGLISH_WITH_HINDI.name,
    val billExportLayoutName: String = BillExportLayout.CLASSIC_NURSERY.name,
    val itemsPerPage: Int? = null,
    val askItemsPerPageOnExport: Boolean? = null,
    val scanEngineName: String = ScanEngine.GEMINI.name,
    val rateNameStyleName: String = RateNameStyle.ROMAN_WITH_HINDI.name,
    val savedAtMs: Long = 0L
) {
    fun overlayOn(base: BusinessSettings): BusinessSettings = base.copy(
        shopNameHindi = shopNameHindi,
        shopNameEnglish = shopNameEnglish,
        tagline = tagline,
        phone = phone,
        email = email,
        addressLine1 = addressLine1,
        addressLine2 = addressLine2,
        gstin = gstin,
        currencySymbol = currencySymbol,
        memoPrefix = memoPrefix,
        nextMemoNumber = nextMemoText.toIntOrNull()?.coerceAtLeast(1) ?: base.nextMemoNumber,
        nextOrderNumber = nextOrderNumber.coerceAtLeast(1),
        defaultTaxPercentage = defaultTaxPercentage,
        enableTax = enableTax,
        taxType = taxType,
        upiVpa = upiVpa,
        upiDefaultNote = upiDefaultNote,
        signerName = signerName,
        termsNote = termsNote,
        serverBaseUrl = serverBaseUrl,
        autoSyncEnabled = autoSyncEnabled,
        geminiModel = geminiModel,
        translationMode = TranslationMode.entries.firstOrNull { it.name == translationModeName } ?: base.translationMode,
        billExportLayout = BillExportLayout.entries.firstOrNull { it.name == billExportLayoutName } ?: base.billExportLayout,
        itemsPerPage = itemsPerPage?.let { com.vishalnursery.cashmemo.domain.util.BillPagination.clamp(it) },
        askItemsPerPageOnExport = askItemsPerPageOnExport ?: base.askItemsPerPageOnExport,
        scanEngine = ScanEngine.entries.firstOrNull { it.name == scanEngineName } ?: base.scanEngine,
        rateNameStyle = RateNameStyle.entries.firstOrNull { it.name == rateNameStyleName } ?: base.rateNameStyle
    )

    companion object {
        fun fromSettings(
            s: BusinessSettings,
            nextMemoText: String,
            savedAtMs: Long
        ): SettingsFormDraft = SettingsFormDraft(
            shopNameHindi = s.shopNameHindi,
            shopNameEnglish = s.shopNameEnglish,
            tagline = s.tagline,
            phone = s.phone,
            email = s.email,
            addressLine1 = s.addressLine1,
            addressLine2 = s.addressLine2,
            gstin = s.gstin,
            currencySymbol = s.currencySymbol,
            memoPrefix = s.memoPrefix,
            nextMemoText = nextMemoText,
            nextOrderNumber = s.nextOrderNumber,
            defaultTaxPercentage = s.defaultTaxPercentage,
            enableTax = s.enableTax,
            taxType = s.taxType,
            upiVpa = s.upiVpa,
            upiDefaultNote = s.upiDefaultNote,
            signerName = s.signerName,
            termsNote = s.termsNote,
            serverBaseUrl = s.serverBaseUrl,
            autoSyncEnabled = s.autoSyncEnabled,
            geminiModel = s.geminiModel,
            translationModeName = s.translationMode.name,
            billExportLayoutName = s.billExportLayout.name,
            itemsPerPage = s.itemsPerPage,
            askItemsPerPageOnExport = s.askItemsPerPageOnExport,
            scanEngineName = s.scanEngine.name,
            rateNameStyleName = s.rateNameStyle.name,
            savedAtMs = savedAtMs
        )
    }
}

/**
 * Device-local persistent store for all in-progress UI drafts, dialog states, and navigation
 * state. Never stored in Room, never included in BusinessSettings, backups, or central sync,
 * and excluded from Android Auto Backup via `filesDir/drafts/`.
 */
class DraftStore(
    private val draftsDir: File,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, DRAFTS_FOLDER))

    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "DraftStore-IO").apply { isDaemon = true }
    }
    private val debounceJobs = ConcurrentHashMap<String, Job>()
    private val pendingWrites = ConcurrentHashMap<String, () -> Unit>()
    private val fileLocks = ConcurrentHashMap<String, Any>()
    private val keyEpochs = ConcurrentHashMap<String, AtomicLong>()

    // --- Navigation ---
    fun scheduleSaveNavigation(draft: NavigationDraft) =
        scheduleWrite(KEY_NAVIGATION) { writeAtomic(KEY_NAVIGATION, draft.copy(savedAtMs = clockMs())) }

    fun saveNavigationNow(draft: NavigationDraft) {
        cancelPending(KEY_NAVIGATION)
        writeAtomic(KEY_NAVIGATION, draft.copy(savedAtMs = clockMs()))
    }

    fun readNavigation(): NavigationDraft? =
        readWithExpiry(KEY_NAVIGATION, NavigationDraft::class.java) { it.savedAtMs }

    // --- Review Editor ---
    fun scheduleSaveEditor(draft: EditorDraft) {
        if (!draft.hasUserContent()) {
            clearEditor()
            return
        }
        scheduleWrite(KEY_EDITOR) { writeAtomic(KEY_EDITOR, draft.copy(savedAtMs = clockMs())) }
    }

    fun saveEditorNow(draft: EditorDraft) {
        if (!draft.hasUserContent()) {
            clearEditor()
            return
        }
        cancelPending(KEY_EDITOR)
        writeAtomic(KEY_EDITOR, draft.copy(savedAtMs = clockMs()))
    }

    fun readEditor(): EditorDraft? =
        readWithExpiry(KEY_EDITOR, EditorDraft::class.java) { it.savedAtMs }?.takeIf { it.hasUserContent() }

    fun clearEditor() = clearKey(KEY_EDITOR)

    // --- Customer Form ---
    fun scheduleSaveCustomerForm(draft: CustomerFormDraft) =
        scheduleWrite(KEY_CUSTOMER_FORM) { writeAtomic(KEY_CUSTOMER_FORM, draft.copy(savedAtMs = clockMs())) }

    fun readCustomerForm(): CustomerFormDraft? =
        readWithExpiry(KEY_CUSTOMER_FORM, CustomerFormDraft::class.java) { it.savedAtMs }

    fun clearCustomerForm() = clearKey(KEY_CUSTOMER_FORM)

    // --- Plant Rate Form ---
    fun scheduleSavePlantRateForm(draft: PlantRateFormDraft) =
        scheduleWrite(KEY_PLANT_RATE_FORM) { writeAtomic(KEY_PLANT_RATE_FORM, draft.copy(savedAtMs = clockMs())) }

    fun readPlantRateForm(): PlantRateFormDraft? =
        readWithExpiry(KEY_PLANT_RATE_FORM, PlantRateFormDraft::class.java) { it.savedAtMs }

    fun clearPlantRateForm() = clearKey(KEY_PLANT_RATE_FORM)

    // --- Settle Due ---
    fun scheduleSaveSettleDue(draft: SettleDueDraft) =
        scheduleWrite(KEY_SETTLE_DUE) { writeAtomic(KEY_SETTLE_DUE, draft.copy(savedAtMs = clockMs())) }

    fun readSettleDue(): SettleDueDraft? = null

    fun clearSettleDue() = clearKey(KEY_SETTLE_DUE)

    // --- Pending Customer Photo Capture / Preview ---
    fun savePendingCustomerPhotoNow(draft: PendingCustomerPhotoDraft) {
        if (draft.customerId.isBlank() ||
            (draft.captureFilePath.isBlank() && draft.previewFilePath.isBlank() && !draft.showRemoveConfirm)
        ) {
            clearPendingCustomerPhoto()
            return
        }
        cancelPending(KEY_CUSTOMER_PHOTO)
        writeAtomic(KEY_CUSTOMER_PHOTO, draft.copy(savedAtMs = clockMs()))
    }

    fun readPendingCustomerPhoto(): PendingCustomerPhotoDraft? =
        readWithExpiry(KEY_CUSTOMER_PHOTO, PendingCustomerPhotoDraft::class.java) { it.savedAtMs }
            ?.takeIf {
                it.customerId.isNotBlank() &&
                    (it.captureFilePath.isNotBlank() || it.previewFilePath.isNotBlank() || it.showRemoveConfirm)
            }

    fun clearPendingCustomerPhoto() = clearKey(KEY_CUSTOMER_PHOTO)

    // --- Per-Bill Payment Confirmation ---
    fun scheduleSaveBillPaymentDraft(draft: BillPaymentConfirmDraft) {
        if (draft.customerId.isBlank() || draft.billId.isBlank()) {
            clearBillPaymentDraft()
            return
        }
        scheduleWrite(KEY_BILL_PAYMENT) { writeAtomic(KEY_BILL_PAYMENT, draft.copy(savedAtMs = clockMs())) }
    }

    fun readBillPaymentDraft(): BillPaymentConfirmDraft? =
        readWithExpiry(KEY_BILL_PAYMENT, BillPaymentConfirmDraft::class.java) { it.savedAtMs }
            ?.takeIf { it.customerId.isNotBlank() && it.billId.isNotBlank() && it.pendingPaymentId.isNotBlank() }

    fun clearBillPaymentDraft() = clearKey(KEY_BILL_PAYMENT)

    // --- Note Form ---
    fun scheduleSaveNoteForm(draft: NoteFormDraft) =
        scheduleWrite(KEY_NOTE_FORM) { writeAtomic(KEY_NOTE_FORM, draft.copy(savedAtMs = clockMs())) }

    fun readNoteForm(): NoteFormDraft? =
        readWithExpiry(KEY_NOTE_FORM, NoteFormDraft::class.java) { it.savedAtMs }

    fun clearNoteForm() = clearKey(KEY_NOTE_FORM)

    // --- Todo Form ---
    fun scheduleSaveTodoForm(draft: TodoFormDraft) =
        scheduleWrite(KEY_TODO_FORM) { writeAtomic(KEY_TODO_FORM, draft.copy(savedAtMs = clockMs())) }

    fun readTodoForm(): TodoFormDraft? =
        readWithExpiry(KEY_TODO_FORM, TodoFormDraft::class.java) { it.savedAtMs }

    fun clearTodoForm() = clearKey(KEY_TODO_FORM)

    // --- Scanner Dialog / AI Paste / AI Review Edit ---
    fun scheduleSaveScannerDialog(draft: ScannerDialogDraft) {
        if (!draft.isAiPasteOpen && draft.pendingAiReview == null && draft.aiPasteText.isBlank()) {
            clearScannerDialog()
            return
        }
        scheduleWrite(KEY_SCANNER) { writeAtomic(KEY_SCANNER, draft.copy(savedAtMs = clockMs())) }
    }

    fun readScannerDialog(): ScannerDialogDraft? =
        readWithExpiry(KEY_SCANNER, ScannerDialogDraft::class.java) { it.savedAtMs }

    fun clearScannerDialog() = clearKey(KEY_SCANNER)

    // --- Rate Import Dialog / Paste Sheet ---
    fun scheduleSaveRateImportDialog(draft: RateImportDialogDraft) {
        if (!draft.isPasteOpen && draft.pendingRows == null && draft.pasteText.isBlank()) {
            clearRateImportDialog()
            return
        }
        scheduleWrite(KEY_RATE_IMPORT) { writeAtomic(KEY_RATE_IMPORT, draft.copy(savedAtMs = clockMs())) }
    }

    fun readRateImportDialog(): RateImportDialogDraft? =
        readWithExpiry(KEY_RATE_IMPORT, RateImportDialogDraft::class.java) { it.savedAtMs }

    fun clearRateImportDialog() = clearKey(KEY_RATE_IMPORT)

    // --- Settings Non-Secret Form ---
    fun scheduleSaveSettingsForm(draft: SettingsFormDraft) =
        scheduleWrite(KEY_SETTINGS_FORM) { writeAtomic(KEY_SETTINGS_FORM, draft.copy(savedAtMs = clockMs())) }

    fun readSettingsForm(): SettingsFormDraft? =
        readWithExpiry(KEY_SETTINGS_FORM, SettingsFormDraft::class.java) { it.savedAtMs }

    fun clearSettingsForm() = clearKey(KEY_SETTINGS_FORM)

    /**
     * Enqueues any pending debounced draft writes onto the single background writer thread
     * and waits up to 500 ms so lifecycle pauses flush cleanly without main-thread disk I/O.
     */
    fun flushAllBlocking() {
        val actions = mutableListOf<() -> Unit>()
        val keys = pendingWrites.keys().toList()
        for (key in keys) {
            debounceJobs.remove(key)?.cancel()
            pendingWrites.remove(key)?.let { actions += it }
        }
        val future = runCatching {
            ioExecutor.submit {
                actions.forEach { action -> runCatching { action() } }
            }
        }.getOrNull() ?: return
        runCatching {
            future.get(500L, TimeUnit.MILLISECONDS)
        }
    }

    /**
     * Purges any expired (> 30 days) or corrupt draft files on startup.
     */
    fun purgeExpiredAndCorrupt() {
        readNavigation()
        readEditor()
        readCustomerForm()
        readPlantRateForm()
        clearSettleDue()
        readPendingCustomerPhoto()
        readBillPaymentDraft()
        readNoteForm()
        readTodoForm()
        readScannerDialog()
        readRateImportDialog()
        readSettingsForm()
    }

    private fun epochFor(key: String): AtomicLong =
        keyEpochs.getOrPut(key) { AtomicLong(0L) }

    private fun scheduleWrite(key: String, writeAction: () -> Unit) {
        val scheduledEpoch = epochFor(key).get()
        pendingWrites[key] = {
            if (epochFor(key).get() == scheduledEpoch) {
                writeAction()
            }
        }
        debounceJobs.remove(key)?.cancel()
        debounceJobs[key] = scope.launch {
            delay(DEBOUNCE_MS)
            val action = pendingWrites.remove(key) ?: return@launch
            runCatching {
                ioExecutor.execute {
                    runCatching { action() }
                }
            }
        }
    }

    private fun cancelPending(key: String) {
        epochFor(key).incrementAndGet()
        debounceJobs.remove(key)?.cancel()
        pendingWrites.remove(key)
    }

    private fun clearKey(key: String) {
        cancelPending(key)
        synchronized(lockFor(key)) {
            runCatching {
                fileFor(key).delete()
                partFileFor(key).delete()
            }
        }
    }

    private fun <T> writeAtomic(key: String, payload: T) {
        synchronized(lockFor(key)) {
            runCatching {
                draftsDir.mkdirs()
                val json = gson.toJson(payload)
                val part = partFileFor(key)
                val target = fileFor(key)
                FileOutputStream(part).use { fos ->
                    fos.write(json.toByteArray(Charsets.UTF_8))
                    fos.fd.sync()
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
            }
        }
    }

    private fun <T> readWithExpiry(
        key: String,
        clazz: Class<T>,
        savedAtExtractor: (T) -> Long
    ): T? {
        synchronized(lockFor(key)) {
            val file = fileFor(key)
            if (!file.exists() || !file.isFile) return null
            val parsed = runCatching {
                val raw = file.readText(Charsets.UTF_8)
                gson.fromJson(raw, clazz)
            }.getOrNull()
            if (parsed == null) {
                runCatching { file.delete() }
                return null
            }
            val savedAt = runCatching { savedAtExtractor(parsed) }.getOrDefault(0L)
            val ageMs = clockMs() - savedAt
            if (savedAt <= 0L || ageMs > EXPIRY_MS || ageMs < -CLOCK_SKEW_TOLERANCE_MS) {
                runCatching { file.delete() }
                return null
            }
            return parsed
        }
    }

    private fun fileFor(key: String): File = File(draftsDir, "$key.json")
    private fun partFileFor(key: String): File = File(draftsDir, "$key.json.part")
    private fun lockFor(key: String): Any = fileLocks.computeIfAbsent(key) { Any() }

    companion object {
        const val DRAFTS_FOLDER = "drafts"
        const val DEBOUNCE_MS = 500L
        const val EXPIRY_MS = 30L * 24L * 60L * 60L * 1000L
        private const val CLOCK_SKEW_TOLERANCE_MS = 7L * 24L * 60L * 60L * 1000L

        private const val KEY_NAVIGATION = "navigation"
        private const val KEY_EDITOR = "editor"
        private const val KEY_CUSTOMER_FORM = "customer_form"
        private const val KEY_PLANT_RATE_FORM = "plant_rate_form"
        private const val KEY_SETTLE_DUE = "settle_due"
        private const val KEY_CUSTOMER_PHOTO = "customer_photo_pending"
        private const val KEY_BILL_PAYMENT = "bill_payment_confirm"
        private const val KEY_NOTE_FORM = "note_form"
        private const val KEY_TODO_FORM = "todo_form"
        private const val KEY_SCANNER = "scanner_dialog"
        private const val KEY_RATE_IMPORT = "rate_import_dialog"
        private const val KEY_SETTINGS_FORM = "settings_form"
    }
}
