package com.vishalnursery.cashmemo.domain.util

import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import java.util.Locale

data class RollForwardTarget(
    val carriedByMemoId: String,
    val carriedByMemoNumber: String
)

/**
 * Single source of truth for bill carry-forward detection across the domain and UI layers.
 *
 * A cash memo is considered rolled forward if it still has an active effective due
 * (> 0.009) and a strictly later cash memo of the same customer carries Previous Dues (> 0.009).
 * Order memos ([CashMemo.isOrder]) are never rolled forward and never act as carry-forward targets.
 */
object RollForward {

    private const val EPSILON = 0.009

    val memoComparator: Comparator<CashMemo> = compareBy<CashMemo> { it.createdAt }
        .thenBy { it.memoNumber.trim().toLongOrNull() ?: Long.MAX_VALUE }
        .thenBy { it.memoNumber }
        .thenBy { it.id }

    /**
     * Computes roll-forward targets for a single customer's memos.
     * Maps each rolled-forward memo's ID to the EARLIEST strictly later cash memo
     * that carried dues forward.
     */
    fun computeForCustomer(customerMemos: List<CashMemo>): Map<String, RollForwardTarget> {
        val sorted = customerMemos.filter { !it.isOrder }.sortedWith(memoComparator)
        if (sorted.size < 2) return emptyMap()

        val result = HashMap<String, RollForwardTarget>()
        var earliestLaterCarry: CashMemo? = null
        for (i in sorted.indices.reversed()) {
            val current = sorted[i]
            val target = earliestLaterCarry
            if (target != null && current.hasEffectivePendingDue) {
                result[current.id] = RollForwardTarget(
                    carriedByMemoId = target.id,
                    carriedByMemoNumber = target.memoNumber
                )
            }
            if (current.previousDues > EPSILON) {
                earliestLaterCarry = current
            }
        }
        return result
    }

    /**
     * Returns open (actively due and not rolled forward) cash memos for a customer
     * in oldest-first allocation order.
     */
    fun openBillsForCustomer(customerMemos: List<CashMemo>): List<CashMemo> {
        val sortedCash = customerMemos.filter { !it.isOrder }.sortedWith(memoComparator)
        if (sortedCash.isEmpty()) return emptyList()
        val targets = computeForCustomer(sortedCash)
        return sortedCash.filter { it.hasEffectivePendingDue && it.id !in targets }
    }

    fun isBillPendingDue(
        memo: CashMemo,
        rollForwardTargets: Map<String, RollForwardTarget>
    ): Boolean = !memo.isOrder && memo.hasEffectivePendingDue && memo.id !in rollForwardTargets

    fun effectiveDueOf(
        memo: CashMemo,
        rollForwardTargets: Map<String, RollForwardTarget>
    ): Double = if (memo.id in rollForwardTargets) 0.0 else memo.effectiveDue

    /**
     * Computes roll-forward targets across all memos in the app, grouping bills using the
     * exact [CustomerMatcher.matches] identity semantics used by the customer profile screen.
     */
    fun computeAcrossMemos(
        memos: List<CashMemo>,
        customers: List<CustomerProfile>
    ): Map<String, RollForwardTarget> {
        val cashMemos = memos.filter { !it.isOrder }
        if (cashMemos.size < 2) return emptyMap()

        val byPhone = HashMap<String, MutableList<Int>>()
        val byNameWhenCustHasNoPhone = HashMap<String, MutableList<Int>>()
        val byName = HashMap<String, MutableList<Int>>()

        customers.forEachIndexed { idx, cust ->
            val phone = cust.phoneNumber.trim()
            val nameLower = cust.name.trim().lowercase(Locale.ROOT)
            if (phone.isNotEmpty()) {
                byPhone.getOrPut(phone) { ArrayList() }.add(idx)
            } else if (nameLower.isNotEmpty()) {
                byNameWhenCustHasNoPhone.getOrPut(nameLower) { ArrayList() }.add(idx)
            }
            if (nameLower.isNotEmpty()) {
                byName.getOrPut(nameLower) { ArrayList() }.add(idx)
            }
        }

        val customerBuckets = HashMap<Int, ArrayList<CashMemo>>()
        val unassignedMemos = ArrayList<CashMemo>()

        for (memo in cashMemos) {
            val mPhone = memo.customerMobile.trim()
            val mNameLower = memo.customerName.trim().lowercase(Locale.ROOT)
            if (mPhone.isEmpty() && mNameLower.isEmpty()) continue

            var matchedAnyCustomer = false
            if (mPhone.isNotEmpty()) {
                byPhone[mPhone]?.forEach { custIdx ->
                    customerBuckets.getOrPut(custIdx) { ArrayList() }.add(memo)
                    matchedAnyCustomer = true
                }
                if (mNameLower.isNotEmpty()) {
                    byNameWhenCustHasNoPhone[mNameLower]?.forEach { custIdx ->
                        customerBuckets.getOrPut(custIdx) { ArrayList() }.add(memo)
                        matchedAnyCustomer = true
                    }
                }
            } else {
                byName[mNameLower]?.forEach { custIdx ->
                    customerBuckets.getOrPut(custIdx) { ArrayList() }.add(memo)
                    matchedAnyCustomer = true
                }
            }
            if (!matchedAnyCustomer) {
                unassignedMemos.add(memo)
            }
        }

        val result = HashMap<String, RollForwardTarget>()
        for (bucket in customerBuckets.values) {
            if (bucket.size >= 2) {
                result.putAll(computeForCustomer(bucket))
            }
        }

        if (unassignedMemos.size >= 2) {
            // Group customer-less memos using phone if present, else lowercase name
            val unassignedBuckets = HashMap<String, ArrayList<CashMemo>>()
            val phoneForName = HashMap<String, String>()
            for (memo in unassignedMemos) {
                val mPhone = memo.customerMobile.trim()
                val mNameLower = memo.customerName.trim().lowercase(Locale.ROOT)
                if (mPhone.isNotEmpty() && mNameLower.isNotEmpty() && !phoneForName.containsKey(mNameLower)) {
                    phoneForName[mNameLower] = mPhone
                }
            }
            for (memo in unassignedMemos) {
                val mPhone = memo.customerMobile.trim()
                val mNameLower = memo.customerName.trim().lowercase(Locale.ROOT)
                val key = when {
                    mPhone.isNotEmpty() -> "p:$mPhone"
                    mNameLower.isNotEmpty() -> {
                        val linkedPhone = phoneForName[mNameLower]
                        if (linkedPhone != null) "p:$linkedPhone" else "n:$mNameLower"
                    }
                    else -> continue
                }
                unassignedBuckets.getOrPut(key) { ArrayList() }.add(memo)
            }
            for (bucket in unassignedBuckets.values) {
                if (bucket.size >= 2) {
                    result.putAll(computeForCustomer(bucket))
                }
            }
        }

        return result
    }
}
