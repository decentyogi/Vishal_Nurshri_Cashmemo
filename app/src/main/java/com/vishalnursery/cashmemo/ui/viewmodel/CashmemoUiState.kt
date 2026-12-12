package com.vishalnursery.cashmemo.ui.viewmodel

import com.vishalnursery.cashmemo.domain.model.AiScanPreview
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.DashboardStats
import com.vishalnursery.cashmemo.domain.model.DiscountType
import com.vishalnursery.cashmemo.domain.model.MemoCalculationResult
import com.vishalnursery.cashmemo.domain.model.MemoFilter
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.OrderFilter
import com.vishalnursery.cashmemo.domain.model.OrderStats
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import com.vishalnursery.cashmemo.domain.model.PlantRate
import com.vishalnursery.cashmemo.domain.sync.BillSyncMetaUi
import com.vishalnursery.cashmemo.domain.sync.ConflictBillInfo
import com.vishalnursery.cashmemo.domain.sync.ConflictingBillOwner
import com.vishalnursery.cashmemo.domain.sync.FirstTimeDryRun
import com.vishalnursery.cashmemo.domain.sync.FirstTimeSummary
import com.vishalnursery.cashmemo.domain.sync.SyncAuthState
import com.vishalnursery.cashmemo.domain.sync.SyncConnectionState
import com.vishalnursery.cashmemo.domain.sync.SyncStatus
import com.vishalnursery.cashmemo.domain.util.ParsedRateRow
import com.vishalnursery.cashmemo.domain.util.RollForwardTarget

enum class AppDestination(val label: String) {
    SCANNER("Scan"),
    EDITOR("Review"),
    HISTORY("History"),
    LEDGER("Ledger"),
    NOTES("Notes"),
    SETTINGS("Settings")
}

data class RateLink(
    val plantRateId: String,
    val customRate: Boolean = false
)

data class EditorUiState(
    val editingMemoId: String? = null,
    val memoType: MemoType = MemoType.CASH,
    val orderStatus: OrderStatus = OrderStatus.PENDING,
    val linkedMemoId: String = "",
    val deliveringOrderId: String? = null,
    val memoNumber: String = "1001",
    val date: String = CashMemo.todayFormatted(),
    val dueDate: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val customerAddress: String = "",
    val items: List<MemoItem> = listOf(MemoItem(serialNo = 1)),
    val discountText: String = "",
    val discountType: DiscountType = DiscountType.AMOUNT,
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
    val createdAt: Long = System.currentTimeMillis(),
    val numberTouchedByUser: Boolean = false,
    val originalSavedMemoNumber: String? = null,
    val typedNumberTakenHint: ConflictingBillOwner? = null,
    val remoteChangeBanner: RemoteEditorBanner? = null,
    val isSavingMemo: Boolean = false
) {
    val isOrder: Boolean
        get() = memoType == MemoType.ORDER

    val calculation: MemoCalculationResult
        get() = MemoCalculationResult.compute(
            items = items,
            discount = discountText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0,
            discountType = discountType,
            taxPercentage = taxPercentageText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0,
            previousDues = if (isOrder) 0.0 else (previousDuesText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0),
            paidAmount = paidAmountText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0,
            hasCustomPayment = hasCustomPayment || isOrder
        )
}

data class ScannerUiState(
    val isProcessingOcr: Boolean = false,
    val processingLabel: String = "Analyzing with Gemini AI...",
    val lastImageUri: String = "",
    val extractedRawText: String = "",
    val pendingAiReview: AiScanPreview? = null,
    val showApiKeyPrompt: Boolean = false,
    val pendingUriForKeySetup: String = "",
    val availableFlashModels: List<String> = emptyList(),
    val isDetectingModels: Boolean = false,
    val errorMessage: String? = null,
    val isAiPasteOpen: Boolean = false,
    val aiPasteText: String = "",
    val aiPasteImageUri: String? = null
)

enum class RateReviewSource { FILE, GEMINI, PASTE }

data class RateScanUiState(
    val isScanning: Boolean = false,
    val errorMessage: String? = null,
    val isPasteOpen: Boolean = false,
    val pasteText: String = "",
    val imageUri: String? = null,
    val pendingRows: List<ParsedRateRow>? = null,
    val pendingSource: RateReviewSource = RateReviewSource.FILE
)

data class SyncDryRunResult(
    val title: String,
    val description: String = "",
    val billsToAdd: Int = 0,
    val billsToUpdate: Int = 0,
    val billsToSkipDuplicates: Int = 0,
    val customersToAdd: Int = 0,
    val customersToUpdate: Int = 0,
    val ratesToAdd: Int = 0,
    val ratesToUpdate: Int = 0,
    val billsToDelete: Int = 0,
    val customersToDelete: Int = 0,
    val ratesToDelete: Int = 0,
    val isDeliberateReplace: Boolean = false,
    val isAppliedResult: Boolean = false,
    val onApply: (suspend () -> Unit)? = null
)

sealed interface UpdateState {
    object Idle : UpdateState
    object Checking : UpdateState
    object UpToDate : UpdateState
    data class Available(val version: String, val apkUrl: String, val sizeBytes: Long) : UpdateState
    data class Downloading(val progress: Float, val bytesRead: Long, val totalBytes: Long) : UpdateState
    data class ReadyToInstall(val apkFile: java.io.File) : UpdateState
    data class Error(val message: String) : UpdateState
}

data class CashmemoUiState(
    val activeDestination: AppDestination = AppDestination.EDITOR,
    val canGoBack: Boolean = false,
    val updateState: UpdateState = UpdateState.Idle,
    val showStartupUpdateDialog: Boolean = false,
    val startupUpdateInfo: UpdateState.Available? = null,
    val settings: BusinessSettings = BusinessSettings(),
    val scanner: ScannerUiState = ScannerUiState(),
    val rateScan: RateScanUiState = RateScanUiState(),
    val editor: EditorUiState = EditorUiState(),
    val allMemos: List<CashMemo> = emptyList(),
    val filteredMemos: List<CashMemo> = emptyList(),
    val rollForwardTargets: Map<String, RollForwardTarget> = emptyMap(),
    val allOrders: List<CashMemo> = emptyList(),
    val filteredOrders: List<CashMemo> = emptyList(),
    val orderStats: OrderStats = OrderStats(),
    val orderFilter: OrderFilter = OrderFilter.ALL,
    val historyTab: Int = 0,
    val ledgerTab: Int = 0,
    val notesTab: Int = 0,
    val selectedCustomerId: String? = null,
    val editorDraftRestored: Boolean = false,
    val scannerDraftRestored: Boolean = false,
    val rateDraftRestored: Boolean = false,
    val searchQuery: String = "",
    val selectedHistoryDate: String = "",
    val historyFilter: MemoFilter = MemoFilter.ALL,
    val dashboardStats: DashboardStats = DashboardStats(),
    val customers: List<CustomerProfile> = emptyList(),
    val customerPhotoMetas: Map<String, Long> = emptyMap(),
    val payments: List<CustomerPayment> = emptyList(),
    val plantRates: List<PlantRate> = emptyList(),
    val isSyncing: Boolean = false,
    val syncProgressText: String? = null,
    val lastSyncStatus: String = "Never synced",
    val dryRunPreview: SyncDryRunResult? = null,
    val centralSync: CentralSyncUiState = CentralSyncUiState(),
    val takenNumberPrompt: TakenNumberPrompt? = null,
    val offlineSharePrompt: OfflineSharePrompt? = null,
    val saveRetryPrompt: SaveRetryPrompt? = null,
    val focusMemoNumberNonce: Int = 0,
    val openCentralSyncNonce: Int = 0
)

enum class PendingEditorAction {
    SAVE_ONLY,
    SAVE_AND_PRINT,
    SHARE_JPEG,
    SHARE_PDF
}

data class TakenNumberPrompt(
    val memo: CashMemo,
    val requestedNumber: Long,
    val suggestedNumber: Long,
    val ownerName: String,
    val ownerDate: String,
    val pendingAction: PendingEditorAction
)

data class OfflineSharePrompt(
    val memo: CashMemo,
    val pendingAction: PendingEditorAction
)

data class SaveRetryPrompt(
    val memo: CashMemo,
    val message: String,
    val pendingAction: PendingEditorAction
)

data class RemoteEditorBanner(
    val billId: String,
    val isDeleted: Boolean
)

data class CentralSyncUiState(
    val syncEnabled: Boolean = false,
    val authState: SyncAuthState = SyncAuthState.SignedOut,
    val connection: SyncConnectionState = SyncConnectionState.Online,
    val status: SyncStatus = SyncStatus.Off,
    val pendingCount: Int = 0,
    val lastSyncAt: Long = 0L,
    val hasCompletedInitialSetup: Boolean = false,
    val isSigningIn: Boolean = false,
    val signInError: String? = null,
    val isManualSyncing: Boolean = false,
    val showFirstTimeSheet: Boolean = false,
    val isLoadingDryRun: Boolean = false,
    val dryRun: FirstTimeDryRun? = null,
    val dryRunError: String? = null,
    val isRunningFirstTime: Boolean = false,
    val firstTimeSummary: FirstTimeSummary? = null,
    val firstTimeError: String? = null,
    val liveNextCashNumber: Long = 1001L,
    val liveNextOrderNumber: Long = 101L,
    val conflicts: List<ConflictBillInfo> = emptyList(),
    val billBadges: Map<String, BillSyncMetaUi> = emptyMap(),
    val remotePulseAtMs: Long = 0L
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class TriggerPrint(val memo: CashMemo, val settings: BusinessSettings) : UiEvent
    data class ShareMemoImages(val memo: CashMemo, val settings: BusinessSettings) : UiEvent
    data class ShareMemoPdf(val memo: CashMemo, val settings: BusinessSettings) : UiEvent
    data class ShareFile(val fileName: String, val mimeType: String, val content: String) : UiEvent
    data class RequestApkInstall(val apkFile: java.io.File) : UiEvent
}
