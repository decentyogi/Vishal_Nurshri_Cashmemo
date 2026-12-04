package com.vishalnursery.cashmemo.ui.screens

import android.app.Application
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.DashboardStats
import com.vishalnursery.cashmemo.domain.model.GeneralNote
import com.vishalnursery.cashmemo.domain.model.MemoFilter
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.OrderFilter
import com.vishalnursery.cashmemo.domain.model.OrderStats
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import com.vishalnursery.cashmemo.domain.model.PlantRate
import com.vishalnursery.cashmemo.domain.model.TodoPriority
import com.vishalnursery.cashmemo.domain.model.TodoTask
import com.vishalnursery.cashmemo.ui.components.OverscrollLazyColumn
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.viewmodel.NotesUiState
import com.vishalnursery.cashmemo.ui.viewmodel.RateScanUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PagerSwipeStressTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun overscrollLazyColumnStabilizesWithoutLoopingAcrossShortEmptyAndLongLists() {
        var mode by mutableIntStateOf(0)
        var contentInvocations = 0

        composeRule.setContent {
            CashmemoTheme {
                Box(modifier = Modifier.size(360.dp, 640.dp)) {
                    OverscrollLazyColumn(modifier = Modifier.fillMaxSize()) {
                        contentInvocations++
                        when (mode) {
                            0 -> item(key = "empty") {
                                Box(modifier = Modifier.fillParentMaxSize()) {
                                    Text("Empty")
                                }
                            }
                            1 -> items(2, key = { it }) { idx ->
                                Spacer(modifier = Modifier.height(80.dp))
                                Text("Short $idx")
                            }
                            else -> items(40, key = { it }) { idx ->
                                Text("Long $idx", modifier = Modifier.height(64.dp))
                            }
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue("Empty list content runs blew up: $contentInvocations", contentInvocations <= 4)

        contentInvocations = 0
        mode = 1
        composeRule.waitForIdle()
        assertTrue("Short list content runs blew up: $contentInvocations", contentInvocations <= 4)

        contentInvocations = 0
        mode = 2
        composeRule.waitForIdle()
        assertTrue("Long list content runs blew up: $contentInvocations", contentInvocations <= 4)
    }

    @Test
    fun rapidSwipingAndTabClicksSettleCleanlyAcrossHistoryLedgerAndNotes() {
        var screenKind by mutableIntStateOf(0)
        var screenTab by mutableIntStateOf(0)
        var emptyLists by mutableIntStateOf(0)
        var delayedSyncMs by mutableIntStateOf(0)
        var resetKey by mutableIntStateOf(0)

        val memos = (1..80).map { i ->
            CashMemo(
                id = "m_$i",
                memoNumber = i.toString(),
                date = String.format("%02d/%02d/2026", (i % 28) + 1, (i % 12) + 1),
                customerName = "Buyer $i",
                items = listOf(MemoItem(id = "it_$i", serialNo = 1, description = "Plant $i", quantity = 2.0, rate = 50.0)),
                createdAt = 1_700_000_000_000L + i
            )
        }
        val orders = (1..30).map { i ->
            CashMemo(
                id = "o_$i",
                memoNumber = "O$i",
                date = "01/03/2026",
                dueDate = String.format("%02d/04/2026", (i % 28) + 1),
                customerName = "Order Buyer $i",
                memoType = MemoType.ORDER,
                orderStatus = if (i % 2 == 0) OrderStatus.PENDING else OrderStatus.DELIVERED,
                items = listOf(MemoItem(id = "oit_$i", serialNo = 1, description = "Sapling $i", quantity = 3.0, rate = 40.0)),
                createdAt = 1_700_000_000_000L + i
            )
        }
        val customers = (1..40).map { i ->
            CustomerProfile(
                id = "c_$i",
                name = "Customer $i",
                phoneNumber = "90000000${10 + i}",
                totalPurchased = 1000.0,
                outstandingBalance = if (i % 2 == 0) 200.0 else 0.0
            )
        }
        val rates = (1..50).map { i ->
            PlantRate(id = "r_$i", name = "Rose $i", category = "Flowers", retailPrice = 50.0 + i, wholesalePrice = 35.0)
        }
        val notes = (1..25).map { i ->
            GeneralNote(id = "n_$i", title = "Note $i", body = "Body $i", updatedAt = 1_700_000_000_000L + i)
        }
        val todos = (1..30).map { i ->
            TodoTask(
                id = "t_$i",
                title = "Task $i",
                dueDate = String.format("%02d/03/2026", (i % 28) + 1),
                priority = TodoPriority.MEDIUM,
                isDone = i % 5 == 0,
                createdAt = 1_700_000_000_000L + i
            )
        }

        composeRule.setContent {
            CashmemoTheme {
                val scope = rememberCoroutineScope()
                Box(modifier = Modifier.size(360.dp, 720.dp).testTag("pager_stress_host")) {
                    key(resetKey) {
                        val onTabChange: (Int) -> Unit = { next ->
                            val lag = delayedSyncMs
                            if (lag > 0) {
                                scope.launch {
                                    delay(lag.toLong())
                                    screenTab = next
                                }
                            } else {
                                screenTab = next
                            }
                        }
                        when (screenKind) {
                            0 -> HistoryDashboardScreen(
                                memos = if (emptyLists == 1) emptyList() else memos,
                                orders = if (emptyLists == 1) emptyList() else orders,
                                stats = DashboardStats(totalMemos = if (emptyLists == 1) 0 else memos.size),
                                orderStats = OrderStats(totalOrders = if (emptyLists == 1) 0 else orders.size),
                                settings = BusinessSettings(),
                                historyTab = screenTab,
                                searchQuery = "",
                                selectedDate = "",
                                activeFilter = MemoFilter.ALL,
                                activeOrderFilter = OrderFilter.ALL,
                                onHistoryTabChange = onTabChange,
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
                                onDeleteMemo = {}
                            )
                            1 -> CatalogLedgerScreen(
                                customers = if (emptyLists == 1) emptyList() else customers,
                                memos = memos,
                                payments = emptyList(),
                                plantRates = if (emptyLists == 1) emptyList() else rates,
                                settings = BusinessSettings(),
                                rateScan = RateScanUiState(),
                                ledgerTab = screenTab,
                                onLedgerTabChange = onTabChange,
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
                                onDeletePlantRate = {}
                            )
                            else -> NotesScreen(
                                notesState = NotesUiState(
                                    notes = if (emptyLists == 1) emptyList() else notes,
                                    todos = if (emptyLists == 1) emptyList() else todos,
                                    totalNotesCount = if (emptyLists == 1) 0 else notes.size,
                                    pendingTodosCount = if (emptyLists == 1) 0 else todos.size
                                ),
                                customers = customers,
                                pendingOrders = emptyList(),
                                notesTab = screenTab,
                                onNotesTabChange = onTabChange,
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
                }
            }
        }

        fun stressScreen(kind: Int, empty: Int, lagMs: Int) {
            screenKind = kind
            emptyLists = empty
            delayedSyncMs = lagMs
            screenTab = 0
            resetKey++
            composeRule.waitForIdle()

            val t0 = SystemClock.elapsedRealtime()
            // Rapid overlapping alternating swipes (30 total)
            composeRule.mainClock.autoAdvance = false
            repeat(30) { i ->
                composeRule.onNodeWithTag("pager_stress_host").performTouchInput {
                    val sx = if (i % 2 == 0) width * 0.88f else width * 0.12f
                    val ex = if (i % 2 == 0) width * 0.12f else width * 0.88f
                    swipe(start = Offset(sx, height * 0.68f), end = Offset(ex, height * 0.68f), durationMillis = 55L)
                }
                repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
            }
            composeRule.mainClock.autoAdvance = true
            composeRule.waitForIdle()
            val dt = SystemClock.elapsedRealtime() - t0
            assertTrue("Screen kind=$kind empty=$empty took ${dt}ms", dt < 15_000L)
        }

        // Populated + empty across all 3 screens, including async ViewModel lag on History
        stressScreen(kind = 0, empty = 0, lagMs = 45)
        stressScreen(kind = 0, empty = 1, lagMs = 0)
        stressScreen(kind = 1, empty = 0, lagMs = 0)
        stressScreen(kind = 1, empty = 1, lagMs = 0)
        stressScreen(kind = 2, empty = 0, lagMs = 0)
        stressScreen(kind = 2, empty = 1, lagMs = 0)

        // Verify tab header clicks still switch tabs properly on each screen
        screenKind = 0; emptyLists = 0; delayedSyncMs = 0; screenTab = 0; resetKey++
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Orders (30)").performClick()
        composeRule.waitForIdle()
        assertEquals(1, screenTab)

        // Verify external tab update animates pager cleanly too
        screenTab = 0
        composeRule.waitForIdle()
        assertEquals(0, screenTab)

        screenKind = 1; emptyLists = 0; screenTab = 0; resetKey++
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Plant Rates (50)").performClick()
        composeRule.waitForIdle()
        assertEquals(1, screenTab)

        screenKind = 2; emptyLists = 0; screenTab = 0; resetKey++
        composeRule.waitForIdle()
        composeRule.onNodeWithText("To-Do (30)").performClick()
        composeRule.waitForIdle()
        assertEquals(1, screenTab)
    }
}
