package com.vishalnursery.cashmemo.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
@Config(sdk = [35], qualifiers = "w411dp-h891dp", application = Application::class)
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
    fun profileDialogShowsCarriedForwardOnlyOneReceivePaymentAndSupportsConfirmAndUndo() {
        val recorded = mutableListOf<Triple<String, Double, String>>()
        val undoneIds = mutableListOf<String>()

        composeRule.setContent {
            CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
                CustomerProfileHistoryDialog(
                    customer = fixtureCustomer(),
                    bills = fixtureBills(),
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
                    onShareBillPdf = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit Profile").assertIsDisplayed()
        composeRule.onNodeWithText("Recalculate From Bills").assertIsDisplayed()
        // Scroll lazy profile content to inspect carried-forward bill (#1038 -> Carried To #1039)
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Carried To #1039"))
        composeRule.onNodeWithText("Carried To #1039").assertIsDisplayed()

        // Scroll to open bill (#1039) Receive Payment button and verify exactly one exists
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Receive Payment"))
        composeRule.onAllNodesWithContentDescription("Receive Payment").assertCountEquals(1)

        // Tap per-bill Receive Payment -> confirmation dialog opens
        composeRule.onNodeWithContentDescription("Receive Payment").performClick()
        composeRule.onNodeWithText("Mark Bill #1039 As Paid?").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.waitForIdle()

        assertEquals(1, recorded.size)
        assertEquals("b_open", recorded[0].first)
        assertEquals(580.0, recorded[0].second, 0.01)
        val generatedPaymentId = recorded[0].third
        assertTrue(generatedPaymentId.isNotBlank())

        // Dialog snackbar with Undo appears and Undo triggers onUndoBillPayment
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
