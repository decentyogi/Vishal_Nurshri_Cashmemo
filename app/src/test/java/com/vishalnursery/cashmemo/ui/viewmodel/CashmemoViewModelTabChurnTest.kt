package com.vishalnursery.cashmemo.ui.viewmodel

import android.app.Application
import android.content.Context
import android.os.Looper
import android.os.SystemClock
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.vishalnursery.cashmemo.data.local.CashmemoDatabase
import com.vishalnursery.cashmemo.data.local.SettingsDataStore
import com.vishalnursery.cashmemo.data.ocr.GeminiVisionService
import com.vishalnursery.cashmemo.data.repository.CashmemoRepository
import com.vishalnursery.cashmemo.data.repository.toEntity
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CashmemoViewModelTabChurnTest {

    @Test
    fun rapidSetHistoryTabOn5000BillsTriggersZeroHeavyTransformsAndRunsOffMainThread() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CashmemoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val entities = ArrayList<com.vishalnursery.cashmemo.data.local.entity.CashMemoEntity>(5500)
            for (i in 1..5000) {
                entities.add(
                    CashMemo(
                        id = "bill_$i",
                        memoNumber = i.toString(),
                        date = String.format("%02d/%02d/2026", (i % 28) + 1, (i % 12) + 1),
                        customerName = "Buyer $i",
                        memoType = MemoType.CASH,
                        createdAt = 1_700_000_000_000L + i * 1000L
                    ).toEntity()
                )
            }
            for (i in 1..500) {
                entities.add(
                    CashMemo(
                        id = "order_$i",
                        memoNumber = "O$i",
                        date = "01/03/2026",
                        dueDate = String.format("%02d/%02d/2026", (i % 28) + 1, (i % 12) + 1),
                        customerName = "Order Buyer $i",
                        memoType = MemoType.ORDER,
                        orderStatus = when (i % 3) {
                            0 -> OrderStatus.PENDING
                            1 -> OrderStatus.DELIVERED
                            else -> OrderStatus.CANCELLED
                        },
                        createdAt = 1_700_000_000_000L + i * 1000L
                    ).toEntity()
                )
            }
            runBlocking {
                db.withTransaction {
                    entities.forEach { db.memoDao().insertMemo(it) }
                }
            }

            val dispatchCount = AtomicInteger(0)
            val dispatchThreads = CopyOnWriteArrayList<String>()
            val mainThread = Looper.getMainLooper().thread
            val instrumentedComputeDispatcher = object : CoroutineDispatcher() {
                override fun dispatch(context: CoroutineContext, block: Runnable) {
                    Dispatchers.Default.dispatch(context) {
                        dispatchCount.incrementAndGet()
                        dispatchThreads.add(Thread.currentThread().name)
                        block.run()
                    }
                }
            }

            val vm = CashmemoViewModel(
                repository = CashmemoRepository(db, SettingsDataStore(context), context),
                geminiService = GeminiVisionService(context),
                computeDispatcher = instrumentedComputeDispatcher
            )

            val deadline = SystemClock.elapsedRealtime() + 8_000L
            while ((vm.uiState.value.allMemos.size < 5000 || vm.uiState.value.allOrders.size < 500) &&
                SystemClock.elapsedRealtime() < deadline
            ) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10)
            }
            assertEquals(5000, vm.uiState.value.allMemos.size)
            assertEquals(500, vm.uiState.value.allOrders.size)
            assertTrue("Expected initial combine work on compute dispatcher", dispatchCount.get() > 0)
            assertTrue(
                "Compute work unexpectedly ran on main thread (${mainThread.name}): $dispatchThreads",
                dispatchThreads.all { it != mainThread.name }
            )

            // Wait briefly for any initial Room/DataStore settling then snapshot baseline count
            Thread.sleep(50)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val dispatchesBeforeTabs = dispatchCount.get()

            repeat(50) { i ->
                vm.setHistoryTab(i % 2)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(60)
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            assertEquals(1, vm.uiState.value.historyTab)
            assertEquals(
                "setHistoryTab should never trigger heavy combine recomputation",
                dispatchesBeforeTabs,
                dispatchCount.get()
            )
            // Verify decorated order sort invariant stays intact (PENDING before DELIVERED before CANCELLED)
            val orders = vm.uiState.value.filteredOrders
            val statusRanks = orders.map {
                when (it.orderStatus) {
                    OrderStatus.PENDING -> 0
                    OrderStatus.DELIVERED -> 1
                    OrderStatus.CANCELLED -> 2
                }
            }
            assertEquals(statusRanks.sorted(), statusRanks)
        } finally {
            db.close()
        }
    }
}
