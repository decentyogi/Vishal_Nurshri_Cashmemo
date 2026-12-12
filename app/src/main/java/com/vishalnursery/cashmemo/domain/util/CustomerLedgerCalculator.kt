package com.vishalnursery.cashmemo.domain.util

import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.round2
import kotlin.math.max

data class CustomerLedgerSummary(
    val outstanding: Double,
    val totalPurchased: Double,
    val totalPaid: Double,
    val lastStatusNote: String,
    val lastTransactionAt: Long
)

object CustomerLedgerCalculator {

    private sealed interface TimelineEvent {
        val timestamp: Long
        val sortOrder: Int

        data class MemoEvent(val memo: CashMemo) : TimelineEvent {
            override val timestamp: Long get() = memo.createdAt
            override val sortOrder: Int get() = 0
        }

        data class PaymentEvent(val payment: CustomerPayment) : TimelineEvent {
            override val timestamp: Long get() = payment.createdAt
            override val sortOrder: Int get() = 1
        }
    }

    fun calculate(
        memos: List<CashMemo>,
        payments: List<CustomerPayment>
    ): CustomerLedgerSummary {
        val cashMemos = memos.filter { !it.isOrder }
        if (cashMemos.isEmpty() && payments.isEmpty()) {
            return CustomerLedgerSummary(
                outstanding = 0.0,
                totalPurchased = 0.0,
                totalPaid = 0.0,
                lastStatusNote = "Fully Paid",
                lastTransactionAt = 0L
            )
        }

        // Shared roll-forward truth ensures ledger calculation & UI use identical chronological bill rules
        val rollForwardTargets = RollForward.computeForCustomer(cashMemos)

        val events = buildList {
            cashMemos.forEach { add(TimelineEvent.MemoEvent(it)) }
            payments.forEach { add(TimelineEvent.PaymentEvent(it)) }
        }.sortedWith { a, b ->
            val cmpTs = a.timestamp.compareTo(b.timestamp)
            if (cmpTs != 0) return@sortedWith cmpTs
            val cmpOrder = a.sortOrder.compareTo(b.sortOrder)
            if (cmpOrder != 0) return@sortedWith cmpOrder
            if (a is TimelineEvent.MemoEvent && b is TimelineEvent.MemoEvent) {
                RollForward.memoComparator.compare(a.memo, b.memo)
            } else {
                0
            }
        }

        var balance = 0.0
        var totalPurchased = 0.0
        var lastNote = "Fully Paid"
        var lastTxAt = 0L

        for (event in events) {
            when (event) {
                is TimelineEvent.MemoEvent -> {
                    val m = event.memo
                    totalPurchased += m.grandTotal
                    val carriedOut = m.id in rollForwardTargets
                    balance = if (m.previousDues > 0.009) {
                        round2(max(0.0, m.balanceDue))
                    } else {
                        round2(max(0.0, balance + m.grandTotal - m.paidAmount))
                    }
                    lastTxAt = maxOf(lastTxAt, m.createdAt, m.updatedAt)
                    if (!carriedOut) {
                        lastNote = if (balance > 0.009) {
                            m.paymentStatusNote.trim()
                                .takeIf { it.isNotEmpty() && !it.equals("Fully Paid", ignoreCase = true) }
                                ?: "Carry Forward"
                        } else {
                            "Fully Paid"
                        }
                    }
                }
                is TimelineEvent.PaymentEvent -> {
                    val p = event.payment
                    balance = round2(max(0.0, balance - p.amount))
                    lastTxAt = maxOf(lastTxAt, p.createdAt)
                    lastNote = if (balance <= 0.009) {
                        "Fully Paid"
                    } else {
                        p.note.trim()
                            .takeIf { it.isNotEmpty() && !it.equals("Fully Paid", ignoreCase = true) }
                            ?: "Carry Forward"
                    }
                }
            }
        }

        val cleanBilled = round2(max(0.0, totalPurchased))
        val cleanBalance = round2(max(0.0, balance))
        val reconciledPaid = round2(max(0.0, cleanBilled - cleanBalance))
        val finalStatusNote = when {
            cleanBalance <= 0.009 -> "Fully Paid"
            lastNote.isBlank() || lastNote.equals("Fully Paid", ignoreCase = true) -> "Carry Forward"
            else -> lastNote
        }
        return CustomerLedgerSummary(
            outstanding = cleanBalance,
            totalPurchased = cleanBilled,
            totalPaid = reconciledPaid,
            lastStatusNote = finalStatusNote,
            lastTransactionAt = lastTxAt
        )
    }
}
