package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.MemoType

enum class SyncEntityType(val collectionPath: String, val wireName: String) {
    BILL("bills", "BILL"),
    CUSTOMER("customers", "CUSTOMER"),
    PLANT_RATE("plantRates", "PLANT_RATE"),
    PAYMENT("payments", "PAYMENT"),
    NOTE("notes", "NOTE"),
    TODO("todos", "TODO"),
    SETTINGS("settings", "SETTINGS");

    companion object {
        fun fromWire(value: String?): SyncEntityType? =
            entries.firstOrNull { it.wireName == value || it.name == value }
    }
}

enum class SyncOp(val wireValue: String) {
    UPSERT("UPSERT"),
    DELETE("DELETE"),
    CLAIM("CLAIM");

    companion object {
        fun fromWire(value: String?): SyncOp =
            entries.firstOrNull { it.wireValue == value || it.name == value } ?: UPSERT
    }
}

enum class NumberSeries(val id: String) {
    CASH("cash"),
    ORDER("order");

    companion object {
        fun forMemo(memo: CashMemo): NumberSeries =
            if (memo.memoType == MemoType.ORDER) ORDER else CASH

        fun fromMemoTypeWire(memoType: String?): NumberSeries =
            if (MemoType.fromWire(memoType) == MemoType.ORDER) ORDER else CASH
    }
}

enum class NumberState(val wireValue: String) {
    CONFIRMED("CONFIRMED"),
    PROVISIONAL("PROVISIONAL"),
    CONFLICT("CONFLICT");

    companion object {
        fun fromWire(value: String?): NumberState =
            entries.firstOrNull { it.wireValue == value || it.name == value } ?: CONFIRMED
    }
}

sealed interface NumberMode {
    data object Auto : NumberMode
    data class Exact(val number: Long) : NumberMode
    data object Keep : NumberMode
}

sealed interface ClaimResult {
    data class Saved(val number: Long, val wasBumped: Boolean) : ClaimResult
    data class Taken(val requested: Long, val suggestion: Long, val claimedByDeviceId: String = "") : ClaimResult
    data object Offline : ClaimResult
    data class Failed(val reason: String) : ClaimResult
}

sealed interface SyncAuthState {
    data object SignedOut : SyncAuthState
    data class SignedIn(val email: String) : SyncAuthState
    data class Error(val message: String) : SyncAuthState
}

sealed interface SyncConnectionState {
    data object Online : SyncConnectionState
    data object Offline : SyncConnectionState
}

sealed interface SyncStatus {
    data object Off : SyncStatus
    data object Connecting : SyncStatus
    data class Synced(val lastSyncAt: Long) : SyncStatus
    data class Syncing(val pendingCount: Int) : SyncStatus
    data class NeedsAttention(val reason: String) : SyncStatus
}

enum class FirstTimeMode {
    UPLOAD_THIS_DEVICE,
    JOIN
}

data class CollectionCounts(
    val bills: Int = 0,
    val customers: Int = 0,
    val plantRates: Int = 0,
    val payments: Int = 0,
    val notes: Int = 0,
    val todos: Int = 0
)

data class FirstTimeDryRun(
    val localCounts: CollectionCounts,
    val remoteCounts: CollectionCounts
)

data class FirstTimeSummary(
    val mode: FirstTimeMode,
    val uploadedCount: Int = 0,
    val downloadedCount: Int = 0,
    val mergedCount: Int = 0,
    val conflictsCount: Int = 0,
    val safetySnapshotPath: String = "",
    val message: String = ""
)

data class ConflictBillInfo(
    val billId: String,
    val memoNumber: String,
    val series: NumberSeries,
    val customerName: String,
    val date: String,
    val grandTotal: Double,
    val numberState: NumberState,
    val claimedBy: String,
    val suggestedNumber: Long,
    val otherCustomerName: String = "",
    val otherDate: String = ""
)

enum class BillSyncBadge {
    SYNCED,
    PENDING,
    DUPLICATE
}

data class BillSyncMetaUi(
    val billId: String,
    val badge: BillSyncBadge,
    val claimOwner: String = "",
    val numberState: NumberState = NumberState.CONFIRMED
)

data class ConflictingBillOwner(
    val billId: String,
    val memoNumber: String,
    val series: NumberSeries,
    val customerName: String,
    val date: String,
    val claimedByDeviceId: String = ""
)

enum class RemoteChangeKind {
    UPDATED,
    DELETED,
    CONFLICT
}

data class RemoteChangeEvent(
    val billId: String,
    val series: NumberSeries,
    val kind: RemoteChangeKind,
    val timestamp: Long = System.currentTimeMillis()
)

data class RemoteCursor(
    val seconds: Long = 0L,
    val nanoseconds: Int = 0
) : Comparable<RemoteCursor> {
    override fun compareTo(other: RemoteCursor): Int {
        val secCmp = seconds.compareTo(other.seconds)
        return if (secCmp != 0) secCmp else nanoseconds.compareTo(other.nanoseconds)
    }

    val isZero: Boolean get() = seconds <= 0L && nanoseconds <= 0
}

data class RemoteCounters(
    val nextMemoNo: Long = 1001L,
    val nextOrderNo: Long = 101L
) {
    fun nextFor(series: NumberSeries): Long = when (series) {
        NumberSeries.CASH -> nextMemoNo
        NumberSeries.ORDER -> nextOrderNo
    }

    fun withNext(series: NumberSeries, value: Long): RemoteCounters = when (series) {
        NumberSeries.CASH -> copy(nextMemoNo = value)
        NumberSeries.ORDER -> copy(nextOrderNo = value)
    }
}

data class RemoteClaim(
    val billId: String,
    val series: NumberSeries,
    val number: Long,
    val deviceId: String,
    val claimedAtMillis: Long = 0L
) {
    val claimDocId: String get() = "${series.id}_${number}"
}

data class RemoteEnvelope<T>(
    val id: String,
    val data: T?,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deviceId: String = "",
    val serverCursor: RemoteCursor? = null,
    val hasPendingWrites: Boolean = false
)

/**
 * Public shop settings synced via settings/shop.
 * Strictly excludes device-local, secret, sync, or counter fields.
 */
data class ShopSettings(
    val shopNameHindi: String = "विशाल नर्सरी",
    val shopNameEnglish: String = "Vishal Nursery",
    val tagline: String = "",
    val phone: String = "",
    val email: String = "",
    val addressLine1: String = "",
    val addressLine2: String = "",
    val gstin: String = "",
    val currencySymbol: String = "₹",
    val memoPrefix: String = "VN-",
    val defaultTaxPercentage: Double = 0.0,
    val enableTax: Boolean = false,
    val taxType: String = "GST",
    val upiVpa: String = "",
    val upiDefaultNote: String = "",
    val signerName: String = "VISHAL NURSERY",
    val termsNote: String = "Thanks For Visiting Vishal Nurshri !! Visit Again... Thanks",
    val itemsPerPage: Int? = null,
    val askItemsPerPageOnExport: Boolean? = null
) {
    fun mergeInto(local: BusinessSettings): BusinessSettings = local.copy(
        shopNameHindi = shopNameHindi.ifBlank { local.shopNameHindi },
        shopNameEnglish = shopNameEnglish.ifBlank { local.shopNameEnglish },
        tagline = tagline,
        phone = phone,
        email = email,
        addressLine1 = addressLine1,
        addressLine2 = addressLine2,
        gstin = gstin.trim().takeUnless { it.equals("NaN", ignoreCase = true) || it.equals("N/A", ignoreCase = true) } ?: "",
        currencySymbol = currencySymbol.ifBlank { local.currencySymbol },
        memoPrefix = memoPrefix.ifBlank { local.memoPrefix },
        defaultTaxPercentage = defaultTaxPercentage,
        enableTax = enableTax,
        taxType = taxType.ifBlank { local.taxType },
        upiVpa = upiVpa,
        upiDefaultNote = upiDefaultNote,
        signerName = signerName.ifBlank { local.signerName },
        termsNote = termsNote.ifBlank { local.termsNote },
        itemsPerPage = itemsPerPage?.let { com.vishalnursery.cashmemo.domain.util.BillPagination.clamp(it) },
        askItemsPerPageOnExport = askItemsPerPageOnExport ?: local.askItemsPerPageOnExport
    )
}

fun BusinessSettings.toShopSettings(): ShopSettings = ShopSettings(
    shopNameHindi = shopNameHindi,
    shopNameEnglish = shopNameEnglish,
    tagline = tagline,
    phone = phone,
    email = email,
    addressLine1 = addressLine1,
    addressLine2 = addressLine2,
    gstin = gstin,
    currencySymbol = currencySymbol,
    memoPrefix = memoPrefix,
    defaultTaxPercentage = defaultTaxPercentage,
    enableTax = enableTax,
    taxType = taxType,
    upiVpa = upiVpa,
    upiDefaultNote = upiDefaultNote,
    signerName = signerName,
    termsNote = termsNote,
    itemsPerPage = itemsPerPage?.let { com.vishalnursery.cashmemo.domain.util.BillPagination.clamp(it) },
    askItemsPerPageOnExport = askItemsPerPageOnExport
)

interface CentralSyncHooks {
    fun isEnabledSync(): Boolean
    suspend fun onBillSaved(memo: CashMemo, isNewBill: Boolean, numberChanged: Boolean, timestamp: Long)
    suspend fun onBillDeleted(billId: String, timestamp: Long)
    suspend fun onCustomerSaved(customerId: String, timestamp: Long)
    suspend fun onCustomerDeleted(customerId: String, timestamp: Long)
    suspend fun onPaymentSaved(paymentId: String, timestamp: Long)
    suspend fun onPaymentDeleted(paymentId: String, timestamp: Long)
    suspend fun onPlantRateSaved(rateId: String, timestamp: Long)
    suspend fun onPlantRateDeleted(rateId: String, timestamp: Long)
    suspend fun onNoteSaved(noteId: String, timestamp: Long)
    suspend fun onNoteDeleted(noteId: String, timestamp: Long)
    suspend fun onTodoSaved(todoId: String, timestamp: Long)
    suspend fun onTodoDeleted(todoId: String, timestamp: Long)
    suspend fun onShopSettingsSaved(settings: BusinessSettings, timestamp: Long)
}
