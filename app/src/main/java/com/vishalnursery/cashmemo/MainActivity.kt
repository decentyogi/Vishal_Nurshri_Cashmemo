package com.vishalnursery.cashmemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.Gson
import com.vishalnursery.cashmemo.data.local.AppearancePreferencesStore
import com.vishalnursery.cashmemo.data.local.DraftStore
import com.vishalnursery.cashmemo.data.local.UpdaterPreferencesStore
import com.vishalnursery.cashmemo.data.update.UpdateChecker
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.util.BillPagination
import com.vishalnursery.cashmemo.ui.components.BeforeYouInstallSheet
import com.vishalnursery.cashmemo.ui.components.BillDocumentRenderer
import com.vishalnursery.cashmemo.ui.components.CashmemoPrintHelper
import com.vishalnursery.cashmemo.ui.components.LocalBottomOverlayInset
import com.vishalnursery.cashmemo.ui.components.OfflineShareConfirmDialog
import com.vishalnursery.cashmemo.ui.components.PageSetupBottomSheet
import com.vishalnursery.cashmemo.ui.components.PageSetupExportAction
import com.vishalnursery.cashmemo.ui.components.SaveRetryDialog
import com.vishalnursery.cashmemo.ui.components.SavedPageSetupPayload
import com.vishalnursery.cashmemo.ui.components.ShareExportHelper
import com.vishalnursery.cashmemo.ui.components.SyncStatusChip
import com.vishalnursery.cashmemo.ui.components.TakenNumberDialog
import com.vishalnursery.cashmemo.ui.components.shouldPromptPageSetup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import com.vishalnursery.cashmemo.ui.screens.CatalogLedgerScreen
import com.vishalnursery.cashmemo.ui.screens.HistoryDashboardScreen
import com.vishalnursery.cashmemo.ui.screens.NotesScreen
import com.vishalnursery.cashmemo.ui.screens.ReviewEditorScreen
import com.vishalnursery.cashmemo.ui.screens.ScannerScreen
import com.vishalnursery.cashmemo.ui.screens.SettingsScreen
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import com.vishalnursery.cashmemo.ui.viewmodel.AppDestination
import com.vishalnursery.cashmemo.ui.viewmodel.CashmemoViewModel
import com.vishalnursery.cashmemo.ui.viewmodel.NotesViewModel
import com.vishalnursery.cashmemo.ui.viewmodel.RateReviewSource
import com.vishalnursery.cashmemo.ui.viewmodel.UiEvent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as CashmemoApplication
        setContent {
            val appearance by app.appearancePreferencesStore.appearanceState.collectAsStateWithLifecycle()
            val activeFontDescriptor by app.appearancePreferencesStore.activeFontDescriptor.collectAsStateWithLifecycle()
            CashmemoTheme(
                appearance = appearance,
                activeFontDescriptor = activeFontDescriptor
            ) {
                val viewModel: CashmemoViewModel = viewModel(
                    factory = CashmemoViewModel.Factory(
                        repository = app.repository,
                        geminiService = app.geminiVisionService,
                        syncController = app.syncController,
                        draftStore = app.draftStore,
                        updaterStore = app.updaterPreferencesStore
                    )
                )
                val notesViewModel: NotesViewModel = viewModel(
                    factory = NotesViewModel.Factory(app.notesRepository)
                )
                CashmemoAppRoot(
                    viewModel = viewModel,
                    notesViewModel = notesViewModel,
                    appearanceStore = app.appearancePreferencesStore,
                    updaterStore = app.updaterPreferencesStore,
                    draftStore = app.draftStore
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashmemoAppRoot(
    viewModel: CashmemoViewModel,
    notesViewModel: NotesViewModel,
    appearanceStore: AppearancePreferencesStore,
    updaterStore: UpdaterPreferencesStore,
    draftStore: DraftStore
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val notesUiState by notesViewModel.uiState.collectAsStateWithLifecycle()
    val appearance by appearanceStore.appearanceState.collectAsStateWithLifecycle()
    val activeFontDescriptor by appearanceStore.activeFontDescriptor.collectAsStateWithLifecycle()
    val catalogEntries by appearanceStore.catalogEntries.collectAsStateWithLifecycle()
    val downloadedFontIds by appearanceStore.downloadedFontIds.collectAsStateWithLifecycle()
    val downloadStates by appearanceStore.downloadStates.collectAsStateWithLifecycle()
    val downloadedStats by appearanceStore.downloadedStats.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val bottomOverlayInset = remember { mutableStateOf(0.dp) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingPlayProtectApkPath by rememberSaveable { mutableStateOf<String?>(null) }
    val exportGson = remember { Gson() }
    var pendingPageSetupJson by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingPageSetup = remember(pendingPageSetupJson) {
        pendingPageSetupJson?.let { raw ->
            runCatching { exportGson.fromJson(raw, SavedPageSetupPayload::class.java) }.getOrNull()
        }
    }

    DisposableEffect(lifecycleOwner, notesViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notesViewModel.refreshToday()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(appearanceStore) {
        appearanceStore.consumePendingStartupMessage()?.let { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
        appearanceStore.messages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(notesViewModel) {
        notesViewModel.messages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Short)
                }
                is UiEvent.TriggerPrint -> {
                    if (shouldPromptPageSetup(event.memo, event.settings)) {
                        val effective = BillPagination.effectivePerPage(
                            event.settings.billExportLayout,
                            event.settings.itemsPerPage
                        )
                        pendingPageSetupJson = exportGson.toJson(
                            SavedPageSetupPayload(
                                actionName = PageSetupExportAction.PRINT.name,
                                memoJson = exportGson.toJson(event.memo),
                                settingsJson = exportGson.toJson(event.settings),
                                chosenPerPage = effective,
                                rememberAsDefault = false
                            )
                        )
                    } else {
                        scope.launch {
                            performMemoExport(
                                context = context,
                                snackbarHostState = snackbarHostState,
                                action = PageSetupExportAction.PRINT,
                                memo = event.memo,
                                settings = event.settings
                            )
                        }
                    }
                }
                is UiEvent.ShareMemoImages -> {
                    if (shouldPromptPageSetup(event.memo, event.settings)) {
                        val effective = BillPagination.effectivePerPage(
                            event.settings.billExportLayout,
                            event.settings.itemsPerPage
                        )
                        pendingPageSetupJson = exportGson.toJson(
                            SavedPageSetupPayload(
                                actionName = PageSetupExportAction.SHARE_JPEG.name,
                                memoJson = exportGson.toJson(event.memo),
                                settingsJson = exportGson.toJson(event.settings),
                                chosenPerPage = effective,
                                rememberAsDefault = false
                            )
                        )
                    } else {
                        scope.launch {
                            performMemoExport(
                                context = context,
                                snackbarHostState = snackbarHostState,
                                action = PageSetupExportAction.SHARE_JPEG,
                                memo = event.memo,
                                settings = event.settings
                            )
                        }
                    }
                }
                is UiEvent.ShareMemoPdf -> {
                    if (shouldPromptPageSetup(event.memo, event.settings)) {
                        val effective = BillPagination.effectivePerPage(
                            event.settings.billExportLayout,
                            event.settings.itemsPerPage
                        )
                        pendingPageSetupJson = exportGson.toJson(
                            SavedPageSetupPayload(
                                actionName = PageSetupExportAction.SHARE_PDF.name,
                                memoJson = exportGson.toJson(event.memo),
                                settingsJson = exportGson.toJson(event.settings),
                                chosenPerPage = effective,
                                rememberAsDefault = false
                            )
                        )
                    } else {
                        scope.launch {
                            performMemoExport(
                                context = context,
                                snackbarHostState = snackbarHostState,
                                action = PageSetupExportAction.SHARE_PDF,
                                memo = event.memo,
                                settings = event.settings
                            )
                        }
                    }
                }
                is UiEvent.ShareFile -> ShareExportHelper.shareTextFile(
                    context = context,
                    fileName = event.fileName,
                    mimeType = event.mimeType,
                    content = event.content
                )
                is UiEvent.RequestApkInstall -> {
                    if (updaterStore.shouldShowPlayProtectNotice()) {
                        pendingPlayProtectApkPath = event.apkFile.absolutePath
                    } else if (!UpdateChecker.installApk(context, event.apkFile)) {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("No app found to install APK.", duration = SnackbarDuration.Short)
                    }
                }
            }
        }
    }

    val navItems = listOf(
        AppDestination.EDITOR to Icons.Default.EditNote,
        AppDestination.LEDGER to Icons.Default.People,
        AppDestination.SCANNER to Icons.Default.DocumentScanner,
        AppDestination.HISTORY to Icons.Default.History,
        AppDestination.NOTES to Icons.Default.StickyNote2
    )

    CompositionLocalProvider(LocalBottomOverlayInset provides bottomOverlayInset) {
        BackHandler(enabled = uiState.canGoBack) {
            viewModel.navigateBack()
        }

        // Non-blocking Startup Update Dialog
        val startupInfo = uiState.startupUpdateInfo
        if (uiState.showStartupUpdateDialog && startupInfo != null) {
            AlertDialog(
                onDismissRequest = { viewModel.dismissStartupUpdateDialog(startupInfo.version) },
                title = { Text("Update Available: v${startupInfo.version}") },
                text = {
                    Text("A newer version of Vishal Nursery Cashmemo is available. Do you want to download and install the update now?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.dismissStartupUpdateDialog()
                            viewModel.startDownloadAndInstall(context, startupInfo)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.BotanicalGreen)
                    ) {
                        Text("Update Now")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissStartupUpdateDialog(startupInfo.version) }) {
                        Text("Later")
                    }
                }
            )
        }

        // Play Protect notice bottom sheet before APK installer launch
        pendingPlayProtectApkPath?.let { apkPath ->
            BeforeYouInstallSheet(
                onContinue = { dontShowAgain ->
                    if (dontShowAgain) {
                        updaterStore.setDontShowPlayProtectNotice(true)
                    }
                    pendingPlayProtectApkPath = null
                    if (!UpdateChecker.installApk(context, java.io.File(apkPath))) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("No app found to install APK.", duration = SnackbarDuration.Short)
                        }
                    }
                },
                onCancel = {
                    pendingPlayProtectApkPath = null
                }
            )
        }

        // Export-time Page Setup bottom sheet for multi-page bills
        pendingPageSetup?.let { payload ->
            val pendingAction = runCatching { PageSetupExportAction.valueOf(payload.actionName) }.getOrNull()
            val pendingMemo = remember(payload.memoJson) {
                runCatching { exportGson.fromJson(payload.memoJson, CashMemo::class.java) }.getOrNull()
            }
            val pendingSettings = remember(payload.settingsJson) {
                runCatching { exportGson.fromJson(payload.settingsJson, BusinessSettings::class.java) }.getOrNull()
            }
            if (pendingAction == null || pendingMemo == null || pendingSettings == null) {
                LaunchedEffect(payload) { pendingPageSetupJson = null }
            } else {
                PageSetupBottomSheet(
                    action = pendingAction,
                    itemCount = pendingMemo.items.size,
                    layout = pendingSettings.billExportLayout,
                    initialPerPage = payload.chosenPerPage,
                    onChosenPerPageChanged = { updated ->
                        if (updated != payload.chosenPerPage) {
                            pendingPageSetupJson = exportGson.toJson(payload.copy(chosenPerPage = updated))
                        }
                    },
                    rememberAsDefault = payload.rememberAsDefault,
                    onRememberAsDefaultChanged = { updated ->
                        if (updated != payload.rememberAsDefault) {
                            pendingPageSetupJson = exportGson.toJson(payload.copy(rememberAsDefault = updated))
                        }
                    },
                    onConfirm = { chosenPerPage, rememberAsDefault ->
                        pendingPageSetupJson = null
                        val clamped = BillPagination.clamp(chosenPerPage)
                        if (rememberAsDefault) {
                            viewModel.setItemsPerPage(clamped)
                        }
                        val effectiveSettings = pendingSettings.copy(itemsPerPage = clamped)
                        scope.launch {
                            performMemoExport(
                                context = context,
                                snackbarHostState = snackbarHostState,
                                action = pendingAction,
                                memo = pendingMemo,
                                settings = effectiveSettings
                            )
                        }
                    },
                    onCancel = {
                        pendingPageSetupJson = null
                    }
                )
            }
        }

        // Sync confirmation & collision dialogs
        uiState.takenNumberPrompt?.let { prompt ->
            TakenNumberDialog(
                prompt = prompt,
                onUseSuggestion = viewModel::confirmUseSuggestedNumber,
                onPickAnother = viewModel::dismissTakenPromptAndFocusNumber
            )
        }
        uiState.offlineSharePrompt?.let { prompt ->
            OfflineShareConfirmDialog(
                prompt = prompt,
                onShareAnyway = viewModel::confirmOfflineShareAnyway,
                onWait = viewModel::dismissOfflineSharePrompt
            )
        }
        uiState.saveRetryPrompt?.let { prompt ->
            SaveRetryDialog(
                prompt = prompt,
                onRetry = viewModel::retryFailedSave,
                onDismiss = viewModel::dismissSaveRetryPrompt
            )
        }

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .padding(bottom = bottomOverlayInset.value)
                        .padding(horizontal = 12.dp)
                        .widthIn(max = 480.dp)
                ) { data ->
                    SwipeToDismissBox(
                        state = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value != SwipeToDismissBoxValue.Settled) {
                                    data.dismiss()
                                    true
                                } else false
                            }
                        ),
                        backgroundContent = {}
                    ) {
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(12.dp),
                            containerColor = NurseryColors.InkDark,
                            contentColor = Color.White
                        )
                    }
                }
            },
            containerColor = NurseryColors.CreamBackground,
            topBar = {
                val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = uiState.settings.shopNameHindi,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${uiState.settings.shopNameEnglish} • Cashmemo AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NurseryColors.Maroon,
                        actionIconContentColor = Color.White
                    ),
                    actions = {
                        SyncStatusChip(
                            syncEnabled = uiState.centralSync.syncEnabled,
                            connection = uiState.centralSync.connection,
                            status = uiState.centralSync.status,
                            onClick = viewModel::openCentralSyncSettings,
                            iconOnly = isLargeScale,
                            remotePulseAtMs = uiState.centralSync.remotePulseAtMs,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                        IconButton(onClick = { viewModel.navigateTo(AppDestination.SETTINGS) }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(containerColor = NurseryColors.PaperSurface) {
                    navItems.forEach { (destination, icon) ->
                        NavigationBarItem(
                            selected = uiState.activeDestination == destination,
                            onClick = { viewModel.navigateTo(destination) },
                            icon = { Icon(icon, contentDescription = destination.label) },
                            label = {
                                val currentDensity = LocalDensity.current
                                val cappedDensity = remember(currentDensity) {
                                    Density(
                                        density = currentDensity.density,
                                        fontScale = currentDensity.fontScale.coerceAtMost(CompactTokens.LARGE_SCALE_THRESHOLD)
                                    )
                                }
                                CompositionLocalProvider(LocalDensity provides cappedDensity) {
                                    Text(
                                        text = destination.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)

            when (uiState.activeDestination) {
                AppDestination.SCANNER -> ScannerScreen(
                    scannerState = uiState.scanner,
                    settings = uiState.settings,
                    scannerDraftRestored = uiState.scannerDraftRestored,
                    onDiscardRestoredDraft = viewModel::discardRestoredScannerDraft,
                    onUpdatePendingAiReview = viewModel::updatePendingAiReviewDraft,
                    onSelectScanEngine = viewModel::setScanEngine,
                    onSelectTranslationMode = viewModel::setTranslationMode,
                    onImageCaptured = viewModel::processImageForOcr,
                    onOpenApiKeySetup = viewModel::openApiKeyPrompt,
                    onDismissApiKeyPrompt = viewModel::dismissApiKeyPrompt,
                    onSaveGeminiConfig = viewModel::saveGeminiConfigAndResumeScan,
                    onDetectFlashModels = viewModel::detectAvailableGeminiModels,
                    onOpenAiPaste = viewModel::openAiPaste,
                    onCloseAiPaste = viewModel::closeAiPaste,
                    onUpdateAiPasteText = viewModel::updateAiPasteText,
                    onSubmitAiPaste = viewModel::submitAiPaste,
                    onConfirmAiReview = viewModel::applyAiReviewToEditor,
                    onDismissAiReview = viewModel::dismissAiReviewDialog,
                    onOpenReview = viewModel::openReviewFromLastScan,
                    onNewBlankMemo = viewModel::startNewBlankMemo,
                    modifier = contentModifier
                )

                AppDestination.EDITOR -> ReviewEditorScreen(
                    editorState = uiState.editor,
                    settings = uiState.settings,
                    customers = uiState.customers,
                    plantRates = uiState.plantRates,
                    centralSync = uiState.centralSync,
                    focusMemoNumberNonce = uiState.focusMemoNumberNonce,
                    draftRestored = uiState.editorDraftRestored,
                    onDiscardRestoredDraft = viewModel::discardRestoredEditorDraft,
                    onSnapToLiveNumber = viewModel::snapEditorToLiveNumber,
                    onLoadRemoteVersion = viewModel::loadRemoteVersionIntoEditor,
                    onKeepLocalVersion = viewModel::keepLocalEditorVersion,
                    onUpdateMemoNumber = viewModel::updateMemoNumber,
                    onUpdateDate = viewModel::updateDate,
                    onToggleMemoType = viewModel::toggleMemoType,
                    onUpdateDueDate = viewModel::updateDueDate,
                    onUpdateOrderStatus = viewModel::updateOrderStatusInEditor,
                    onUpdateCustomerName = viewModel::updateCustomerName,
                    onUpdateCustomerMobile = viewModel::updateCustomerMobile,
                    onUpdateCustomerAddress = viewModel::updateCustomerAddress,
                    onSelectCustomer = viewModel::applyCustomerSuggestion,
                    onAddCustomerToLedger = viewModel::addCurrentCustomerToLedger,
                    lastTierForCustomer = { name, phone -> viewModel.lastTierFor(name, phone, uiState.editor.editingMemoId) },
                    onCustomerFieldFocusLost = { viewModel.checkAndAutoApplyRememberedTier(uiState.editor.customerName, uiState.editor.customerMobile) },
                    onToggleWholesale = viewModel::toggleWholesaleMode,
                    onAddItemRow = viewModel::addItemRow,
                    onCloneItemRow = viewModel::cloneItemRow,
                    onRemoveItemRow = viewModel::removeItemRow,
                    onMoveItemRow = viewModel::moveItemRow,
                    onUpdateItemDescription = viewModel::updateItemDescription,
                    onUpdateItemQuantity = viewModel::updateItemQuantity,
                    onUpdateItemRate = viewModel::updateItemRate,
                    onSelectPlantRate = viewModel::applyPlantRateSuggestion,
                    onResetItemRate = viewModel::resetItemToSavedRate,
                    onSavePlantRate = viewModel::savePlantRate,
                    onUpdateDiscount = viewModel::updateDiscount,
                    onUpdateDiscountType = viewModel::updateDiscountType,
                    onUpdateTaxPercentage = viewModel::updateTaxPercentage,
                    onUpdatePreviousDues = viewModel::updatePreviousDues,
                    onUpdatePaidAmount = viewModel::updatePaidAmount,
                    onUpdatePaymentMethod = viewModel::updatePaymentMethod,
                    onUpdatePaymentNote = viewModel::updatePaymentStatusNote,
                    onSelectExportLayout = viewModel::setBillExportLayout,
                    onSaveMemo = viewModel::saveCurrentMemo,
                    onShareAsJpeg = viewModel::shareCurrentEditorAsJpeg,
                    onShareAsPdf = viewModel::shareCurrentEditorAsPdf,
                    onSavePermanentQr = { vpa, payee, note -> viewModel.savePermanentUpiConfig(vpa, payee, note) },
                    onNewMemo = viewModel::startNewBlankMemo,
                    modifier = contentModifier
                )

                AppDestination.HISTORY -> HistoryDashboardScreen(
                    memos = uiState.filteredMemos,
                    orders = uiState.filteredOrders,
                    stats = uiState.dashboardStats,
                    orderStats = uiState.orderStats,
                    settings = uiState.settings,
                    centralSync = uiState.centralSync,
                    rollForwardTargets = uiState.rollForwardTargets,
                    onResolveDuplicateNumber = viewModel::resolveDuplicateBillNumber,
                    onKeepDuplicateAsIs = viewModel::keepDuplicateNumberAsIs,
                    historyTab = uiState.historyTab,
                    searchQuery = uiState.searchQuery,
                    selectedDate = uiState.selectedHistoryDate,
                    activeFilter = uiState.historyFilter,
                    activeOrderFilter = uiState.orderFilter,
                    onHistoryTabChange = viewModel::setHistoryTab,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSelectedDateChange = viewModel::updateSelectedHistoryDate,
                    onFilterChange = viewModel::updateHistoryFilter,
                    onOrderFilterChange = viewModel::updateOrderFilter,
                    onDeliverOrder = viewModel::startDeliverOrder,
                    onEditMemo = viewModel::editMemo,
                    onDuplicateMemo = viewModel::duplicateMemo,
                    onPrintMemo = viewModel::printMemo,
                    onShareMemo = viewModel::shareMemoSummary,
                    onShareMemoJpeg = viewModel::shareMemoAsJpeg,
                    onShareMemoPdf = viewModel::shareMemoAsPdf,
                    onDeleteMemo = viewModel::deleteMemo,
                    modifier = contentModifier
                )

                AppDestination.LEDGER -> CatalogLedgerScreen(
                    customers = uiState.customers,
                    customerPhotoMetas = uiState.customerPhotoMetas,
                    loadCustomerPhotoBytes = viewModel::getCustomerPhotoBytes,
                    onSetCustomerPhoto = viewModel::setCustomerPhoto,
                    onRemoveCustomerPhoto = viewModel::removeCustomerPhoto,
                    memos = uiState.allMemos,
                    payments = uiState.payments,
                    plantRates = uiState.plantRates,
                    settings = uiState.settings,
                    rateScan = uiState.rateScan,
                    ledgerTab = uiState.ledgerTab,
                    onLedgerTabChange = viewModel::setLedgerTab,
                    selectedCustomerId = uiState.selectedCustomerId,
                    onSelectedCustomerIdChange = viewModel::setSelectedCustomerId,
                    draftStore = draftStore,
                    rateDraftRestored = uiState.rateDraftRestored,
                    onDiscardRestoredRateDraft = viewModel::discardRestoredRateDraft,
                    onUpdatePendingRateReviewDraft = viewModel::updatePendingRateReviewDraft,
                    onSelectScanEngine = viewModel::setScanEngine,
                    onSelectRateNameStyle = viewModel::setRateNameStyle,
                    onScanRateImage = viewModel::scanRateListImage,
                    onOpenRatePaste = viewModel::openRatePaste,
                    onCloseRatePaste = viewModel::closeRatePaste,
                    onUpdateRatePasteText = viewModel::updateRatePasteText,
                    onSubmitRatePaste = viewModel::submitRatePaste,
                    onFileRatesParsed = { rows -> viewModel.showRateReview(rows, RateReviewSource.FILE) },
                    onDismissRateReview = viewModel::dismissRateReview,
                    onConfirmRateImport = viewModel::confirmRateImport,
                    onClearRateScanError = viewModel::clearRateScanError,
                    onOpenSettings = { viewModel.navigateTo(AppDestination.SETTINGS) },
                    onSaveCustomer = viewModel::saveCustomer,
                    onReceivePayment = viewModel::receiveCustomerPayment,
                    onRecordBillPayment = viewModel::recordBillPayment,
                    onUndoBillPayment = viewModel::deletePaymentForUndo,
                    onDeletePayment = viewModel::deleteCustomerPayment,
                    onRecalculateCustomer = viewModel::recalculateCustomerBalance,
                    onDeleteCustomer = viewModel::deleteCustomer,
                    onCreateBillForCustomer = viewModel::createNewBillForCustomer,
                    onEditMemo = viewModel::editMemo,
                    onPrintMemo = viewModel::printMemo,
                    onShareMemoJpeg = viewModel::shareMemoAsJpeg,
                    onShareMemoPdf = viewModel::shareMemoAsPdf,
                    onSavePlantRate = viewModel::savePlantRate,
                    onDeletePlantRate = viewModel::deletePlantRate,
                    onExportPlantRatesJson = viewModel::exportPlantRatesJson,
                    onExportPlantRatesCsv = viewModel::exportPlantRatesCsv,
                    modifier = contentModifier
                )

                AppDestination.NOTES -> NotesScreen(
                    notesState = notesUiState,
                    customers = uiState.customers,
                    pendingOrders = uiState.allOrders.filter { it.orderStatus == com.vishalnursery.cashmemo.domain.model.OrderStatus.PENDING },
                    notesTab = uiState.notesTab,
                    onNotesTabChange = viewModel::setNotesTab,
                    draftStore = draftStore,
                    onSearchQueryChange = notesViewModel::updateSearchQuery,
                    onTodoFilterChange = notesViewModel::updateTodoFilter,
                    onSaveNote = notesViewModel::saveNote,
                    onTogglePinNote = notesViewModel::togglePinNote,
                    onDeleteNote = notesViewModel::deleteNote,
                    onSaveTodo = notesViewModel::saveTodo,
                    onToggleTodoDone = notesViewModel::toggleTodoDone,
                    onDeleteTodo = notesViewModel::deleteTodo,
                    modifier = contentModifier
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    settings = uiState.settings,
                    appearance = appearance,
                    activeFontDescriptor = activeFontDescriptor,
                    catalogEntries = catalogEntries,
                    downloadedFontIds = downloadedFontIds,
                    downloadStates = downloadStates,
                    downloadedStats = downloadedStats,
                    resolveDownloadedDescriptor = appearanceStore::descriptorForDownloaded,
                    onChangeCustomScale = { scale ->
                        scope.launch { appearanceStore.setCustomScale(scale) }
                    },
                    onSelectBuiltInOrCustomFont = { fontId ->
                        scope.launch { appearanceStore.selectBuiltInOrCustomFont(fontId) }
                    },
                    onSelectOrDownloadCatalogFont = { entry ->
                        appearanceStore.selectOrDownloadCatalogFont(entry)
                    },
                    onRetryFontDownload = { entry ->
                        appearanceStore.downloadAndApplyFont(entry)
                    },
                    onCancelFontDownload = { fontId ->
                        appearanceStore.cancelFontDownload(fontId)
                    },
                    onDeleteDownloadedFont = { fontId ->
                        scope.launch { appearanceStore.deleteDownloadedFont(fontId) }
                    },
                    onDeleteAllDownloadedFonts = {
                        scope.launch { appearanceStore.deleteAllDownloadedFonts() }
                    },
                    onImportCustomFont = { uri ->
                        scope.launch {
                            appearanceStore.importCustomFont(uri).onFailure { err ->
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    err.localizedMessage ?: context.getString(R.string.appearance_custom_font_pick_failed),
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    },
                    onRemoveCustomFont = {
                        scope.launch { appearanceStore.removeCustomFont() }
                    },
                    onResetAppearance = {
                        scope.launch { appearanceStore.resetToDefault() }
                    },
                    draftStore = draftStore,
                    onExportCsvReport = viewModel::exportCsvReport,
                    centralSync = uiState.centralSync,
                    openCentralSyncNonce = uiState.openCentralSyncNonce,
                    onToggleCentralSync = viewModel::setCentralSyncEnabled,
                    onSignInCentralSync = viewModel::signInCentralSync,
                    onSignOutCentralSync = viewModel::signOutCentralSync,
                    onSyncNowCentralSync = viewModel::syncNowCentralSync,
                    onOpenFirstTimeSyncSetup = viewModel::openFirstTimeSyncSetup,
                    onRunFirstTimeSyncSetup = viewModel::runFirstTimeSyncSetup,
                    onDismissFirstTimeSyncSetup = viewModel::dismissFirstTimeSyncSetup,
                    onResolveDuplicateNumber = viewModel::resolveDuplicateBillNumber,
                    onKeepDuplicateAsIs = viewModel::keepDuplicateNumberAsIs,
                    isSyncing = uiState.isSyncing,
                    syncProgressText = uiState.syncProgressText,
                    lastSyncStatus = uiState.lastSyncStatus,
                    dryRunPreview = uiState.dryRunPreview,
                    availableFlashModels = uiState.scanner.availableFlashModels,
                    isDetectingModels = uiState.scanner.isDetectingModels,
                    safetySnapshots = viewModel.listSafetySnapshots(),
                    updateState = uiState.updateState,
                    onCheckForUpdates = viewModel::checkForUpdatesManual,
                    onStartDownloadAndInstall = { available -> viewModel.startDownloadAndInstall(context, available) },
                    onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                    onInstallDownloadedApk = { file -> viewModel.installDownloadedApk(context, file) },
                    onSaveSettings = { s, onResult -> viewModel.saveSettings(s, onResult) },
                    onSavePermanentQr = { vpa, payee, note -> viewModel.savePermanentUpiConfig(vpa, payee, note) },
                    onDetectFlashModels = viewModel::detectAvailableGeminiModels,
                    onTestConnection = viewModel::testConnection,
                    onRequestSync = viewModel::requestSyncDryRun,
                    onConfirmDryRun = viewModel::confirmDryRun,
                    onDismissDryRun = viewModel::dismissDryRun,
                    onRestoreSnapshot = viewModel::restoreSnapshotFile,
                    onExportJsonBackup = viewModel::exportJsonBackup,
                    onImportJsonBackup = viewModel::importBackupJson,
                    onClose = viewModel::closeSettings,
                    modifier = contentModifier
                )
            }
        }
    }
}

private suspend fun performMemoExport(
    context: android.content.Context,
    snackbarHostState: SnackbarHostState,
    action: PageSetupExportAction,
    memo: CashMemo,
    settings: BusinessSettings
) {
    when (action) {
        PageSetupExportAction.PRINT -> CashmemoPrintHelper.printCashMemo(context, memo, settings)
        PageSetupExportAction.SHARE_JPEG -> {
            runCatching {
                val files = withContext(Dispatchers.Default) {
                    BillDocumentRenderer.renderJpegFiles(context, memo, settings)
                }
                val prefix = if (memo.isOrder) "OrderMemo" else "CashMemo"
                ShareExportHelper.shareImageFiles(
                    context = context,
                    files = files,
                    subject = "${prefix}_${memo.memoNumber}"
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    "JPEG export failed: ${err.localizedMessage}",
                    duration = SnackbarDuration.Short
                )
            }
        }
        PageSetupExportAction.SHARE_PDF -> {
            runCatching {
                val file = withContext(Dispatchers.Default) {
                    BillDocumentRenderer.renderPdfFile(context, memo, settings)
                }
                val prefix = if (memo.isOrder) "OrderMemo" else "CashMemo"
                ShareExportHelper.sharePdfFile(
                    context = context,
                    file = file,
                    subject = "${prefix}_${memo.memoNumber}.pdf"
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    "PDF export failed: ${err.localizedMessage}",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
}
