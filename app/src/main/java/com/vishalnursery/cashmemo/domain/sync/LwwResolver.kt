package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto

enum class PushOutcome {
    APPLIED,
    DROPPED_REMOTE_WINS
}

object LwwResolver {

    /**
     * Last-write-wins comparison with deterministic deviceId tie-breaker.
     * Returns true if the remote change beats the local state.
     */
    fun shouldRemoteWin(
        localUpdatedAt: Long,
        localDeviceId: String,
        remoteUpdatedAt: Long,
        remoteDeviceId: String
    ): Boolean {
        if (remoteUpdatedAt != localUpdatedAt) {
            return remoteUpdatedAt > localUpdatedAt
        }
        if (remoteDeviceId.isEmpty() && localDeviceId.isEmpty()) return false
        return remoteDeviceId > localDeviceId
    }

    /**
     * Remote should win if equal only when neither side has pending edits cleanly synced,
     * OR during initial sync when server matches or beats local timestamp.
     */
    fun shouldApplyPull(
        localUpdatedAt: Long,
        localDeviceId: String,
        localHasPending: Boolean,
        remoteUpdatedAt: Long,
        remoteDeviceId: String
    ): Boolean {
        if (remoteUpdatedAt != localUpdatedAt) {
            return remoteUpdatedAt > localUpdatedAt
        }
        if (!localHasPending && remoteDeviceId == localDeviceId) {
            return true
        }
        return remoteDeviceId > localDeviceId
    }

    /**
     * Customer ledger fields (outstandingBalance, totalPurchased, totalPaid,
     * lastPromiseNote, lastTransactionAt) are strictly DERIVED locally from bills & payments.
     * Strip them before uploading so remote never acts as truth.
     */
    fun sanitizeCustomerForRemote(dto: CustomerDto): CustomerDto = dto.copy(
        outstandingBalance = 0.0,
        totalPurchased = 0.0,
        totalPaid = 0.0,
        lastPromiseNote = "",
        lastTransactionAt = 0L
    )

    /**
     * Apply remote customer identity fields without ever trusting remote derived balances.
     * Preserves local derived values until CustomerLedgerCalculator recalculates affected customers.
     */
    fun mergeRemoteCustomerPreservingDerived(
        remote: CustomerDto,
        existingLocal: CustomerDto?
    ): CustomerDto {
        return CustomerDto(
            id = remote.id,
            name = remote.name,
            phoneNumber = remote.phoneNumber,
            address = remote.address,
            outstandingBalance = existingLocal?.outstandingBalance ?: 0.0,
            totalPurchased = existingLocal?.totalPurchased ?: 0.0,
            totalPaid = existingLocal?.totalPaid ?: 0.0,
            lastPromiseNote = existingLocal?.lastPromiseNote ?: "Fully Paid",
            lastTransactionAt = existingLocal?.lastTransactionAt ?: 0L,
            createdAt = if (remote.createdAt > 0L) remote.createdAt else (existingLocal?.createdAt ?: 0L),
            photoBase64 = remote.photoBase64
        )
    }

    fun resolveMergedCounter(localCounter: Long, serverCounter: Long): Long =
        maxOf(localCounter, serverCounter)
}
