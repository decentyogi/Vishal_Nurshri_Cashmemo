package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.PlantRate
import com.vishalnursery.cashmemo.domain.util.CustomerMatcher
import com.vishalnursery.cashmemo.domain.util.PlantNameMatcher

/**
 * Copies the matching rules from legacy SyncManager for JOIN conflict-free deduplication
 * without modifying legacy SyncManager.kt.
 */
object LegacyRecordMatcher {

    fun findMatchingBill(remote: BillDto, localList: List<CashMemo>): CashMemo? {
        return localList.firstOrNull { it.id == remote.id }
            ?: localList.firstOrNull {
                it.memoNumber.trim() == remote.memoNumber.trim() &&
                    it.date.trim() == remote.date.trim() &&
                    it.customerName.trim().equals(remote.customerName.trim(), ignoreCase = true) &&
                    it.memoType.wireValue == (remote.memoType ?: "CASH").ifBlank { "CASH" }
            }
    }

    fun findMatchingCustomer(remote: CustomerDto, localList: List<CustomerProfile>): CustomerProfile? {
        localList.firstOrNull { it.id == remote.id }?.let { return it }
        return CustomerMatcher.findMatch(localList, remote.name, remote.phoneNumber)
    }

    fun findMatchingPlantRate(remote: PlantRateDto, localList: List<PlantRate>): PlantRate? {
        localList.firstOrNull { it.id == remote.id }?.let { return it }
        return localList.firstOrNull { PlantNameMatcher.matches(it.name, remote.name) }
    }
}
