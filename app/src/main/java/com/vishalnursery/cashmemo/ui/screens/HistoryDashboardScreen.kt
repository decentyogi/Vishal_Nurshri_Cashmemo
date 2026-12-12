@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.vishalnursery.cashmemo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.DashboardStats
import com.vishalnursery.cashmemo.domain.model.MemoFilter
import com.vishalnursery.cashmemo.domain.model.OrderFilter
import com.vishalnursery.cashmemo.domain.model.OrderStats
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import com.vishalnursery.cashmemo.domain.model.round2
import com.vishalnursery.cashmemo.domain.sync.BillSyncBadge
import com.vishalnursery.cashmemo.domain.sync.ConflictBillInfo
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.NumberState
import com.vishalnursery.cashmemo.domain.util.DateUtils
import com.vishalnursery.cashmemo.domain.util.IndianCurrencyFormatter
import com.vishalnursery.cashmemo.domain.util.RollForward
import com.vishalnursery.cashmemo.domain.util.RollForwardTarget
import com.vishalnursery.cashmemo.ui.components.CollapsibleHeaderPanel
import com.vishalnursery.cashmemo.ui.components.CompactTabHeader
import com.vishalnursery.cashmemo.ui.components.DuplicateNumberBottomSheet
import com.vishalnursery.cashmemo.ui.components.HistorySyncBadge
import com.vishalnursery.cashmemo.ui.components.KpiSummaryPill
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
import com.vishalnursery.cashmemo.ui.viewmodel.CentralSyncUiState
import kotlinx.coroutines.launch

internal fun isHistoryFilterActive(
    page: Int,
    memoFilter: MemoFilter,
    orderFilter: OrderFilter
): Boolean = if (page == 0) memoFilter != MemoFilter.ALL else orderFilter != OrderFilter.ALL

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryDashboardScreen(
    memos: List<CashMemo>,
    orders: List<CashMemo>,
    stats: DashboardStats,
    orderStats: OrderStats,
    settings: BusinessSettings,
    centralSync: CentralSyncUiState = CentralSyncUiState(),
    onResolveDuplicateNumber: (String, Long) -> Unit = { _, _ -> },
    onKeepDuplicateAsIs: (String) -> Unit = {},
    historyTab: Int,
    searchQuery: String,
    selectedDate: String,
    activeFilter: MemoFilter,
    activeOrderFilter: OrderFilter,
    onHistoryTabChange: (Int) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectedDateChange: (String) -> Unit,
    onFilterChange: (MemoFilter) -> Unit,
    onOrderFilterChange: (OrderFilter) -> Unit,
    onDeliverOrder: (CashMemo) -> Unit,
    onEditMemo: (CashMemo) -> Unit,
    onDuplicateMemo: (CashMemo) -> Unit,
    onPrintMemo: (CashMemo) -> Unit,
    onShareMemo: (CashMemo) -> Unit,
    onShareMemoJpeg: (CashMemo) -> Unit,
    onShareMemoPdf: (CashMemo) -> Unit,
    onDeleteMemo: (String) -> Unit,
    modifier: Modifier = Modifier,
    initialFiltersExpanded: Boolean = false,
    rollForwardTargets: Map<String, RollForwardTarget> = emptyMap()
) {
    var pendingDeleteMemo by remember { mutableStateOf<CashMemo?>(null) }
    var activeDuplicateConflict by remember { mutableStateOf<ConflictBillInfo?>(null) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var filtersPanelExpanded by rememberSaveable { mutableStateOf(initialFiltersExpanded) }
    var expandedDates by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = historyTab.coerceIn(0, 1)) { 2 }

    PagerTabSync(
        pagerState = pagerState,
        targetTab = historyTab,
        onTargetTabChange = onHistoryTabChange
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.parseDdMmYyyyUtcMillis(selectedDate) ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        onSelectedDateChange(DateUtils.formatUtcMillisDdMmYyyy(millis))
                    }
                    showDatePicker = false
                }) {
                    Text("Filter Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    pendingDeleteMemo?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMemo = null },
            title = { Text(if (target.isOrder) "Delete Order Memo?" else "Delete Cash Memo?") },
            text = {
                Text(
                    if (target.isOrder) {
                        "This removes Order #${target.memoNumber} from your offline database."
                    } else {
                        "This removes Cash Memo #${target.memoNumber} from your offline database."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteMemo(target.id)
                    pendingDeleteMemo = null
                }) {
                    Text("Delete", color = NurseryColors.DueRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMemo = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    activeDuplicateConflict?.let { conflict ->
        DuplicateNumberBottomSheet(
            conflict = conflict,
            onChangeNumber = { chosen ->
                activeDuplicateConflict = null
                onResolveDuplicateNumber(conflict.billId, chosen)
            },
            onKeepAsIs = {
                activeDuplicateConflict = null
                onKeepDuplicateAsIs(conflict.billId)
            },
            onDismiss = { activeDuplicateConflict = null }
        )
    }

    fun openDuplicateSheetFor(bill: CashMemo) {
        val fromList = centralSync.conflicts.firstOrNull { it.billId == bill.id }
        if (fromList != null) {
            activeDuplicateConflict = fromList
            return
        }
        val series = NumberSeries.forMemo(bill)
        val parsed = bill.memoNumber.filter { it.isDigit() }.toLongOrNull() ?: 0L
        val liveNext = if (series == NumberSeries.ORDER) {
            centralSync.liveNextOrderNumber
        } else {
            centralSync.liveNextCashNumber
        }
        val pool = if (series == NumberSeries.ORDER) orders else memos
        val other = pool.firstOrNull {
            it.id != bill.id &&
                (it.memoNumber.filter { c -> c.isDigit() }.toLongOrNull() ?: -1L) == parsed
        }
        activeDuplicateConflict = ConflictBillInfo(
            billId = bill.id,
            memoNumber = bill.memoNumber,
            series = series,
            customerName = bill.customerName,
            date = bill.date,
            grandTotal = bill.grandTotal,
            numberState = NumberState.CONFLICT,
            claimedBy = centralSync.billBadges[bill.id]?.claimOwner.orEmpty(),
            suggestedNumber = maxOf(liveNext, parsed + 1L),
            otherCustomerName = other?.customerName.orEmpty(),
            otherDate = other?.date.orEmpty()
        )
    }

    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD

    Column(modifier = modifier.fillMaxSize()) {
        // --- STICKY HEADER (<= 90dp at 100%, scale-safe at large text sizes) ---
        Surface(
            color = NurseryColors.PaperSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isLargeScale) {
                    CompactTabHeader(
                        tabs = listOf(
                            "Sales (${stats.totalMemos})",
                            "Orders (${orderStats.totalOrders})"
                        ),
                        selectedIndex = pagerState.currentPage,
                        onSelectTab = { idx ->
                            coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                        }
                    )
                } else {
                    TabRow(
                        selectedTabIndex = pagerState.currentPage,
                        containerColor = NurseryColors.PaperSurface,
                        contentColor = NurseryColors.Maroon,
                        modifier = Modifier.heightIn(min = 42.dp),
                        indicator = { tabPositions ->
                            val safeIndex = pagerState.currentPage.coerceIn(0, (tabPositions.size - 1).coerceAtLeast(0))
                            if (tabPositions.isNotEmpty()) {
                                TabRowDefaults.SecondaryIndicator(
                                    Modifier.tabIndicatorOffset(tabPositions[safeIndex]),
                                    color = NurseryColors.Maroon
                                )
                            }
                        }
                    ) {
                        Tab(
                            selected = pagerState.currentPage == 0,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                            modifier = Modifier.heightIn(min = 42.dp),
                            text = {
                                Text(
                                    text = "Sales (${stats.totalMemos})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        Tab(
                            selected = pagerState.currentPage == 1,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
                            modifier = Modifier.heightIn(min = 42.dp),
                            text = {
                                Text(
                                    text = "Orders (${orderStats.totalOrders})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }

                // Compact Search Bar + Collapsible KPI/Filter Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NurseryColors.CreamBackground,
                        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = CompactTokens.SearchMinHeight)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = NurseryColors.MutedInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = if (pagerState.currentPage == 0) "Search bills, customer, item..." else "Search orders, customer, item...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NurseryColors.MutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = NurseryColors.InkDark),
                                    cursorBrush = SolidColor(NurseryColors.Maroon),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            val iconTargetSize = if (LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD) {
                                CompactTokens.ScaledIconButtonSize
                            } else {
                                36.dp
                            }
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(iconTargetSize)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear Search",
                                        modifier = Modifier.size(16.dp),
                                        tint = NurseryColors.MutedInk
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.size(iconTargetSize)
                            ) {
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = "Filter By Calendar Date",
                                    modifier = Modifier.size(18.dp),
                                    tint = if (selectedDate.isNotBlank()) NurseryColors.Maroon else NurseryColors.MutedInk
                                )
                            }
                        }
                    }

                    PanelToggleButton(
                        expanded = filtersPanelExpanded,
                        onClick = { filtersPanelExpanded = !filtersPanelExpanded },
                        hasActiveFilter = isHistoryFilterActive(
                            page = pagerState.currentPage,
                            memoFilter = activeFilter,
                            orderFilter = activeOrderFilter
                        ),
                        expandContentDescription = "Show Filters",
                        collapseContentDescription = "Hide Filters"
                    )
                }
                HorizontalDivider(color = NurseryColors.OutlineSoft)
            }
        }

        val groupedEntries = remember(memos) {
            memos.groupBy { it.date.ifBlank { "Undated" } }
                .entries
                .map { entry ->
                    Triple(
                        entry,
                        DateUtils.parseDdMmYyyyEpochDay(entry.key) ?: Long.MIN_VALUE,
                        entry.value.maxOfOrNull { it.createdAt } ?: 0L
                    )
                }
                .sortedWith(
                    compareByDescending<Triple<Map.Entry<String, List<CashMemo>>, Long, Long>> { it.second }
                        .thenByDescending { it.third }
                )
                .map { it.first }
        }

        // --- SCROLLABLE PAGER CONTENT ---
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            if (page == 0) {
                Column(modifier = Modifier.fillMaxSize()) {
                    CollapsibleHeaderPanel(visible = filtersPanelExpanded) {
                        Surface(
                            color = NurseryColors.PaperSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ScaleSafeKpiRow(
                                        items = listOf(
                                            StatPillItem(
                                                label = "Total Sales",
                                                value = IndianCurrencyFormatter.formatInr(stats.totalSales, settings.currencySymbol, false),
                                                accentColor = NurseryColors.Maroon,
                                                backgroundColor = NurseryColors.MaroonLight
                                            ),
                                            StatPillItem(
                                                label = "Collected",
                                                value = IndianCurrencyFormatter.formatInr(stats.totalCollected, settings.currencySymbol, false),
                                                accentColor = NurseryColors.BotanicalGreen,
                                                backgroundColor = NurseryColors.BotanicalGreenLight
                                            ),
                                            StatPillItem(
                                                label = "Carry Forward",
                                                value = IndianCurrencyFormatter.formatInr(stats.totalPendingDues, settings.currencySymbol, false),
                                                accentColor = NurseryColors.DueRed,
                                                backgroundColor = NurseryColors.DueRedContainer
                                            )
                                        )
                                    )

                                    val salesChips: @Composable () -> Unit = {
                                        MemoFilter.entries.forEach { filter ->
                                            FilterChip(
                                                selected = activeFilter == filter,
                                                onClick = { onFilterChange(filter) },
                                                modifier = Modifier.heightIn(min = 32.dp),
                                                label = {
                                                    Text(
                                                        text = filter.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = if (isLargeScale) 2 else 1,
                                                        softWrap = isLargeScale
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    if (isLargeScale) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            salesChips()
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            salesChips()
                                        }
                                    }
                                }
                                HorizontalDivider(color = NurseryColors.OutlineSoft)
                            }
                        }
                    }

                    OverscrollLazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedDate.isNotBlank()) {
                            item(key = "sales_date_chip") {
                                SelectedDateChipRow(
                                    selectedDate = selectedDate,
                                    onClear = { onSelectedDateChange("") },
                                    onChange = { showDatePicker = true }
                                )
                            }
                        }

                        if (memos.isEmpty()) {
                            item(key = "sales_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillParentMaxSize()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No saved cash memos match your filter.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                        items(groupedEntries, key = { it.key }) { (dateKey, dayMemos) ->
                            val defaultExpanded = selectedDate.isNotBlank() || searchQuery.isNotBlank()
                            val isExpanded = expandedDates[dateKey] ?: defaultExpanded
                            val daySales = round2(dayMemos.sumOf { it.grandTotal })
                            val dayCollected = round2(dayMemos.sumOf { it.effectivePaid })
                            val dayDue = round2(dayMemos.sumOf { RollForward.effectiveDueOf(it, rollForwardTargets) })

                            Card(
                                colors = CardDefaults.cardColors(containerColor = NurseryColors.PaperSurface),
                                border = BorderStroke(1.dp, NurseryColors.Maroon.copy(alpha = 0.35f))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedDates = expandedDates.toMutableMap().apply {
                                                    put(dateKey, !isExpanded)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Sales On $dateKey",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = NurseryColors.Maroon
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = NurseryColors.MaroonLight
                                                ) {
                                                    Text(
                                                        text = "${dayMemos.size} ${if (dayMemos.size == 1) "Bill" else "Bills"}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = NurseryColors.Maroon,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Sales: ${IndianCurrencyFormatter.formatInr(daySales, settings.currencySymbol, false)}  •  " +
                                                    "Paid: ${IndianCurrencyFormatter.formatInr(dayCollected, settings.currencySymbol, false)}  •  " +
                                                    "Due: ${IndianCurrencyFormatter.formatInr(dayDue, settings.currencySymbol, false)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Collapse Date" else "Expand Date",
                                            tint = NurseryColors.Maroon
                                        )
                                    }

                                    AnimatedVisibility(visible = isExpanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            dayMemos.forEach { memo ->
                                                key(memo.id) {
                                                    MemoHistoryCard(
                                                        memo = memo,
                                                        currencySymbol = settings.currencySymbol,
                                                        carriedToMemoNumber = rollForwardTargets[memo.id]?.carriedByMemoNumber,
                                                        syncEnabled = centralSync.syncEnabled,
                                                        syncBadge = centralSync.billBadges[memo.id]?.badge,
                                                        onDuplicateBadgeClick = { openDuplicateSheetFor(memo) },
                                                        onEdit = { onEditMemo(memo) },
                                                        onDuplicate = { onDuplicateMemo(memo) },
                                                        onPrint = { onPrintMemo(memo) },
                                                        onShare = { onShareMemo(memo) },
                                                        onShareJpeg = { onShareMemoJpeg(memo) },
                                                        onSharePdf = { onShareMemoPdf(memo) },
                                                        onDelete = { pendingDeleteMemo = memo }
                                                    )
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
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    CollapsibleHeaderPanel(visible = filtersPanelExpanded) {
                        Surface(
                            color = NurseryColors.PaperSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ScaleSafeKpiRow(
                                        items = listOf(
                                            StatPillItem(
                                                label = "Pending Orders",
                                                value = orderStats.pendingCount.toString(),
                                                accentColor = NurseryColors.Maroon,
                                                backgroundColor = NurseryColors.MaroonLight
                                            ),
                                            StatPillItem(
                                                label = "Advance",
                                                value = IndianCurrencyFormatter.formatInr(orderStats.advanceCollected, settings.currencySymbol, false),
                                                accentColor = NurseryColors.BotanicalGreen,
                                                backgroundColor = NurseryColors.BotanicalGreenLight
                                            ),
                                            StatPillItem(
                                                label = "Balance Due",
                                                value = IndianCurrencyFormatter.formatInr(orderStats.pendingBalance, settings.currencySymbol, false),
                                                accentColor = NurseryColors.DueRed,
                                                backgroundColor = NurseryColors.DueRedContainer
                                            )
                                        )
                                    )

                                    val orderChips: @Composable () -> Unit = {
                                        OrderFilter.entries.forEach { filter ->
                                            FilterChip(
                                                selected = activeOrderFilter == filter,
                                                onClick = { onOrderFilterChange(filter) },
                                                modifier = Modifier.heightIn(min = 32.dp),
                                                label = {
                                                    Text(
                                                        text = filter.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = if (isLargeScale) 2 else 1,
                                                        softWrap = isLargeScale
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    if (isLargeScale) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            orderChips()
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            orderChips()
                                        }
                                    }
                                }
                                HorizontalDivider(color = NurseryColors.OutlineSoft)
                            }
                        }
                    }

                    OverscrollLazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedDate.isNotBlank()) {
                            item(key = "orders_date_chip") {
                                SelectedDateChipRow(
                                    selectedDate = selectedDate,
                                    onClear = { onSelectedDateChange("") },
                                    onChange = { showDatePicker = true }
                                )
                            }
                        }

                        if (orders.isEmpty()) {
                            item(key = "orders_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillParentMaxSize()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No saved order memos match your filter.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                        items(orders, key = { it.id }) { order ->
                            OrderHistoryCard(
                                order = order,
                                currencySymbol = settings.currencySymbol,
                                syncEnabled = centralSync.syncEnabled,
                                syncBadge = centralSync.billBadges[order.id]?.badge,
                                onDuplicateBadgeClick = { openDuplicateSheetFor(order) },
                                onDeliver = { onDeliverOrder(order) },
                                onEdit = { onEditMemo(order) },
                                onDuplicate = { onDuplicateMemo(order) },
                                onPrint = { onPrintMemo(order) },
                                onShareJpeg = { onShareMemoJpeg(order) },
                                onSharePdf = { onShareMemoPdf(order) },
                                onDelete = { pendingDeleteMemo = order }
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDateChipRow(
    selectedDate: String,
    onClear: () -> Unit,
    onChange: () -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilterChip(
            selected = true,
            onClick = onClear,
            modifier = Modifier.heightIn(min = 30.dp),
            label = { Text("Date: $selectedDate", style = MaterialTheme.typography.labelSmall) },
            trailingIcon = {
                Icon(Icons.Default.Close, contentDescription = "Clear Date Filter", modifier = Modifier.size(14.dp))
            }
        )
        TextButton(
            onClick = onChange,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.heightIn(min = 30.dp)
        ) {
            Text("Change Date", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun MemoHistoryCard(
    memo: CashMemo,
    currencySymbol: String,
    carriedToMemoNumber: String? = null,
    syncEnabled: Boolean,
    syncBadge: BillSyncBadge?,
    onDuplicateBadgeClick: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onShareJpeg: () -> Unit,
    onSharePdf: () -> Unit,
    onDelete: () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val actionSize = if (isLargeScale) CompactTokens.ScaledIconButtonSize else 34.dp
    val actionIconSize = if (isLargeScale) CompactTokens.ScaledActionIconSize else 16.dp

    Card(
        colors = CardDefaults.cardColors(containerColor = NurseryColors.PaperSurface),
        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ScaleSafeSplitRow(
                leading = {
                    val badgeMeta: @Composable () -> Unit = {
                        Text(
                            text = "#${memo.memoNumber}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = NurseryColors.Maroon,
                            maxLines = 1,
                            softWrap = !isLargeScale
                        )
                        Text(
                            text = memo.date,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = isLargeScale
                        )
                        val isCarried = carriedToMemoNumber != null
                        val isActivelyDue = !isCarried && memo.hasEffectivePendingDue
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = if (isCarried) BorderStroke(1.dp, NurseryColors.OutlineSoft) else null,
                            color = when {
                                isCarried -> NurseryColors.CreamBackground
                                isActivelyDue -> NurseryColors.DueRedContainer
                                else -> NurseryColors.BotanicalGreenLight
                            }
                        ) {
                            Text(
                                text = when {
                                    isCarried -> "Carried To #$carriedToMemoNumber"
                                    isActivelyDue -> "Due ${IndianCurrencyFormatter.formatInr(memo.effectiveDue, currencySymbol, false)}"
                                    else -> "Paid"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isCarried -> NurseryColors.MutedInk
                                    isActivelyDue -> NurseryColors.DueRed
                                    else -> NurseryColors.BotanicalGreen
                                },
                                maxLines = if (isLargeScale) 2 else 1,
                                softWrap = isLargeScale,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (isLargeScale) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            badgeMeta()
                        }
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            badgeMeta()
                        }
                    }
                },
                trailing = {
                    Text(
                        text = IndianCurrencyFormatter.formatInr(memo.totalPayable, currencySymbol, false),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = if (isLargeScale) 2 else 1,
                        softWrap = isLargeScale
                    )
                }
            )

            ScaleSafeSplitRow(
                leading = {
                    val partyLine = buildString {
                        append(memo.customerName.ifBlank { "Walk-In / Cash Sale" })
                        if (memo.customerMobile.isNotBlank()) append(" • ${memo.customerMobile}")
                    }
                    Text(
                        text = partyLine,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (isLargeScale) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                },
                trailing = {
                    if (!isLargeScale) Spacer(Modifier.width(6.dp))
                    if (syncEnabled) {
                        HistorySyncBadge(
                            badge = syncBadge ?: BillSyncBadge.SYNCED,
                            onDuplicateClick = onDuplicateBadgeClick
                        )
                    } else {
                        Text(
                            text = if (memo.isSynced) "Synced" else "Offline",
                            fontSize = 10.sp,
                            color = if (memo.isSynced) NurseryColors.BotanicalGreen else NurseryColors.MutedInk,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            )

            Text(
                text = memo.items.joinToString(", ") { "${it.description} (${it.quantity})" },
                fontSize = 11.sp,
                maxLines = if (isLargeScale) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val actionIcons: @Composable () -> Unit = {
                IconButton(onClick = onEdit, modifier = Modifier.size(actionSize)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Memo", modifier = Modifier.size(actionIconSize))
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(actionSize)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Memo", modifier = Modifier.size(actionIconSize))
                }
                IconButton(onClick = onPrint, modifier = Modifier.size(actionSize)) {
                    Icon(Icons.Default.Print, contentDescription = "Print Memo", modifier = Modifier.size(actionIconSize))
                }
                IconButton(onClick = onShareJpeg, modifier = Modifier.size(actionSize)) {
                    Icon(Icons.Default.Image, contentDescription = "Send As JPEG", tint = NurseryColors.BotanicalGreen, modifier = Modifier.size(actionIconSize))
                }
                IconButton(onClick = onSharePdf, modifier = Modifier.size(actionSize)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "Send As PDF", tint = NurseryColors.Maroon, modifier = Modifier.size(actionIconSize))
                }
                IconButton(onClick = onShare, modifier = Modifier.size(actionSize)) {
                    Icon(Icons.Default.Share, contentDescription = "Share Text Summary", modifier = Modifier.size(actionIconSize))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(actionSize)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Memo", tint = NurseryColors.DueRed, modifier = Modifier.size(actionIconSize))
                }
            }
            if (isLargeScale) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    actionIcons()
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 34.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    actionIcons()
                }
            }
        }
    }
}

@Composable
private fun OrderHistoryCard(
    order: CashMemo,
    currencySymbol: String,
    syncEnabled: Boolean,
    syncBadge: BillSyncBadge?,
    onDuplicateBadgeClick: () -> Unit,
    onDeliver: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onPrint: () -> Unit,
    onShareJpeg: () -> Unit,
    onSharePdf: () -> Unit,
    onDelete: () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val actionSize = if (isLargeScale) CompactTokens.ScaledIconButtonSize else 34.dp
    val actionIconSize = if (isLargeScale) CompactTokens.ScaledActionIconSize else 16.dp
    val overdue = order.orderStatus == OrderStatus.PENDING && DateUtils.isOverdue(order.dueDate)
    val statusBg = when (order.orderStatus) {
        OrderStatus.PENDING -> NurseryColors.WarningSoft
        OrderStatus.DELIVERED -> NurseryColors.BotanicalGreenLight
        OrderStatus.CANCELLED -> NurseryColors.CreamBackground
    }
    val statusColor = when (order.orderStatus) {
        OrderStatus.PENDING -> NurseryColors.WarningHeader
        OrderStatus.DELIVERED -> NurseryColors.BotanicalGreen
        OrderStatus.CANCELLED -> NurseryColors.MutedInk
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = NurseryColors.PaperSurface),
        border = BorderStroke(1.dp, if (overdue) NurseryColors.DueRed.copy(alpha = 0.45f) else NurseryColors.OutlineSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            ScaleSafeSplitRow(
                leading = {
                    val headerMeta: @Composable () -> Unit = {
                        Text(
                            text = "#${order.memoNumber}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = NurseryColors.Maroon,
                            maxLines = 1,
                            softWrap = !isLargeScale
                        )
                        Text(
                            text = order.date,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = isLargeScale
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = statusBg
                        ) {
                            Text(
                                text = order.orderStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                maxLines = if (isLargeScale) 2 else 1,
                                softWrap = isLargeScale,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (isLargeScale) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            headerMeta()
                        }
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            headerMeta()
                        }
                    }
                },
                trailing = {
                    Text(
                        text = IndianCurrencyFormatter.formatInr(order.grandTotal, currencySymbol, false),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = if (isLargeScale) 2 else 1,
                        softWrap = isLargeScale
                    )
                }
            )

            ScaleSafeSplitRow(
                leading = {
                    val partyLine = buildString {
                        append(order.customerName.ifBlank { "Walk-In Customer" })
                        if (order.customerMobile.isNotBlank()) append(" • ${order.customerMobile}")
                    }
                    Text(
                        text = partyLine,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (isLargeScale) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                },
                trailing = {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (order.dueDate.isNotBlank()) {
                            Text(
                                text = if (overdue) "Overdue: ${order.dueDate}" else "Delivery: ${order.dueDate}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (overdue) FontWeight.Bold else FontWeight.Medium,
                                color = if (overdue) NurseryColors.DueRed else NurseryColors.MutedInk,
                                maxLines = 1,
                                softWrap = isLargeScale
                            )
                        }
                        if (syncEnabled) {
                            HistorySyncBadge(
                                badge = syncBadge ?: BillSyncBadge.SYNCED,
                                onDuplicateClick = onDuplicateBadgeClick
                            )
                        }
                    }
                }
            )

            ScaleSafeSplitRow(
                leading = {
                    Text(
                        text = order.items.joinToString(", ") { "${it.description} (${it.quantity})" },
                        fontSize = 11.sp,
                        maxLines = if (isLargeScale) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                },
                trailing = {
                    if (!isLargeScale) Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Adv ${IndianCurrencyFormatter.formatInr(order.paidAmount, currencySymbol, false)} • Bal ${IndianCurrencyFormatter.formatInr(order.balanceDue, currencySymbol, false)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (order.balanceDue > 0.009) NurseryColors.DueRed else NurseryColors.BotanicalGreen,
                        maxLines = if (isLargeScale) 2 else 1,
                        softWrap = isLargeScale
                    )
                }
            )

            ScaleSafeSplitRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                leading = {
                    if (order.orderStatus == OrderStatus.PENDING) {
                        Button(
                            onClick = onDeliver,
                            colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.BotanicalGreen),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 32.dp)
                        ) {
                            Text(
                                text = "Deliver →",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = isLargeScale
                            )
                        }
                    } else {
                        Text(
                            text = if (order.orderStatus == OrderStatus.DELIVERED && order.linkedMemoId.isNotBlank()) "Billed" else order.orderStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                trailing = {
                    FlowRow(
                        horizontalArrangement = Arrangement.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(actionSize)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Order", modifier = Modifier.size(actionIconSize))
                        }
                        IconButton(onClick = onDuplicate, modifier = Modifier.size(actionSize)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Order", modifier = Modifier.size(actionIconSize))
                        }
                        IconButton(onClick = onPrint, modifier = Modifier.size(actionSize)) {
                            Icon(Icons.Default.Print, contentDescription = "Print Order", modifier = Modifier.size(actionIconSize))
                        }
                        IconButton(onClick = onShareJpeg, modifier = Modifier.size(actionSize)) {
                            Icon(Icons.Default.Image, contentDescription = "Send As JPEG", tint = NurseryColors.BotanicalGreen, modifier = Modifier.size(actionIconSize))
                        }
                        IconButton(onClick = onSharePdf, modifier = Modifier.size(actionSize)) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Send As PDF", tint = NurseryColors.Maroon, modifier = Modifier.size(actionIconSize))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(actionSize)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Order", tint = NurseryColors.DueRed, modifier = Modifier.size(actionIconSize))
                        }
                    }
                }
            )
        }
    }
}
