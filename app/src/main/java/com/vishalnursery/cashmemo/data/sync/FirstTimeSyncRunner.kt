package com.vishalnursery.cashmemo.data.sync

import android.content.Context
import androidx.room.withTransaction
import com.vishalnursery.cashmemo.data.local.CashmemoDatabase
import com.vishalnursery.cashmemo.data.local.SettingsDataStore
import com.vishalnursery.cashmemo.data.local.entity.SyncMetaEntity
import com.vishalnursery.cashmemo.data.repository.SyncManager
import com.vishalnursery.cashmemo.data.repository.toDomain
import com.vishalnursery.cashmemo.data.repository.toDto
import com.vishalnursery.cashmemo.data.repository.toEntity
import com.vishalnursery.cashmemo.data.repository.toItemEntities
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.sync.BulkWriteOp
import com.vishalnursery.cashmemo.domain.sync.CollectionCounts
import com.vishalnursery.cashmemo.domain.sync.FirstTimeDryRun
import com.vishalnursery.cashmemo.domain.sync.FirstTimeMode
import com.vishalnursery.cashmemo.domain.sync.FirstTimeSummary
import com.vishalnursery.cashmemo.domain.sync.LegacyRecordMatcher
import com.vishalnursery.cashmemo.domain.sync.LwwResolver
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.NumberState
import com.vishalnursery.cashmemo.domain.sync.RemoteChangeEvent
import com.vishalnursery.cashmemo.domain.sync.RemoteClaim
import com.vishalnursery.cashmemo.domain.sync.RemoteCounters
import com.vishalnursery.cashmemo.domain.sync.RemoteEnvelope
import com.vishalnursery.cashmemo.domain.sync.RemoteStore
import com.vishalnursery.cashmemo.domain.sync.SyncEntityType
import com.vishalnursery.cashmemo.domain.sync.SyncOp
import com.vishalnursery.cashmemo.domain.sync.toShopSettings
import com.vishalnursery.cashmemo.domain.util.CustomerPhotoCodec
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Handles first-time onboarding flows:
 * - UPLOAD_THIS_DEVICE: chunked upload of all local data + claim docs, flagging collisions as CONFLICT
 * - JOIN: automatic local safety snapshot + non-destructive deduplicating merge via LegacyRecordMatcher
 */
class FirstTimeSyncRunner(
    private val context: Context,
    private val database: CashmemoDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val preferences: SyncPreferencesStore,
    private val remoteStore: RemoteStore,
    private val applier: RemoteSyncApplier
) {
    private val memoDao = database.memoDao()
    private val customerDao = database.customerDao()
    private val customerPhotoDao = database.customerPhotoDao()
    private val rateDao = database.plantRateDao()
    private val paymentDao = database.paymentDao()
    private val noteDao = database.noteDao()
    private val todoDao = database.todoDao()
    private val syncDao = database.syncDao()

    suspend fun dryRun(): FirstTimeDryRun = coroutineScope {
        val localBills = memoDao.getEverythingOnce().size
        val localCustomers = customerDao.getAllCustomersOnce().size
        val localRates = rateDao.getAllRatesOnce().size
        val localPayments = paymentDao.getAllPaymentsOnce().size
        val localNotes = noteDao.getAllNotesOnce().size
        val localTodos = todoDao.getAllTodosOnce().size

        val remoteBillsDeferred = async { remoteStore.fetchAllBills(includeDeleted = false).size }
        val remoteCustomersDeferred = async { remoteStore.fetchAllCustomers(includeDeleted = false).size }
        val remoteRatesDeferred = async { remoteStore.fetchAllPlantRates(includeDeleted = false).size }
        val remotePaymentsDeferred = async { remoteStore.fetchAllPayments(includeDeleted = false).size }
        val remoteNotesDeferred = async { remoteStore.fetchAllNotes(includeDeleted = false).size }
        val remoteTodosDeferred = async { remoteStore.fetchAllTodos(includeDeleted = false).size }

        FirstTimeDryRun(
            localCounts = CollectionCounts(
                bills = localBills,
                customers = localCustomers,
                plantRates = localRates,
                payments = localPayments,
                notes = localNotes,
                todos = localTodos
            ),
            remoteCounts = CollectionCounts(
                bills = remoteBillsDeferred.await(),
                customers = remoteCustomersDeferred.await(),
                plantRates = remoteRatesDeferred.await(),
                payments = remotePaymentsDeferred.await(),
                notes = remoteNotesDeferred.await(),
                todos = remoteTodosDeferred.await()
            )
        )
    }

    suspend fun execute(
        mode: FirstTimeMode,
        onBillEvents: (List<RemoteChangeEvent>) -> Unit = {}
    ): FirstTimeSummary {
        return when (mode) {
            FirstTimeMode.UPLOAD_THIS_DEVICE -> runUploadThisDevice()
            FirstTimeMode.JOIN -> runJoin(onBillEvents)
        }
    }

    private suspend fun runUploadThisDevice(): FirstTimeSummary {
        val deviceId = preferences.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val settings = settingsDataStore.getSettingsOnce()
        val bills = memoDao.getEverythingOnce().map { it.toDomain() }
        val customers = customerDao.getAllCustomersOnce().map { it.toDomain() }
        val photosByCustomerId = customerPhotoDao.getAllPhotosOnce().associateBy { it.customerId }
        val rates = rateDao.getAllRatesOnce().map { it.toDomain() }
        val payments = paymentDao.getAllPaymentsOnce().map { it.toDomain() }
        val notes = noteDao.getAllNotesOnce().map { it.toDomain() }
        val todos = todoDao.getAllTodosOnce().map { it.toDomain() }

        val existingClaims = remoteStore.fetchAllClaims().associateBy { it.claimDocId }
        val remoteCounters = remoteStore.fetchCounters()

        val ops = mutableListOf<BulkWriteOp>()
        val metas = mutableListOf<SyncMetaEntity>()
        var conflictsCount = 0
        var maxCashNum = 0L
        var maxOrderNum = 0L

        for (bill in bills) {
            val series = NumberSeries.forMemo(bill)
            val parsedNum = bill.memoNumber.filter { it.isDigit() }.toLongOrNull() ?: 0L
            if (parsedNum > 0L) {
                if (series == NumberSeries.ORDER) {
                    maxOrderNum = maxOf(maxOrderNum, parsedNum)
                } else {
                    maxCashNum = maxOf(maxCashNum, parsedNum)
                }
            }
            val updatedAt = maxOf(bill.updatedAt, bill.createdAt, now)
            ops += BulkWriteOp.SetBill(
                RemoteEnvelope(
                    id = bill.id,
                    data = bill.toDto().copy(updatedAt = updatedAt),
                    updatedAt = updatedAt,
                    deviceId = deviceId
                )
            )
            val claimKey = if (parsedNum > 0L) "${series.id}_${parsedNum}" else ""
            val existingClaim = if (claimKey.isNotEmpty()) existingClaims[claimKey] else null
            if (existingClaim != null && existingClaim.billId != bill.id) {
                conflictsCount++
                metas += SyncMetaEntity(
                    entityType = SyncEntityType.BILL.wireName,
                    entityId = bill.id,
                    localUpdatedAt = updatedAt,
                    serverUpdatedAt = updatedAt,
                    deleted = false,
                    pending = false,
                    numberState = NumberState.CONFLICT.wireValue,
                    claimOwner = existingClaim.deviceId
                )
            } else {
                if (parsedNum > 0L && existingClaim == null) {
                    ops += BulkWriteOp.SetClaim(
                        RemoteClaim(
                            billId = bill.id,
                            series = series,
                            number = parsedNum,
                            deviceId = deviceId
                        )
                    )
                }
                metas += SyncMetaEntity(
                    entityType = SyncEntityType.BILL.wireName,
                    entityId = bill.id,
                    localUpdatedAt = updatedAt,
                    serverUpdatedAt = updatedAt,
                    deleted = false,
                    pending = false,
                    numberState = NumberState.CONFIRMED.wireValue
                )
            }
        }

        customers.forEach { c ->
            val photoEntity = photosByCustomerId[c.id]
            val photoB64 = photoEntity?.imageBytes
                ?.takeIf { CustomerPhotoCodec.hasValidImageBytesHeader(it) }
                ?.let { CustomerPhotoCodec.encodeBase64(it) }
            val updatedAt = maxOf(c.lastTransactionAt, c.createdAt, photoEntity?.updatedAt ?: 0L, now)
            ops += BulkWriteOp.SetCustomer(
                RemoteEnvelope(
                    id = c.id,
                    data = LwwResolver.sanitizeCustomerForRemote(c.toDto().copy(photoBase64 = photoB64)),
                    updatedAt = updatedAt,
                    deviceId = deviceId
                )
            )
            metas += confirmedMeta(SyncEntityType.CUSTOMER, c.id, updatedAt)
        }

        rates.forEach { r ->
            val updatedAt = maxOf(r.updatedAt, now)
            ops += BulkWriteOp.SetPlantRate(
                RemoteEnvelope(
                    id = r.id,
                    data = r.toDto().copy(updatedAt = updatedAt),
                    updatedAt = updatedAt,
                    deviceId = deviceId
                )
            )
            metas += confirmedMeta(SyncEntityType.PLANT_RATE, r.id, updatedAt)
        }

        payments.forEach { p ->
            val updatedAt = maxOf(p.createdAt, now)
            ops += BulkWriteOp.SetPayment(
                RemoteEnvelope(
                    id = p.id,
                    data = p.toDto(),
                    updatedAt = updatedAt,
                    deviceId = deviceId
                )
            )
            metas += confirmedMeta(SyncEntityType.PAYMENT, p.id, updatedAt)
        }

        notes.forEach { n ->
            val updatedAt = maxOf(n.updatedAt, n.createdAt, now)
            ops += BulkWriteOp.SetNote(
                RemoteEnvelope(
                    id = n.id,
                    data = n.toDto().copy(updatedAt = updatedAt),
                    updatedAt = updatedAt,
                    deviceId = deviceId
                )
            )
            metas += confirmedMeta(SyncEntityType.NOTE, n.id, updatedAt)
        }

        todos.forEach { t ->
            val updatedAt = maxOf(t.updatedAt, t.createdAt, now)
            ops += BulkWriteOp.SetTodo(
                RemoteEnvelope(
                    id = t.id,
                    data = t.toDto().copy(updatedAt = updatedAt),
                    updatedAt = updatedAt,
                    deviceId = deviceId
                )
            )
            metas += confirmedMeta(SyncEntityType.TODO, t.id, updatedAt)
        }

        ops += BulkWriteOp.SetShopSettings(
            RemoteEnvelope(
                id = "shop",
                data = settings.toShopSettings(),
                updatedAt = now,
                deviceId = deviceId
            )
        )
        metas += confirmedMeta(SyncEntityType.SETTINGS, "shop", now)

        val mergedCounters = RemoteCounters(
            nextMemoNo = maxOf(
                settings.nextMemoNumber.toLong(),
                remoteCounters?.nextMemoNo ?: 1001L,
                if (maxCashNum > 0L) maxCashNum + 1L else 0L
            ),
            nextOrderNo = maxOf(
                settings.nextOrderNumber.toLong(),
                remoteCounters?.nextOrderNo ?: 101L,
                if (maxOrderNum > 0L) maxOrderNum + 1L else 0L
            )
        )
        ops += BulkWriteOp.SetCounters(mergedCounters)

        remoteStore.commitBatchChunked(ops, chunkSize = 450)

        database.withTransaction {
            syncDao.clearOutbox()
            syncDao.upsertMetas(metas)
            bills.forEach { memoDao.markSynced(it.id, true) }
        }
        preferences.setSettingsUpdatedAt(now)
        preferences.updateMirroredCounters(
            incoming = mergedCounters,
            onAdvanceLocalCounters = { merged ->
                RemoteSyncApplier.mirrorCountersToLocalSettings(settingsDataStore, merged)
            }
        )
        preferences.setLastSyncAt(now)

        val uploadedEntities = bills.size + customers.size + rates.size + payments.size + notes.size + todos.size + 1
        return FirstTimeSummary(
            mode = FirstTimeMode.UPLOAD_THIS_DEVICE,
            uploadedCount = uploadedEntities,
            conflictsCount = conflictsCount,
            message = if (conflictsCount > 0) {
                "Uploaded $uploadedEntities items; $conflictsCount bill numbers collided with existing server claims."
            } else {
                "Uploaded $uploadedEntities items to central sync."
            }
        )
    }

    private suspend fun runJoin(onBillEvents: (List<RemoteChangeEvent>) -> Unit): FirstTimeSummary {
        val snapshotFile = SyncManager(context, database, settingsDataStore).createSafetySnapshot()
        val deviceId = preferences.getOrCreateDeviceId()
        val now = System.currentTimeMillis()

        val remoteCounters = remoteStore.fetchCounters()
        val remoteSettings = remoteStore.fetchShopSettings()
        val remoteBills = remoteStore.fetchAllBills(includeDeleted = true)
        val remoteCustomers = remoteStore.fetchAllCustomers(includeDeleted = true)
        val remoteRates = remoteStore.fetchAllPlantRates(includeDeleted = true)
        val remotePayments = remoteStore.fetchAllPayments(includeDeleted = true)
        val remoteNotes = remoteStore.fetchAllNotes(includeDeleted = true)
        val remoteTodos = remoteStore.fetchAllTodos(includeDeleted = true)
        val remoteClaims = remoteStore.fetchAllClaims().associateBy { it.claimDocId }

        val localBills = memoDao.getEverythingOnce().map { it.toDomain() }
        val localCustomers = customerDao.getAllCustomersOnce().map { it.toDomain() }
        val localPhotosByCustomerId = customerPhotoDao.getAllPhotosOnce().associateBy { it.customerId }
        val localRates = rateDao.getAllRatesOnce().map { it.toDomain() }
        val localPayments = paymentDao.getAllPaymentsOnce().map { it.toDomain() }
        val localNotes = noteDao.getAllNotesOnce().map { it.toDomain() }
        val localTodos = todoDao.getAllTodosOnce().map { it.toDomain() }

        val matchedLocalBillIds = hashSetOf<String>()
        val matchedLocalCustomerIds = hashSetOf<String>()
        val matchedLocalRateIds = hashSetOf<String>()
        val matchedLocalPaymentIds = hashSetOf<String>()
        val matchedLocalNoteIds = hashSetOf<String>()
        val matchedLocalTodoIds = hashSetOf<String>()

        var mergedDuplicatesCount = 0
        val matchedLocalNewerUpserts = mutableListOf<Triple<SyncEntityType, String, Long>>()

        // Deduplicate content-matching legacy records before applying remote envelopes
        database.withTransaction {
            remoteBills.filter { !it.deleted }.forEach { env ->
                val data = env.data ?: return@forEach
                val match = LegacyRecordMatcher.findMatchingBill(data, localBills)
                if (match != null) {
                    matchedLocalBillIds += match.id
                    val localTs = maxOf(match.updatedAt, match.createdAt)
                    val localWins = !LwwResolver.shouldRemoteWin(
                        localUpdatedAt = localTs,
                        localDeviceId = deviceId,
                        remoteUpdatedAt = env.updatedAt,
                        remoteDeviceId = env.deviceId
                    )
                    if (match.id != env.id) {
                        if (localWins) {
                            val migrated = match.copy(id = env.id, updatedAt = localTs)
                            memoDao.upsertMemoWithItems(migrated.toEntity(), migrated.toItemEntities())
                            matchedLocalNewerUpserts += Triple(SyncEntityType.BILL, env.id, localTs)
                        }
                        memoDao.deleteMemoById(match.id)
                        mergedDuplicatesCount++
                    } else if (localWins && localTs > env.updatedAt) {
                        matchedLocalNewerUpserts += Triple(SyncEntityType.BILL, env.id, localTs)
                    }
                }
            }
            remoteCustomers.filter { !it.deleted }.forEach { env ->
                val data = env.data ?: return@forEach
                val match = LegacyRecordMatcher.findMatchingCustomer(data, localCustomers)
                if (match != null) {
                    matchedLocalCustomerIds += match.id
                    val localPhotoTs = localPhotosByCustomerId[match.id]?.updatedAt ?: 0L
                    val localTs = maxOf(match.lastTransactionAt, match.createdAt, localPhotoTs)
                    val localWins = !LwwResolver.shouldRemoteWin(
                        localUpdatedAt = localTs,
                        localDeviceId = deviceId,
                        remoteUpdatedAt = env.updatedAt,
                        remoteDeviceId = env.deviceId
                    )
                    if (match.id != env.id) {
                        customerPhotoDao.migrateCustomerId(oldCustomerId = match.id, newCustomerId = env.id)
                        if (localWins) {
                            customerDao.upsertCustomer(match.copy(id = env.id).toEntity())
                            matchedLocalNewerUpserts += Triple(SyncEntityType.CUSTOMER, env.id, localTs)
                        }
                        customerDao.deleteCustomerById(match.id)
                        mergedDuplicatesCount++
                    } else if (localWins && localTs > env.updatedAt) {
                        matchedLocalNewerUpserts += Triple(SyncEntityType.CUSTOMER, env.id, localTs)
                    }
                }
            }
            remoteRates.filter { !it.deleted }.forEach { env ->
                val data = env.data ?: return@forEach
                val match = LegacyRecordMatcher.findMatchingPlantRate(data, localRates)
                if (match != null) {
                    matchedLocalRateIds += match.id
                    val localTs = match.updatedAt
                    val localWins = !LwwResolver.shouldRemoteWin(
                        localUpdatedAt = localTs,
                        localDeviceId = deviceId,
                        remoteUpdatedAt = env.updatedAt,
                        remoteDeviceId = env.deviceId
                    )
                    if (match.id != env.id) {
                        if (localWins) {
                            rateDao.upsertRate(match.copy(id = env.id).toEntity())
                            matchedLocalNewerUpserts += Triple(SyncEntityType.PLANT_RATE, env.id, localTs)
                        }
                        rateDao.deleteRateById(match.id)
                        mergedDuplicatesCount++
                    } else if (localWins && localTs > env.updatedAt) {
                        matchedLocalNewerUpserts += Triple(SyncEntityType.PLANT_RATE, env.id, localTs)
                    }
                }
            }
            remotePayments.filter { !it.deleted && it.data != null }.forEach { env ->
                val match = localPayments.firstOrNull { it.id == env.id }
                if (match != null) matchedLocalPaymentIds += match.id
            }
            remoteNotes.filter { !it.deleted && it.data != null }.forEach { env ->
                val match = localNotes.firstOrNull { it.id == env.id }
                if (match != null) {
                    matchedLocalNoteIds += match.id
                    val localTs = maxOf(match.updatedAt, match.createdAt)
                    if (localTs > env.updatedAt && !LwwResolver.shouldRemoteWin(localTs, deviceId, env.updatedAt, env.deviceId)) {
                        matchedLocalNewerUpserts += Triple(SyncEntityType.NOTE, env.id, localTs)
                    }
                }
            }
            remoteTodos.filter { !it.deleted && it.data != null }.forEach { env ->
                val match = localTodos.firstOrNull { it.id == env.id }
                if (match != null) {
                    matchedLocalTodoIds += match.id
                    val localTs = maxOf(match.updatedAt, match.createdAt)
                    if (localTs > env.updatedAt && !LwwResolver.shouldRemoteWin(localTs, deviceId, env.updatedAt, env.deviceId)) {
                        matchedLocalNewerUpserts += Triple(SyncEntityType.TODO, env.id, localTs)
                    }
                }
            }
        }

        // Apply all remote docs cleanly in a transaction + recompute customer ledgers
        val applyResult = applier.applyBatch(
            bills = remoteBills,
            customers = remoteCustomers,
            plantRates = remoteRates,
            payments = remotePayments,
            notes = remoteNotes,
            todos = remoteTodos,
            shopSettings = remoteSettings,
            counters = remoteCounters
        )
        if (applyResult.billEvents.isNotEmpty()) {
            onBillEvents(applyResult.billEvents)
        }

        // Queue genuinely unique local-only records (flagging conflicting bill numbers instead of overwriting claims)
        var conflictsCount = 0
        var queuedLocalCount = 0
        database.withTransaction {
            localBills.filter { it.id !in matchedLocalBillIds }.forEach { localBill: CashMemo ->
                val series = NumberSeries.forMemo(localBill)
                val parsedNum = localBill.memoNumber.filter { it.isDigit() }.toLongOrNull() ?: 0L
                val existingClaim = if (parsedNum > 0L) remoteClaims["${series.id}_${parsedNum}"] else null
                val updatedAt = maxOf(localBill.updatedAt, localBill.createdAt, now)
                if (existingClaim != null && existingClaim.billId != localBill.id) {
                    conflictsCount++
                    syncDao.upsertMeta(
                        SyncMetaEntity(
                            entityType = SyncEntityType.BILL.wireName,
                            entityId = localBill.id,
                            localUpdatedAt = updatedAt,
                            serverUpdatedAt = 0L,
                            deleted = false,
                            pending = false,
                            numberState = NumberState.CONFLICT.wireValue,
                            claimOwner = existingClaim.deviceId
                        )
                    )
                } else {
                    syncDao.enqueueOutboxAndBumpMeta(
                        entityType = SyncEntityType.BILL.wireName,
                        entityId = localBill.id,
                        op = SyncOp.CLAIM.wireValue,
                        updatedAt = updatedAt,
                        numberState = NumberState.PROVISIONAL.wireValue,
                        deleted = false
                    )
                    queuedLocalCount++
                }
            }

            localCustomers.filter { it.id !in matchedLocalCustomerIds }.forEach { c ->
                val photoTs = localPhotosByCustomerId[c.id]?.updatedAt ?: 0L
                val ts = maxOf(c.lastTransactionAt, c.createdAt, photoTs, now)
                syncDao.enqueueOutboxAndBumpMeta(
                    entityType = SyncEntityType.CUSTOMER.wireName,
                    entityId = c.id,
                    op = SyncOp.UPSERT.wireValue,
                    updatedAt = ts,
                    numberState = NumberState.CONFIRMED.wireValue,
                    deleted = false
                )
                queuedLocalCount++
            }

            localRates.filter { it.id !in matchedLocalRateIds }.forEach { r ->
                val ts = maxOf(r.updatedAt, now)
                syncDao.enqueueOutboxAndBumpMeta(
                    entityType = SyncEntityType.PLANT_RATE.wireName,
                    entityId = r.id,
                    op = SyncOp.UPSERT.wireValue,
                    updatedAt = ts,
                    numberState = NumberState.CONFIRMED.wireValue,
                    deleted = false
                )
                queuedLocalCount++
            }

            localPayments.filter { it.id !in matchedLocalPaymentIds }.forEach { p ->
                val ts = maxOf(p.createdAt, now)
                syncDao.enqueueOutboxAndBumpMeta(
                    entityType = SyncEntityType.PAYMENT.wireName,
                    entityId = p.id,
                    op = SyncOp.UPSERT.wireValue,
                    updatedAt = ts,
                    numberState = NumberState.CONFIRMED.wireValue,
                    deleted = false
                )
                queuedLocalCount++
            }

            localNotes.filter { it.id !in matchedLocalNoteIds }.forEach { n ->
                val ts = maxOf(n.updatedAt, n.createdAt, now)
                syncDao.enqueueOutboxAndBumpMeta(
                    entityType = SyncEntityType.NOTE.wireName,
                    entityId = n.id,
                    op = SyncOp.UPSERT.wireValue,
                    updatedAt = ts,
                    numberState = NumberState.CONFIRMED.wireValue,
                    deleted = false
                )
                queuedLocalCount++
            }

            localTodos.filter { it.id !in matchedLocalTodoIds }.forEach { t ->
                val ts = maxOf(t.updatedAt, t.createdAt, now)
                syncDao.enqueueOutboxAndBumpMeta(
                    entityType = SyncEntityType.TODO.wireName,
                    entityId = t.id,
                    op = SyncOp.UPSERT.wireValue,
                    updatedAt = ts,
                    numberState = NumberState.CONFIRMED.wireValue,
                    deleted = false
                )
                queuedLocalCount++
            }

            matchedLocalNewerUpserts.forEach { (entityType, entityId, ts) ->
                syncDao.enqueueOutboxAndBumpMeta(
                    entityType = entityType.wireName,
                    entityId = entityId,
                    op = SyncOp.UPSERT.wireValue,
                    updatedAt = maxOf(ts, now),
                    numberState = NumberState.CONFIRMED.wireValue,
                    deleted = false
                )
                queuedLocalCount++
            }
        }

        // Recompute ledgers once more in case any customer ID dedup changed links
        applier.recalculateAllCustomerLedgers()
        preferences.setLastSyncAt(now)

        return FirstTimeSummary(
            mode = FirstTimeMode.JOIN,
            uploadedCount = queuedLocalCount,
            downloadedCount = applyResult.appliedCount,
            mergedCount = mergedDuplicatesCount,
            conflictsCount = conflictsCount,
            safetySnapshotPath = snapshotFile.absolutePath,
            message = "Joined shop sync (backup saved). Applied ${applyResult.appliedCount} items, queued $queuedLocalCount local-only items."
        )
    }

    private fun confirmedMeta(type: SyncEntityType, entityId: String, updatedAt: Long): SyncMetaEntity =
        SyncMetaEntity(
            entityType = type.wireName,
            entityId = entityId,
            localUpdatedAt = updatedAt,
            serverUpdatedAt = updatedAt,
            deleted = false,
            pending = false,
            numberState = NumberState.CONFIRMED.wireValue
        )
}
