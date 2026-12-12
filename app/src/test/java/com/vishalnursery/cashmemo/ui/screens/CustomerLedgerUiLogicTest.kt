package com.vishalnursery.cashmemo.ui.screens

import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomerLedgerUiLogicTest {

    @Test
    fun initialsForHandlesBlankSingleMultiWordAndHindiNames() {
        assertEquals("", CustomerAvatarUtils.initialsFor(""))
        assertEquals("", CustomerAvatarUtils.initialsFor("   "))
        assertEquals("", CustomerAvatarUtils.initialsFor("---"))

        assertEquals("S", CustomerAvatarUtils.initialsFor("sample"))
        assertEquals("B", CustomerAvatarUtils.initialsFor("Buyer"))

        assertEquals("SB", CustomerAvatarUtils.initialsFor("Sample Buyer"))
        assertEquals("SB", CustomerAvatarUtils.initialsFor("  sample   buyer  "))

        // Long names cap at two initials
        assertEquals("SB", CustomerAvatarUtils.initialsFor("Sample Buyer Enterprise Depot"))

        // Hindi Devanagari preserves first base consonant of each of first two words
        assertEquals("रक", CustomerAvatarUtils.initialsFor("रमेश कुमार"))
    }

    @Test
    fun colorsForReflectsDueVsSettledAndNeutralColorsStayDeterministic() {
        val dueColors = CustomerAvatarUtils.colorsFor("Sample Customer", hasDue = true)
        val settledColors = CustomerAvatarUtils.colorsFor("Sample Customer", hasDue = false)

        assertEquals(NurseryColors.DueRedContainer, dueColors.background)
        assertEquals(NurseryColors.DueRed, dueColors.content)

        assertEquals(NurseryColors.BotanicalGreenLight, settledColors.background)
        assertEquals(NurseryColors.BotanicalGreen, settledColors.content)
        assertNotEquals(dueColors, settledColors)

        val neutralFirst = CustomerAvatarUtils.neutralColorsFor("Sample Customer")
        val neutralSecond = CustomerAvatarUtils.neutralColorsFor("  sample customer ")
        assertEquals(neutralFirst, neutralSecond)
    }

    @Test
    fun filterBillsAndPaymentsForCustomerReturnsAllMatchesNewestFirst() {
        val customer = CustomerProfile(
            id = "cust_1",
            name = "Sample Customer",
            phoneNumber = "9000000001",
            address = "Nursery Road"
        )

        val oldestBill = CashMemo(
            id = "m1",
            memoNumber = "1001",
            customerName = "Sample Customer",
            customerMobile = "9000000001",
            createdAt = 100L
        )
        val middleBillByPhone = CashMemo(
            id = "m2",
            memoNumber = "1002",
            customerName = "Sample Customer Office",
            customerMobile = "9000000001",
            createdAt = 200L
        )
        val newestBillByName = CashMemo(
            id = "m3",
            memoNumber = "1003",
            customerName = "sample customer",
            customerMobile = "",
            createdAt = 300L
        )
        val unrelatedBill = CashMemo(
            id = "m4",
            memoNumber = "1004",
            customerName = "Other Buyer",
            customerMobile = "9000000099",
            createdAt = 400L
        )

        val filteredBills = filterBillsForCustomer(
            customer = customer,
            memos = listOf(oldestBill, unrelatedBill, newestBillByName, middleBillByPhone)
        )
        assertEquals(listOf("m3", "m2", "m1"), filteredBills.map { it.id })

        val oldestPay = CustomerPayment(
            id = "p1",
            customerId = "cust_1",
            amount = 500.0,
            createdAt = 150L
        )
        val newestPayByPhone = CustomerPayment(
            id = "p2",
            customerId = "",
            customerName = "Sample Customer",
            customerMobile = "9000000001",
            amount = 1000.0,
            createdAt = 250L
        )
        val unrelatedPay = CustomerPayment(
            id = "p3",
            customerId = "cust_9",
            customerName = "Other Buyer",
            customerMobile = "9000000099",
            amount = 750.0,
            createdAt = 350L
        )

        val filteredPayments = filterPaymentsForCustomer(
            customer = customer,
            payments = listOf(oldestPay, unrelatedPay, newestPayByPhone)
        )
        assertEquals(listOf("p2", "p1"), filteredPayments.map { it.id })
    }

    @Test
    fun filterTwoDecimalAmountInputAndFormatWorkCorrectly() {
        assertEquals("", filterTwoDecimalAmountInput(""))
        assertEquals("0.", filterTwoDecimalAmountInput("."))
        assertEquals("580", filterTwoDecimalAmountInput("580"))
        assertEquals("580.25", filterTwoDecimalAmountInput("580.2589"))
        assertEquals("580.2", filterTwoDecimalAmountInput("580.2."))
        assertEquals("580.23", filterTwoDecimalAmountInput("580.2.3"))
        assertEquals("125.50", filterTwoDecimalAmountInput("ab125.50xyz"))

        assertEquals("580", formatTwoDecimalAmount(580.0))
        assertEquals("580.5", formatTwoDecimalAmount(580.5))
        assertEquals("580.25", formatTwoDecimalAmount(580.25))
    }

    @Test
    fun customerDisplayNoteNeverShowsFullyPaidWhileDueOrDueNoteWhenSettled() {
        val dueWithBadNote = CustomerProfile(
            id = "c1",
            name = "Buyer",
            outstandingBalance = 580.0,
            lastPromiseNote = "Fully Paid"
        )
        assertEquals("Carry Forward", customerDisplayNote(dueWithBadNote))

        val dueWithCustomNote = dueWithBadNote.copy(lastPromiseNote = "360 today Full paid + 150 Previous")
        assertEquals("360 today Full paid + 150 Previous", customerDisplayNote(dueWithCustomNote))

        val settledWithCarryNote = CustomerProfile(
            id = "c2",
            name = "Buyer",
            outstandingBalance = 0.0,
            lastPromiseNote = "Carry Forward"
        )
        assertNull(customerDisplayNote(settledWithCarryNote))

        val settledWithStaleDueText = settledWithCarryNote.copy(lastPromiseNote = "500 due next week")
        assertNull(customerDisplayNote(settledWithStaleDueText))
    }
}
