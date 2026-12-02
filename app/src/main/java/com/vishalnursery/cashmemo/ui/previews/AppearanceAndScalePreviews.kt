@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.vishalnursery.cashmemo.ui.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.domain.model.AppearanceFonts
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.DashboardStats
import com.vishalnursery.cashmemo.domain.model.GeneralNote
import com.vishalnursery.cashmemo.domain.model.MemoFilter
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.model.OrderFilter
import com.vishalnursery.cashmemo.domain.model.OrderStats
import com.vishalnursery.cashmemo.domain.model.PlantRate
import com.vishalnursery.cashmemo.domain.sync.SyncConnectionState
import com.vishalnursery.cashmemo.domain.sync.SyncStatus
import com.vishalnursery.cashmemo.ui.components.CompactCard
import com.vishalnursery.cashmemo.ui.components.ScaleSafeKpiRow
import com.vishalnursery.cashmemo.ui.components.ScaleSafeSplitRow
import com.vishalnursery.cashmemo.ui.components.SectionLabel
import com.vishalnursery.cashmemo.ui.components.StatPillItem
import com.vishalnursery.cashmemo.ui.components.SyncStatusChip
import com.vishalnursery.cashmemo.ui.screens.CatalogLedgerScreen
import com.vishalnursery.cashmemo.ui.screens.HistoryDashboardScreen
import com.vishalnursery.cashmemo.ui.screens.NotesScreen
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import com.vishalnursery.cashmemo.ui.viewmodel.AppDestination
import com.vishalnursery.cashmemo.ui.viewmodel.NotesUiState
import com.vishalnursery.cashmemo.ui.viewmodel.RateScanUiState

private fun sampleAppearance(scale: Float, fontId: String = AppearanceFonts.POPPINS_ID): AppearanceSettings {
    return AppearanceSettings(
        scaleOverride = scale,
        fontId = fontId,
        fontDisplayName = "Poppins"
    )
}

@Composable
private fun PreviewChromeShell(content: @Composable (Modifier) -> Unit) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val navItems = listOf(
        AppDestination.EDITOR to Icons.Default.EditNote,
        AppDestination.LEDGER to Icons.Default.People,
        AppDestination.SCANNER to Icons.Default.DocumentScanner,
        AppDestination.HISTORY to Icons.Default.History,
        AppDestination.NOTES to Icons.Default.StickyNote2
    )
    Scaffold(
        containerColor = NurseryColors.CreamBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "नर्सरी कैशमेमो",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Cashmemo Preview",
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
                        syncEnabled = true,
                        connection = SyncConnectionState.Online,
                        status = SyncStatus.Synced(100L),
                        onClick = {},
                        iconOnly = isLargeScale
                    )
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = NurseryColors.PaperSurface) {
                navItems.forEach { (dest, icon) ->
                    NavigationBarItem(
                        selected = dest == AppDestination.HISTORY,
                        onClick = {},
                        icon = { Icon(icon, contentDescription = dest.label) },
                        label = {
                            val currentDensity = LocalDensity.current
                            val capped = remember(currentDensity) {
                                Density(
                                    density = currentDensity.density,
                                    fontScale = currentDensity.fontScale.coerceAtMost(CompactTokens.LARGE_SCALE_THRESHOLD)
                                )
                            }
                            CompositionLocalProvider(LocalDensity provides capped) {
                                Text(
                                    text = dest.label,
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
        content(Modifier.padding(innerPadding))
    }
}

@Composable
private fun PreviewHistoryFixture(
    modifier: Modifier = Modifier,
    historyTab: Int = 0,
    activeFilter: MemoFilter = MemoFilter.ALL,
    activeOrderFilter: OrderFilter = OrderFilter.ALL,
    initialFiltersExpanded: Boolean = false
) {
    val sampleMemo = CashMemo(
        id = "m1",
        memoNumber = "1001",
        date = "01/12/2026",
        customerName = "Sample Customer",
        grandTotal = 1250.0,
        paidAmount = 750.0,
        balanceDue = 500.0,
        items = listOf(MemoItem(description = "Item A", quantity = 10.0, rate = 125.0))
    )
    HistoryDashboardScreen(
        memos = listOf(sampleMemo),
        orders = emptyList(),
        stats = DashboardStats(totalMemos = 1, totalSales = 1250.0, totalCollected = 750.0, totalPendingDues = 500.0),
        orderStats = OrderStats(),
        settings = BusinessSettings(),
        historyTab = historyTab,
        searchQuery = "",
        selectedDate = "",
        activeFilter = activeFilter,
        activeOrderFilter = activeOrderFilter,
        onHistoryTabChange = {},
        onSearchQueryChange = {},
        onSelectedDateChange = {},
        onFilterChange = {},
        onOrderFilterChange = {},
        onDeliverOrder = {},
        onEditMemo = {},
        onDuplicateMemo = {},
        onPrintMemo = {},
        onShareMemo = {},
        onShareMemoJpeg = {},
        onShareMemoPdf = {},
        onDeleteMemo = {},
        modifier = modifier,
        initialFiltersExpanded = initialFiltersExpanded
    )
}

@Composable
private fun PreviewLedgerFixture(modifier: Modifier = Modifier) {
    CatalogLedgerScreen(
        customers = listOf(
            CustomerProfile(id = "c1", name = "Sample Customer", totalPurchased = 1250.0, outstandingBalance = 500.0)
        ),
        memos = emptyList(),
        payments = emptyList(),
        plantRates = listOf(
            PlantRate(id = "p1", name = "Sample Plant / नमूना पौधा", category = "Sample", wholesalePrice = 80.0, retailPrice = 100.0)
        ),
        settings = BusinessSettings(),
        rateScan = RateScanUiState(),
        onSelectScanEngine = {},
        onSelectRateNameStyle = {},
        onScanRateImage = {},
        onOpenRatePaste = {},
        onCloseRatePaste = {},
        onUpdateRatePasteText = {},
        onSubmitRatePaste = {},
        onFileRatesParsed = {},
        onDismissRateReview = {},
        onConfirmRateImport = { _, _ -> },
        onClearRateScanError = {},
        onOpenSettings = {},
        onSaveCustomer = {},
        onReceivePayment = { _, _, _, _, _, _ -> },
        onDeletePayment = {},
        onRecalculateCustomer = {},
        onDeleteCustomer = {},
        onCreateBillForCustomer = {},
        onEditMemo = {},
        onPrintMemo = {},
        onShareMemoJpeg = {},
        onShareMemoPdf = {},
        onSavePlantRate = {},
        onDeletePlantRate = {},
        modifier = modifier
    )
}

@Composable
private fun PreviewNotesAndItemsFixture() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScaleSafeKpiRow(
            items = listOf(
                StatPillItem("Total", "₹12,500", NurseryColors.Maroon, NurseryColors.MaroonLight),
                StatPillItem("Paid", "₹10,000", NurseryColors.BotanicalGreen, NurseryColors.BotanicalGreenLight),
                StatPillItem("Due", "₹2,500", NurseryColors.DueRed, NurseryColors.DueRedContainer)
            )
        )
        CompactCard {
            SectionLabel("ITEMS / PLANTS (2)")
            ScaleSafeSplitRow(
                leading = {
                    Text(
                        text = "#1 Item A (नमूना पौधा)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                },
                trailing = {
                    Text(
                        text = "10 × 125 = ₹1,250",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )
        }
        NotesScreen(
            notesState = NotesUiState(
                notes = listOf(
                    GeneralNote(id = "n1", title = "Sample Note", body = "Follow up bill memo", customerName = "Sample Customer", isPinned = true)
                ),
                totalNotesCount = 1
            ),
            customers = emptyList(),
            pendingOrders = emptyList(),
            onSearchQueryChange = {},
            onTodoFilterChange = {},
            onSaveNote = {},
            onTogglePinNote = {},
            onDeleteNote = {},
            onSaveTodo = {},
            onToggleTodoDone = {},
            onDeleteTodo = {}
        )
    }
}

@Preview(name = "Chrome + History 360dp - 0.9x", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewHistory09() {
    CashmemoTheme(appearance = sampleAppearance(0.9f)) {
        PreviewChromeShell { mod -> PreviewHistoryFixture(mod) }
    }
}

@Preview(name = "Chrome + History 360dp - 1.0x", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewHistory10() {
    CashmemoTheme(appearance = sampleAppearance(1.0f)) {
        PreviewChromeShell { mod -> PreviewHistoryFixture(mod) }
    }
}

@Preview(name = "Chrome + History 360dp - 1.3x", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewHistory13() {
    CashmemoTheme(appearance = sampleAppearance(1.3f)) {
        PreviewChromeShell { mod -> PreviewHistoryFixture(mod) }
    }
}

@Preview(name = "Chrome + History 360dp - 1.5x", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewHistory15() {
    CashmemoTheme(appearance = sampleAppearance(1.5f)) {
        PreviewChromeShell { mod -> PreviewHistoryFixture(mod) }
    }
}

@Preview(name = "Chrome + History 320dp - 2.0x", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewHistory20Narrow() {
    CashmemoTheme(appearance = sampleAppearance(2.0f)) {
        PreviewChromeShell { mod -> PreviewHistoryFixture(mod) }
    }
}

@Preview(name = "Ledger 360dp - 1.0x", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewLedger10() {
    CashmemoTheme(appearance = sampleAppearance(1.0f)) { PreviewLedgerFixture() }
}

@Preview(name = "Ledger 320dp - 2.0x", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewLedger20Narrow() {
    CashmemoTheme(appearance = sampleAppearance(2.0f)) { PreviewLedgerFixture() }
}

@Preview(name = "Notes + Review Row 360dp - 1.5x", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewNotesReview15() {
    CashmemoTheme(appearance = sampleAppearance(1.5f)) { PreviewNotesAndItemsFixture() }
}

@Preview(name = "Notes + Review Row 320dp - 2.0x", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewNotesReview20Narrow() {
    CashmemoTheme(appearance = sampleAppearance(2.0f)) { PreviewNotesAndItemsFixture() }
}

@Preview(name = "History Sales Expanded 320dp - 1.0x", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewHistorySalesExpanded10() {
    CashmemoTheme(appearance = sampleAppearance(1.0f)) {
        PreviewHistoryFixture(historyTab = 0, activeFilter = MemoFilter.PENDING_DUE, initialFiltersExpanded = true)
    }
}

@Preview(name = "History Sales Expanded 320dp - 1.5x", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewHistorySalesExpanded15() {
    CashmemoTheme(appearance = sampleAppearance(1.5f)) {
        PreviewHistoryFixture(historyTab = 0, activeFilter = MemoFilter.PENDING_DUE, initialFiltersExpanded = true)
    }
}

@Preview(name = "History Orders Expanded 320dp - 2.0x", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun PreviewHistoryOrdersExpanded20() {
    CashmemoTheme(appearance = sampleAppearance(2.0f)) {
        PreviewHistoryFixture(historyTab = 1, activeOrderFilter = OrderFilter.PENDING, initialFiltersExpanded = true)
    }
}
