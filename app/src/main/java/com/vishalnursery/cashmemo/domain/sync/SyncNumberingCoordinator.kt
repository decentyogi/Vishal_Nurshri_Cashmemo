package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.data.remote.dto.BillDto

/**
 * Pure Kotlin transactional numbering & LWW push logic backed by RemoteStore.
 * Strictly executes all transaction reads before all transaction writes.
 */
class SyncNumberingCoordinator(
    private val remoteStore: RemoteStore
) {

    suspend fun claimNumberAndSave(
        bill: BillDto,
        series: NumberSeries,
        mode: NumberMode,
        deviceId: String,
        localUpdatedAt: Long,
        initialLocalCounters: RemoteCounters,
        expectedUiNumber: Long? = null
    ): ClaimResult {
        return remoteStore.runTransaction { tx ->
            // --- 1. ALL READS FIRST ---
            val existingBill = tx.getBill(bill.id)
            val existingCounters = tx.getCounters()

            // Determine baseline counters before creating/advancing
            val baseCounters = existingCounters ?: initialLocalCounters
            val initialCountersMissing = existingCounters == null

            when (mode) {
                is NumberMode.Keep -> {
                    val existingNum = bill.memoNumber.filter { it.isDigit() }.toLongOrNull()
                        ?: existingBill?.data?.memoNumber?.filter { it.isDigit() }?.toLongOrNull()
                        ?: 0L
                    if (existingBill != null && LwwResolver.shouldRemoteWin(
                            localUpdatedAt = localUpdatedAt,
                            localDeviceId = deviceId,
                            remoteUpdatedAt = existingBill.updatedAt,
                            remoteDeviceId = existingBill.deviceId
                        )
                    ) {
                        val winnerNum = existingBill.data?.memoNumber?.filter { it.isDigit() }?.toLongOrNull() ?: existingNum
                        return@runTransaction ClaimResult.Saved(number = winnerNum, wasBumped = false)
                    }

                    // All writes after reads
                    if (initialCountersMissing) {
                        val bumpedNext = maxOf(baseCounters.nextFor(series), if (existingNum > 0L) existingNum + 1L else baseCounters.nextFor(series))
                        tx.setCounters(baseCounters.withNext(series, bumpedNext))
                    }
                    tx.setBill(
                        bill.id,
                        RemoteEnvelope(
                            id = bill.id,
                            data = bill.copy(updatedAt = localUpdatedAt),
                            updatedAt = localUpdatedAt,
                            deleted = false,
                            deletedAt = 0L,
                            deviceId = deviceId
                        )
                    )
                    ClaimResult.Saved(number = existingNum, wasBumped = false)
                }

                is NumberMode.Auto -> {
                    // Idempotency: if this billId already exists on server with a number, never burn a second number
                    val alreadyAssigned = existingBill?.data?.memoNumber?.filter { it.isDigit() }?.toLongOrNull()
                    if (existingBill != null && !existingBill.deleted && alreadyAssigned != null && alreadyAssigned > 0L) {
                        val wasBumped = expectedUiNumber != null && alreadyAssigned != expectedUiNumber
                        return@runTransaction ClaimResult.Saved(number = alreadyAssigned, wasBumped = wasBumped)
                    }

                    val assigned = baseCounters.nextFor(series).coerceAtLeast(1L)
                    val existingClaim = tx.getClaim(series, assigned)
                    if (existingClaim != null && existingClaim.billId != bill.id) {
                        // Invariant violation guard: advance counter above claimed slot and fail so retry picks next cleanly
                        tx.setCounters(baseCounters.withNext(series, assigned + 1L))
                        return@runTransaction ClaimResult.Failed("Counter collision at $assigned; retry needed")
                    }

                    // --- 2. ALL WRITES AFTER READS ---
                    if (existingClaim == null) {
                        tx.setClaim(
                            RemoteClaim(
                                billId = bill.id,
                                series = series,
                                number = assigned,
                                deviceId = deviceId
                            )
                        )
                    }
                    val updatedBill = bill.copy(
                        memoNumber = assigned.toString(),
                        updatedAt = localUpdatedAt
                    )
                    tx.setBill(
                        bill.id,
                        RemoteEnvelope(
                            id = bill.id,
                            data = updatedBill,
                            updatedAt = localUpdatedAt,
                            deleted = false,
                            deletedAt = 0L,
                            deviceId = deviceId
                        )
                    )
                    tx.setCounters(baseCounters.withNext(series, assigned + 1L))

                    val wasBumped = expectedUiNumber != null && assigned != expectedUiNumber
                    ClaimResult.Saved(number = assigned, wasBumped = wasBumped)
                }

                is NumberMode.Exact -> {
                    val requested = mode.number
                    require(requested > 0L) { "Memo number must be positive" }

                    // Idempotency if already claimed this exact number for the same billId
                    val existingClaim = tx.getClaim(series, requested)
                    if (existingClaim != null && existingClaim.billId != bill.id) {
                        return@runTransaction ClaimResult.Taken(
                            requested = requested,
                            suggestion = maxOf(baseCounters.nextFor(series), requested + 1L),
                            claimedByDeviceId = existingClaim.deviceId
                        )
                    }

                    // Also check LWW if updating existing remote bill with different data
                    if (existingBill != null && existingBill.data?.memoNumber == requested.toString() &&
                        LwwResolver.shouldRemoteWin(
                            localUpdatedAt = localUpdatedAt,
                            localDeviceId = deviceId,
                            remoteUpdatedAt = existingBill.updatedAt,
                            remoteDeviceId = existingBill.deviceId
                        )
                    ) {
                        return@runTransaction ClaimResult.Saved(number = requested, wasBumped = false)
                    }

                    // --- 2. ALL WRITES AFTER READS ---
                    if (existingClaim == null) {
                        tx.setClaim(
                            RemoteClaim(
                                billId = bill.id,
                                series = series,
                                number = requested,
                                deviceId = deviceId
                            )
                        )
                    }
                    val updatedBill = bill.copy(
                        memoNumber = requested.toString(),
                        updatedAt = localUpdatedAt
                    )
                    tx.setBill(
                        bill.id,
                        RemoteEnvelope(
                            id = bill.id,
                            data = updatedBill,
                            updatedAt = localUpdatedAt,
                            deleted = false,
                            deletedAt = 0L,
                            deviceId = deviceId
                        )
                    )
                    tx.setCounters(
                        baseCounters.withNext(
                            series,
                            maxOf(baseCounters.nextFor(series), requested + 1L)
                        )
                    )
                    ClaimResult.Saved(number = requested, wasBumped = false)
                }
            }
        }
    }

    suspend fun pushUpsertWithLww(
        entityType: SyncEntityType,
        docId: String,
        localUpdatedAt: Long,
        deviceId: String,
        writeToTx: (RemoteTransaction) -> Unit
    ): PushOutcome {
        return remoteStore.runTransaction { tx ->
            val existing = tx.getEntityMeta(entityType, docId)
            if (existing != null && LwwResolver.shouldRemoteWin(
                    localUpdatedAt = localUpdatedAt,
                    localDeviceId = deviceId,
                    remoteUpdatedAt = existing.updatedAt,
                    remoteDeviceId = existing.deviceId
                )
            ) {
                PushOutcome.DROPPED_REMOTE_WINS
            } else {
                writeToTx(tx)
                PushOutcome.APPLIED
            }
        }
    }

    suspend fun pushDeleteTombstoneWithLww(
        entityType: SyncEntityType,
        docId: String,
        deletedAt: Long,
        deviceId: String,
        writeTombstone: (RemoteTransaction) -> Unit
    ): PushOutcome {
        return remoteStore.runTransaction { tx ->
            val existing = tx.getEntityMeta(entityType, docId)
            if (existing != null && LwwResolver.shouldRemoteWin(
                    localUpdatedAt = deletedAt,
                    localDeviceId = deviceId,
                    remoteUpdatedAt = existing.updatedAt,
                    remoteDeviceId = existing.deviceId
                )
            ) {
                PushOutcome.DROPPED_REMOTE_WINS
            } else {
                writeTombstone(tx)
                PushOutcome.APPLIED
            }
        }
    }
}
