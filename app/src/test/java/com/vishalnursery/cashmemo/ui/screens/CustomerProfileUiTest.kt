package com.vishalnursery.cashmemo.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.vishalnursery.cashmemo.data.local.DraftStore
import com.vishalnursery.cashmemo.data.local.PendingCustomerPhotoDraft
import com.vishalnursery.cashmemo.data.local.SettleDueDraft
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CustomerProfileUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixtureCustomer(): CustomerProfile = CustomerProfile(
        id = "cust_test",
        name = "Sample Buyer",
        phoneNumber = "9000000001",
        address = "Nursery Lane",
        outstandingBalance = 580.0,
        totalPurchased = 4239.0,
        totalPaid = 3659.0,
        lastPromiseNote = "Carry Forward"
    )

    private fun fixtureBills(): List<CashMemo> = listOf(
        CashMemo(
            id = "b_open",
            memoNumber = "1039",
            date = "18/03/2026",
            customerName = "Sample Buyer",
            customerMobile = "9000000001",
            grandTotal = 2180.0,
            subtotal = 2180.0,
            previousDues = 709.0,
            paidAmount = 2309.0,
            balanceDue = 580.0,
            createdAt = 200L
        ),
        CashMemo(
            id = "b_carried",
            memoNumber = "1038",
            date = "17/03/2026",
            customerName = "Sample Buyer",
            customerMobile = "9000000001",
            grandTotal = 2059.0,
            subtotal = 2059.0,
            paidAmount = 1350.0,
            balanceDue = 709.0,
            createdAt = 100L
        ),
        CashMemo(
            id = "b_paid",
            memoNumber = "1037",
            date = "10/03/2026",
            customerName = "Sample Buyer",
            customerMobile = "9000000001",
            grandTotal = 500.0,
            subtotal = 500.0,
            paidAmount = 500.0,
            balanceDue = 0.0,
            createdAt = 50L
        )
    )

    @Test
    fun customerCardOmitsReceivePaymentButtonAndKeepsDeleteOverflow() {
        composeRule.setContent {
            CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
                CustomerCard(
                    customer = fixtureCustomer(),
                    currencySymbol = "₹",
                    onOpenProfile = {},
                    onDelete = {}
                )
            }
        }

        composeRule.onAllNodesWithContentDescription("Receive Payment").assertCountEquals(0)
        composeRule.onNodeWithText("Sample Buyer").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More Options").assertIsDisplayed()
    }

    @Test
    fun profileContentShowsCarriedForwardAndOnlyOneReceivePaymentAtLargeAndNarrowWidths() {
        var scrollIndex by mutableIntStateOf(0)

        composeRule.setContent {
            CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
                val listState = remember { LazyListState() }
                LaunchedEffect(scrollIndex) {
                    if (scrollIndex > 0) {
                        listState.scrollToItem(scrollIndex)
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    CustomerProfileHistoryContent(
                        customer = fixtureCustomer(),
                        bills = fixtureBills(),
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
                        onShareBillPdf = {},
                        listState = listState
                    )
                }
            }
        }

        // Top section (index 0): Header Edit + Close & Summary Recalculate From Bills
        composeRule.onNodeWithContentDescription("Edit Profile").assertIsDisplayed()
        composeRule.onNodeWithText("Recalculate From Bills").assertIsDisplayed()

        // Scroll to Billing History header + open bill (#1039)
        scrollIndex = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Billing History (3)").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Receive Payment").assertCountEquals(1)

        // Scroll straight to carried-forward bill (#1038 -> Carried To #1039)
        scrollIndex = 5
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Carried To #1039").assertIsDisplayed()
        composeRule.onNodeWithText("Carried forward into #1039").assertIsDisplayed()
    }

    @Test
    fun profileDialogConfirmPerBillPaymentAndUndoWorkEndToEnd() {
        val recorded = mutableListOf<Triple<String, Double, String>>()
        val undoneIds = mutableListOf<String>()
        var scrollIndex by mutableIntStateOf(4)

        composeRule.setContent {
            CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
                val listState = remember { LazyListState(firstVisibleItemIndex = 4) }
                LaunchedEffect(scrollIndex) {
                    listState.scrollToItem(scrollIndex)
                }
                CustomerProfileHistoryDialog(
                    customer = fixtureCustomer(),
                    bills = listOf(fixtureBills().first()),
                    payments = emptyList(),
                    currencySymbol = "₹",
                    onDismiss = {},
                    onEditCustomer = {},
                    onRecordBillPayment = { billId, amount, _, _, _, paymentId ->
                        recorded += Triple(billId, amount, paymentId)
                        Result.success(
                            CustomerPayment(
                                id = paymentId,
                                customerId = "cust_test",
                                amount = amount
                            )
                        )
                    },
                    onUndoBillPayment = { pid ->
                        undoneIds += pid
                        Result.success(Unit)
                    },
                    onDeletePayment = {},
                    onRecalculateCustomer = {},
                    onCreateNewBill = {},
                    onEditBill = {},
                    onPrintBill = {},
                    onShareBillJpeg = {},
                    onShareBillPdf = {},
                    listState = listState
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit Profile").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Receive Payment").performClick()
        composeRule.onNodeWithText("Mark Bill #1039 As Paid?").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.waitForIdle()

        assertEquals(1, recorded.size)
        assertEquals("b_open", recorded[0].first)
        assertEquals(580.0, recorded[0].second, 0.01)
        val generatedPaymentId = recorded[0].third
        assertTrue(generatedPaymentId.isNotBlank())

        composeRule.onNodeWithText("Bill #1039 marked as paid").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(generatedPaymentId), undoneIds)
    }

    @Test
    fun draftStoreIgnoresDeprecatedSettleDueAndPersistsPendingCustomerPhoto() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dir = File(context.cacheDir, "draft_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val store = DraftStore(dir)
            store.scheduleSaveSettleDue(SettleDueDraft(customerId = "c1", amountText = "500"))
            store.flushAllBlocking()
            assertNull(store.readSettleDue())

            store.savePendingCustomerPhotoNow(
                PendingCustomerPhotoDraft(
                    customerId = "c1",
                    captureFilePath = "/tmp/cap.jpg"
                )
            )
            val restoredPhoto = store.readPendingCustomerPhoto()
            assertNotNull(restoredPhoto)
            assertEquals("c1", restoredPhoto?.customerId)
            assertEquals("/tmp/cap.jpg", restoredPhoto?.captureFilePath)
        } finally {
            dir.deleteRecursively()
        }
    }
}
