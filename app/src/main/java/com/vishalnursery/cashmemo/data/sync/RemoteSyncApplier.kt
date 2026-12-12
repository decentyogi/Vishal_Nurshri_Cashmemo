package com.vishalnursery.cashmemo.data.sync

import androidx.room.withTransaction
import com.vishalnursery.cashmemo.data.local.CashmemoDatabase
import com.vishalnursery.cashmemo.data.local.SettingsDataStore
import com.vishalnursery.cashmemo.data.local.entity.CustomerPhotoEntity
import com.vishalnursery.cashmemo.data.local.entity.SyncMetaEntity
import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.data.remote.dto.TodoDto
import com.vishalnursery.cashmemo.data.repository.toAllocationEntities
import com.vishalnursery.cashmemo.data.repository.toDomain
import com.vishalnursery.cashmemo.data.repository.toDto
import com.vishalnursery.cashmemo.data.repository.toEntity
import com.vishalnursery.cashmemo.data.repository.toItemEntities
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.sync.LwwResolver
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.NumberState
import com.vishalnursery.cashmemo.domain.sync.RemoteChangeEvent
import com.vishalnursery.cashmemo.domain.sync.RemoteChangeKind
import com.vishalnursery.cashmemo.domain.sync.RemoteCounters
import com.vishalnursery.cashmemo.domain.sync.RemoteCursor
import com.vishalnursery.cashmemo.domain.sync.RemoteEnvelope
import com.vishalnursery.cashmemo.domain.sync.ShopSettings
import com.vishalnursery.cashmemo.domain.sync.SyncEntityType
import com.vishalnursery.cashmemo.domain.util.CustomerLedgerCalculator
import com.vishalnursery.cashmemo.domain.util.CustomerMatcher
import com.vishalnursery.cashmemo.domain.util.CustomerPhotoCodec
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RemoteBatchApplyResult(
    val appliedCount: Int = 0,
    val billEvents: List<RemoteChangeEvent> = emptyList()
)

/**
 * Applies pulled remote documents directly via Room DAOs inside a single transaction.
 * Never calls CashmemoRepository / NotesRepository sync hooks and never trusts
 * remote customer ledger totals (recalculates affected customers locally via CustomerLedgerCalculator).
 */
class RemoteSyncApplier(
    private val database: CashmemoDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val preferences: SyncPreferencesStore
) {
    private val memoDao = database.memoDao()
    private val customerDao = database.customerDao()
    private val customerPhotoDao = database.customerPhotoDao()
    private val rateDao = database.plantRateDao()
    private val paymentDao = database.paymentDao()
    private val noteDao = database.noteDao()
    private val todoDao = database.todoDao()
    private val syncDao = database.syncDao()

    private val applyMutex = Mutex()

    suspend fun applyBatch(
        bills: List<RemoteEnvelope<BillDto>> = emptyList(),
        customers: List<RemoteEnvelope<CustomerDto>> = emptyList(),
        plantRates: List<RemoteEnvelope<PlantRateDto>> = emptyList(),
        payments: List<RemoteEnvelope<PaymentDto>> = emptyList(),
        notes: List<RemoteEnvelope<NoteDto>> = emptyList(),
        todos: List<RemoteEnvelope<TodoDto>> = emptyList(),
        shopSettings: RemoteEnvelope<ShopSettings>? = null,
        counters: RemoteCounters? = null
    ): RemoteBatchApplyResult = applyMutex.withLock {
        val localDeviceId = preferences.getOrCreateDeviceId()
        val affectedCustomerIds = linkedSetOf<String>()
        val affectedCustomerKeys = mutableListOf<Pair<String, String>>()
        val billEvents = mutableListOf<RemoteChangeEvent>()
        var appliedCount = 0

        val highestConfirmedBillCursor = highestCursor(bills)
        val highestConfirmedCustomerCursor = highestCursor(customers)
        val highestConfirmedRateCursor = highestCursor(plantRates)
        val highestConfirmedPaymentCursor = highestCursor(payments)
        val highestConfirmedNoteCursor = highestCursor(notes)
        val highestConfirmedTodoCursor = highestCursor(todos)

        var maxCashNumberSeen = 0L
        var maxOrderNumberSeen = 0L

        database.withTransaction {
            // 1. Bills & Orders
            for (env in bills) {
                val existing = memoDao.getMemoById(env.id)
                val meta = syncDao.getMeta(SyncEntityType.BILL.wireName, env.id)
                val localUpdatedAt = maxOf(meta?.localUpdatedAt ?: 0L, existing?.memo?.updatedAt ?: 0L)
                val shouldApply = LwwResolver.shouldApplyPull(
                    localUpdatedAt = localUpdatedAt,
                    localDeviceId = localDeviceId,
                    localHasPending = meta?.pending == true,
                    remoteUpdatedAt = env.updatedAt,
                    remoteDeviceId = env.deviceId
                )
                if (!shouldApply) continue

                if (existing != null) {
                    affectedCustomerKeys += existing.memo.customerName to existing.memo.customerMobile
                }

                syncDao.deleteOutboxForEntity(SyncEntityType.BILL.wireName, env.id)
                if (env.deleted) {
                    if (existing != null) {
                        memoDao.deleteMemoById(env.id)
                        billEvents += RemoteChangeEvent(
                            billId = env.id,
                            series = NumberSeries.fromMemoTypeWire(existing.memo.memoType),
                            kind = RemoteChangeKind.DELETED
                        )
                    }
                    val effectiveUpdatedAt = maxOf(env.updatedAt, env.deletedAt)
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.BILL.wireName,
                            entityId = env.id,
                            localUpdatedAt = effectiveUpdatedAt,
                            serverUpdatedAt = effectiveUpdatedAt,
                            deleted = true,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                } else if (env.data != null) {
                    val domain = env.data.toDomain(synced = true).let { parsed ->
                        parsed.copy(updatedAt = maxOf(parsed.updatedAt, env.updatedAt))
                    }
                    affectedCustomerKeys += domain.customerName to domain.customerMobile
                    memoDao.upsertMemoWithItems(domain.toEntity(), domain.toItemEntities())
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.BILL.wireName,
                            entityId = env.id,
                            localUpdatedAt = maxOf(env.updatedAt, domain.updatedAt),
                            serverUpdatedAt = env.updatedAt,
                            deleted = false,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue,
                            claimOwner = ""
                        )
                    )
                    val parsedNum = domain.memoNumber.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    if (parsedNum > 0L) {
                        if (NumberSeries.forMemo(domain) == NumberSeries.ORDER) {
                            maxOrderNumberSeen = maxOf(maxOrderNumberSeen, parsedNum)
                        } else {
                            maxCashNumberSeen = maxOf(maxCashNumberSeen, parsedNum)
                        }
                    }
                    billEvents += RemoteChangeEvent(
                        billId = env.id,
                        series = NumberSeries.forMemo(domain),
                        kind = RemoteChangeKind.UPDATED
                    )
                    appliedCount++
                }
            }

            // 2. Customers (never trust remote derived ledger totals)
            for (env in customers) {
                val existingEntity = customerDao.getCustomerById(env.id)
                val existingPhoto = customerPhotoDao.getPhoto(env.id)
                val meta = syncDao.getMeta(SyncEntityType.CUSTOMER.wireName, env.id)
                val entityTs = maxOf(
                    existingEntity?.lastTransactionAt ?: 0L,
                    existingEntity?.createdAt ?: 0L,
                    existingPhoto?.updatedAt ?: 0L
                )
                val localUpdatedAt = maxOf(meta?.localUpdatedAt ?: 0L, entityTs)
                val shouldApply = LwwResolver.shouldApplyPull(
                    localUpdatedAt = localUpdatedAt,
                    localDeviceId = localDeviceId,
                    localHasPending = meta?.pending == true,
                    remoteUpdatedAt = env.updatedAt,
                    remoteDeviceId = env.deviceId
                )
                if (!shouldApply) continue

                syncDao.deleteOutboxForEntity(SyncEntityType.CUSTOMER.wireName, env.id)
                if (env.deleted) {
                    if (existingEntity != null) {
                        customerDao.deleteCustomerById(env.id)
                    }
                    customerPhotoDao.deletePhoto(env.id)
                    val effectiveUpdatedAt = maxOf(env.updatedAt, env.deletedAt)
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.CUSTOMER.wireName,
                            entityId = env.id,
                            localUpdatedAt = effectiveUpdatedAt,
                            serverUpdatedAt = effectiveUpdatedAt,
                            deleted = true,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                } else if (env.data != null) {
                    val merged = LwwResolver.mergeRemoteCustomerPreservingDerived(
                        remote = env.data,
                        existingLocal = existingEntity?.toDomain()?.toDto()
                    )
                    customerDao.upsertCustomer(merged.toDomain().toEntity())
                    val rawPhotoB64 = env.data.photoBase64
                    if (rawPhotoB64.isNullOrBlank()) {
                        customerPhotoDao.deletePhoto(env.id)
                    } else {
                        val decodedPhoto = CustomerPhotoCodec.decodeValidSyncedPhotoBytes(rawPhotoB64)
                        if (decodedPhoto != null) {
                            customerPhotoDao.upsertPhoto(
                                CustomerPhotoEntity(
                                    customerId = env.id,
                                    imageBytes = decodedPhoto,
                                    updatedAt = env.updatedAt
                                )
                            )
                        }
                    }
                    affectedCustomerIds += env.id
                    affectedCustomerKeys += merged.name to merged.phoneNumber
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.CUSTOMER.wireName,
                            entityId = env.id,
                            localUpdatedAt = env.updatedAt,
                            serverUpdatedAt = env.updatedAt,
                            deleted = false,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                }
            }

            // 3. Plant Rates
            for (env in plantRates) {
                val existing = rateDao.getAllRatesOnce().firstOrNull { it.id == env.id }
                val meta = syncDao.getMeta(SyncEntityType.PLANT_RATE.wireName, env.id)
                val localUpdatedAt = maxOf(meta?.localUpdatedAt ?: 0L, existing?.updatedAt ?: 0L)
                val shouldApply = LwwResolver.shouldApplyPull(
                    localUpdatedAt = localUpdatedAt,
                    localDeviceId = localDeviceId,
                    localHasPending = meta?.pending == true,
                    remoteUpdatedAt = env.updatedAt,
                    remoteDeviceId = env.deviceId
                )
                if (!shouldApply) continue

                syncDao.deleteOutboxForEntity(SyncEntityType.PLANT_RATE.wireName, env.id)
                if (env.deleted) {
                    if (existing != null) {
                        rateDao.deleteRateById(env.id)
                    }
                    val effectiveUpdatedAt = maxOf(env.updatedAt, env.deletedAt)
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.PLANT_RATE.wireName,
                            entityId = env.id,
                            localUpdatedAt = effectiveUpdatedAt,
                            serverUpdatedAt = effectiveUpdatedAt,
                            deleted = true,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                } else if (env.data != null) {
                    val rate = env.data.toDomain().let { parsed ->
                        parsed.copy(updatedAt = maxOf(parsed.updatedAt, env.updatedAt))
                    }
                    rateDao.upsertRate(rate.toEntity())
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.PLANT_RATE.wireName,
                            entityId = env.id,
                            localUpdatedAt = rate.updatedAt,
                            serverUpdatedAt = env.updatedAt,
                            deleted = false,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                }
            }

            // 4. Payments (allocations applied directly from remote; never re-run PaymentAllocator)
            for (env in payments) {
                val existing = paymentDao.getPaymentById(env.id)
                val meta = syncDao.getMeta(SyncEntityType.PAYMENT.wireName, env.id)
                val localUpdatedAt = maxOf(meta?.localUpdatedAt ?: 0L, existing?.payment?.createdAt ?: 0L)
                val shouldApply = LwwResolver.shouldApplyPull(
                    localUpdatedAt = localUpdatedAt,
                    localDeviceId = localDeviceId,
                    localHasPending = meta?.pending == true,
                    remoteUpdatedAt = env.updatedAt,
                    remoteDeviceId = env.deviceId
                )
                if (!shouldApply) continue

                if (existing != null) {
                    if (existing.payment.customerId.isNotBlank()) {
                        affectedCustomerIds += existing.payment.customerId
                    }
                    affectedCustomerKeys += existing.payment.customerName to existing.payment.customerMobile
                }

                syncDao.deleteOutboxForEntity(SyncEntityType.PAYMENT.wireName, env.id)
                if (env.deleted) {
                    if (existing != null) {
                        paymentDao.deletePaymentById(env.id)
                    }
                    val effectiveUpdatedAt = maxOf(env.updatedAt, env.deletedAt)
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.PAYMENT.wireName,
                            entityId = env.id,
                            localUpdatedAt = effectiveUpdatedAt,
                            serverUpdatedAt = effectiveUpdatedAt,
                            deleted = true,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                } else if (env.data != null) {
                    val payment = env.data.toDomain()
                    paymentDao.upsertPaymentWithAllocations(payment.toEntity(), payment.toAllocationEntities())
                    if (payment.customerId.isNotBlank()) {
                        affectedCustomerIds += payment.customerId
                    }
                    affectedCustomerKeys += payment.customerName to payment.customerMobile
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.PAYMENT.wireName,
                            entityId = env.id,
                            localUpdatedAt = maxOf(env.updatedAt, payment.createdAt),
                            serverUpdatedAt = env.updatedAt,
                            deleted = false,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                }
            }

            // 5. Notes
            for (env in notes) {
                val existing = noteDao.getAllNotesOnce().firstOrNull { it.id == env.id }
                val meta = syncDao.getMeta(SyncEntityType.NOTE.wireName, env.id)
                val localUpdatedAt = maxOf(meta?.localUpdatedAt ?: 0L, existing?.updatedAt ?: 0L)
                val shouldApply = LwwResolver.shouldApplyPull(
                    localUpdatedAt = localUpdatedAt,
                    localDeviceId = localDeviceId,
                    localHasPending = meta?.pending == true,
                    remoteUpdatedAt = env.updatedAt,
                    remoteDeviceId = env.deviceId
                )
                if (!shouldApply) continue

                syncDao.deleteOutboxForEntity(SyncEntityType.NOTE.wireName, env.id)
                if (env.deleted) {
                    if (existing != null) noteDao.deleteNoteById(env.id)
                    val effectiveUpdatedAt = maxOf(env.updatedAt, env.deletedAt)
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.NOTE.wireName,
                            entityId = env.id,
                            localUpdatedAt = effectiveUpdatedAt,
                            serverUpdatedAt = effectiveUpdatedAt,
                            deleted = true,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                } else if (env.data != null) {
                    val note = env.data.toDomain().let { parsed ->
                        parsed.copy(updatedAt = maxOf(parsed.updatedAt, env.updatedAt))
                    }
                    noteDao.upsertNote(note.toEntity())
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.NOTE.wireName,
                            entityId = env.id,
                            localUpdatedAt = note.updatedAt,
                            serverUpdatedAt = env.updatedAt,
                            deleted = false,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                }
            }

            // 6. To-dos
            for (env in todos) {
                val existing = todoDao.getAllTodosOnce().firstOrNull { it.id == env.id }
                val meta = syncDao.getMeta(SyncEntityType.TODO.wireName, env.id)
                val localUpdatedAt = maxOf(meta?.localUpdatedAt ?: 0L, existing?.updatedAt ?: 0L)
                val shouldApply = LwwResolver.shouldApplyPull(
                    localUpdatedAt = localUpdatedAt,
                    localDeviceId = localDeviceId,
                    localHasPending = meta?.pending == true,
                    remoteUpdatedAt = env.updatedAt,
                    remoteDeviceId = env.deviceId
                )
                if (!shouldApply) continue

                syncDao.deleteOutboxForEntity(SyncEntityType.TODO.wireName, env.id)
                if (env.deleted) {
                    if (existing != null) todoDao.deleteTodoById(env.id)
                    val effectiveUpdatedAt = maxOf(env.updatedAt, env.deletedAt)
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.TODO.wireName,
                            entityId = env.id,
                            localUpdatedAt = effectiveUpdatedAt,
                            serverUpdatedAt = effectiveUpdatedAt,
                            deleted = true,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                } else if (env.data != null) {
                    val todo = env.data.toDomain().let { parsed ->
                        parsed.copy(updatedAt = maxOf(parsed.updatedAt, env.updatedAt))
                    }
                    todoDao.upsertTodo(todo.toEntity())
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.TODO.wireName,
                            entityId = env.id,
                            localUpdatedAt = todo.updatedAt,
                            serverUpdatedAt = env.updatedAt,
                            deleted = false,
                            pending = false,
                            numberState = NumberState.CONFIRMED.wireValue
                        )
                    )
                    appliedCount++
                }
            }

            // 7. Recompute derived ledger fields for affected customers
            if (affectedCustomerIds.isNotEmpty() || affectedCustomerKeys.isNotEmpty()) {
                recalculateCustomersLocked(affectedCustomerIds, affectedCustomerKeys)
            }
        }

        // Advance cursors monotonically ONLY from server-confirmed docs
        highestConfirmedBillCursor?.let { preferences.advanceCursor(SyncEntityType.BILL, it) }
        highestConfirmedCustomerCursor?.let { preferences.advanceCursor(SyncEntityType.CUSTOMER, it) }
        highestConfirmedRateCursor?.let { preferences.advanceCursor(SyncEntityType.PLANT_RATE, it) }
        highestConfirmedPaymentCursor?.let { preferences.advanceCursor(SyncEntityType.PAYMENT, it) }
        highestConfirmedNoteCursor?.let { preferences.advanceCursor(SyncEntityType.NOTE, it) }
        highestConfirmedTodoCursor?.let { preferences.advanceCursor(SyncEntityType.TODO, it) }

        // Apply remote shop settings outside Room (DataStore) without triggering repo hooks
        if (shopSettings != null && !shopSettings.hasPendingWrites && shopSettings.data != null) {
            val localSettingsUpdatedAt = preferences.getSettingsUpdatedAt()
            val settingsMeta = syncDao.getMeta(SyncEntityType.SETTINGS.wireName, "shop")
            val shouldApplySettings = LwwResolver.shouldApplyPull(
                localUpdatedAt = maxOf(localSettingsUpdatedAt, settingsMeta?.localUpdatedAt ?: 0L),
                localDeviceId = localDeviceId,
                localHasPending = settingsMeta?.pending == true,
                remoteUpdatedAt = shopSettings.updatedAt,
                remoteDeviceId = shopSettings.deviceId
            )
            if (shouldApplySettings) {
                val currentSettings = settingsDataStore.getSettingsOnce()
                val merged = shopSettings.data.mergeInto(currentSettings)
                settingsDataStore.saveSettings(merged)
                preferences.setSettingsUpdatedAt(shopSettings.updatedAt)
                syncDao.deleteOutboxForEntity(SyncEntityType.SETTINGS.wireName, "shop")
                syncDao.upsertMeta(
                    SyncMetaEntity(
                        entityType = SyncEntityType.SETTINGS.wireName,
                        entityId = "shop",
                        localUpdatedAt = shopSettings.updatedAt,
                        serverUpdatedAt = shopSettings.updatedAt,
                        deleted = false,
                        pending = false,
                        numberState = NumberState.CONFIRMED.wireValue
                    )
                )
                shopSettings.serverCursor?.let {
                    preferences.advanceCursor(SyncEntityType.SETTINGS, it)
                }
                appliedCount++
            }
        }

        // Mirror counters = max(local, server, seen bills)
        val localSettings = settingsDataStore.getSettingsOnce()
        val candidateMemo = maxOf(
            localSettings.nextMemoNumber.toLong(),
            counters?.nextMemoNo ?: 1001L,
            if (maxCashNumberSeen > 0L) maxCashNumberSeen + 1L else 0L
        )
        val candidateOrder = maxOf(
            localSettings.nextOrderNumber.toLong(),
            counters?.nextOrderNo ?: 101L,
            if (maxOrderNumberSeen > 0L) maxOrderNumberSeen + 1L else 0L
        )
        preferences.updateMirroredCounters(
            incoming = RemoteCounters(nextMemoNo = candidateMemo, nextOrderNo = candidateOrder),
            onAdvanceLocalCounters = { merged ->
                mirrorCountersToLocalSettings(settingsDataStore, merged)
            }
        )

        RemoteBatchApplyResult(
            appliedCount = appliedCount,
            billEvents = billEvents
        )
    }

    suspend fun recalculateAllCustomerLedgers() = applyMutex.withLock {
        database.withTransaction {
            val allCustomers = customerDao.getAllCustomersOnce().map { it.toDomain() }
            if (allCustomers.isEmpty()) return@withTransaction
            val allIds = allCustomers.mapTo(linkedSetOf()) { it.id }
            recalculateCustomersLocked(allIds, emptyList())
        }
    }

    private suspend fun recalculateCustomersLocked(
        customerIds: Set<String>,
        customerKeys: List<Pair<String, String>>
    ) {
        val allCustomers = customerDao.getAllCustomersOnce().map { it.toDomain() }
        if (allCustomers.isEmpty()) return
        val targetCustomers = allCustomers.filter { profile ->
            profile.id in customerIds || customerKeys.any { (rawName, rawPhone) ->
                val cleanName = rawName.trim()
                val cleanPhone = rawPhone.trim()
                (cleanName.isNotEmpty() || cleanPhone.isNotEmpty()) &&
                    CustomerMatcher.matches(profile, cleanName, cleanPhone)
            }
        }
        if (targetCustomers.isEmpty()) return

        val allCashMemos = memoDao.getAllMemosOnce().map { it.toDomain() }
        val allPayments = paymentDao.getAllPaymentsOnce().map { it.toDomain() }

        targetCustomers.forEach { profile ->
            val customerMemos = allCashMemos.filter { m ->
                matchesCustomer(m.customerName, m.customerMobile, profile)
            }
            val customerPayments = allPayments.filter { p ->
                p.customerId == profile.id ||
                    matchesCustomer(p.customerName, p.customerMobile, profile)
            }
            val updatedProfile = if (customerMemos.isEmpty() && customerPayments.isEmpty()) {
                profile.copy(
                    outstandingBalance = 0.0,
                    totalPurchased = 0.0,
                    totalPaid = 0.0,
                    lastPromiseNote = "Fully Paid"
                )
            } else {
                val summary = CustomerLedgerCalculator.calculate(customerMemos, customerPayments)
                profile.copy(
                    outstandingBalance = summary.outstanding,
                    totalPurchased = summary.totalPurchased,
                    totalPaid = summary.totalPaid,
                    lastPromiseNote = summary.lastStatusNote,
                    lastTransactionAt = if (summary.lastTransactionAt > 0L) {
                        summary.lastTransactionAt
                    } else {
                        profile.lastTransactionAt
                    }
                )
            }
            customerDao.upsertCustomer(updatedProfile.toEntity())
        }
    }

    private fun matchesCustomer(
        rawName: String,
        rawPhone: String,
        customer: CustomerProfile
    ): Boolean {
        return CustomerMatcher.matches(rawName, rawPhone, customer.name, customer.phoneNumber)
    }

    private fun <T> highestCursor(items: List<RemoteEnvelope<T>>): RemoteCursor? {
        var maxCursor: RemoteCursor? = null
        items.forEach { env ->
            if (!env.hasPendingWrites && env.serverCursor != null) {
                val currentMax = maxCursor
                if (currentMax == null || env.serverCursor > currentMax) {
                    maxCursor = env.serverCursor
                }
            }
        }
        return maxCursor
    }

    companion object {
        suspend fun mirrorCountersToLocalSettings(
            settingsDataStore: SettingsDataStore,
            merged: RemoteCounters
        ) {
            if (merged.nextMemoNo > 1L) {
                settingsDataStore.incrementNextMemoIfNeeded((merged.nextMemoNo - 1L).toString())
            }
            if (merged.nextOrderNo > 1L) {
                settingsDataStore.incrementNextOrderIfNeeded((merged.nextOrderNo - 1L).toString())
            }
        }
    }
}
