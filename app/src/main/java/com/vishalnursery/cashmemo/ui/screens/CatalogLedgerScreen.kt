@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.vishalnursery.cashmemo.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.vishalnursery.cashmemo.data.local.BillPaymentConfirmDraft
import com.vishalnursery.cashmemo.data.local.CustomerFormDraft
import com.vishalnursery.cashmemo.data.local.CustomerPhotoProcessor
import com.vishalnursery.cashmemo.data.local.DraftStore
import com.vishalnursery.cashmemo.data.local.PendingCustomerPhotoDraft
import com.vishalnursery.cashmemo.data.local.PlantRateFormDraft
import com.vishalnursery.cashmemo.data.local.SettleDueDraft
import com.vishalnursery.cashmemo.data.repository.PlantRateImportPolicy
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.PaymentAllocation
import com.vishalnursery.cashmemo.domain.model.PlantRate
import com.vishalnursery.cashmemo.domain.model.RateNameStyle
import com.vishalnursery.cashmemo.domain.model.ScanEngine
import com.vishalnursery.cashmemo.domain.model.round2
import com.vishalnursery.cashmemo.domain.util.AiPrompts
import com.vishalnursery.cashmemo.domain.util.AiTextParser
import com.vishalnursery.cashmemo.domain.util.CustomerMatcher
import com.vishalnursery.cashmemo.domain.util.IndianCurrencyFormatter
import com.vishalnursery.cashmemo.domain.util.ParsedRateRow
import com.vishalnursery.cashmemo.domain.util.PaymentAllocator
import com.vishalnursery.cashmemo.domain.util.PlantNameMatcher
import com.vishalnursery.cashmemo.domain.util.RollForward
import com.vishalnursery.cashmemo.ui.components.AiPasteSheet
import com.vishalnursery.cashmemo.ui.components.CollapsibleHeaderPanel
import com.vishalnursery.cashmemo.ui.components.CompactCard
import com.vishalnursery.cashmemo.ui.components.CompactChip
import com.vishalnursery.cashmemo.ui.components.CompactSearchBar
import com.vishalnursery.cashmemo.ui.components.CompactStickyHeaderContainer
import com.vishalnursery.cashmemo.ui.components.CompactTabHeader
import com.vishalnursery.cashmemo.ui.components.DiscardChangesConfirmDialog
import com.vishalnursery.cashmemo.ui.components.DraftRestoredChip
import com.vishalnursery.cashmemo.ui.components.OverscrollLazyColumn
import com.vishalnursery.cashmemo.ui.components.PagerTabSync
import com.vishalnursery.cashmemo.ui.components.PanelToggleButton
import com.vishalnursery.cashmemo.ui.components.ScaleSafeKpiRow
import com.vishalnursery.cashmemo.ui.components.ScaleSafeSplitRow
import com.vishalnursery.cashmemo.ui.components.StatPillItem
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import com.vishalnursery.cashmemo.ui.viewmodel.RateReviewSource
import com.vishalnursery.cashmemo.ui.viewmodel.RateScanUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class PlantRateSortOrder(val label: String) {
    A_TO_Z("Name (A To Z)"),
    RECENTLY_UPDATED("Recently Updated"),
    PRICE_LOW_HIGH("Price: Low To High"),
    PRICE_HIGH_LOW("Price: High To Low")
}

internal fun isCustomersFilterActive(searchQuery: String, filterMode: Int): Boolean {
    return searchQuery.isNotBlank() || filterMode != 0
}

internal fun isPlantRatesCategoryActive(selectedCategory: String): Boolean {
    return selectedCategory != "All"
}

internal data class CustomerAvatarColors(
    val background: Color,
    val content: Color
)

internal object CustomerAvatarUtils {
    private val neutralPalettes = listOf(
        CustomerAvatarColors(NurseryColors.MaroonLight, NurseryColors.Maroon),
        CustomerAvatarColors(NurseryColors.BotanicalGreenLight, NurseryColors.BotanicalGreen),
        CustomerAvatarColors(NurseryColors.GoldAccent.copy(alpha = 0.16f), NurseryColors.MaroonDark),
        CustomerAvatarColors(NurseryColors.CreamBackground, NurseryColors.InkDark)
    )

    fun initialsFor(name: String): String {
        val parts = name.trim()
            .split(Regex("\\s+"))
            .mapNotNull { firstLetterOrDigit(it) }
        return when (parts.size) {
            0 -> ""
            1 -> parts[0]
            else -> parts[0] + parts[1]
        }
    }

    private fun firstLetterOrDigit(word: String): String? {
        var i = 0
        while (i < word.length) {
            val cp = word.codePointAt(i)
            if (Character.isLetterOrDigit(cp)) {
                return String(Character.toChars(Character.toUpperCase(cp)))
            }
            i += Character.charCount(cp)
        }
        return null
    }

    fun colorsFor(name: String, hasDue: Boolean): CustomerAvatarColors {
        return if (hasDue) {
            CustomerAvatarColors(NurseryColors.DueRedContainer, NurseryColors.DueRed)
        } else {
            CustomerAvatarColors(NurseryColors.BotanicalGreenLight, NurseryColors.BotanicalGreen)
        }
    }

    fun neutralColorsFor(name: String): CustomerAvatarColors {
        val normalized = name.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return neutralPalettes.first()
        val hash = normalized.fold(0) { acc, ch -> acc * 31 + ch.code }
        val index = (hash and Int.MAX_VALUE) % neutralPalettes.size
        return neutralPalettes[index]
    }
}

internal fun customerDisplayNote(customer: CustomerProfile): String? {
    val note = customer.lastPromiseNote.trim()
    if (note.isBlank()) return null
    val hasDue = customer.outstandingBalance > 0.009
    return if (hasDue) {
        if (note.equals("Fully Paid", ignoreCase = true)) "Carry Forward" else note
    } else if (
        note.equals("Fully Paid", ignoreCase = true) ||
        note.equals("Carry Forward", ignoreCase = true) ||
        note.contains("due", ignoreCase = true) ||
        note.contains("carry", ignoreCase = true) ||
        note.contains("pending", ignoreCase = true) ||
        note.contains("balance", ignoreCase = true)
    ) {
        null
    } else {
        note
    }
}

internal object CustomerPhotoBitmapCache {
    private val lock = Any()
    private val cache = object : LruCache<String, Bitmap>(64) {}

    fun get(customerId: String, updatedAt: Long): Bitmap? {
        if (customerId.isBlank() || updatedAt <= 0L) return null
        return synchronized(lock) { cache.get("$customerId:$updatedAt") }
    }

    fun put(customerId: String, updatedAt: Long, bitmap: Bitmap) {
        if (customerId.isBlank() || updatedAt <= 0L) return
        synchronized(lock) { cache.put("$customerId:$updatedAt", bitmap) }
    }
}

internal fun filterTwoDecimalAmountInput(raw: String): String {
    if (raw.isEmpty()) return ""
    val out = StringBuilder(raw.length)
    var seenDot = false
    var decimals = 0
    for (ch in raw) {
        when {
            ch in '0'..'9' -> {
                if (seenDot) {
                    if (decimals < 2) {
                        out.append(ch)
                        decimals++
                    }
                } else {
                    out.append(ch)
                }
            }
            ch == '.' && !seenDot -> {
                seenDot = true
                if (out.isEmpty()) out.append('0')
                out.append('.')
            }
        }
    }
    return out.toString()
}

internal fun formatTwoDecimalAmount(amount: Double): String {
    val clean = round2(maxOf(0.0, amount))
    return if (clean % 1.0 == 0.0) {
        clean.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", clean).trimEnd('0').trimEnd('.')
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CatalogLedgerScreen(
    customers: List<CustomerProfile>,
    memos: List<CashMemo>,
    payments: List<CustomerPayment>,
    plantRates: List<PlantRate>,
    settings: BusinessSettings,
    rateScan: RateScanUiState,
    customerPhotoMetas: Map<String, Long> = emptyMap(),
    loadCustomerPhotoBytes: suspend (String) -> ByteArray? = { null },
    onSetCustomerPhoto: suspend (String, ByteArray) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onRemoveCustomerPhoto: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    ledgerTab: Int = 0,
    onLedgerTabChange: (Int) -> Unit = {},
    selectedCustomerId: String? = null,
    onSelectedCustomerIdChange: (String?) -> Unit = {},
    draftStore: DraftStore? = null,
    rateDraftRestored: Boolean = false,
    onDiscardRestoredRateDraft: () -> Unit = {},
    onUpdatePendingRateReviewDraft: (List<ParsedRateRow>, Set<String>?, String?) -> Unit = { _, _, _ -> },
    onSelectScanEngine: (ScanEngine) -> Unit,
    onSelectRateNameStyle: (RateNameStyle) -> Unit,
    onScanRateImage: (Uri) -> Unit,
    onOpenRatePaste: (String?) -> Unit,
    onCloseRatePaste: () -> Unit,
    onUpdateRatePasteText: (String) -> Unit,
    onSubmitRatePaste: () -> Unit,
    onFileRatesParsed: (List<ParsedRateRow>) -> Unit,
    onDismissRateReview: () -> Unit,
    onConfirmRateImport: (List<PlantRate>, PlantRateImportPolicy) -> Unit,
    onClearRateScanError: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveCustomer: (CustomerProfile) -> Unit,
    onReceivePayment: (String, Double, String, String, String, Set<String>?) -> Unit = { _, _, _, _, _, _ -> },
    onRecordBillPayment: suspend (customerId: String, billId: String, amount: Double, method: String, date: String, note: String, paymentId: String) -> Result<CustomerPayment> = { _, _, _, _, _, _, _ ->
        Result.failure(IllegalStateException("Payment handler unavailable"))
    },
    onUndoBillPayment: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onDeletePayment: (String) -> Unit,
    onRecalculateCustomer: (String) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onCreateBillForCustomer: (CustomerProfile) -> Unit,
    onEditMemo: (CashMemo) -> Unit,
    onPrintMemo: (CashMemo) -> Unit,
    onShareMemoJpeg: (CashMemo) -> Unit,
    onShareMemoPdf: (CashMemo) -> Unit,
    onSavePlantRate: (PlantRate) -> Unit,
    onDeletePlantRate: (String) -> Unit,
    onExportPlantRatesJson: () -> Unit = {},
    onExportPlantRatesCsv: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = ledgerTab.coerceIn(0, 1)) { 2 }

    PagerTabSync(
        pagerState = pagerState,
        targetTab = ledgerTab,
        onTargetTabChange = onLedgerTabChange
    )

    // Hoisted session-persisted header states (default collapsed per opening of Ledger screen)
    var customersPanelExpanded by rememberSaveable { mutableStateOf(false) }
    var customerSearchQuery by rememberSaveable { mutableStateOf("") }
    var customerFilterMode by rememberSaveable { mutableStateOf(0) } // 0 = All, 1 = Due

    var ratesPanelExpanded by rememberSaveable { mutableStateOf(false) }
    var rateSearchQuery by rememberSaveable { mutableStateOf("") }
    var rateSelectedCategory by rememberSaveable { mutableStateOf("All") }
    var rateSortOrderName by rememberSaveable { mutableStateOf(PlantRateSortOrder.A_TO_Z.name) }
    val rateSortOrder = PlantRateSortOrder.entries.firstOrNull { it.name == rateSortOrderName }
        ?: PlantRateSortOrder.A_TO_Z

    // Initial DraftStore reads for dialogs restored after process death
    val initialCustDraft = remember(draftStore) { draftStore?.readCustomerForm() }
    val initialRateDraft = remember(draftStore) { draftStore?.readPlantRateForm() }
    LaunchedEffect(draftStore) {
        draftStore?.clearSettleDue()
        CustomerPhotoProcessor.pruneStaleTempFiles(context)
    }

    // Dialog & Flow States (rememberSaveable + DraftStore)
    var showCustomerFormDialog by rememberSaveable { mutableStateOf(initialCustDraft != null) }
    var editingCustomerId by rememberSaveable { mutableStateOf(initialCustDraft?.editingCustomerId) }
    var custDraftRestored by rememberSaveable { mutableStateOf(initialCustDraft != null) }

    var showPlantRateDialog by rememberSaveable { mutableStateOf(initialRateDraft != null) }
    var editingPlantRateId by rememberSaveable { mutableStateOf(initialRateDraft?.editingRateId) }
    var plantRateDraftRestored by rememberSaveable { mutableStateOf(initialRateDraft != null) }

    var deletingPlantRateId by rememberSaveable { mutableStateOf<String?>(null) }
    val deletingPlantRate = plantRates.firstOrNull { it.id == deletingPlantRateId }

    var deletingCustomerId by rememberSaveable { mutableStateOf<String?>(null) }
    val deletingCustomer = customers.firstOrNull { it.id == deletingCustomerId }

    // File Import launcher (JSON / CSV)
    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val parsed = parsePlantRatesFromUri(context, uri)
                if (parsed.isNotEmpty()) {
                    onFileRatesParsed(parsed)
                }
            }
        }
    }

    // Camera & Gallery launchers
    val photoFile = remember {
        val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
        File(scansDir, "rate_list_capture.jpg")
    }
    val photoUri = remember {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onScanRateImage(uri)
        }
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            onScanRateImage(photoUri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                takePhotoLauncher.launch(photoUri)
            } catch (e: Exception) {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        } else {
            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    fun launchCamera() {
        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            try {
                takePhotoLauncher.launch(photoUri)
            } catch (e: Exception) {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Modal: Customer Dialog (Add / Edit)
    if (showCustomerFormDialog) {
        val editingTarget = editingCustomerId?.let { id -> customers.firstOrNull { it.id == id } }
        CustomerFormDialog(
            title = if (editingTarget != null || editingCustomerId != null) "Edit Customer" else "Add Customer",
            initial = editingTarget,
            restoredDraft = if (custDraftRestored) initialCustDraft else null,
            onDraftChange = { name, phone, addr ->
                draftStore?.scheduleSaveCustomerForm(
                    CustomerFormDraft(
                        editingCustomerId = editingCustomerId,
                        name = name,
                        mobile = phone,
                        address = addr
                    )
                )
            },
            onDismiss = {
                draftStore?.clearCustomerForm()
                custDraftRestored = false
                showCustomerFormDialog = false
                editingCustomerId = null
            },
            onSave = { saved ->
                onSaveCustomer(saved)
                draftStore?.clearCustomerForm()
                custDraftRestored = false
                showCustomerFormDialog = false
                editingCustomerId = null
            }
        )
    }

    // Modal: Plant Rate Dialog (Add / Edit)
    if (showPlantRateDialog) {
        val editingRate = editingPlantRateId?.let { id -> plantRates.firstOrNull { it.id == id } }
        PlantRateDialog(
            initial = editingRate,
            allRates = plantRates,
            currencySymbol = settings.currencySymbol,
            restoredDraft = if (plantRateDraftRestored) initialRateDraft else null,
            onDraftChange = { n, c, r, w ->
                draftStore?.scheduleSavePlantRateForm(
                    PlantRateFormDraft(
                        editingRateId = editingPlantRateId,
                        name = n,
                        category = c,
                        retailPrice = r,
                        wholesalePrice = w
                    )
                )
            },
            onDismiss = {
                draftStore?.clearPlantRateForm()
                plantRateDraftRestored = false
                showPlantRateDialog = false
                editingPlantRateId = null
            },
            onSave = { savedRate ->
                onSavePlantRate(savedRate)
                draftStore?.clearPlantRateForm()
                plantRateDraftRestored = false
                showPlantRateDialog = false
                editingPlantRateId = null
            },
            onDelete = { target ->
                draftStore?.clearPlantRateForm()
                plantRateDraftRestored = false
                deletingPlantRateId = target.id
            }
        )
    }

    // Modal: Delete confirmation with Undo
    deletingPlantRate?.let { rate ->
        AlertDialog(
            onDismissRequest = { deletingPlantRateId = null },
            title = { Text("Delete Plant Rate") },
            text = { Text("Are you sure you want to remove '${rate.name}' from your saved plant rates?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlantRate(rate.id)
                        deletingPlantRateId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.DueRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlantRateId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal: Delete Customer confirmation
    deletingCustomer?.let { customer ->
        AlertDialog(
            onDismissRequest = { deletingCustomerId = null },
            title = { Text("Delete Customer?") },
            text = {
                Text(
                    "Remove '${customer.name}' from Customers? Existing cash memos will remain in History."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomer(customer.id)
                        deletingCustomerId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.DueRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCustomerId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal: Rate Import / Scan Review Dialog (Part 8)
    rateScan.pendingRows?.let { rows ->
        RateImportReviewDialog(
            parsedRows = rows,
            source = rateScan.pendingSource,
            imageUri = rateScan.imageUri,
            existingRates = plantRates,
            currencySymbol = settings.currencySymbol,
            draftRestored = rateDraftRestored,
            onDiscardRestoredDraft = onDiscardRestoredRateDraft,
            onDraftChange = onUpdatePendingRateReviewDraft,
            onDismiss = onDismissRateReview,
            onApply = onConfirmRateImport
        )
    }

    // Modal: AI Paste Sheet for Rate List (Part 6)
    if (rateScan.isPasteOpen) {
        AiPasteSheet(
            title = "Rate List From Another AI",
            promptText = AiPrompts.getRateListPrompt(settings.rateNameStyle),
            hint = "Paste the AI's reply here",
            liveStatus = { text ->
                if (text.isBlank()) null
                else {
                    val parsed = AiTextParser.parseRateList(text)
                    val needPrice = parsed.count { it.wholesalePrice == 0.0 && it.retailPrice == 0.0 }
                    if (parsed.isNotEmpty()) {
                        "${parsed.size} plants found" + (if (needPrice > 0) " - $needPrice need a price" else "")
                    } else {
                        "No plants detected yet"
                    }
                }
            },
            onSubmit = { onSubmitRatePaste() },
            onDismiss = onCloseRatePaste,
            imageUri = rateScan.imageUri,
            onPickImage = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            currentTranslationMode = settings.translationMode,
            onSelectTranslationMode = {},
            chipsCaption = "Plant Names",
            chipLabels = RateNameStyle.entries.map { it.label },
            selectedChipIndex = RateNameStyle.entries.indexOf(settings.rateNameStyle),
            onSelectChip = { onSelectRateNameStyle(RateNameStyle.entries[it]) },
            readyCheck = { AiTextParser.parseRateList(it).isNotEmpty() },
            submitLabel = "Review Rates",
            pastedText = rateScan.pasteText,
            onPastedTextChanged = onUpdateRatePasteText,
            draftRestored = rateDraftRestored && rateScan.pendingRows == null,
            onDiscardDraft = onDiscardRestoredRateDraft
        )
    }

    // Modal: Customer Profile & Bills Dialog
    selectedCustomerId?.let { id ->
        val customer = customers.firstOrNull { it.id == id }
        if (customer != null) {
            val customerBills = remember(customer, memos) {
                filterBillsForCustomer(customer, memos)
            }
            val customerPayments = remember(customer, payments) {
                filterPaymentsForCustomer(customer, payments)
            }
            CustomerProfileHistoryDialog(
                customer = customer,
                bills = customerBills,
                payments = customerPayments,
                currencySymbol = settings.currencySymbol,
                photoUpdatedAt = customerPhotoMetas[customer.id] ?: 0L,
                draftStore = draftStore,
                loadCustomerPhotoBytes = loadCustomerPhotoBytes,
                onSetCustomerPhoto = { bytes -> onSetCustomerPhoto(customer.id, bytes) },
                onRemoveCustomerPhoto = { onRemoveCustomerPhoto(customer.id) },
                onDismiss = {
                    draftStore?.clearBillPaymentDraft()
                    draftStore?.clearPendingCustomerPhoto()
                    onSelectedCustomerIdChange(null)
                },
                onEditCustomer = {
                    editingCustomerId = customer.id
                    custDraftRestored = false
                    showCustomerFormDialog = true
                },
                onRecordBillPayment = { billId, amount, method, date, note, paymentId ->
                    onRecordBillPayment(customer.id, billId, amount, method, date, note, paymentId)
                },
                onUndoBillPayment = onUndoBillPayment,
                onDeletePayment = onDeletePayment,
                onRecalculateCustomer = { onRecalculateCustomer(customer.id) },
                onCreateNewBill = {
                    draftStore?.clearBillPaymentDraft()
                    draftStore?.clearPendingCustomerPhoto()
                    onSelectedCustomerIdChange(null)
                    onCreateBillForCustomer(customer)
                },
                onEditBill = { bill ->
                    draftStore?.clearBillPaymentDraft()
                    draftStore?.clearPendingCustomerPhoto()
                    onSelectedCustomerIdChange(null)
                    onEditMemo(bill)
                },
                onPrintBill = onPrintMemo,
                onShareBillJpeg = onShareMemoJpeg,
                onShareBillPdf = onShareMemoPdf
            )
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sticky compact Tab Row matching History density
        CompactStickyHeaderContainer {
            CompactTabHeader(
                tabs = listOf(
                    "Customers (${customers.size})",
                    "Plant Rates (${plantRates.size})"
                ),
                selectedIndex = pagerState.currentPage,
                onSelectTab = { idx ->
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                }
            )
        }

        val dueCount = remember(customers) { customers.count { it.outstandingBalance > 0.009 } }
        val totalBilled = remember(customers) { customers.sumOf { it.totalPurchased } }
        val totalDue = remember(customers) { customers.sumOf { it.outstandingBalance } }
        val filteredCustomers = remember(customers, customerSearchQuery, customerFilterMode) {
            val q = customerSearchQuery.trim().lowercase()
            customers.filter { cust ->
                val matchFilter = customerFilterMode == 0 || cust.outstandingBalance > 0.009
                val matchSearch = q.isEmpty() ||
                    cust.name.lowercase().contains(q) ||
                    cust.phoneNumber.lowercase().contains(q) ||
                    cust.address.lowercase().contains(q)
                matchFilter && matchSearch
            }
        }
        val distinctCategories = remember(plantRates) {
            listOf("All") + plantRates.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        }
        val filteredRates = remember(plantRates, rateSearchQuery, rateSelectedCategory, rateSortOrder) {
            val q = rateSearchQuery.trim().lowercase()
            plantRates.filter { rate ->
                val matchQuery = q.isEmpty() || rate.name.lowercase().contains(q) || rate.category.lowercase().contains(q)
                val matchCat = rateSelectedCategory == "All" || rate.category.trim().equals(rateSelectedCategory, ignoreCase = true)
                matchQuery && matchCat
            }.sortedWith { a, b ->
                when (rateSortOrder) {
                    PlantRateSortOrder.A_TO_Z -> a.name.compareTo(b.name, ignoreCase = true)
                    PlantRateSortOrder.RECENTLY_UPDATED -> b.updatedAt.compareTo(a.updatedAt)
                    PlantRateSortOrder.PRICE_LOW_HIGH -> a.retailPrice.compareTo(b.retailPrice)
                    PlantRateSortOrder.PRICE_HIGH_LOW -> b.retailPrice.compareTo(a.retailPrice)
                }
            }
        }

        // Horizontal Pager: Page 0 = Customers, Page 1 = Plant Rates
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { pageIndex ->
            when (pageIndex) {
                0 -> CustomersTabPage(
                    customers = customers,
                    filteredCustomers = filteredCustomers,
                    customerPhotoMetas = customerPhotoMetas,
                    loadCustomerPhotoBytes = loadCustomerPhotoBytes,
                    dueCount = dueCount,
                    totalBilled = totalBilled,
                    totalDue = totalDue,
                    settings = settings,
                    searchQuery = customerSearchQuery,
                    onSearchQueryChange = { customerSearchQuery = it },
                    filterMode = customerFilterMode,
                    onFilterModeChange = { customerFilterMode = it },
                    panelExpanded = customersPanelExpanded,
                    onTogglePanel = { customersPanelExpanded = !customersPanelExpanded },
                    onAddCustomer = {
                        editingCustomerId = null
                        custDraftRestored = false
                        showCustomerFormDialog = true
                    },
                    onOpenProfile = { onSelectedCustomerIdChange(it.id) },
                    onDelete = { deletingCustomerId = it.id }
                )
                1 -> PlantRatesTabPage(
                    plantRates = plantRates,
                    filteredRates = filteredRates,
                    distinctCategories = distinctCategories,
                    settings = settings,
                    rateScan = rateScan,
                    searchQuery = rateSearchQuery,
                    onSearchQueryChange = { rateSearchQuery = it },
                    selectedCategory = rateSelectedCategory,
                    onSelectedCategoryChange = { rateSelectedCategory = it },
                    sortOrder = rateSortOrder,
                    onSortOrderChange = { rateSortOrderName = it.name },
                    panelExpanded = ratesPanelExpanded,
                    onTogglePanel = { ratesPanelExpanded = !ratesPanelExpanded },
                    onSelectScanEngine = onSelectScanEngine,
                    onSelectRateNameStyle = onSelectRateNameStyle,
                    onOpenRatePaste = onOpenRatePaste,
                    onClearRateScanError = onClearRateScanError,
                    onOpenSettings = onOpenSettings,
                    onAddPlant = {
                        editingPlantRateId = null
                        plantRateDraftRestored = false
                        showPlantRateDialog = true
                    },
                    onEditPlant = { rate ->
                        editingPlantRateId = rate.id
                        plantRateDraftRestored = false
                        showPlantRateDialog = true
                    },
                    onTakePhoto = { launchCamera() },
                    onChooseGallery = {
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onImportFile = { fileImportLauncher.launch("*/*") },
                    onExportCsv = onExportPlantRatesCsv,
                    onExportJson = onExportPlantRatesJson
                )
            }
        }
    }
}

@Composable
private fun CustomersTabPage(
    customers: List<CustomerProfile>,
    filteredCustomers: List<CustomerProfile>,
    customerPhotoMetas: Map<String, Long>,
    loadCustomerPhotoBytes: suspend (String) -> ByteArray?,
    dueCount: Int,
    totalBilled: Double,
    totalDue: Double,
    settings: BusinessSettings,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filterMode: Int,
    onFilterModeChange: (Int) -> Unit,
    panelExpanded: Boolean,
    onTogglePanel: () -> Unit,
    onAddCustomer: () -> Unit,
    onOpenProfile: (CustomerProfile) -> Unit,
    onDelete: (CustomerProfile) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        CustomersStickyHeader(
            customerCount = customers.size,
            filteredCustomerCount = filteredCustomers.size,
            dueCount = dueCount,
            totalBilled = totalBilled,
            totalDue = totalDue,
            currencySymbol = settings.currencySymbol,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            filterMode = filterMode,
            onFilterModeChange = onFilterModeChange,
            panelExpanded = panelExpanded,
            onTogglePanel = onTogglePanel,
            onAddCustomer = onAddCustomer
        )

        OverscrollLazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                horizontal = CompactTokens.ListHorizontalPadding,
                vertical = CompactTokens.ListVerticalPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CompactTokens.ListItemSpacing)
        ) {
            if (filteredCustomers.isEmpty()) {
                item(key = "customers_empty") {
                    Box(
                        modifier = Modifier.fillParentMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyLedgerNotice(
                            message = if (customers.isEmpty()) {
                                "No customer records yet. Saved cash memos automatically sync here."
                            } else {
                                "No customers match your filter."
                            },
                            icon = if (customers.isEmpty()) {
                                Icons.Default.PeopleOutline
                            } else {
                                Icons.Default.SearchOff
                            }
                        )
                    }
                }
            } else {
                items(filteredCustomers, key = { it.id }) { customer ->
                    CustomerCard(
                        customer = customer,
                        currencySymbol = settings.currencySymbol,
                        photoUpdatedAt = customerPhotoMetas[customer.id] ?: 0L,
                        loadCustomerPhotoBytes = loadCustomerPhotoBytes,
                        onOpenProfile = { onOpenProfile(customer) },
                        onDelete = { onDelete(customer) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun CustomersStickyHeader(
    customerCount: Int,
    dueCount: Int,
    totalBilled: Double,
    totalDue: Double,
    currencySymbol: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filterMode: Int,
    onFilterModeChange: (Int) -> Unit,
    panelExpanded: Boolean,
    onTogglePanel: () -> Unit,
    onAddCustomer: () -> Unit,
    filteredCustomerCount: Int = customerCount
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val density = LocalDensity.current
    var kpiRowHeightPx by remember { mutableIntStateOf(0) }
    val toggleTargetHeight = if (!isLargeScale && kpiRowHeightPx > 0) {
        with(density) { kpiRowHeightPx.toDp() }
    } else {
        null
    }

    Surface(
        color = NurseryColors.PaperSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CompactTokens.ListHorizontalPadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScaleSafeKpiRow(
                        modifier = Modifier
                            .weight(1f)
                            .onSizeChanged { kpiRowHeightPx = it.height },
                        items = listOf(
                            StatPillItem(
                                label = "Customers ($customerCount)",
                                value = "$dueCount Due",
                                accentColor = NurseryColors.Maroon,
                                backgroundColor = NurseryColors.MaroonLight,
                                icon = Icons.Default.People
                            ),
                            StatPillItem(
                                label = "Billed",
                                value = IndianCurrencyFormatter.formatInr(totalBilled, currencySymbol),
                                accentColor = NurseryColors.BotanicalGreen,
                                backgroundColor = NurseryColors.BotanicalGreenLight,
                                icon = Icons.Default.Receipt
                            ),
                            StatPillItem(
                                label = "Balance Due",
                                value = IndianCurrencyFormatter.formatInr(totalDue, currencySymbol),
                                accentColor = NurseryColors.DueRed,
                                backgroundColor = NurseryColors.DueRedContainer,
                                icon = Icons.Default.Warning
                            )
                        )
                    )

                    PanelToggleButton(
                        expanded = panelExpanded,
                        onClick = onTogglePanel,
                        hasActiveFilter = isCustomersFilterActive(searchQuery, filterMode),
                        targetHeight = toggleTargetHeight,
                        expandContentDescription = "Show Customer Filters",
                        collapseContentDescription = "Hide Customer Filters"
                    )
                }

                CollapsibleHeaderPanel(visible = panelExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactSearchBar(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange,
                            placeholder = "Search customer, phone or village..."
                        )

                        ScaleSafeSplitRow(
                            leading = {
                                FlowRow(
                                    modifier = Modifier.weight(1f, fill = false),
                                    horizontalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CompactChip(
                                        label = "All ($customerCount)",
                                        selected = filterMode == 0,
                                        onClick = { onFilterModeChange(0) }
                                    )
                                    CompactChip(
                                        label = "Due ($dueCount)",
                                        selected = filterMode == 1,
                                        onClick = { onFilterModeChange(1) }
                                    )
                                }
                            },
                            trailing = {
                                Button(
                                    onClick = onAddCustomer,
                                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 36.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Customer", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        )
                    }
                }
            }
            if (isCustomersFilterActive(searchQuery, filterMode)) {
                Text(
                    text = "Showing $filteredCustomerCount of $customerCount customers",
                    style = MaterialTheme.typography.labelSmall,
                    color = NurseryColors.MutedInk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = CompactTokens.ListHorizontalPadding,
                            end = CompactTokens.ListHorizontalPadding,
                            bottom = 6.dp
                        )
                )
            }
            HorizontalDivider(color = NurseryColors.OutlineSoft)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PlantRatesTabPage(
    plantRates: List<PlantRate>,
    filteredRates: List<PlantRate>,
    distinctCategories: List<String>,
    settings: BusinessSettings,
    rateScan: RateScanUiState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: String,
    onSelectedCategoryChange: (String) -> Unit,
    sortOrder: PlantRateSortOrder,
    onSortOrderChange: (PlantRateSortOrder) -> Unit,
    panelExpanded: Boolean,
    onTogglePanel: () -> Unit,
    onSelectScanEngine: (ScanEngine) -> Unit,
    onSelectRateNameStyle: (RateNameStyle) -> Unit,
    onOpenRatePaste: (String?) -> Unit,
    onClearRateScanError: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddPlant: () -> Unit,
    onEditPlant: (PlantRate) -> Unit,
    onTakePhoto: () -> Unit,
    onChooseGallery: () -> Unit,
    onImportFile: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD

    Column(modifier = Modifier.fillMaxSize()) {
        // Non-scrolling Top Controls: Search + Sort + PanelToggleButton -> Collapsible Panel -> Count + Divider
        PlantRatesStickyHeader(
            totalPlantCount = plantRates.size,
            filteredPlantCount = filteredRates.size,
            distinctCategories = distinctCategories,
            selectedCategory = selectedCategory,
            onSelectedCategoryChange = onSelectedCategoryChange,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            sortOrder = sortOrder,
            onSortOrderChange = onSortOrderChange,
            panelExpanded = panelExpanded,
            onTogglePanel = onTogglePanel,
            scanEngine = settings.scanEngine,
            onSelectScanEngine = onSelectScanEngine,
            rateNameStyle = settings.rateNameStyle,
            onSelectRateNameStyle = onSelectRateNameStyle,
            onOpenRatePaste = { onOpenRatePaste(null) },
            onAddPlant = onAddPlant,
            onTakePhoto = onTakePhoto,
            onChooseGallery = onChooseGallery,
            onImportFile = onImportFile,
            onExportCsv = onExportCsv,
            onExportJson = onExportJson
        )

        // Live scanning progress / error banner (always visible when active)
        if (rateScan.isScanning) {
            Surface(
                color = NurseryColors.GreenSoft,
                shape = RoundedCornerShape(CompactTokens.CardCornerRadius),
                border = BorderStroke(1.dp, NurseryColors.BotanicalGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CompactTokens.ListHorizontalPadding, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Gemini is reading your rate list...",
                        style = MaterialTheme.typography.bodySmall,
                        color = NurseryColors.DarkInk
                    )
                }
            }
        } else if (rateScan.errorMessage != null) {
            Surface(
                color = NurseryColors.WarningSoft,
                shape = RoundedCornerShape(CompactTokens.CardCornerRadius),
                border = BorderStroke(1.dp, NurseryColors.WarningHeader),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CompactTokens.ListHorizontalPadding, vertical = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = NurseryColors.WarningHeader, modifier = Modifier.size(18.dp))
                        Text(
                            text = rateScan.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = NurseryColors.DarkInk,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { onOpenRatePaste(rateScan.imageUri) },
                            colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text("Use Another AI", style = MaterialTheme.typography.labelMedium)
                        }

                        if (rateScan.errorMessage.contains("Settings", ignoreCase = true) ||
                            rateScan.errorMessage.contains("API key", ignoreCase = true)
                        ) {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.heightIn(min = 36.dp)
                            ) {
                                Text("Open Settings", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        TextButton(
                            onClick = onClearRateScanError,
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text("Dismiss", color = NurseryColors.MutedInk, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Scrolling Plant Rates List
        OverscrollLazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(CompactTokens.ListItemSpacing)
        ) {
            if (filteredRates.isEmpty()) {
                item(key = "rates_empty") {
                    Box(
                        modifier = Modifier.fillParentMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (plantRates.isEmpty()) {
                            EmptyRateListState(
                                onScan = onTakePhoto,
                                onPaste = { onOpenRatePaste(null) },
                                onImport = onImportFile,
                                onAdd = onAddPlant
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No plants match '$searchQuery'.", style = MaterialTheme.typography.bodyMedium, color = NurseryColors.MutedInk)
                            }
                        }
                    }
                }
            } else {
                items(filteredRates, key = { it.id }) { rate ->
                    PlantRateCard(
                        rate = rate,
                        currencySymbol = settings.currencySymbol,
                        onEdit = { onEditPlant(rate) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlantRatesStickyHeader(
    totalPlantCount: Int,
    filteredPlantCount: Int,
    distinctCategories: List<String>,
    selectedCategory: String,
    onSelectedCategoryChange: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortOrder: PlantRateSortOrder,
    onSortOrderChange: (PlantRateSortOrder) -> Unit,
    panelExpanded: Boolean,
    onTogglePanel: () -> Unit,
    scanEngine: ScanEngine,
    onSelectScanEngine: (ScanEngine) -> Unit,
    rateNameStyle: RateNameStyle,
    onSelectRateNameStyle: (RateNameStyle) -> Unit,
    onOpenRatePaste: () -> Unit,
    onAddPlant: () -> Unit,
    onTakePhoto: () -> Unit,
    onChooseGallery: () -> Unit,
    onImportFile: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    var showSortMenu by remember { mutableStateOf(false) }

    Surface(
        color = NurseryColors.PaperSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Row 1: Search Bar + Sort Button + PanelToggleButton
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = CompactTokens.SearchOuterHorizontalPadding,
                        vertical = CompactTokens.SearchOuterVerticalPadding
                    ),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Search plants...",
                    modifier = Modifier.weight(1f)
                )

                Box {
                    OutlinedButton(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(CompactTokens.SearchCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = CompactTokens.SearchMinHeight)
                    ) {
                        Icon(Icons.Default.Sort, contentDescription = "Sort")
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        PlantRateSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.label) },
                                trailingIcon = {
                                    if (sortOrder == order) Icon(Icons.Default.Check, contentDescription = null)
                                },
                                onClick = {
                                    onSortOrderChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }

                PanelToggleButton(
                    expanded = panelExpanded,
                    onClick = onTogglePanel,
                    hasActiveFilter = isPlantRatesCategoryActive(selectedCategory),
                    expandContentDescription = "Show Plant Rate Tools",
                    collapseContentDescription = "Hide Plant Rate Tools"
                )
            }

            // Collapsible Panel: Add Plant, Scan List, Overflow Menu, Engine/Paste/Translate/Style Strip + Categories
            CollapsibleHeaderPanel(visible = panelExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CompactTokens.ListHorizontalPadding, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = onAddPlant,
                            colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f, fill = true)
                                .defaultMinSize(minWidth = 110.dp)
                                .heightIn(min = 38.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Plant", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }

                        var scanMenuOpen by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = true)
                                .defaultMinSize(minWidth = 110.dp)
                        ) {
                            OutlinedButton(
                                onClick = { scanMenuOpen = true },
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 38.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Scan List", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                            DropdownMenu(
                                expanded = scanMenuOpen,
                                onDismissRequest = { scanMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Take Photo") },
                                    leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                                    onClick = {
                                        scanMenuOpen = false
                                        onTakePhoto()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Choose From Gallery") },
                                    leadingIcon = { Icon(Icons.Default.Image, contentDescription = null) },
                                    onClick = {
                                        scanMenuOpen = false
                                        onChooseGallery()
                                    }
                                )
                            }
                        }

                        var fileMenuOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(
                                onClick = { fileMenuOpen = true },
                                modifier = Modifier.size(if (isLargeScale) 44.dp else 38.dp)
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More Actions", tint = NurseryColors.DarkInk)
                            }
                            DropdownMenu(
                                expanded = fileMenuOpen,
                                onDismissRequest = { fileMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Import From File (JSON / CSV)") },
                                    leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null) },
                                    onClick = {
                                        fileMenuOpen = false
                                        onImportFile()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export CSV (Excel)") },
                                    leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                    onClick = {
                                        fileMenuOpen = false
                                        onExportCsv()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export JSON") },
                                    leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                    onClick = {
                                        fileMenuOpen = false
                                        onExportJson()
                                    }
                                )
                            }
                        }
                    }

                    RateEngineStrip(
                        scanEngine = scanEngine,
                        onSelectScanEngine = onSelectScanEngine,
                        onOpenRatePaste = onOpenRatePaste,
                        currentStyle = rateNameStyle,
                        onSelectStyle = onSelectRateNameStyle
                    )

                    if (distinctCategories.size > 2) {
                        val chipModifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CompactTokens.SearchOuterHorizontalPadding)
                        if (isLargeScale) {
                            FlowRow(
                                modifier = chipModifier,
                                horizontalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                distinctCategories.forEach { category ->
                                    CompactChip(
                                        label = category,
                                        selected = selectedCategory == category,
                                        onClick = { onSelectedCategoryChange(category) },
                                        selectedContainerColor = NurseryColors.GreenSoft,
                                        selectedLabelColor = NurseryColors.GreenHeader
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = chipModifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap)
                            ) {
                                distinctCategories.forEach { category ->
                                    CompactChip(
                                        label = category,
                                        selected = selectedCategory == category,
                                        onClick = { onSelectedCategoryChange(category) },
                                        selectedContainerColor = NurseryColors.GreenSoft,
                                        selectedLabelColor = NurseryColors.GreenHeader
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (totalPlantCount > 0) {
                Text(
                    text = if (filteredPlantCount == 1) "1 Plant" else "$filteredPlantCount Plants",
                    style = MaterialTheme.typography.labelSmall,
                    color = NurseryColors.MutedInk,
                    modifier = Modifier.padding(
                        horizontal = CompactTokens.SearchOuterHorizontalPadding,
                        vertical = 4.dp
                    )
                )
            }
            HorizontalDivider(color = NurseryColors.OutlineSoft)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RateEngineStrip(
    scanEngine: ScanEngine,
    onSelectScanEngine: (ScanEngine) -> Unit,
    onOpenRatePaste: () -> Unit,
    currentStyle: RateNameStyle,
    onSelectStyle: (RateNameStyle) -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val stripContent: @Composable () -> Unit = {
        // Gemini | Other AI segmented pill
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = NurseryColors.CreamBackground,
            border = BorderStroke(1.dp, NurseryColors.OutlineSoft)
        ) {
            Row(modifier = Modifier.padding(2.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (scanEngine == ScanEngine.GEMINI) NurseryColors.Maroon else Color.Transparent,
                    onClick = { onSelectScanEngine(ScanEngine.GEMINI) }
                ) {
                    Text(
                        text = "Gemini",
                        color = if (scanEngine == ScanEngine.GEMINI) Color.White else NurseryColors.DarkInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (scanEngine == ScanEngine.OTHER_AI) NurseryColors.Maroon else Color.Transparent,
                    onClick = { onSelectScanEngine(ScanEngine.OTHER_AI) }
                ) {
                    Text(
                        text = "Other AI",
                        color = if (scanEngine == ScanEngine.OTHER_AI) Color.White else NurseryColors.DarkInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Outlined pill: Paste AI Text
        OutlinedButton(
            onClick = onOpenRatePaste,
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.heightIn(min = 32.dp)
        ) {
            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Paste AI Text", style = MaterialTheme.typography.labelSmall)
        }

        Icon(
            imageVector = Icons.Default.Translate,
            contentDescription = null,
            tint = NurseryColors.MutedInk,
            modifier = Modifier.size(16.dp)
        )

        // Filter chips for RateNameStyle
        RateNameStyle.entries.forEach { style ->
            CompactChip(
                label = style.label,
                selected = currentStyle == style,
                onClick = { onSelectStyle(style) },
                selectedContainerColor = NurseryColors.GreenSoft,
                selectedLabelColor = NurseryColors.GreenHeader
            )
        }
    }

    if (isLargeScale) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CompactTokens.ListHorizontalPadding, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            stripContent()
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CompactTokens.ListHorizontalPadding, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stripContent()
        }
    }
}

@Composable
private fun EmptyRateListState(
    onScan: () -> Unit,
    onPaste: () -> Unit,
    onImport: () -> Unit,
    onAdd: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No plant rates yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NurseryColors.DarkInk
            )
            Text(
                text = "Add or scan your nursery price list to get instant autocomplete while billing.",
                style = MaterialTheme.typography.bodySmall,
                color = NurseryColors.MutedInk,
                textAlign = TextAlign.Center
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            EmptyOptionRow(
                icon = Icons.Default.CameraAlt,
                title = "Scan A Rate List",
                subtitle = "Take a photo or choose from gallery",
                onClick = onScan
            )
            EmptyOptionRow(
                icon = Icons.Default.ContentPaste,
                title = "Paste AI Text",
                subtitle = "Paste rates from ChatGPT, Gemini, or Claude",
                onClick = onPaste
            )
            EmptyOptionRow(
                icon = Icons.Default.FileUpload,
                title = "Import A File",
                subtitle = "Load prices from JSON or CSV",
                onClick = onImport
            )
            EmptyOptionRow(
                icon = Icons.Default.Add,
                title = "Add Manually",
                subtitle = "Type plant name, wholesale and retail price",
                onClick = onAdd
            )
        }
    }
}

@Composable
private fun EmptyOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = NurseryColors.PaperSurface,
        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = NurseryColors.MaroonLight,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = NurseryColors.Maroon, modifier = Modifier.size(18.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = NurseryColors.DarkInk)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = NurseryColors.MutedInk)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NurseryColors.MutedInk)
        }
    }
}

@Composable
private fun PlantRateCard(
    rate: PlantRate,
    currencySymbol: String,
    onEdit: () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    CompactCard(
        modifier = Modifier.padding(horizontal = CompactTokens.ListHorizontalPadding),
        onClick = onEdit
    ) {
        ScaleSafeSplitRow(
            leading = {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rate.name,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = if (isLargeScale) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                        color = NurseryColors.DarkInk
                    )
                    if (rate.category.isNotBlank() || rate.updatedAt > 0L) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            if (rate.category.isNotBlank()) {
                                Surface(
                                    color = NurseryColors.CreamBackground,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft)
                                ) {
                                    Text(
                                        text = rate.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NurseryColors.MutedInk,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (rate.updatedAt > 0L) {
                                val dateStr = SimpleDateFormat("dd/MM/yy", Locale.US).format(Date(rate.updatedAt))
                                Text(
                                    text = "Updated $dateStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NurseryColors.MutedInk.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }
            },
            trailing = {
                Column(
                    horizontalAlignment = if (isLargeScale) Alignment.Start else Alignment.End,
                    modifier = if (isLargeScale) Modifier.padding(top = 2.dp) else Modifier.padding(start = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Wholesale: ",
                            style = MaterialTheme.typography.labelSmall,
                            color = NurseryColors.MutedInk
                        )
                        Text(
                            text = IndianCurrencyFormatter.formatInr(rate.wholesalePrice, currencySymbol),
                            fontFamily = FontFamily.Monospace,
                            fontSize = CompactTokens.KeyNumberFontSize,
                            fontWeight = FontWeight.ExtraBold,
                            color = NurseryColors.BotanicalGreen
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 1.dp)) {
                        Text(
                            text = "Retail: ",
                            style = MaterialTheme.typography.labelSmall,
                            color = NurseryColors.MutedInk
                        )
                        Text(
                            text = IndianCurrencyFormatter.formatInr(rate.retailPrice, currencySymbol),
                            fontFamily = FontFamily.Monospace,
                            fontSize = CompactTokens.KeyNumberFontSize,
                            fontWeight = FontWeight.ExtraBold,
                            color = NurseryColors.Maroon
                        )
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantRateDialog(
    initial: PlantRate?,
    allRates: List<PlantRate>,
    currencySymbol: String,
    restoredDraft: PlantRateFormDraft? = null,
    onDraftChange: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onDismiss: () -> Unit,
    onSave: (PlantRate) -> Unit,
    onDelete: (PlantRate) -> Unit
) {
    val origName = initial?.name ?: ""
    val origCategory = initial?.category ?: ""
    val origRetail = initial?.retailPrice?.takeIf { it > 0.0 }?.toString() ?: ""
    val origWholesale = initial?.wholesalePrice?.takeIf { it > 0.0 }?.toString() ?: ""

    var name by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.name ?: origName)
    }
    var category by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.category ?: origCategory)
    }
    var retailText by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.retailPrice ?: origRetail)
    }
    var wholesaleText by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.wholesalePrice ?: origWholesale)
    }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val isDirty = name != origName ||
        category != origCategory ||
        retailText != origRetail ||
        wholesaleText != origWholesale

    LaunchedEffect(name, category, retailText, wholesaleText) {
        if (isDirty) {
            onDraftChange(name, category, retailText, wholesaleText)
        }
    }

    fun requestDismiss() {
        if (isDirty || restoredDraft != null) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    DiscardChangesConfirmDialog(
        visible = showDiscardConfirm,
        onKeepEditing = { showDiscardConfirm = false },
        onDiscard = {
            showDiscardConfirm = false
            onDismiss()
        }
    )

    val isEditing = initial != null
    val isDuplicateName = remember(name) {
        val clean = name.trim().lowercase()
        clean.isNotEmpty() && allRates.any { it.name.trim().lowercase() == clean && it.id != (initial?.id ?: "") }
    }

    val existingCategories = remember(allRates) {
        allRates.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().take(6)
    }

    val isValid = name.isNotBlank() && ((retailText.toDoubleOrNull() ?: 0.0) > 0.0 || (wholesaleText.toDoubleOrNull() ?: 0.0) > 0.0)

    AlertDialog(
        onDismissRequest = { requestDismiss() },
        title = {
            Text(if (isEditing) "Edit Plant Rate" else "Add Plant Rate", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DraftRestoredChip(
                    visible = restoredDraft != null,
                    onDiscard = onDismiss
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Plant / Variety Name *") },
                    singleLine = true,
                    isError = isDuplicateName,
                    supportingText = {
                        if (isDuplicateName) {
                            Text("Warning: plant name already exists", color = NurseryColors.WarningHeader)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (existingCategories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        existingCategories.forEach { cat ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (category.trim() == cat) NurseryColors.GreenSoft else NurseryColors.CreamBackground,
                                border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                                modifier = Modifier.clickable { category = cat }
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 11.sp,
                                    color = if (category.trim() == cat) NurseryColors.GreenHeader else NurseryColors.DarkInk,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wholesaleText,
                        onValueChange = { wholesaleText = it },
                        label = { Text("Wholesale ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = retailText,
                        onValueChange = { retailText = it },
                        label = { Text("Retail ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val r = retailText.toDoubleOrNull() ?: 0.0
                    val w = wholesaleText.toDoubleOrNull() ?: r
                    val saved = (initial ?: PlantRate(name = name.trim())).copy(
                        name = name.trim(),
                        category = category.trim(),
                        retailPrice = r,
                        wholesalePrice = w,
                        updatedAt = System.currentTimeMillis()
                    )
                    onSave(saved)
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon)
            ) {
                Text("Save Plant")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isEditing) {
                    TextButton(
                        onClick = {
                            initial?.let { onDelete(it) }
                            onDismiss()
                        }
                    ) {
                        Text("Delete", color = NurseryColors.DueRed)
                    }
                }
                TextButton(onClick = { requestDismiss() }) { Text("Cancel") }
            }
        }
    )
}

private val stringSnapshotMapSaver = listSaver<SnapshotStateMap<String, String>, String>(
    save = { map -> map.entries.flatMap { listOf(it.key, it.value) } },
    restore = { flat ->
        mutableStateMapOf<String, String>().apply {
            var idx = 0
            while (idx + 1 < flat.size) {
                put(flat[idx], flat[idx + 1])
                idx += 2
            }
        }
    }
)

private val boolSnapshotMapSaver = listSaver<SnapshotStateMap<String, Boolean>, String>(
    save = { map -> map.entries.flatMap { listOf(it.key, if (it.value) "1" else "0") } },
    restore = { flat ->
        mutableStateMapOf<String, Boolean>().apply {
            var idx = 0
            while (idx + 1 < flat.size) {
                put(flat[idx], flat[idx + 1] == "1")
                idx += 2
            }
        }
    }
)

@Composable
private fun RateImportReviewDialog(
    parsedRows: List<ParsedRateRow>,
    source: RateReviewSource,
    imageUri: String?,
    existingRates: List<PlantRate>,
    currencySymbol: String,
    draftRestored: Boolean = false,
    onDiscardRestoredDraft: () -> Unit = {},
    onDraftChange: (List<ParsedRateRow>, Set<String>?, String?) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
    onApply: (List<PlantRate>, PlantRateImportPolicy) -> Unit
) {
    var policyName by rememberSaveable {
        mutableStateOf(PlantRateImportPolicy.ADD_NEW_AND_UPDATE_EXISTING.name)
    }
    val policy = PlantRateImportPolicy.entries.firstOrNull { it.name == policyName }
        ?: PlantRateImportPolicy.ADD_NEW_AND_UPDATE_EXISTING
    var isMoreOptionsOpen by rememberSaveable { mutableStateOf(false) }
    var showReplaceConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    // Collapsible photo state
    var showLargePhoto by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    var thumbnailBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(imageUri) {
        if (!imageUri.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(imageUri)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }?.let { thumbnailBitmap = it }
        }
    }

    // Editable state keyed by row.id (saved across rotation via rememberSaveable)
    val rowsKey = remember(parsedRows) { parsedRows.joinToString(",") { it.id } }
    val nameEdits = rememberSaveable(rowsKey, saver = stringSnapshotMapSaver) {
        mutableStateMapOf<String, String>().apply {
            parsedRows.forEach { row -> put(row.id, row.name) }
        }
    }
    val wholesaleEdits = rememberSaveable(rowsKey, saver = stringSnapshotMapSaver) {
        mutableStateMapOf<String, String>().apply {
            parsedRows.forEach { row ->
                put(row.id, if (row.wholesalePrice > 0.0) row.wholesalePrice.toString() else "")
            }
        }
    }
    val retailEdits = rememberSaveable(rowsKey, saver = stringSnapshotMapSaver) {
        mutableStateMapOf<String, String>().apply {
            parsedRows.forEach { row ->
                put(row.id, if (row.retailPrice > 0.0) row.retailPrice.toString() else "")
            }
        }
    }
    val categoryEdits = rememberSaveable(rowsKey, saver = stringSnapshotMapSaver) {
        mutableStateMapOf<String, String>().apply {
            parsedRows.forEach { row -> put(row.id, row.category) }
        }
    }

    // Initial checked state: valid rows with prices and names start checked, problems start unchecked
    val checkedMap = rememberSaveable(rowsKey, saver = boolSnapshotMapSaver) {
        mutableStateMapOf<String, Boolean>().apply {
            val nameCounts = parsedRows.groupingBy { PlantNameMatcher.normalize(it.name) }.eachCount()
            parsedRows.forEach { row ->
                val norm = PlantNameMatcher.normalize(row.name)
                val isDup = (nameCounts[norm] ?: 0) > 1
                val hasPrice = row.retailPrice > 0.0 || row.wholesalePrice > 0.0
                val hasName = row.name.isNotBlank() && row.name != "?"
                put(row.id, hasPrice && hasName && row.isValid && !isDup)
            }
        }
    }

    LaunchedEffect(
        nameEdits.entries.toList(),
        wholesaleEdits.entries.toList(),
        retailEdits.entries.toList(),
        categoryEdits.entries.toList(),
        checkedMap.entries.toList(),
        policyName
    ) {
        val updatedRows = parsedRows.map { row ->
            row.copy(
                name = nameEdits[row.id] ?: row.name,
                category = categoryEdits[row.id] ?: row.category,
                wholesalePrice = wholesaleEdits[row.id]?.toDoubleOrNull() ?: row.wholesalePrice,
                retailPrice = retailEdits[row.id]?.toDoubleOrNull() ?: row.retailPrice
            )
        }
        val selectedIds = checkedMap.filterValues { it }.keys.toSet()
        onDraftChange(updatedRows, selectedIds, policyName)
    }

    fun requestDismiss() {
        showDiscardConfirm = true
    }

    DiscardChangesConfirmDialog(
        visible = showDiscardConfirm,
        onKeepEditing = { showDiscardConfirm = false },
        onDiscard = {
            showDiscardConfirm = false
            onDismiss()
        }
    )

    // Duplicate detection in this list
    val currentNormCounts = remember(nameEdits.values.toList()) {
        nameEdits.values.groupingBy { PlantNameMatcher.normalize(it) }.eachCount()
    }

    // Summary counts
    val summary = remember(nameEdits.values.toList(), wholesaleEdits.values.toList(), retailEdits.values.toList(), existingRates) {
        var newCount = 0
        var updateCount = 0
        var needCheckCount = 0

        parsedRows.forEach { row ->
            val name = nameEdits[row.id] ?: ""
            val w = wholesaleEdits[row.id]?.toDoubleOrNull() ?: 0.0
            val r = retailEdits[row.id]?.toDoubleOrNull() ?: 0.0
            val match = existingRates.firstOrNull { PlantNameMatcher.matches(it.name, name) }

            if (name.isBlank() || (w == 0.0 && r == 0.0) || (w > r && r > 0.0)) {
                needCheckCount++
            } else if (match == null) {
                newCount++
            } else if (match.retailPrice != r || match.wholesalePrice != w) {
                updateCount++
            }
        }
        Triple(newCount, updateCount, needCheckCount)
    }

    Dialog(
        onDismissRequest = { requestDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .imePadding(),
            shape = RoundedCornerShape(16.dp),
            color = NurseryColors.CreamBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Review Plant Rates",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = NurseryColors.DarkInk
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text("${summary.first} new", fontSize = 11.sp, color = NurseryColors.BotanicalGreen, fontWeight = FontWeight.Bold)
                            Text("•", fontSize = 11.sp, color = NurseryColors.MutedInk)
                            Text("${summary.second} update", fontSize = 11.sp, color = NurseryColors.Maroon, fontWeight = FontWeight.Bold)
                            if (summary.third > 0) {
                                Text("•", fontSize = 11.sp, color = NurseryColors.MutedInk)
                                Text("${summary.third} need checking", fontSize = 11.sp, color = NurseryColors.WarningHeader, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    IconButton(onClick = { requestDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = NurseryColors.DarkInk)
                    }
                }

                DraftRestoredChip(
                    visible = draftRestored,
                    onDiscard = onDiscardRestoredDraft
                )

                // Collapsible photo strip when image exists
                thumbnailBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NurseryColors.PaperSurface,
                        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showLargePhoto = !showLargePhoto },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Original Scan Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (showLargePhoto) "Hide Photo Preview" else "Tap Photo To Compare Digits",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NurseryColors.Maroon
                                    )
                                    Text(
                                        text = "Compare against handwritten values while checking",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NurseryColors.MutedInk
                                    )
                                }
                                Icon(
                                    imageVector = if (showLargePhoto) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = NurseryColors.MutedInk
                                )
                            }

                            if (showLargePhoto) {
                                Spacer(Modifier.height(8.dp))
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Full Photo Preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 160.dp, max = 240.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    }
                }

                // Toolbar: Select all | Select none | Swap Wholesale <-> Retail
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            parsedRows.forEach { row ->
                                val currentName = nameEdits[row.id] ?: ""
                                val currentW = wholesaleEdits[row.id]?.toDoubleOrNull() ?: 0.0
                                val currentR = retailEdits[row.id]?.toDoubleOrNull() ?: 0.0
                                if (currentName.isNotBlank() && (currentW > 0.0 || currentR > 0.0)) {
                                    checkedMap[row.id] = true
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Text("Select All", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = { checkedMap.clear() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Text("Select None", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = {
                            parsedRows.forEach { row ->
                                val oldW = wholesaleEdits[row.id] ?: ""
                                val oldR = retailEdits[row.id] ?: ""
                                wholesaleEdits[row.id] = oldR
                                retailEdits[row.id] = oldW
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Swap W <-> R", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Rows list
                OverscrollLazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(parsedRows, key = { it.id }) { row ->
                        val isChecked = checkedMap[row.id] ?: false
                        val currentName = nameEdits[row.id] ?: ""
                        val currentWText = wholesaleEdits[row.id] ?: ""
                        val currentRText = retailEdits[row.id] ?: ""
                        val currentW = currentWText.toDoubleOrNull() ?: 0.0
                        val currentR = currentRText.toDoubleOrNull() ?: 0.0
                        val hasPrice = currentW > 0.0 || currentR > 0.0
                        val isNameMissing = currentName.isBlank()
                        val norm = PlantNameMatcher.normalize(currentName)
                        val isDuplicateInList = norm.isNotBlank() && (currentNormCounts[norm] ?: 0) > 1

                        val match = existingRates.firstOrNull { PlantNameMatcher.matches(it.name, currentName) }

                        val isWarningWholesaleHigher = currentW > currentR && currentR > 0.0

                        val statusLabel: String
                        val statusColor: Color
                        val statusBg: Color

                        when {
                            isNameMissing -> {
                                statusLabel = "Name Missing"
                                statusColor = Color.White
                                statusBg = NurseryColors.DueRed
                            }
                            !hasPrice -> {
                                statusLabel = "Missing Price"
                                statusColor = Color.White
                                statusBg = NurseryColors.DueRed
                            }
                            isDuplicateInList -> {
                                statusLabel = "Duplicate In List"
                                statusColor = NurseryColors.WarningHeader
                                statusBg = NurseryColors.WarningSoft
                            }
                            isWarningWholesaleHigher -> {
                                statusLabel = "Check: Wholesale Higher Than Retail"
                                statusColor = NurseryColors.WarningHeader
                                statusBg = NurseryColors.WarningSoft
                            }
                            match == null -> {
                                statusLabel = "New"
                                statusColor = NurseryColors.GreenHeader
                                statusBg = NurseryColors.GreenSoft
                            }
                            match.retailPrice != currentR || match.wholesalePrice != currentW -> {
                                statusLabel = "Will Update (R ${match.retailPrice.toInt()} -> ${currentR.toInt()})"
                                statusColor = NurseryColors.Maroon
                                statusBg = NurseryColors.MaroonLight
                            }
                            else -> {
                                statusLabel = "Unchanged"
                                statusColor = NurseryColors.MutedInk
                                statusBg = NurseryColors.CreamBackground
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = NurseryColors.PaperSurface),
                            border = BorderStroke(1.dp, if (!hasPrice || isNameMissing) NurseryColors.DueRed.copy(alpha = 0.5f) else NurseryColors.OutlineSoft),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (hasPrice && !isNameMissing) {
                                                checkedMap[row.id] = checked
                                            }
                                        },
                                        enabled = hasPrice && !isNameMissing,
                                        colors = CheckboxDefaults.colors(checkedColor = NurseryColors.Maroon)
                                    )

                                    OutlinedTextField(
                                        value = currentName,
                                        onValueChange = { newName ->
                                            nameEdits[row.id] = newName
                                            if (newName.isNotBlank() && hasPrice) checkedMap[row.id] = true
                                        },
                                        label = { Text("Plant Name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 56.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = currentWText,
                                        onValueChange = {
                                            wholesaleEdits[row.id] = it
                                            if ((it.toDoubleOrNull() ?: 0.0) > 0.0 && !isNameMissing) checkedMap[row.id] = true
                                        },
                                        label = { Text("Wholesale ($currencySymbol)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 56.dp)
                                    )

                                    OutlinedTextField(
                                        value = currentRText,
                                        onValueChange = {
                                            retailEdits[row.id] = it
                                            if ((it.toDoubleOrNull() ?: 0.0) > 0.0 && !isNameMissing) checkedMap[row.id] = true
                                        },
                                        label = { Text("Retail ($currencySymbol)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 56.dp)
                                    )
                                }

                                Surface(
                                    color = statusBg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = statusLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Import Policy Selector
                Card(
                    colors = CardDefaults.cardColors(containerColor = NurseryColors.PaperSurface),
                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { policyName = PlantRateImportPolicy.ADD_NEW_AND_UPDATE_EXISTING.name }
                        ) {
                            RadioButton(
                                selected = policy == PlantRateImportPolicy.ADD_NEW_AND_UPDATE_EXISTING,
                                onClick = { policyName = PlantRateImportPolicy.ADD_NEW_AND_UPDATE_EXISTING.name },
                                colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = NurseryColors.Maroon)
                            )
                            Text("Add New + Update Existing", style = MaterialTheme.typography.bodySmall)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { policyName = PlantRateImportPolicy.ADD_NEW_ONLY.name }
                        ) {
                            RadioButton(
                                selected = policy == PlantRateImportPolicy.ADD_NEW_ONLY,
                                onClick = { policyName = PlantRateImportPolicy.ADD_NEW_ONLY.name },
                                colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = NurseryColors.Maroon)
                            )
                            Text("Add New Only", style = MaterialTheme.typography.bodySmall)
                        }

                        if (source == RateReviewSource.FILE) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isMoreOptionsOpen = !isMoreOptionsOpen }
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("More Options", style = MaterialTheme.typography.labelSmall, color = NurseryColors.MutedInk)
                                Icon(
                                    if (isMoreOptionsOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = NurseryColors.MutedInk
                                )
                            }

                            if (isMoreOptionsOpen) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showReplaceConfirmDialog = true }
                                ) {
                                    RadioButton(
                                        selected = policy == PlantRateImportPolicy.REPLACE_ALL,
                                        onClick = { showReplaceConfirmDialog = true },
                                        colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = NurseryColors.DueRed)
                                    )
                                    Text("Replace All Plant Rates (Destructive)", style = MaterialTheme.typography.bodySmall, color = NurseryColors.DueRed)
                                }
                            }
                        }
                    }
                }

                // Footer Actions
                val checkedCount = checkedMap.values.count { it }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { requestDismiss() },
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .defaultMinSize(minWidth = 104.dp)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            val approved = parsedRows.mapIndexedNotNull { _, row ->
                                if (checkedMap[row.id] == true) {
                                    val name = (nameEdits[row.id] ?: row.name).trim()
                                    val r = retailEdits[row.id]?.toDoubleOrNull() ?: 0.0
                                    val w = wholesaleEdits[row.id]?.toDoubleOrNull() ?: r
                                    val cat = (categoryEdits[row.id] ?: row.category).trim()
                                    PlantRate(
                                        name = name,
                                        category = cat,
                                        retailPrice = r,
                                        wholesalePrice = w,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                } else null
                            }
                            onApply(approved, policy)
                        },
                        enabled = checkedCount > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                        modifier = Modifier
                            .weight(1.5f, fill = true)
                            .defaultMinSize(minWidth = 148.dp)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (checkedCount == 1) "Save 1 Plant" else "Save $checkedCount Plants",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showReplaceConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceConfirmDialog = false },
            title = { Text("Replace All Plant Rates?", color = NurseryColors.DueRed, fontWeight = FontWeight.Bold) },
            text = {
                Text("This will permanently delete all ${existingRates.size} existing plant rates and replace them with the imported list. Are you sure?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        policyName = PlantRateImportPolicy.REPLACE_ALL.name
                        showReplaceConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.DueRed)
                ) {
                    Text("Confirm Replace All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private suspend fun parsePlantRatesFromUri(context: Context, uri: Uri): List<ParsedRateRow> = withContext(Dispatchers.IO) {
    runCatching {
        val rawText = context.contentResolver.openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: return@withContext emptyList()

        val text = rawText.removePrefix("\uFEFF").trim()

        // 1. JSON Parsing: bare array, {"rates": [...]}, or backup format
        if ((text.startsWith("[") && text.endsWith("]")) || (text.startsWith("{") && text.endsWith("}"))) {
            val jsonRows = runCatching {
                val array = if (text.startsWith("[")) {
                    JSONArray(text)
                } else {
                    val root = JSONObject(text)
                    root.optJSONArray("rates")
                }
                if (array != null && array.length() > 0) {
                    val list = mutableListOf<ParsedRateRow>()
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val name = item.optString("name", item.optString("plant", item.optString("PlantName", ""))).trim()
                        val cat = item.optString("category", item.optString("Category", "")).trim()
                        val r = item.optDouble("retailPrice", item.optDouble("retail", item.optDouble("RetailPrice", 0.0)))
                        val w = item.optDouble("wholesalePrice", item.optDouble("wholesale", item.optDouble("WholesalePrice", 0.0)))
                        val hasPrice = r > 0.0 || w > 0.0
                        val nameMissing = name.isBlank() || name == "?"
                        list.add(
                            ParsedRateRow(
                                name = if (name == "?") "" else name,
                                category = cat,
                                retailPrice = r,
                                wholesalePrice = w,
                                isValid = !nameMissing && hasPrice,
                                statusNote = if (nameMissing) "Name Missing" else if (!hasPrice) "Missing Price" else ""
                            )
                        )
                    }
                    list
                } else null
            }.getOrNull()

            if (!jsonRows.isNullOrEmpty()) {
                return@withContext jsonRows
            }
        }

        // 2. Real CSV Parsing
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return@withContext emptyList()

        // Detect delimiter (comma, semicolon, tab)
        val firstLine = lines.first()
        val commaCount = firstLine.count { it == ',' }
        val semiCount = firstLine.count { it == ';' }
        val tabCount = firstLine.count { it == '\t' }
        val delimiter = when {
            semiCount > commaCount && semiCount > tabCount -> ';'
            tabCount > commaCount && tabCount > semiCount -> '\t'
            else -> ','
        }

        fun parseCsvRow(row: String): List<String> {
            val cells = mutableListOf<String>()
            val sb = java.lang.StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < row.length) {
                val c = row[i]
                if (c == '\"') {
                    if (inQuotes && i + 1 < row.length && row[i + 1] == '\"') {
                        sb.append('\"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                } else if (c == delimiter && !inQuotes) {
                    cells.add(sb.toString().trim())
                    sb.setLength(0)
                } else {
                    sb.append(c)
                }
                i++
            }
            cells.add(sb.toString().trim())
            return cells
        }

        val firstRowCells = parseCsvRow(firstLine)
        val lowerHeaders = firstRowCells.map { it.lowercase() }

        var nameCol = -1
        var catCol = -1
        var retailCol = -1
        var wholesaleCol = -1

        for (i in lowerHeaders.indices) {
            val h = lowerHeaders[i]
            when {
                nameCol == -1 && (h.contains("plant") || h.contains("name") || h.contains("item")) -> nameCol = i
                catCol == -1 && h.contains("category") -> catCol = i
                wholesaleCol == -1 && h.contains("wholesale") -> wholesaleCol = i
                retailCol == -1 && (h.contains("retail") || h.contains("price") || h.contains("rate")) -> retailCol = i
            }
        }

        val hasHeader = nameCol != -1 || retailCol != -1 || wholesaleCol != -1
        val dataLines = if (hasHeader) lines.drop(1) else lines

        if (!hasHeader) {
            // Assume order: Name, Wholesale, Retail (or Name, Retail if 2 columns)
            if (firstRowCells.size >= 3) {
                nameCol = 0
                wholesaleCol = 1
                retailCol = 2
            } else {
                nameCol = 0
                wholesaleCol = -1
                retailCol = 1
            }
        }

        val parsed = mutableListOf<ParsedRateRow>()
        for (line in dataLines) {
            val cells = parseCsvRow(line)
            if (cells.isEmpty()) continue
            val rawName = if (nameCol in cells.indices) cells[nameCol] else cells.firstOrNull().orEmpty()
            val cat = if (catCol in cells.indices) cells[catCol] else ""
            val wStr = if (wholesaleCol in cells.indices) AiTextParser.cleanNumber(cells[wholesaleCol]) else ""
            val rStr = if (retailCol in cells.indices) AiTextParser.cleanNumber(cells[retailCol]) else ""
            val w = wStr.toDoubleOrNull() ?: 0.0
            val r = rStr.toDoubleOrNull() ?: 0.0
            val nameMissing = rawName.isBlank() || rawName == "?"
            val name = if (rawName == "?") "" else rawName
            val hasPrice = r > 0.0 || w > 0.0

            parsed.add(
                ParsedRateRow(
                    name = name,
                    category = cat,
                    retailPrice = r,
                    wholesalePrice = w,
                    isValid = !nameMissing && hasPrice,
                    statusNote = if (nameMissing) "Name Missing" else if (!hasPrice) "Missing Price" else ""
                )
            )
        }
        parsed
    }.getOrElse { emptyList() }
}

@Composable
private fun EmptyLedgerNotice(
    message: String,
    icon: ImageVector? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) {
            Surface(
                shape = CircleShape,
                color = NurseryColors.MaroonLight,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = NurseryColors.Maroon,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun CustomerAvatar(
    name: String,
    hasDue: Boolean,
    baseSize: Dp = 36.dp,
    customerId: String = "",
    photoUpdatedAt: Long = 0L,
    loadPhotoBytes: (suspend (String) -> ByteArray?)? = null,
    previewBitmap: Bitmap? = null,
    showCameraBadge: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val avatarSize = if (isLargeScale) maxOf(baseSize, 44.dp) else baseSize
    val initials = CustomerAvatarUtils.initialsFor(name)
    val colors = CustomerAvatarUtils.colorsFor(name = name, hasDue = hasDue)

    val decodedBitmap by produceState<Bitmap?>(
        initialValue = previewBitmap ?: CustomerPhotoBitmapCache.get(customerId, photoUpdatedAt),
        key1 = previewBitmap,
        key2 = customerId,
        key3 = photoUpdatedAt
    ) {
        if (previewBitmap != null) {
            value = previewBitmap
            return@produceState
        }
        if (photoUpdatedAt <= 0L || customerId.isBlank() || loadPhotoBytes == null) {
            value = null
            return@produceState
        }
        val cached = CustomerPhotoBitmapCache.get(customerId, photoUpdatedAt)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val bmp = withContext(Dispatchers.IO) {
            loadPhotoBytes(customerId)?.let { CustomerPhotoProcessor.decodeDisplayBitmap(it) }
        }
        if (bmp != null) {
            CustomerPhotoBitmapCache.put(customerId, photoUpdatedAt, bmp)
        }
        value = bmp
    }

    val containerModifier = if (onClick != null) {
        Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = "Customer Photo",
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = colors.background,
            border = BorderStroke(1.dp, colors.content.copy(alpha = 0.25f)),
            modifier = Modifier.size(avatarSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                val activeBitmap = decodedBitmap
                if (activeBitmap != null) {
                    Image(
                        bitmap = activeBitmap.asImageBitmap(),
                        contentDescription = "Customer Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (initials.isNotEmpty()) {
                    Text(
                        text = initials,
                        style = if (avatarSize >= 50.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.content,
                        maxLines = 1
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = colors.content,
                        modifier = Modifier.size(avatarSize * 0.54f)
                    )
                }
            }
        }
        if (showCameraBadge) {
            Surface(
                shape = CircleShape,
                color = NurseryColors.PaperSurface,
                border = BorderStroke(1.5.dp, NurseryColors.CreamBackground),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Change Customer Photo",
                        tint = NurseryColors.Maroon,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CustomerStatusPill(
    hasDue: Boolean,
    paidLabel: String = "Settled",
    carriedToMemoNumber: String? = null,
    modifier: Modifier = Modifier
) {
    val isCarried = carriedToMemoNumber != null
    val bgColor = when {
        isCarried -> NurseryColors.CreamBackground
        hasDue -> NurseryColors.DueRedContainer
        else -> NurseryColors.BotanicalGreenLight
    }
    val fgColor = when {
        isCarried -> NurseryColors.MutedInk
        hasDue -> NurseryColors.DueRed
        else -> NurseryColors.BotanicalGreen
    }
    val borderColor = if (isCarried) NurseryColors.OutlineSoft else fgColor.copy(alpha = 0.25f)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Text(
            text = when {
                isCarried -> "Carried To #$carriedToMemoNumber"
                hasDue -> "Due"
                else -> paidLabel
            },
            style = MaterialTheme.typography.labelSmall,
            fontFamily = if (isCarried) FontFamily.Default else FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            color = fgColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun CustomerCard(
    customer: CustomerProfile,
    currencySymbol: String,
    onOpenProfile: () -> Unit,
    onDelete: () -> Unit,
    photoUpdatedAt: Long = 0L,
    loadCustomerPhotoBytes: (suspend (String) -> ByteArray?)? = null,
    previewPhotoBitmap: Bitmap? = null
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val touchTargetSize = if (isLargeScale) 48.dp else 44.dp
    val iconSize = if (isLargeScale) CompactTokens.ScaledActionIconSize else CompactTokens.CompactActionIconSize
    val hasDue = customer.outstandingBalance > 0.009
    val contactLine = remember(customer.phoneNumber, customer.address) {
        listOf(customer.phoneNumber.trim(), customer.address.trim())
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }
    val displayNote = remember(customer.lastPromiseNote, hasDue) {
        customerDisplayNote(customer)
    }
    var showOverflowMenu by remember { mutableStateOf(false) }

    CompactCard(
        onClick = onOpenProfile,
        startAccentColor = if (hasDue) NurseryColors.DueRed else null,
        modifier = Modifier.heightIn(min = 64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            CustomerAvatar(
                name = customer.name,
                hasDue = hasDue,
                baseSize = 36.dp,
                customerId = customer.id,
                photoUpdatedAt = photoUpdatedAt,
                loadPhotoBytes = loadCustomerPhotoBytes,
                previewBitmap = previewPhotoBitmap
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = customer.name.ifBlank { "Unnamed Customer" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = NurseryColors.DarkInk,
                            maxLines = if (isLargeScale) 3 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (contactLine.isNotEmpty()) {
                            Text(
                                text = contactLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = NurseryColors.MutedInk,
                                maxLines = if (isLargeScale) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.size(touchTargetSize)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "More Options",
                                tint = NurseryColors.MutedInk,
                                modifier = Modifier.size(iconSize)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Delete Customer", color = NurseryColors.DueRed) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = NurseryColors.DueRed
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }

                if (displayNote != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                            contentDescription = null,
                            tint = NurseryColors.MutedInk,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = displayNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = NurseryColors.MutedInk,
                            maxLines = if (isLargeScale) 3 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CustomerStatusPill(hasDue = hasDue)
                    if (hasDue) {
                        Text(
                            text = IndianCurrencyFormatter.formatInr(customer.outstandingBalance, currencySymbol),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = NurseryColors.DueRed,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        if (customer.totalPurchased > 0.009) {
                            Text(
                                text = "Total: ${IndianCurrencyFormatter.formatInr(customer.totalPurchased, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = NurseryColors.MutedInk,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Total: ${IndianCurrencyFormatter.formatInr(customer.totalPurchased, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = NurseryColors.BotanicalGreen,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerFormDialog(
    title: String,
    initial: CustomerProfile?,
    restoredDraft: CustomerFormDraft? = null,
    onDraftChange: (String, String, String) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
    onSave: (CustomerProfile) -> Unit
) {
    val origName = initial?.name ?: ""
    val origPhone = initial?.phoneNumber ?: ""
    val origAddress = initial?.address ?: ""

    var name by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.name ?: origName)
    }
    var phone by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.mobile ?: origPhone)
    }
    var address by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.address ?: origAddress)
    }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val isDirty = name != origName || phone != origPhone || address != origAddress
    val isValid = name.isNotBlank()

    LaunchedEffect(name, phone, address) {
        if (isDirty) {
            onDraftChange(name, phone, address)
        }
    }

    fun requestDismiss() {
        if (isDirty || restoredDraft != null) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    DiscardChangesConfirmDialog(
        visible = showDiscardConfirm,
        onKeepEditing = { showDiscardConfirm = false },
        onDiscard = {
            showDiscardConfirm = false
            onDismiss()
        }
    )

    AlertDialog(
        onDismissRequest = { requestDismiss() },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DraftRestoredChip(
                    visible = restoredDraft != null,
                    onDiscard = onDismiss
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer / Nursery Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile / Phone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Village / Address") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val saved = (initial ?: CustomerProfile(name = name.trim())).copy(
                        name = name.trim(),
                        phoneNumber = phone.trim(),
                        address = address.trim()
                    )
                    onSave(saved)
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = { requestDismiss() }) { Text("Cancel") }
        }
    )
}

internal fun filterBillsForCustomer(customer: CustomerProfile, memos: List<CashMemo>): List<CashMemo> {
    val cPhone = customer.phoneNumber.trim()
    val cName = customer.name.trim()
    return memos.filter { m ->
        CustomerMatcher.matches(m.customerName, m.customerMobile, cName, cPhone)
    }.sortedByDescending { it.createdAt }
}

internal fun filterPaymentsForCustomer(customer: CustomerProfile, payments: List<CustomerPayment>): List<CustomerPayment> {
    val cPhone = customer.phoneNumber.trim()
    val cName = customer.name.trim()
    return payments.filter { p ->
        (customer.id.isNotBlank() && p.customerId == customer.id) ||
            CustomerMatcher.matches(p.customerName, p.customerMobile, cName, cPhone)
    }.sortedByDescending { it.createdAt }
}

private fun parseDdMmYyyyUtcMillis(text: String): Long? {
    val trimmed = text.trim()
    if (trimmed.isBlank()) return null
    return runCatching {
        SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(trimmed)?.time
    }.getOrNull()
}

private fun formatUtcMillisDdMmYyyy(millis: Long): String {
    return SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))
}

@Suppress("UNUSED")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettleDueDialog(
    customer: CustomerProfile,
    customerBills: List<CashMemo>,
    currencySymbol: String,
    restoredDraft: SettleDueDraft? = null,
    onDraftChange: (String, String, String, String, Set<String>) -> Unit = { _, _, _, _, _ -> },
    onDismiss: () -> Unit,
    onConfirm: (Double, String, String, String, Set<String>?) -> Unit
) {
    val maxDue = round2(customer.outstandingBalance)
    val openBills = remember(customerBills) { PaymentAllocator.findOpenBills(customerBills) }
    val origAmount = if (maxDue > 0.009) {
        if (maxDue % 1.0 == 0.0) maxDue.toLong().toString() else maxDue.toString()
    } else ""
    val origMethod = "Cash"
    val origDate = CashMemo.todayFormatted()
    val origNote = ""

    var selectedIdsList by rememberSaveable(customer.id, openBills.size, restoredDraft?.savedAtMs) {
        mutableStateOf(
            restoredDraft?.selectedBillIds?.takeIf { it.isNotEmpty() }
                ?: openBills.map { it.id }
        )
    }
    val selectedIds = remember(selectedIdsList) { selectedIdsList.toSet() }
    var amountText by rememberSaveable(customer.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.amountText ?: origAmount)
    }
    var method by rememberSaveable(customer.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.method?.ifBlank { origMethod } ?: origMethod)
    }
    var dateText by rememberSaveable(customer.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.date?.ifBlank { origDate } ?: origDate)
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable(customer.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.note ?: origNote)
    }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val isDirty = amountText != origAmount ||
        method != origMethod ||
        note != origNote

    LaunchedEffect(amountText, method, dateText, note, selectedIdsList) {
        if (isDirty || restoredDraft != null) {
            onDraftChange(amountText, method, dateText, note, selectedIdsList.toSet())
        }
    }

    fun requestDismiss() {
        if (isDirty || restoredDraft != null) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    DiscardChangesConfirmDialog(
        visible = showDiscardConfirm,
        onKeepEditing = { showDiscardConfirm = false },
        onDiscard = {
            showDiscardConfirm = false
            onDismiss()
        }
    )

    val enteredAmount = amountText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    val exceedsDue = enteredAmount > maxDue + 0.009
    val isValid = enteredAmount > 0.009 && !exceedsDue
    val selectedBills = remember(openBills, selectedIds) { openBills.filter { it.id in selectedIds } }
    val previewAllocation = remember(selectedBills, enteredAmount) {
        PaymentAllocator.allocate(selectedBills, enteredAmount)
    }
    val remainingDue = round2((maxDue - enteredAmount).coerceAtLeast(0.0))

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseDdMmYyyyUtcMillis(dateText) ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateText = formatUtcMillisDdMmYyyy(millis)
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = { requestDismiss() },
        title = { Text("Receive Payment", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DraftRestoredChip(
                    visible = restoredDraft != null,
                    onDiscard = onDismiss
                )
                Text("Customer: ${customer.name}", fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Outstanding Due: ${IndianCurrencyFormatter.formatInr(maxDue, currencySymbol)}",
                    color = NurseryColors.DueRed,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    singleLine = true,
                    isError = exceedsDue,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (exceedsDue) {
                    Text(
                        text = "Cannot exceed outstanding due (${IndianCurrencyFormatter.formatInr(maxDue, currencySymbol)})",
                        color = NurseryColors.DueRed,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Cash", "Online").forEach { option ->
                        val selected = method == option
                        FilterChip(
                            selected = selected,
                            onClick = { method = option },
                            label = {
                                Text(
                                    option,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NurseryColors.BotanicalGreenLight,
                                selectedLabelColor = NurseryColors.BotanicalGreen
                            )
                        )
                    }
                }

                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                    color = NurseryColors.PaperSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Payment Date", style = MaterialTheme.typography.labelSmall, color = NurseryColors.MutedInk)
                            Text(dateText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(
                            Icons.Default.CalendarToday,
                            contentDescription = "Pick Date",
                            tint = NurseryColors.Maroon,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (openBills.isNotEmpty()) {
                    Text(
                        text = "Open Bills (${selectedBills.size}/${openBills.size} Selected)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = NurseryColors.Maroon
                    )
                    openBills.forEach { bill ->
                        val checked = bill.id in selectedIds
                        val share = previewAllocation.shareByMemoId[bill.id] ?: 0.0
                        Surface(
                            onClick = {
                                selectedIdsList = if (checked) (selectedIds - bill.id).toList() else (selectedIds + bill.id).toList()
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (checked) NurseryColors.BotanicalGreenLight.copy(alpha = 0.35f) else NurseryColors.CreamBackground,
                            border = BorderStroke(
                                1.dp,
                                if (checked) NurseryColors.BotanicalGreen.copy(alpha = 0.45f) else NurseryColors.OutlineSoft
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedIdsList = if (isChecked) (selectedIds + bill.id).toList() else (selectedIds - bill.id).toList()
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = NurseryColors.BotanicalGreen)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("#${bill.memoNumber} • ${bill.date}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    val shareLabel = if (checked && share > 0.009) {
                                        if (share >= bill.effectiveDue - 0.009) {
                                            "Due ${IndianCurrencyFormatter.formatInr(bill.effectiveDue, currencySymbol)} -> Settled"
                                        } else {
                                            "Due ${IndianCurrencyFormatter.formatInr(bill.effectiveDue, currencySymbol)} -> -${IndianCurrencyFormatter.formatInr(share, currencySymbol)}"
                                        }
                                    } else {
                                        "Due ${IndianCurrencyFormatter.formatInr(bill.effectiveDue, currencySymbol)}"
                                    }
                                    Text(
                                        text = shareLabel,
                                        fontSize = 11.sp,
                                        color = if (checked && share > 0.009) NurseryColors.BotanicalGreen else NurseryColors.DueRed
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NurseryColors.CreamBackground,
                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Remaining Due: ${IndianCurrencyFormatter.formatInr(remainingDue, currencySymbol)}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (remainingDue > 0.009) NurseryColors.DueRed else NurseryColors.BotanicalGreen
                        )
                        if (openBills.isNotEmpty() && previewAllocation.totalAllocated > 0.009) {
                            Text(
                                text = "Allocated to ${previewAllocation.allocations.size} bill(s): ${IndianCurrencyFormatter.formatInr(previewAllocation.totalAllocated, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NurseryColors.MutedInk
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        round2(enteredAmount),
                        method,
                        dateText,
                        note.trim(),
                        if (openBills.isEmpty()) null else selectedIds
                    )
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.BotanicalGreen)
            ) {
                Text("Receive Payment", maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = { requestDismiss() }) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun CustomerProfileHistoryDialog(
    customer: CustomerProfile,
    bills: List<CashMemo>,
    payments: List<CustomerPayment>,
    currencySymbol: String,
    photoUpdatedAt: Long = 0L,
    draftStore: DraftStore? = null,
    loadCustomerPhotoBytes: suspend (String) -> ByteArray? = { null },
    onSetCustomerPhoto: suspend (ByteArray) -> Result<Unit> = { Result.success(Unit) },
    onRemoveCustomerPhoto: suspend () -> Result<Unit> = { Result.success(Unit) },
    onDismiss: () -> Unit,
    onEditCustomer: () -> Unit,
    onRecordBillPayment: suspend (billId: String, amount: Double, method: String, date: String, note: String, paymentId: String) -> Result<CustomerPayment> = { _, _, _, _, _, _ ->
        Result.failure(IllegalStateException("Payment handler unavailable"))
    },
    onUndoBillPayment: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onDeletePayment: (String) -> Unit,
    onRecalculateCustomer: () -> Unit,
    onCreateNewBill: () -> Unit,
    onEditBill: (CashMemo) -> Unit,
    onPrintBill: (CashMemo) -> Unit,
    onShareBillJpeg: (CashMemo) -> Unit,
    onShareBillPdf: (CashMemo) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val profileSnackbarHostState = remember { SnackbarHostState() }

    val initialPhotoDraft = remember(draftStore, customer.id) {
        draftStore?.readPendingCustomerPhoto()?.takeIf { it.customerId == customer.id }
    }
    val initialBillPayDraft = remember(draftStore, customer.id) {
        draftStore?.readBillPaymentDraft()?.takeIf { it.customerId == customer.id }
    }

    var paymentsExpanded by rememberSaveable(customer.id) { mutableStateOf(false) }
    var pendingDeletePayment by remember { mutableStateOf<CustomerPayment?>(null) }

    // Photo capture / preview states (restored across rotation & process death)
    var showPhotoSheet by rememberSaveable(customer.id) { mutableStateOf(false) }
    var showRemovePhotoConfirm by rememberSaveable(customer.id) {
        mutableStateOf(initialPhotoDraft?.showRemoveConfirm == true)
    }
    var pendingCapturePath by rememberSaveable(customer.id) {
        mutableStateOf(initialPhotoDraft?.captureFilePath ?: "")
    }
    var pendingPreviewPath by rememberSaveable(customer.id) {
        mutableStateOf(initialPhotoDraft?.previewFilePath ?: "")
    }
    var showCameraPermissionDialog by rememberSaveable(customer.id) { mutableStateOf(false) }
    var cameraPermissionPermanentlyDenied by rememberSaveable(customer.id) { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var isSavingPhoto by remember { mutableStateOf(false) }

    // Per-bill Receive Payment confirmation dialog states (rememberSaveable + DraftStore)
    var activeBillPayId by rememberSaveable(customer.id) {
        mutableStateOf(initialBillPayDraft?.billId ?: "")
    }
    var billPayAmountText by rememberSaveable(customer.id) {
        mutableStateOf(initialBillPayDraft?.amountText ?: "")
    }
    var billPayPendingPaymentId by rememberSaveable(customer.id) {
        mutableStateOf(initialBillPayDraft?.pendingPaymentId ?: "")
    }
    var isSubmittingBillPay by rememberSaveable(customer.id) { mutableStateOf(false) }
    var isUndoingPayment by remember { mutableStateOf(false) }

    val rollForwardTargets = remember(bills) { RollForward.computeForCustomer(bills) }

    LaunchedEffect(customer.id, pendingCapturePath, pendingPreviewPath, showRemovePhotoConfirm) {
        if (pendingCapturePath.isBlank() && pendingPreviewPath.isBlank() && !showRemovePhotoConfirm) {
            draftStore?.clearPendingCustomerPhoto()
        } else {
            draftStore?.savePendingCustomerPhotoNow(
                PendingCustomerPhotoDraft(
                    customerId = customer.id,
                    captureFilePath = pendingCapturePath,
                    previewFilePath = pendingPreviewPath,
                    showRemoveConfirm = showRemovePhotoConfirm
                )
            )
        }
    }

    LaunchedEffect(customer.id, activeBillPayId, billPayAmountText, billPayPendingPaymentId) {
        if (activeBillPayId.isBlank() || billPayPendingPaymentId.isBlank()) {
            draftStore?.clearBillPaymentDraft()
        } else {
            val targetBill = bills.firstOrNull { it.id == activeBillPayId }
            draftStore?.scheduleSaveBillPaymentDraft(
                BillPaymentConfirmDraft(
                    customerId = customer.id,
                    billId = activeBillPayId,
                    billNumber = targetBill?.memoNumber.orEmpty(),
                    amountText = billPayAmountText,
                    pendingPaymentId = billPayPendingPaymentId
                )
            )
        }
    }

    fun showDialogSnackbar(message: String) {
        coroutineScope.launch {
            profileSnackbarHostState.currentSnackbarData?.dismiss()
            profileSnackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    fun handleSelectedPhotoUri(uri: Uri, tempCaptureToDelete: String?) {
        coroutineScope.launch {
            isProcessingPhoto = true
            val processed = try {
                CustomerPhotoProcessor.processUri(context, uri)
            } finally {
                CustomerPhotoProcessor.deleteFileQuietly(tempCaptureToDelete)
                if (pendingCapturePath == tempCaptureToDelete) {
                    pendingCapturePath = ""
                }
            }
            isProcessingPhoto = false
            processed.onSuccess { jpegBytes ->
                val prevFile = withContext(Dispatchers.IO) {
                    CustomerPhotoProcessor.writePreviewTempFile(context, customer.id, jpegBytes)
                }
                if (prevFile != null) {
                    CustomerPhotoProcessor.deleteFileQuietly(pendingPreviewPath)
                    pendingPreviewPath = prevFile.absolutePath
                    draftStore?.savePendingCustomerPhotoNow(
                        PendingCustomerPhotoDraft(
                            customerId = customer.id,
                            previewFilePath = prevFile.absolutePath
                        )
                    )
                } else {
                    showDialogSnackbar("Could not prepare photo preview.")
                }
            }.onFailure {
                draftStore?.clearPendingCustomerPhoto()
                showDialogSnackbar("Could not read selected image. Try another photo.")
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleSelectedPhotoUri(uri, null)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCapturePath
        if (success && path.isNotBlank() && File(path).exists()) {
            handleSelectedPhotoUri(Uri.fromFile(File(path)), path)
        } else {
            CustomerPhotoProcessor.deleteFileQuietly(path)
            pendingCapturePath = ""
            draftStore?.clearPendingCustomerPhoto()
        }
    }

    fun launchCameraCapture() {
        val file = CustomerPhotoProcessor.newCaptureFile(context, customer.id)
        pendingCapturePath = file.absolutePath
        draftStore?.savePendingCustomerPhotoNow(
            PendingCustomerPhotoDraft(
                customerId = customer.id,
                captureFilePath = file.absolutePath
            )
        )
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            takePictureLauncher.launch(uri)
        }.onFailure {
            CustomerPhotoProcessor.deleteFileQuietly(file.absolutePath)
            pendingCapturePath = ""
            draftStore?.clearPendingCustomerPhoto()
            showDialogSnackbar("No camera app available to capture photo.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            val activity = context.findHostActivity()
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            cameraPermissionPermanentlyDenied = !canShowRationale
            showCameraPermissionDialog = true
        }
    }

    fun requestCameraForCustomerPhoto() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Delete standalone payment confirmation (existing Payments (N) flow)
    pendingDeletePayment?.let { payment ->
        AlertDialog(
            onDismissRequest = { pendingDeletePayment = null },
            title = { Text("Delete Payment?") },
            text = {
                Text(
                    "Remove ${IndianCurrencyFormatter.formatInr(payment.amount, currencySymbol)} (${payment.method} on ${payment.date}) and recalculate ${customer.name}'s balance?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePayment(payment.id)
                        pendingDeletePayment = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.DueRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePayment = null }) { Text("Cancel") }
            }
        )
    }

    // Camera Permission Denied / Settings fallback dialog
    if (showCameraPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showCameraPermissionDialog = false },
            title = { Text("Camera Permission Required", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (cameraPermissionPermanentlyDenied) {
                        "Camera access is turned off in system settings. Open App Settings to enable camera permission, or choose a photo from your gallery."
                    } else {
                        "Camera permission is required to take a customer photo. Allow camera access or choose a photo from your gallery."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCameraPermissionDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon)
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showCameraPermissionDialog = false
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text("Choose From Gallery")
                    }
                    TextButton(onClick = { showCameraPermissionDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    // Customer Photo Bottom Sheet
    if (showPhotoSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPhotoSheet = false },
            sheetState = sheetState,
            containerColor = NurseryColors.CreamBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Customer Photo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NurseryColors.DarkInk,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Surface(
                    onClick = {
                        showPhotoSheet = false
                        requestCameraForCustomerPhoto()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = NurseryColors.PaperSurface,
                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = NurseryColors.Maroon)
                        Text(
                            text = "Take Photo",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = NurseryColors.DarkInk
                        )
                    }
                }
                Surface(
                    onClick = {
                        showPhotoSheet = false
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = NurseryColors.PaperSurface,
                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = NurseryColors.BotanicalGreen)
                        Text(
                            text = "Choose From Gallery",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = NurseryColors.DarkInk
                        )
                    }
                }
                if (photoUpdatedAt > 0L) {
                    Surface(
                        onClick = {
                            showPhotoSheet = false
                            showRemovePhotoConfirm = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = NurseryColors.PaperSurface,
                        border = BorderStroke(1.dp, NurseryColors.DueRed.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = NurseryColors.DueRed)
                            Text(
                                text = "Remove Photo",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = NurseryColors.DueRed
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Remove Customer Photo Confirmation Dialog
    if (showRemovePhotoConfirm) {
        AlertDialog(
            onDismissRequest = {
                if (!isSavingPhoto) showRemovePhotoConfirm = false
            },
            title = { Text("Remove Customer Photo?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Removes the saved photo for ${customer.name.ifBlank { "this customer" }} and returns to initials."
                )
            },
            confirmButton = {
                Button(
                    enabled = !isSavingPhoto,
                    onClick = {
                        coroutineScope.launch {
                            isSavingPhoto = true
                            val res = onRemoveCustomerPhoto()
                            isSavingPhoto = false
                            showRemovePhotoConfirm = false
                            draftStore?.clearPendingCustomerPhoto()
                            res.onSuccess {
                                showDialogSnackbar("Customer photo removed.")
                            }.onFailure {
                                showDialogSnackbar("Could not remove customer photo.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.DueRed)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingPhoto,
                    onClick = { showRemovePhotoConfirm = false }
                ) { Text("Cancel") }
            }
        )
    }

    // Circle Photo Preview Dialog before saving
    if (pendingPreviewPath.isNotBlank()) {
        val previewData by produceState<Pair<ByteArray, Bitmap>?>(initialValue = null, key1 = pendingPreviewPath) {
            value = withContext(Dispatchers.IO) {
                val file = File(pendingPreviewPath)
                if (!file.exists()) return@withContext null
                val bytes = runCatching { file.readBytes() }.getOrNull() ?: return@withContext null
                val bmp = CustomerPhotoProcessor.decodeDisplayBitmap(bytes) ?: return@withContext null
                bytes to bmp
            }
        }
        if (previewData == null && !File(pendingPreviewPath).exists()) {
            LaunchedEffect(pendingPreviewPath) {
                pendingPreviewPath = ""
                draftStore?.clearPendingCustomerPhoto()
            }
        } else {
            AlertDialog(
                onDismissRequest = {
                    if (!isSavingPhoto) {
                        CustomerPhotoProcessor.deleteFileQuietly(pendingPreviewPath)
                        pendingPreviewPath = ""
                        draftStore?.clearPendingCustomerPhoto()
                    }
                },
                title = { Text("Customer Photo Preview", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(160.dp)
                                .clip(CircleShape)
                                .background(NurseryColors.CreamBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = previewData?.second
                            if (bmp != null) {
                                Surface(
                                    shape = CircleShape,
                                    border = BorderStroke(2.dp, NurseryColors.OutlineSoft),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Customer Photo Preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(32.dp),
                                    color = NurseryColors.Maroon
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(
                                enabled = !isSavingPhoto,
                                onClick = {
                                    CustomerPhotoProcessor.deleteFileQuietly(pendingPreviewPath)
                                    pendingPreviewPath = ""
                                    draftStore?.clearPendingCustomerPhoto()
                                    showPhotoSheet = true
                                }
                            ) {
                                Text("Choose Another")
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isSavingPhoto && previewData != null,
                        onClick = {
                            val bytes = previewData?.first ?: return@Button
                            coroutineScope.launch {
                                isSavingPhoto = true
                                val res = onSetCustomerPhoto(bytes)
                                isSavingPhoto = false
                                CustomerPhotoProcessor.deleteFileQuietly(pendingPreviewPath)
                                pendingPreviewPath = ""
                                draftStore?.clearPendingCustomerPhoto()
                                res.onSuccess {
                                    showDialogSnackbar("Customer photo saved.")
                                }.onFailure {
                                    showDialogSnackbar("Could not save customer photo.")
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.BotanicalGreen)
                    ) {
                        Text("Use Photo")
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isSavingPhoto,
                        onClick = {
                            CustomerPhotoProcessor.deleteFileQuietly(pendingPreviewPath)
                            pendingPreviewPath = ""
                            draftStore?.clearPendingCustomerPhoto()
                        }
                    ) { Text("Cancel") }
                }
            )
        }
    }

    // Per-Bill Receive Payment Confirmation Dialog
    val activeBillForPay = if (activeBillPayId.isNotBlank()) {
        bills.firstOrNull { it.id == activeBillPayId && it.id !in rollForwardTargets && it.hasEffectivePendingDue }
    } else {
        null
    }
    if (activeBillPayId.isNotBlank() && activeBillForPay == null && !isSubmittingBillPay) {
        LaunchedEffect(activeBillPayId, bills) {
            activeBillPayId = ""
            billPayAmountText = ""
            billPayPendingPaymentId = ""
            draftStore?.clearBillPaymentDraft()
        }
    }
    activeBillForPay?.let { bill ->
        val maxBillDue = round2(bill.effectiveDue)
        val enteredAmount = round2(billPayAmountText.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0)
        val exceedsDue = enteredAmount > maxBillDue + 0.009
        val isAmountPositive = enteredAmount > 0.009
        val isValidAmount = isAmountPositive && !exceedsDue
        val remainingDue = round2((maxBillDue - enteredAmount).coerceAtLeast(0.0))
        val customerLabel = customer.name.ifBlank { "this customer" }
        val amountDisplay = IndianCurrencyFormatter.formatInr(
            if (isAmountPositive) enteredAmount else maxBillDue,
            currencySymbol
        )
        val confirmationBody = if (isValidAmount && remainingDue > 0.009) {
            "Records $amountDisplay received from $customerLabel today. ${IndianCurrencyFormatter.formatInr(remainingDue, currencySymbol)} stays due on this bill."
        } else {
            "Records $amountDisplay received from $customerLabel today and settles this bill."
        }

        AlertDialog(
            onDismissRequest = {
                if (!isSubmittingBillPay) {
                    activeBillPayId = ""
                    billPayAmountText = ""
                    billPayPendingPaymentId = ""
                    draftStore?.clearBillPaymentDraft()
                }
            },
            title = {
                Text(
                    text = "Mark Bill #${bill.memoNumber} As Paid?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = confirmationBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NurseryColors.DarkInk
                    )
                    OutlinedTextField(
                        value = billPayAmountText,
                        onValueChange = { raw -> billPayAmountText = filterTwoDecimalAmountInput(raw) },
                        label = { Text("Amount Received ($currencySymbol)") },
                        singleLine = true,
                        enabled = !isSubmittingBillPay,
                        isError = billPayAmountText.isNotEmpty() && !isValidAmount,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (exceedsDue) {
                        Text(
                            text = "Cannot exceed bill due (${IndianCurrencyFormatter.formatInr(maxBillDue, currencySymbol)}).",
                            style = MaterialTheme.typography.labelSmall,
                            color = NurseryColors.DueRed
                        )
                    } else if (billPayAmountText.isNotEmpty() && !isAmountPositive) {
                        Text(
                            text = "Enter an amount greater than zero.",
                            style = MaterialTheme.typography.labelSmall,
                            color = NurseryColors.DueRed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = isValidAmount && !isSubmittingBillPay,
                    onClick = {
                        val paymentIdToUse = billPayPendingPaymentId.ifBlank {
                            "pay_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
                        }
                        val amountToSave = enteredAmount
                        val isPartial = remainingDue > 0.009
                        val billNo = bill.memoNumber
                        coroutineScope.launch {
                            isSubmittingBillPay = true
                            val result = onRecordBillPayment(
                                bill.id,
                                amountToSave,
                                "Cash",
                                CashMemo.todayFormatted(),
                                "",
                                paymentIdToUse
                            )
                            isSubmittingBillPay = false
                            if (result.isSuccess) {
                                activeBillPayId = ""
                                billPayAmountText = ""
                                billPayPendingPaymentId = ""
                                draftStore?.clearBillPaymentDraft()
                                val snackMsg = if (isPartial) {
                                    "${IndianCurrencyFormatter.formatInr(amountToSave, currencySymbol)} received for bill #$billNo"
                                } else {
                                    "Bill #$billNo marked as paid"
                                }
                                profileSnackbarHostState.currentSnackbarData?.dismiss()
                                val actionResult = profileSnackbarHostState.showSnackbar(
                                    message = snackMsg,
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Long
                                )
                                if (actionResult == SnackbarResult.ActionPerformed && !isUndoingPayment) {
                                    isUndoingPayment = true
                                    val undoRes = onUndoBillPayment(paymentIdToUse)
                                    isUndoingPayment = false
                                    if (undoRes.isSuccess) {
                                        showDialogSnackbar("Payment undone.")
                                    } else {
                                        showDialogSnackbar("Could not undo payment.")
                                    }
                                }
                            } else {
                                showDialogSnackbar(
                                    result.exceptionOrNull()?.localizedMessage
                                        ?: "Could not record payment."
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.BotanicalGreen)
                ) {
                    Text(if (isSubmittingBillPay) "Saving…" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmittingBillPay,
                    onClick = {
                        activeBillPayId = ""
                        billPayAmountText = ""
                        billPayPendingPaymentId = ""
                        draftStore?.clearBillPaymentDraft()
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CustomerProfileHistoryContent(
                customer = customer,
                bills = bills,
                payments = payments,
                currencySymbol = currencySymbol,
                photoUpdatedAt = photoUpdatedAt,
                isProcessingPhoto = isProcessingPhoto,
                loadCustomerPhotoBytes = loadCustomerPhotoBytes,
                onPhotoClick = { showPhotoSheet = true },
                paymentsExpanded = paymentsExpanded,
                onTogglePayments = { paymentsExpanded = !paymentsExpanded },
                onRequestDeletePayment = { pendingDeletePayment = it },
                onReceiveBillPayment = { bill ->
                    billPayPendingPaymentId = "pay_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
                    billPayAmountText = formatTwoDecimalAmount(bill.effectiveDue)
                    activeBillPayId = bill.id
                },
                onDismiss = onDismiss,
                onEditCustomer = onEditCustomer,
                onRecalculateCustomer = onRecalculateCustomer,
                onCreateNewBill = onCreateNewBill,
                onEditBill = onEditBill,
                onPrintBill = onPrintBill,
                onShareBillJpeg = onShareBillJpeg,
                onShareBillPdf = onShareBillPdf,
                listState = listState
            )

            SnackbarHost(
                hostState = profileSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = NurseryColors.DarkInk,
                    contentColor = NurseryColors.PaperSurface,
                    actionColor = NurseryColors.BotanicalGreenLight
                )
            }
        }
    }
}

@Composable
internal fun CustomerProfileHistoryContent(
    customer: CustomerProfile,
    bills: List<CashMemo>,
    payments: List<CustomerPayment>,
    currencySymbol: String,
    photoUpdatedAt: Long = 0L,
    isProcessingPhoto: Boolean = false,
    loadCustomerPhotoBytes: (suspend (String) -> ByteArray?)? = null,
    previewPhotoBitmap: Bitmap? = null,
    onPhotoClick: () -> Unit = {},
    paymentsExpanded: Boolean,
    onTogglePayments: () -> Unit,
    onRequestDeletePayment: (CustomerPayment) -> Unit,
    onReceiveBillPayment: (CashMemo) -> Unit = {},
    onDismiss: () -> Unit,
    onEditCustomer: () -> Unit,
    onRecalculateCustomer: () -> Unit,
    onCreateNewBill: () -> Unit,
    onEditBill: (CashMemo) -> Unit,
    onPrintBill: (CashMemo) -> Unit,
    onShareBillJpeg: (CashMemo) -> Unit,
    onShareBillPdf: (CashMemo) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val hasDue = customer.outstandingBalance > 0.009
    val actionTouchSize = if (isLargeScale) 48.dp else 44.dp
    val actionIconSize = if (isLargeScale) CompactTokens.ScaledActionIconSize else CompactTokens.CompactActionIconSize
    val contactLine = remember(customer.phoneNumber, customer.address) {
        listOf(customer.phoneNumber.trim(), customer.address.trim())
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }
    val displayNote = remember(customer.lastPromiseNote, hasDue) {
        customerDisplayNote(customer)
    }
    val billsById = remember(bills) { bills.associateBy { it.id } }
    val rollForwardTargets = remember(bills) { RollForward.computeForCustomer(bills) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        shape = RoundedCornerShape(16.dp),
        color = NurseryColors.CreamBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header with Tappable Photo Avatar, Name/Status, Edit Profile & Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CustomerAvatar(
                        name = customer.name,
                        hasDue = hasDue,
                        baseSize = 56.dp,
                        customerId = customer.id,
                        photoUpdatedAt = photoUpdatedAt,
                        loadPhotoBytes = loadCustomerPhotoBytes,
                        previewBitmap = previewPhotoBitmap,
                        showCameraBadge = true,
                        onClick = onPhotoClick
                    )
                    if (isProcessingPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = NurseryColors.Maroon
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = customer.name.ifBlank { "Unnamed Customer" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = NurseryColors.DarkInk,
                        maxLines = if (isLargeScale) 3 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (contactLine.isNotEmpty()) {
                        Text(
                            text = contactLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = NurseryColors.MutedInk,
                            maxLines = if (isLargeScale) 3 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CustomerStatusPill(hasDue = hasDue)
                        if (displayNote != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                                    contentDescription = null,
                                    tint = NurseryColors.MutedInk,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = displayNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NurseryColors.MutedInk,
                                    maxLines = if (isLargeScale) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = onEditCustomer,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = NurseryColors.MaroonLight,
                            contentColor = NurseryColors.Maroon
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Profile",
                            modifier = Modifier.size(actionIconSize)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close"
                        )
                    }
                }
            }

            // Single scrollable unit for Summary, CTA, Payments & Billing History
            OverscrollLazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "summary_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NurseryColors.PaperSurface),
                        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val recalculateButton: @Composable () -> Unit = {
                                OutlinedButton(
                                    onClick = onRecalculateCustomer,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = NurseryColors.Maroon,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Recalculate From Bills",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NurseryColors.Maroon,
                                        maxLines = 2,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            val dueAmountHeader: @Composable (Modifier) -> Unit = { m ->
                                Column(
                                    modifier = m,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Outstanding Due",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NurseryColors.MutedInk
                                        )
                                        CustomerStatusPill(hasDue = hasDue)
                                    }
                                    Text(
                                        text = IndianCurrencyFormatter.formatInr(customer.outstandingBalance, currencySymbol),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (hasDue) NurseryColors.DueRed else NurseryColors.BotanicalGreen
                                    )
                                }
                            }

                            if (isLargeScale) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    dueAmountHeader(Modifier.fillMaxWidth())
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        recalculateButton()
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    dueAmountHeader(Modifier.weight(1f))
                                    recalculateButton()
                                }
                            }

                            // Billed & Paid Stat Blocks
                            if (isLargeScale) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CustomerStatTile(
                                        label = "Billed",
                                        value = IndianCurrencyFormatter.formatInr(customer.totalPurchased, currencySymbol),
                                        valueColor = NurseryColors.DarkInk,
                                        backgroundColor = NurseryColors.CreamBackground,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    CustomerStatTile(
                                        label = "Paid",
                                        value = IndianCurrencyFormatter.formatInr(customer.totalPaid, currencySymbol),
                                        valueColor = NurseryColors.BotanicalGreen,
                                        backgroundColor = NurseryColors.BotanicalGreenLight.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CustomerStatTile(
                                        label = "Billed",
                                        value = IndianCurrencyFormatter.formatInr(customer.totalPurchased, currencySymbol),
                                        valueColor = NurseryColors.DarkInk,
                                        backgroundColor = NurseryColors.CreamBackground,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CustomerStatTile(
                                        label = "Paid",
                                        value = IndianCurrencyFormatter.formatInr(customer.totalPaid, currencySymbol),
                                        valueColor = NurseryColors.BotanicalGreen,
                                        backgroundColor = NurseryColors.BotanicalGreenLight.copy(alpha = 0.45f),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "create_bill_cta") {
                    Button(
                        onClick = onCreateNewBill,
                        colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Create New Bill For This Customer",
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                item(key = "payments_header") {
                    Surface(
                        onClick = onTogglePayments,
                        shape = RoundedCornerShape(10.dp),
                        color = NurseryColors.PaperSurface,
                        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Payments (${payments.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = NurseryColors.Maroon
                            )
                            Icon(
                                imageVector = if (paymentsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (paymentsExpanded) "Collapse Payments" else "Expand Payments",
                                tint = NurseryColors.Maroon
                            )
                        }
                    }
                }

                if (paymentsExpanded) {
                    if (payments.isEmpty()) {
                        item(key = "payments_empty") {
                            Text(
                                text = "No standalone payments recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NurseryColors.MutedInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        items(payments, key = { "pay_${it.id}" }) { payment ->
                            val coveredMemos = payment.allocations.mapNotNull { alloc ->
                                billsById[alloc.memoId]?.let { "#${it.memoNumber}" }
                            }.distinct()
                            Card(
                                colors = CardDefaults.cardColors(containerColor = NurseryColors.PaperSurface),
                                border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${IndianCurrencyFormatter.formatInr(payment.amount, currencySymbol)}  •  ${payment.method}  •  ${payment.date}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = NurseryColors.BotanicalGreen
                                        )
                                        if (coveredMemos.isNotEmpty()) {
                                            Text(
                                                text = "Applied to: ${coveredMemos.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NurseryColors.MutedInk
                                            )
                                        }
                                        if (payment.note.isNotBlank()) {
                                            Text(
                                                text = payment.note,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRequestDeletePayment(payment) },
                                        modifier = Modifier.size(actionTouchSize)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete Payment",
                                            tint = NurseryColors.DueRed,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "bills_header") {
                    Text(
                        text = "Billing History (${bills.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = NurseryColors.MutedInk,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (bills.isEmpty()) {
                    item(key = "bills_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No past cash memos found for this customer.",
                                color = NurseryColors.MutedInk,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(bills, key = { "bill_${it.id}" }) { bill ->
                        val carriedTarget = rollForwardTargets[bill.id]
                        val isCarried = carriedTarget != null
                        val billDue = !isCarried && bill.hasEffectivePendingDue
                        CompactCard(
                            startAccentColor = when {
                                billDue -> NurseryColors.DueRed
                                isCarried -> null
                                else -> NurseryColors.BotanicalGreen
                            }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ScaleSafeSplitRow(
                                    verticalAlignment = Alignment.CenterVertically,
                                    leading = {
                                        Text(
                                            text = "#${bill.memoNumber} • ${bill.date}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = NurseryColors.DarkInk,
                                            modifier = Modifier.weight(1f),
                                            maxLines = if (isLargeScale) 2 else 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailing = {
                                        CustomerStatusPill(
                                            hasDue = billDue,
                                            paidLabel = "Paid",
                                            carriedToMemoNumber = carriedTarget?.carriedByMemoNumber
                                        )
                                    }
                                )

                                val figuresBlock: @Composable (Modifier) -> Unit = { m ->
                                    Column(
                                        modifier = m,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Total: ${IndianCurrencyFormatter.formatInr(bill.totalPayable, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = NurseryColors.DarkInk
                                            )
                                            Text(
                                                text = "Paid: ${IndianCurrencyFormatter.formatInr(bill.effectivePaid, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = NurseryColors.BotanicalGreen
                                            )
                                            if (carriedTarget != null) {
                                                Text(
                                                    text = "Carried: ${IndianCurrencyFormatter.formatInr(bill.effectiveDue, currencySymbol)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = NurseryColors.MutedInk
                                                )
                                            } else {
                                                Text(
                                                    text = "Due: ${IndianCurrencyFormatter.formatInr(bill.effectiveDue, currencySymbol)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = if (billDue) FontWeight.ExtraBold else FontWeight.Normal,
                                                    color = if (billDue) NurseryColors.DueRed else NurseryColors.MutedInk
                                                )
                                            }
                                        }
                                        if (carriedTarget != null) {
                                            Text(
                                                text = "Carried forward into #${carriedTarget.carriedByMemoNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NurseryColors.MutedInk
                                            )
                                        }
                                    }
                                }

                                val receiveBillPaymentButton: @Composable () -> Unit = {
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(CircleShape)
                                            .clickable(
                                                role = Role.Button,
                                                onClickLabel = "Receive Payment",
                                                onClick = { onReceiveBillPayment(bill) }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = NurseryColors.BotanicalGreenLight,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Payments,
                                                    contentDescription = "Receive Payment",
                                                    tint = NurseryColors.BotanicalGreen,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (isLargeScale) {
                                    figuresBlock(Modifier.fillMaxWidth())
                                    if (billDue) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            receiveBillPaymentButton()
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        figuresBlock(Modifier.weight(1f))
                                        if (billDue) {
                                            receiveBillPaymentButton()
                                        }
                                    }
                                }

                                val billActionRow: @Composable () -> Unit = {
                                    IconButton(
                                        onClick = { onEditBill(bill) },
                                        modifier = Modifier.size(actionTouchSize)
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Edit Bill",
                                            tint = NurseryColors.Maroon,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onPrintBill(bill) },
                                        modifier = Modifier.size(actionTouchSize)
                                    ) {
                                        Icon(
                                            Icons.Default.Print,
                                            contentDescription = "Print Bill",
                                            tint = NurseryColors.DarkInk,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onShareBillJpeg(bill) },
                                        modifier = Modifier.size(actionTouchSize)
                                    ) {
                                        Icon(
                                            Icons.Default.Image,
                                            contentDescription = "Share JPEG",
                                            tint = NurseryColors.DarkInk,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onShareBillPdf(bill) },
                                        modifier = Modifier.size(actionTouchSize)
                                    ) {
                                        Icon(
                                            Icons.Default.FileUpload,
                                            contentDescription = "Share PDF",
                                            tint = NurseryColors.DarkInk,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                }
                                if (isLargeScale) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        billActionRow()
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        billActionRow()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerStatTile(
    label: String,
    value: String,
    valueColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = NurseryColors.MutedInk
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
        }
    }
}

@Preview(name = "Customers Header 320dp 1.0x Collapsed+Badge", showBackground = true, widthDp = 320)
@Composable
private fun PreviewCustomersHeaderCollapsed10() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
        CustomersStickyHeader(
            customerCount = 42,
            filteredCustomerCount = 24,
            dueCount = 7,
            totalBilled = 125000.0,
            totalDue = 18500.0,
            currencySymbol = "₹",
            searchQuery = "",
            onSearchQueryChange = {},
            filterMode = 1,
            onFilterModeChange = {},
            panelExpanded = false,
            onTogglePanel = {},
            onAddCustomer = {}
        )
    }
}

@Preview(name = "Customers Header 320dp 1.5x Expanded", showBackground = true, widthDp = 320)
@Composable
private fun PreviewCustomersHeaderExpanded15() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.5f)) {
        CustomersStickyHeader(
            customerCount = 42,
            filteredCustomerCount = 24,
            dueCount = 7,
            totalBilled = 125000.0,
            totalDue = 18500.0,
            currencySymbol = "₹",
            searchQuery = "Mango",
            onSearchQueryChange = {},
            filterMode = 1,
            onFilterModeChange = {},
            panelExpanded = true,
            onTogglePanel = {},
            onAddCustomer = {}
        )
    }
}

@Preview(name = "Customers Header 320dp 2.0x Expanded", showBackground = true, widthDp = 320)
@Composable
private fun PreviewCustomersHeaderExpanded20() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 2.0f)) {
        CustomersStickyHeader(
            customerCount = 42,
            dueCount = 7,
            totalBilled = 125000.0,
            totalDue = 18500.0,
            currencySymbol = "₹",
            searchQuery = "",
            onSearchQueryChange = {},
            filterMode = 0,
            onFilterModeChange = {},
            panelExpanded = true,
            onTogglePanel = {},
            onAddCustomer = {}
        )
    }
}

@Preview(name = "Plant Rates Header 320dp 1.0x Collapsed+Badge", showBackground = true, widthDp = 320)
@Composable
private fun PreviewPlantRatesHeaderCollapsed10() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
        PlantRatesStickyHeader(
            totalPlantCount = 85,
            filteredPlantCount = 24,
            distinctCategories = listOf("Fruit", "Timber"),
            selectedCategory = "Fruit",
            onSelectedCategoryChange = {},
            searchQuery = "",
            onSearchQueryChange = {},
            sortOrder = PlantRateSortOrder.A_TO_Z,
            onSortOrderChange = {},
            panelExpanded = false,
            onTogglePanel = {},
            scanEngine = ScanEngine.GEMINI,
            onSelectScanEngine = {},
            rateNameStyle = RateNameStyle.ROMAN_WITH_HINDI,
            onSelectRateNameStyle = {},
            onOpenRatePaste = {},
            onAddPlant = {},
            onTakePhoto = {},
            onChooseGallery = {},
            onImportFile = {},
            onExportCsv = {},
            onExportJson = {}
        )
    }
}

@Preview(name = "Plant Rates Header 320dp 1.5x Expanded", showBackground = true, widthDp = 320)
@Composable
private fun PreviewPlantRatesHeaderExpanded15() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.5f)) {
        PlantRatesStickyHeader(
            totalPlantCount = 85,
            filteredPlantCount = 85,
            distinctCategories = listOf("Fruit", "Timber"),
            selectedCategory = "All",
            onSelectedCategoryChange = {},
            searchQuery = "",
            onSearchQueryChange = {},
            sortOrder = PlantRateSortOrder.A_TO_Z,
            onSortOrderChange = {},
            panelExpanded = true,
            onTogglePanel = {},
            scanEngine = ScanEngine.GEMINI,
            onSelectScanEngine = {},
            rateNameStyle = RateNameStyle.ROMAN_WITH_HINDI,
            onSelectRateNameStyle = {},
            onOpenRatePaste = {},
            onAddPlant = {},
            onTakePhoto = {},
            onChooseGallery = {},
            onImportFile = {},
            onExportCsv = {},
            onExportJson = {}
        )
    }
}

@Preview(name = "Plant Rates Header 320dp 2.0x Expanded", showBackground = true, widthDp = 320)
@Composable
private fun PreviewPlantRatesHeaderExpanded20() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 2.0f)) {
        PlantRatesStickyHeader(
            totalPlantCount = 85,
            filteredPlantCount = 24,
            distinctCategories = listOf("Fruit", "Timber"),
            selectedCategory = "Fruit",
            onSelectedCategoryChange = {},
            searchQuery = "",
            onSearchQueryChange = {},
            sortOrder = PlantRateSortOrder.A_TO_Z,
            onSortOrderChange = {},
            panelExpanded = true,
            onTogglePanel = {},
            scanEngine = ScanEngine.OTHER_AI,
            onSelectScanEngine = {},
            rateNameStyle = RateNameStyle.ENGLISH_WITH_HINDI,
            onSelectRateNameStyle = {},
            onOpenRatePaste = {},
            onAddPlant = {},
            onTakePhoto = {},
            onChooseGallery = {},
            onImportFile = {},
            onExportCsv = {},
            onExportJson = {}
        )
    }
}

private fun samplePreviewCustomers(): List<CustomerProfile> = listOf(
    CustomerProfile(
        id = "preview_cust_1",
        name = "Sample Customer One",
        phoneNumber = "9000000001",
        address = "Green Valley Road",
        outstandingBalance = 4500.0,
        totalPurchased = 18500.0,
        totalPaid = 14000.0,
        lastPromiseNote = "Balance next week"
    ),
    CustomerProfile(
        id = "preview_cust_2",
        name = "Sample Customer Two",
        phoneNumber = "9000000002",
        address = "Orchard Lane",
        outstandingBalance = 0.0,
        totalPurchased = 9200.0,
        totalPaid = 9200.0,
        lastPromiseNote = "Fully Paid"
    ),
    CustomerProfile(
        id = "preview_cust_3",
        name = "Sample Wholesale Nursery And Farm Supply Depot",
        phoneNumber = "9000000003",
        address = "District Nursery Market",
        outstandingBalance = 18500.0,
        totalPurchased = 42000.0,
        totalPaid = 23500.0,
        lastPromiseNote = "Carry Forward"
    ),
    CustomerProfile(
        id = "preview_cust_4",
        name = "",
        phoneNumber = "",
        address = "Walk-In Block",
        outstandingBalance = 0.0,
        totalPurchased = 1500.0,
        totalPaid = 1500.0,
        lastPromiseNote = "Advance cleared"
    )
)

private fun samplePreviewPhotoBitmap(): Bitmap =
    Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
        eraseColor(android.graphics.Color.rgb(46, 125, 50))
    }

private fun samplePreviewBills(): List<CashMemo> = listOf(
    CashMemo(
        id = "preview_bill_3",
        memoNumber = "1039",
        date = "18/03/2026",
        customerName = "Sample Customer One",
        customerMobile = "9000000001",
        grandTotal = 2180.0,
        previousDues = 709.0,
        paidAmount = 2309.0,
        balanceDue = 580.0,
        createdAt = 300L
    ),
    CashMemo(
        id = "preview_bill_2",
        memoNumber = "1038",
        date = "17/03/2026",
        customerName = "Sample Customer One",
        customerMobile = "9000000001",
        grandTotal = 2059.0,
        paidAmount = 1350.0,
        balanceDue = 709.0,
        createdAt = 200L
    ),
    CashMemo(
        id = "preview_bill_1",
        memoNumber = "1009",
        date = "12/02/2026",
        customerName = "Sample Customer One",
        customerMobile = "9000000001",
        grandTotal = 5000.0,
        paidAmount = 5000.0,
        balanceDue = 0.0,
        createdAt = 100L
    )
)

private fun samplePreviewPayments(): List<CustomerPayment> = listOf(
    CustomerPayment(
        id = "preview_pay_1",
        customerId = "preview_cust_1",
        customerName = "Sample Customer One",
        customerMobile = "9000000001",
        amount = 2000.0,
        method = "UPI",
        note = "Settled against previous bill",
        date = "10/03/2026",
        allocations = listOf(
            PaymentAllocation(
                paymentId = "preview_pay_1",
                memoId = "preview_bill_1",
                amount = 2000.0
            )
        )
    ),
    CustomerPayment(
        id = "preview_pay_2",
        customerId = "preview_cust_1",
        customerName = "Sample Customer One",
        customerMobile = "9000000001",
        amount = 5000.0,
        method = "Cash",
        note = "On-account payment",
        date = "12/02/2026"
    )
)

@Preview(name = "Customer Cards 360dp 1.0x (Photo+Fallback)", showBackground = true, widthDp = 360)
@Composable
private fun PreviewCustomerCards360_10() {
    val previewBmp = remember { samplePreviewPhotoBitmap() }
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
        Column(
            modifier = Modifier
                .background(NurseryColors.CreamBackground)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            samplePreviewCustomers().forEachIndexed { idx, customer ->
                CustomerCard(
                    customer = customer,
                    currencySymbol = "₹",
                    onOpenProfile = {},
                    onDelete = {},
                    previewPhotoBitmap = if (idx == 0) previewBmp else null
                )
            }
        }
    }
}

@Preview(name = "Customer Cards 320dp 1.5x", showBackground = true, widthDp = 320)
@Composable
private fun PreviewCustomerCards320_15() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.5f)) {
        Column(
            modifier = Modifier
                .background(NurseryColors.CreamBackground)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            samplePreviewCustomers().take(2).forEach { customer ->
                CustomerCard(
                    customer = customer,
                    currencySymbol = "₹",
                    onOpenProfile = {},
                    onDelete = {}
                )
            }
        }
    }
}

@Preview(name = "Customer Cards 320dp 2.0x", showBackground = true, widthDp = 320)
@Composable
private fun PreviewCustomerCards320_20() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 2.0f)) {
        Column(
            modifier = Modifier
                .background(NurseryColors.CreamBackground)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            samplePreviewCustomers().take(2).forEach { customer ->
                CustomerCard(
                    customer = customer,
                    currencySymbol = "₹",
                    onOpenProfile = {},
                    onDelete = {}
                )
            }
        }
    }
}

@Preview(name = "Customer Profile Dialog 360dp 1.0x With Photo", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewCustomerProfileHistory360_10() {
    val previewBmp = remember { samplePreviewPhotoBitmap() }
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
        CustomerProfileHistoryContent(
            customer = samplePreviewCustomers().first(),
            bills = samplePreviewBills(),
            payments = samplePreviewPayments(),
            currencySymbol = "₹",
            previewPhotoBitmap = previewBmp,
            paymentsExpanded = true,
            onTogglePayments = {},
            onRequestDeletePayment = {},
            onDismiss = {},
            onEditCustomer = {},
            onRecalculateCustomer = {},
            onCreateNewBill = {},
            onEditBill = {},
            onPrintBill = {},
            onShareBillJpeg = {},
            onShareBillPdf = {}
        )
    }
}

@Preview(name = "Customer Profile Dialog 320dp 1.0x No Photo/Payments", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewCustomerProfileHistory320_10() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
        CustomerProfileHistoryContent(
            customer = samplePreviewCustomers()[1],
            bills = samplePreviewBills(),
            payments = emptyList(),
            currencySymbol = "₹",
            paymentsExpanded = false,
            onTogglePayments = {},
            onRequestDeletePayment = {},
            onDismiss = {},
            onEditCustomer = {},
            onRecalculateCustomer = {},
            onCreateNewBill = {},
            onEditBill = {},
            onPrintBill = {},
            onShareBillJpeg = {},
            onShareBillPdf = {}
        )
    }
}

@Preview(name = "Customer Profile Dialog 360dp 1.5x", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewCustomerProfileHistory360_15() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.5f)) {
        CustomerProfileHistoryContent(
            customer = samplePreviewCustomers().first(),
            bills = samplePreviewBills(),
            payments = samplePreviewPayments(),
            currencySymbol = "₹",
            paymentsExpanded = true,
            onTogglePayments = {},
            onRequestDeletePayment = {},
            onDismiss = {},
            onEditCustomer = {},
            onRecalculateCustomer = {},
            onCreateNewBill = {},
            onEditBill = {},
            onPrintBill = {},
            onShareBillJpeg = {},
            onShareBillPdf = {}
        )
    }
}

@Preview(name = "Customer Profile Dialog 320dp 2.0x", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewCustomerProfileHistory320_20() {
    CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 2.0f)) {
        CustomerProfileHistoryContent(
            customer = samplePreviewCustomers().first(),
            bills = samplePreviewBills(),
            payments = samplePreviewPayments(),
            currencySymbol = "₹",
            paymentsExpanded = false,
            onTogglePayments = {},
            onRequestDeletePayment = {},
            onDismiss = {},
            onEditCustomer = {},
            onRecalculateCustomer = {},
            onCreateNewBill = {},
            onEditBill = {},
            onPrintBill = {},
            onShareBillJpeg = {},
            onShareBillPdf = {}
        )
    }
}
