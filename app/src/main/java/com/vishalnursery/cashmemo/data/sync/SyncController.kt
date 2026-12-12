package com.vishalnursery.cashmemo.data.sync

import android.content.Context
import androidx.room.withTransaction
import com.vishalnursery.cashmemo.data.local.CashmemoDatabase
import com.vishalnursery.cashmemo.data.local.SettingsDataStore
import com.vishalnursery.cashmemo.data.local.entity.SyncMetaEntity
import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.data.remote.dto.TodoDto
import com.vishalnursery.cashmemo.data.repository.toDomain
import com.vishalnursery.cashmemo.data.repository.toDto
import com.vishalnursery.cashmemo.data.repository.toEntity
import com.vishalnursery.cashmemo.data.repository.toItemEntities
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.sync.BillSyncBadge
import com.vishalnursery.cashmemo.domain.sync.BillSyncMetaUi
import com.vishalnursery.cashmemo.domain.sync.CentralSyncHooks
import com.vishalnursery.cashmemo.domain.sync.ClaimResult
import com.vishalnursery.cashmemo.domain.sync.ConflictBillInfo
import com.vishalnursery.cashmemo.domain.sync.ConflictingBillOwner
import com.vishalnursery.cashmemo.domain.sync.FirstTimeDryRun
import com.vishalnursery.cashmemo.domain.sync.FirstTimeMode
import com.vishalnursery.cashmemo.domain.sync.FirstTimeSummary
import com.vishalnursery.cashmemo.domain.sync.LwwResolver
import com.vishalnursery.cashmemo.domain.sync.NumberMode
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.NumberState
import com.vishalnursery.cashmemo.domain.sync.PushOutcome
import com.vishalnursery.cashmemo.domain.sync.RemoteChangeEvent
import com.vishalnursery.cashmemo.domain.sync.RemoteChangeKind
import com.vishalnursery.cashmemo.domain.sync.RemoteCounters
import com.vishalnursery.cashmemo.domain.sync.RemoteCursor
import com.vishalnursery.cashmemo.domain.sync.RemoteEnvelope
import com.vishalnursery.cashmemo.domain.sync.SyncAuthState
import com.vishalnursery.cashmemo.domain.sync.SyncConnectionState
import com.vishalnursery.cashmemo.domain.sync.SyncEntityType
import com.vishalnursery.cashmemo.domain.sync.SyncNumberingCoordinator
import com.vishalnursery.cashmemo.domain.sync.SyncOp
import com.vishalnursery.cashmemo.domain.sync.SyncStatus
import com.vishalnursery.cashmemo.domain.sync.toShopSettings
import com.vishalnursery.cashmemo.domain.util.CustomerPhotoCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException

/**
 * Central coordinator for Firebase Cloud Sync + offline outbox + ticket-booking numbering.
 * Exposes StateFlows and actions for the upcoming Settings/Conflict UI without touching UI screens.
 */
class SyncController(
    private val context: Context,
    private val database: CashmemoDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val preferences: SyncPreferencesStore = SyncPreferencesStore(context),
    private val authClient: FirebaseAuthClient = FirebaseAuthClient(),
    private val networkMonitor: NetworkConnectivityMonitor = NetworkConnectivityMonitor(context),
    private val remoteStore: FirestoreRemoteStore = FirestoreRemoteStore()
) : CentralSyncHooks {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val memoDao = database.memoDao()
    private val customerDao = database.customerDao()
    private val rateDao = database.plantRateDao()
    private val paymentDao = database.paymentDao()
    private val noteDao = database.noteDao()
    private val todoDao = database.todoDao()
    private val syncDao = database.syncDao()

    private val numberingCoordinator = SyncNumberingCoordinator(remoteStore)
    private val applier = RemoteSyncApplier(database, settingsDataStore, preferences)
    private val firstTimeRunner = FirstTimeSyncRunner(
        context = context,
        database = database,
        settingsDataStore = settingsDataStore,
        preferences = preferences,
        remoteStore = remoteStore,
        applier = applier
    )

    private val initialized = AtomicBoolean(false)
    private val flushMutex = Mutex()
    private val listenerMutex = Mutex()
    private val listenerLock = Any()
    private val isForeground = MutableStateFlow(false)
    private val fatalSyncError = MutableStateFlow<String?>(null)

    private var listenerHandle: SyncListenerHandle? = null
    private var retryJob: Job? = null
    private var consecutiveFailures: Int = 0

    val syncEnabled: StateFlow<Boolean> = preferences.syncEnabledFlow
        .stateIn(scope, SharingStarted.Eagerly, false)

    val authState: StateFlow<SyncAuthState> = authClient.authState

    val connection: StateFlow<SyncConnectionState> = networkMonitor.connectionState

    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Off)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    val pendingCount: StateFlow<Int> = syncDao.observeOutboxCount()
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val lastSyncAt: StateFlow<Long> = preferences.lastSyncAtFlow
        .stateIn(scope, SharingStarted.Eagerly, 0L)

    val hasCompletedInitialSetup: StateFlow<Boolean> = preferences.initialSetupDoneFlow
        .stateIn(scope, SharingStarted.Eagerly, false)

    val billSyncMetas: StateFlow<Map<String, BillSyncMetaUi>> = combine(
        memoDao.observeEverything(),
        syncDao.observeAllBillMetas()
    ) { memos, metas ->
        val metaById = metas.associateBy { it.entityId }
        memos.associate { entity ->
            val id = entity.memo.id
            val meta = metaById[id]
            val numberState = NumberState.fromWire(meta?.numberState)
            val badge = when {
                numberState == NumberState.CONFLICT -> BillSyncBadge.DUPLICATE
                meta?.pending == true || numberState == NumberState.PROVISIONAL -> BillSyncBadge.PENDING
                meta == null && !entity.memo.isSynced -> BillSyncBadge.PENDING
                else -> BillSyncBadge.SYNCED
            }
            id to BillSyncMetaUi(
                billId = id,
                badge = badge,
                claimOwner = meta?.claimOwner.orEmpty(),
                numberState = numberState
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    val conflicts: StateFlow<List<ConflictBillInfo>> = combine(
        memoDao.observeEverything(),
        syncDao.observeAllBillMetas(),
        preferences.mirroredCountersFlow
    ) { memos, metas, counters ->
        val memoById = memos.associateBy { it.memo.id }
        val allDomains = memos.map { it.toDomain() }
        metas.asSequence()
            .filter { it.numberState == NumberState.CONFLICT.wireValue && !it.deleted }
            .mapNotNull { meta ->
                val entity = memoById[meta.entityId] ?: return@mapNotNull null
                val memo = entity.toDomain()
                val series = NumberSeries.forMemo(memo)
                val currentNum = memo.memoNumber.filter { it.isDigit() }.toLongOrNull() ?: 0L
                val suggested = maxOf(counters.nextFor(series), currentNum + 1L)
                val otherBill = allDomains.firstOrNull { other ->
                    other.id != memo.id &&
                        NumberSeries.forMemo(other) == series &&
                        (other.memoNumber.filter { c -> c.isDigit() }.toLongOrNull() ?: -1L) == currentNum
                }
                ConflictBillInfo(
                    billId = memo.id,
                    memoNumber = memo.memoNumber,
                    series = series,
                    customerName = memo.customerName,
                    date = memo.date,
                    grandTotal = memo.grandTotal,
                    numberState = NumberState.CONFLICT,
                    claimedBy = meta.claimOwner,
                    suggestedNumber = suggested,
                    otherCustomerName = otherBill?.customerName.orEmpty(),
                    otherDate = otherBill?.date.orEmpty()
                )
            }
            .toList()
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val nextNumberFlows = ConcurrentHashMap<NumberSeries, StateFlow<Long>>()

    private val _remoteChangeEvents = MutableSharedFlow<RemoteChangeEvent>(extraBufferCapacity = 32)
    val remoteChangeEvents: SharedFlow<RemoteChangeEvent> = _remoteChangeEvents.asSharedFlow()

    private val _remoteSyncPulse = MutableSharedFlow<Long>(extraBufferCapacity = 16)
    val remoteSyncPulse: SharedFlow<Long> = _remoteSyncPulse.asSharedFlow()

    fun liveNextNumber(series: NumberSeries): StateFlow<Long> {
        return nextNumberFlows.getOrPut(series) {
            combine(
                preferences.mirroredCountersFlow,
                settingsDataStore.settingsFlow
            ) { counters, settings ->
                val localNext = when (series) {
                    NumberSeries.CASH -> settings.nextMemoNumber.toLong()
                    NumberSeries.ORDER -> settings.nextOrderNumber.toLong()
                }
                maxOf(counters.nextFor(series), localNext)
            }.distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = SharingStarted.Eagerly,
                    initialValue = if (series == NumberSeries.CASH) 1001L else 101L
                )
        }
    }

    fun initialize() {
        if (!initialized.compareAndSet(false, true)) return

        scope.launch {
            preferences.getOrCreateDeviceId()
        }

        // Start foreground listener + outbox flusher orchestrator
        scope.launch {
            combine(
                preferences.syncEnabledFlow,
                authState,
                connection,
                isForeground
            ) { enabled, auth, conn, fg ->
                OrchestrationState(enabled, auth, conn, fg)
            }.distinctUntilChanged().collect { state ->
                updateOrchestration(state)
            }
        }
    }

    fun onAppForeground() {
        val wasForeground = isForeground.value
        fatalSyncError.value = null
        isForeground.value = true
        if (wasForeground) {
            scope.launch {
                if (canActOnline()) {
                    attachListenersLocked()
                    flushOutboxInternal()
                }
            }
        }
    }

    fun onAppBackground() {
        isForeground.value = false
        stopListeners()
        retryJob?.cancel()
        retryJob = null
    }

    suspend fun setEnabled(enabled: Boolean) {
        fatalSyncError.value = null
        preferences.setSyncEnabled(enabled)
        if (!enabled) {
            stopListeners()
            retryJob?.cancel()
            retryJob = null
            _status.value = SyncStatus.Off
        } else if (canActOnline()) {
            attachListenersLocked()
            triggerFlush()
        } else {
            refreshStatusSnapshot()
        }
    }

    suspend fun signIn(email: String, password: String): Result<String> {
        fatalSyncError.value = null
        val res = authClient.signIn(email, password)
        if (res.isSuccess && canActOnline()) {
            attachListenersLocked()
            triggerFlush()
        } else {
            refreshStatusSnapshot()
        }
        return res
    }

    fun signOut() {
        fatalSyncError.value = null
        stopListeners()
        retryJob?.cancel()
        retryJob = null
        authClient.signOut()
        scope.launch {
            preferences.setSyncEnabled(false)
            _status.value = SyncStatus.Off
        }
    }

    suspend fun syncNow(): Result<Unit> {
        if (!preferences.isSyncEnabled()) {
            return Result.failure(IllegalStateException("Central sync is turned off."))
        }
        if (!authClient.isSignedIn()) {
            return Result.failure(IllegalStateException("Sign in first to sync."))
        }
        if (!networkMonitor.isOnline()) {
            refreshStatusSnapshot()
            return Result.failure(IllegalStateException("Device is offline. Changes remain queued locally."))
        }

        fatalSyncError.value = null
        return runCatching {
            val flushSuccess = flushOutboxInternal()
            if (!flushSuccess) {
                error(fatalSyncError.value ?: "Could not flush queued local changes.")
            }

            _status.value = SyncStatus.Connecting
            val cursors = preferences.getAllCursors()
            val (bills, customers, rates, payments, notes, todos, settings, counters) = coroutineScope {
                val billsDef = async {
                    remoteStore.fetchChangesSince(
                        SyncEntityType.BILL,
                        cursors[SyncEntityType.BILL] ?: com.vishalnursery.cashmemo.domain.sync.RemoteCursor(),
                        BillDto::class.java
                    )
                }
                val custDef = async {
                    remoteStore.fetchChangesSince(
                        SyncEntityType.CUSTOMER,
                        cursors[SyncEntityType.CUSTOMER] ?: com.vishalnursery.cashmemo.domain.sync.RemoteCursor(),
                        CustomerDto::class.java
                    )
                }
                val ratesDef = async {
                    remoteStore.fetchChangesSince(
                        SyncEntityType.PLANT_RATE,
                        cursors[SyncEntityType.PLANT_RATE] ?: com.vishalnursery.cashmemo.domain.sync.RemoteCursor(),
                        PlantRateDto::class.java
                    )
                }
                val payDef = async {
                    remoteStore.fetchChangesSince(
                        SyncEntityType.PAYMENT,
                        cursors[SyncEntityType.PAYMENT] ?: com.vishalnursery.cashmemo.domain.sync.RemoteCursor(),
                        PaymentDto::class.java
                    )
                }
                val notesDef = async {
                    remoteStore.fetchChangesSince(
                        SyncEntityType.NOTE,
                        cursors[SyncEntityType.NOTE] ?: com.vishalnursery.cashmemo.domain.sync.RemoteCursor(),
                        NoteDto::class.java
                    )
                }
                val todosDef = async {
                    remoteStore.fetchChangesSince(
                        SyncEntityType.TODO,
                        cursors[SyncEntityType.TODO] ?: com.vishalnursery.cashmemo.domain.sync.RemoteCursor(),
                        TodoDto::class.java
                    )
                }
                val settingsDef = async { remoteStore.fetchShopSettings() }
                val countersDef = async { remoteStore.fetchCounters() }

                PulledSnapshot(
                    billsDef.await(),
                    custDef.await(),
                    ratesDef.await(),
                    payDef.await(),
                    notesDef.await(),
                    todosDef.await(),
                    settingsDef.await(),
                    countersDef.await()
                )
            }

            val applied = applier.applyBatch(
                bills = bills,
                customers = customers,
                plantRates = rates,
                payments = payments,
                notes = notes,
                todos = todos,
                shopSettings = settings,
                counters = counters
            )
            applied.billEvents.forEach { _remoteChangeEvents.tryEmit(it) }

            val now = System.currentTimeMillis()
            preferences.setLastSyncAt(now)
            _status.value = SyncStatus.Synced(now)
        }.onFailure { err ->
            val msg = FirestoreRemoteStore.mapFirestoreError(err)
            if (!FirestoreRemoteStore.isTransientError(err)) {
                fatalSyncError.value = msg
            }
            _status.value = SyncStatus.NeedsAttention(msg)
        }
    }

    suspend fun dryRunFirstTime(): Result<FirstTimeDryRun> {
        if (!authClient.isSignedIn()) {
            return Result.failure(IllegalStateException("Sign in first."))
        }
        if (!networkMonitor.isOnline()) {
            return Result.failure(IllegalStateException("Connect to the internet first."))
        }
        return runCatching {
            firstTimeRunner.dryRun()
        }.onFailure { err ->
            _status.value = SyncStatus.NeedsAttention(FirestoreRemoteStore.mapFirestoreError(err))
        }
    }

    suspend fun runFirstTime(mode: FirstTimeMode): Result<FirstTimeSummary> {
        if (!authClient.isSignedIn()) {
            return Result.failure(IllegalStateException("Sign in first."))
        }
        if (!networkMonitor.isOnline()) {
            return Result.failure(IllegalStateException("Connect to the internet first."))
        }
        return runCatching {
            _status.value = SyncStatus.Connecting
            stopListeners()
            val summary = firstTimeRunner.execute(mode) { events ->
                events.forEach { _remoteChangeEvents.tryEmit(it) }
            }
            preferences.setInitialSetupDone(true)
            preferences.setSyncEnabled(true)
            fatalSyncError.value = null
            if (isForeground.value && networkMonitor.isOnline()) {
                attachListenersLocked()
                flushOutboxInternal()
            } else {
                refreshStatusSnapshot()
            }
            summary
        }.onFailure { err ->
            _status.value = SyncStatus.NeedsAttention(FirestoreRemoteStore.mapFirestoreError(err))
        }
    }

    /**
     * Online-first ticket-booking save path (for Prompt C UI).
     * When offline or disabled, safely falls back to local provisional save + outbox claim.
     */
    suspend fun claimNumberAndSave(
        memo: CashMemo,
        series: NumberSeries,
        mode: NumberMode,
        expectedUiNumber: Long? = null
    ): ClaimResult {
        val now = System.currentTimeMillis()
        val syncOn = preferences.isSyncEnabled()

        if (!syncOn) {
            val assigned = resolveLocalNumber(memo, series, mode)
            val savedMemo = memo.copy(
                memoNumber = assigned.toString(),
                updatedAt = now
            )
            saveBillLocally(savedMemo, numberState = NumberState.CONFIRMED, pending = false, now = now)
            mirrorNumberAdvance(series, assigned)
            return ClaimResult.Saved(number = assigned, wasBumped = false)
        }

        val deviceId = preferences.getOrCreateDeviceId()
        val canTryOnline = authClient.isSignedIn() && networkMonitor.isOnline() && fatalSyncError.value == null
        if (!canTryOnline) {
            return saveProvisionalOffline(memo, series, mode, now)
        }

        val initialCounters = readCombinedLocalCounters()
        return try {
            val result = numberingCoordinator.claimNumberAndSave(
                bill = memo.toDto().copy(updatedAt = now),
                series = series,
                mode = mode,
                deviceId = deviceId,
                localUpdatedAt = now,
                initialLocalCounters = initialCounters,
                expectedUiNumber = expectedUiNumber
            )
            when (result) {
                is ClaimResult.Saved -> {
                    val savedMemo = memo.copy(
                        memoNumber = result.number.toString(),
                        isSynced = true,
                        updatedAt = now
                    )
                    saveBillLocally(
                        memo = savedMemo,
                        numberState = NumberState.CONFIRMED,
                        pending = false,
                        now = now
                    )
                    mirrorNumberAdvance(series, result.number)
                    preferences.setLastSyncAt(now)
                    if (pendingCount.value == 0) {
                        _status.value = SyncStatus.Synced(now)
                    }
                    result
                }
                is ClaimResult.Taken -> result
                is ClaimResult.Offline -> saveProvisionalOffline(memo, series, mode, now)
                is ClaimResult.Failed -> {
                    saveProvisionalOffline(memo, series, mode, now)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!FirestoreRemoteStore.isTransientError(e)) {
                val msg = FirestoreRemoteStore.mapFirestoreError(e)
                fatalSyncError.value = msg
                _status.value = SyncStatus.NeedsAttention(msg)
                ClaimResult.Failed(msg)
            } else {
                saveProvisionalOffline(memo, series, mode, now)
            }
        }
    }

    suspend fun resolveConflict(billId: String, newNumber: Long? = null): ClaimResult {
        val entity = memoDao.getMemoById(billId) ?: return ClaimResult.Failed("Bill not found.")
        val memo = entity.toDomain()
        val series = NumberSeries.forMemo(memo)
        val mode = if (newNumber != null && newNumber > 0L) {
            NumberMode.Exact(newNumber)
        } else {
            NumberMode.Auto
        }
        val expectedNum = memo.memoNumber.filter { it.isDigit() }.toLongOrNull()
        val result = claimNumberAndSave(memo, series, mode, expectedUiNumber = expectedNum)
        if (result is ClaimResult.Saved) {
            syncDao.deleteOutboxForEntity(SyncEntityType.BILL.wireName, billId)
            applier.recalculateAllCustomerLedgers()
        }
        return result
    }

    suspend fun markInitialSetupDone() {
        preferences.setInitialSetupDone(true)
    }

    suspend fun keepConflictAsIs(billId: String) {
        val existingMeta = syncDao.getMeta(SyncEntityType.BILL.wireName, billId) ?: return
        syncDao.upsertMeta(
            existingMeta.copy(
                numberState = NumberState.CONFIRMED.wireValue,
                claimOwner = "",
                pending = false
            )
        )
    }

    suspend fun lookupConflictingBillOwner(
        series: NumberSeries,
        number: Long,
        excludeBillId: String? = null
    ): ConflictingBillOwner? {
        if (number <= 0L) return null
        val localMatch = memoDao.getEverythingOnce()
            .asSequence()
            .map { it.toDomain() }
            .firstOrNull { memo ->
                memo.id != excludeBillId &&
                    NumberSeries.forMemo(memo) == series &&
                    memo.memoNumber.filter { it.isDigit() }.toLongOrNull() == number
            }
        if (localMatch != null) {
            return ConflictingBillOwner(
                billId = localMatch.id,
                memoNumber = localMatch.memoNumber,
                series = series,
                customerName = localMatch.customerName,
                date = localMatch.date
            )
        }
        if (!authClient.isSignedIn() || !networkMonitor.isOnline()) return null
        return runCatching {
            val claim = remoteStore.fetchClaim(series, number) ?: return@runCatching null
            if (claim.billId == excludeBillId) return@runCatching null
            val remoteBill = remoteStore.fetchBillById(claim.billId)?.data
            ConflictingBillOwner(
                billId = claim.billId,
                memoNumber = remoteBill?.memoNumber?.ifBlank { number.toString() } ?: number.toString(),
                series = series,
                customerName = remoteBill?.customerName.orEmpty(),
                date = remoteBill?.date.orEmpty(),
                claimedByDeviceId = claim.deviceId
            )
        }.getOrNull()
    }

    // --- CentralSyncHooks (invoked by CashmemoRepository & NotesRepository) ---

    override fun isEnabledSync(): Boolean = syncEnabled.value

    override suspend fun onBillSaved(
        memo: CashMemo,
        isNewBill: Boolean,
        numberChanged: Boolean,
        timestamp: Long
    ) {
        if (!preferences.isSyncEnabled()) return
        val existingMeta = syncDao.getMeta(SyncEntityType.BILL.wireName, memo.id)
        val isConflictWithoutNumberChange =
            existingMeta?.numberState == NumberState.CONFLICT.wireValue && !numberChanged

        val needsClaim = isNewBill || numberChanged ||
            existingMeta == null ||
            existingMeta.numberState == NumberState.PROVISIONAL.wireValue

        val targetState = when {
            isConflictWithoutNumberChange -> NumberState.CONFLICT.wireValue
            needsClaim -> NumberState.PROVISIONAL.wireValue
            else -> existingMeta?.numberState ?: NumberState.CONFIRMED.wireValue
        }

        val conflictMeta = if (isConflictWithoutNumberChange) existingMeta else null
        if (conflictMeta != null) {
            // Keep edits locally in Room until user assigns a free number via resolveConflict
            syncDao.upsertMeta(
                conflictMeta.copy(
                    localUpdatedAt = maxOf(conflictMeta.localUpdatedAt, timestamp)
                )
            )
            return
        }

        val op = if (needsClaim) SyncOp.CLAIM.wireValue else SyncOp.UPSERT.wireValue
        syncDao.enqueueOutboxAndBumpMeta(
            entityType = SyncEntityType.BILL.wireName,
            entityId = memo.id,
            op = op,
            updatedAt = timestamp,
            numberState = targetState,
            deleted = false,
            claimOwner = if (targetState == NumberState.CONFLICT.wireValue) {
                existingMeta?.claimOwner.orEmpty()
            } else {
                ""
            }
        )
        triggerFlush()
    }

    override suspend fun onBillDeleted(billId: String, timestamp: Long) {
        if (!preferences.isSyncEnabled()) return
        syncDao.enqueueOutboxAndBumpMeta(
            entityType = SyncEntityType.BILL.wireName,
            entityId = billId,
            op = SyncOp.DELETE.wireValue,
            updatedAt = timestamp,
            numberState = NumberState.CONFIRMED.wireValue,
            deleted = true
        )
        triggerFlush()
    }

    override suspend fun onCustomerSaved(customerId: String, timestamp: Long) {
        enqueueStandardUpsert(SyncEntityType.CUSTOMER, customerId, timestamp)
    }

    override suspend fun onCustomerDeleted(customerId: String, timestamp: Long) {
        enqueueStandardDelete(SyncEntityType.CUSTOMER, customerId, timestamp)
    }

    override suspend fun onPaymentSaved(paymentId: String, timestamp: Long) {
        enqueueStandardUpsert(SyncEntityType.PAYMENT, paymentId, timestamp)
    }

    override suspend fun onPaymentDeleted(paymentId: String, timestamp: Long) {
        enqueueStandardDelete(SyncEntityType.PAYMENT, paymentId, timestamp)
    }

    override suspend fun onPlantRateSaved(rateId: String, timestamp: Long) {
        enqueueStandardUpsert(SyncEntityType.PLANT_RATE, rateId, timestamp)
    }

    override suspend fun onPlantRateDeleted(rateId: String, timestamp: Long) {
        enqueueStandardDelete(SyncEntityType.PLANT_RATE, rateId, timestamp)
    }

    override suspend fun onNoteSaved(noteId: String, timestamp: Long) {
        enqueueStandardUpsert(SyncEntityType.NOTE, noteId, timestamp)
    }

    override suspend fun onNoteDeleted(noteId: String, timestamp: Long) {
        enqueueStandardDelete(SyncEntityType.NOTE, noteId, timestamp)
    }

    override suspend fun onTodoSaved(todoId: String, timestamp: Long) {
        enqueueStandardUpsert(SyncEntityType.TODO, todoId, timestamp)
    }

    override suspend fun onTodoDeleted(todoId: String, timestamp: Long) {
        enqueueStandardDelete(SyncEntityType.TODO, todoId, timestamp)
    }

    override suspend fun onShopSettingsSaved(settings: BusinessSettings, timestamp: Long) {
        if (!preferences.isSyncEnabled()) return
        preferences.setSettingsUpdatedAt(timestamp)
        syncDao.enqueueOutboxAndBumpMeta(
            entityType = SyncEntityType.SETTINGS.wireName,
            entityId = "shop",
            op = SyncOp.UPSERT.wireValue,
            updatedAt = timestamp,
            numberState = NumberState.CONFIRMED.wireValue,
            deleted = false
        )
        triggerFlush()
    }

    // --- Internal Orchestration & Outbox Flusher ---

    private suspend fun enqueueStandardUpsert(
        type: SyncEntityType,
        id: String,
        timestamp: Long
    ) {
        if (!preferences.isSyncEnabled()) return
        syncDao.enqueueOutboxAndBumpMeta(
            entityType = type.wireName,
            entityId = id,
            op = SyncOp.UPSERT.wireValue,
            updatedAt = timestamp,
            numberState = NumberState.CONFIRMED.wireValue,
            deleted = false
        )
        triggerFlush()
    }

    private suspend fun enqueueStandardDelete(
        type: SyncEntityType,
        id: String,
        timestamp: Long
    ) {
        if (!preferences.isSyncEnabled()) return
        syncDao.enqueueOutboxAndBumpMeta(
            entityType = type.wireName,
            entityId = id,
            op = SyncOp.DELETE.wireValue,
            updatedAt = timestamp,
            numberState = NumberState.CONFIRMED.wireValue,
            deleted = true
        )
        triggerFlush()
    }

    private fun triggerFlush() {
        if (!isForeground.value) return
        scope.launch {
            flushOutboxInternal()
        }
    }

    private suspend fun updateOrchestration(state: OrchestrationState) {
        if (!state.enabled) {
            stopListeners()
            retryJob?.cancel()
            retryJob = null
            _status.value = SyncStatus.Off
            return
        }

        if (state.auth !is SyncAuthState.SignedIn) {
            stopListeners()
            retryJob?.cancel()
            retryJob = null
            val msg = (state.auth as? SyncAuthState.Error)?.message
                ?: "Sign in to your Google sync account."
            _status.value = SyncStatus.NeedsAttention(msg)
            return
        }

        if (!state.foreground) {
            stopListeners()
            retryJob?.cancel()
            retryJob = null
            return
        }

        if (state.conn == SyncConnectionState.Offline) {
            stopListeners()
            retryJob?.cancel()
            retryJob = null
            _status.value = SyncStatus.NeedsAttention("Offline — changes saved locally")
            return
        }

        val fatalErr = fatalSyncError.value
        if (fatalErr != null) {
            _status.value = SyncStatus.NeedsAttention(fatalErr)
            return
        }

        attachListenersLocked()
        flushOutboxInternal()
    }

    private suspend fun attachListenersLocked() = listenerMutex.withLock {
        val hasHandle = synchronized(listenerLock) { listenerHandle != null }
        if (hasHandle || !isForeground.value) return@withLock
        if (!canActOnline()) return@withLock
        _status.value = SyncStatus.Connecting
        val cursors = preferences.getAllCursors()
        if (!isForeground.value || !preferences.isSyncEnabled() || fatalSyncError.value != null) {
            return@withLock
        }
        val handle = remoteStore.startForegroundListeners(
            cursors = cursors,
            callbacks = ForegroundPullCallbacks(
                onBills = { batch -> enqueueRemoteApply { applier.applyBatch(bills = batch) } },
                onCustomers = { batch -> enqueueRemoteApply { applier.applyBatch(customers = batch) } },
                onPlantRates = { batch -> enqueueRemoteApply { applier.applyBatch(plantRates = batch) } },
                onPayments = { batch -> enqueueRemoteApply { applier.applyBatch(payments = batch) } },
                onNotes = { batch -> enqueueRemoteApply { applier.applyBatch(notes = batch) } },
                onTodos = { batch -> enqueueRemoteApply { applier.applyBatch(todos = batch) } },
                onShopSettings = { env -> enqueueRemoteApply { applier.applyBatch(shopSettings = env) } },
                onCounters = { counters ->
                    scope.launch {
                        preferences.updateMirroredCounters(counters) { merged ->
                            RemoteSyncApplier.mirrorCountersToLocalSettings(settingsDataStore, merged)
                        }
                    }
                },
                onError = { err ->
                    val msg = FirestoreRemoteStore.mapFirestoreError(err)
                    if (!FirestoreRemoteStore.isTransientError(err)) {
                        fatalSyncError.value = msg
                        stopListeners()
                    }
                    _status.value = SyncStatus.NeedsAttention(msg)
                }
            )
        )
        var removedImmediately = false
        synchronized(listenerLock) {
            if (!isForeground.value || listenerHandle != null) {
                removedImmediately = true
            } else {
                listenerHandle = handle
            }
        }
        if (removedImmediately) {
            handle.remove()
            return@withLock
        }
        refreshStatusSnapshot()
    }

    private fun enqueueRemoteApply(block: suspend () -> RemoteBatchApplyResult) {
        scope.launch {
            try {
                val res = block()
                res.billEvents.forEach { _remoteChangeEvents.tryEmit(it) }
                val now = System.currentTimeMillis()
                if (res.appliedCount > 0) {
                    _remoteSyncPulse.tryEmit(now)
                }
                preferences.setLastSyncAt(now)
                if (syncDao.getOutboxOrdered().isEmpty() && fatalSyncError.value == null) {
                    _status.value = SyncStatus.Synced(now)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = FirestoreRemoteStore.mapFirestoreError(e)
                _status.value = SyncStatus.NeedsAttention(msg)
            }
        }
    }

    private fun stopListeners() {
        val handle = synchronized(listenerLock) {
            val existing = listenerHandle
            listenerHandle = null
            existing
        }
        handle?.remove()
    }

    private suspend fun flushOutboxInternal(): Boolean = flushMutex.withLock {
        if (!canActOnline()) {
            refreshStatusSnapshot()
            return@withLock false
        }

        val deviceId = preferences.getOrCreateDeviceId()

        while (canActOnline()) {
            val queue = syncDao.getOutboxOrdered()
            if (queue.isEmpty()) {
                consecutiveFailures = 0
                val lastSync = preferences.getLastSyncAt()
                if (fatalSyncError.value == null) {
                    _status.value = SyncStatus.Synced(lastSync)
                }
                return@withLock true
            }

            _status.value = SyncStatus.Syncing(queue.size)
            val item = queue.first()
            val entityType = SyncEntityType.fromWire(item.entityType)
            if (entityType == null) {
                syncDao.deleteOutboxById(item.id)
                continue
            }
            val op = SyncOp.fromWire(item.op)

            val stepOk = try {
                processOutboxItem(item, entityType, op, deviceId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = FirestoreRemoteStore.mapFirestoreError(e)
                syncDao.updateOutboxAttempt(item.id, item.attempts + 1, msg)
                if (!FirestoreRemoteStore.isTransientError(e)) {
                    fatalSyncError.value = msg
                    stopListeners()
                    _status.value = SyncStatus.NeedsAttention(msg)
                    return@withLock false
                }
                consecutiveFailures++
                _status.value = SyncStatus.NeedsAttention(msg)
                scheduleRetry()
                return@withLock false
            }

            if (!stepOk) {
                consecutiveFailures++
                scheduleRetry()
                return@withLock false
            }
            consecutiveFailures = 0
        }

        refreshStatusSnapshot()
        false
    }

    private suspend fun processOutboxItem(
        item: com.vishalnursery.cashmemo.data.local.entity.SyncOutboxEntity,
        entityType: SyncEntityType,
        op: SyncOp,
        deviceId: String
    ): Boolean {
        val meta = syncDao.getMeta(entityType.wireName, item.entityId)
        val effectiveUpdatedAt = maxOf(item.createdAt, meta?.localUpdatedAt ?: 0L)

        if (op == SyncOp.DELETE) {
            val outcome = numberingCoordinator.pushDeleteTombstoneWithLww(
                entityType = entityType,
                docId = item.entityId,
                deletedAt = effectiveUpdatedAt,
                deviceId = deviceId
            ) { tx ->
                when (entityType) {
                    SyncEntityType.BILL -> tx.setBill(
                        item.entityId,
                        RemoteEnvelope(
                            id = item.entityId,
                            data = null,
                            updatedAt = effectiveUpdatedAt,
                            deleted = true,
                            deletedAt = effectiveUpdatedAt,
                            deviceId = deviceId
                        )
                    )
                    SyncEntityType.CUSTOMER -> tx.setCustomer(
                        item.entityId,
                        RemoteEnvelope(
                            id = item.entityId,
                            data = null,
                            updatedAt = effectiveUpdatedAt,
                            deleted = true,
                            deletedAt = effectiveUpdatedAt,
                            deviceId = deviceId
                        )
                    )
                    SyncEntityType.PLANT_RATE -> tx.setPlantRate(
                        item.entityId,
                        RemoteEnvelope(
                            id = item.entityId,
                            data = null,
                            updatedAt = effectiveUpdatedAt,
                            deleted = true,
                            deletedAt = effectiveUpdatedAt,
                            deviceId = deviceId
                        )
                    )
                    SyncEntityType.PAYMENT -> tx.setPayment(
                        item.entityId,
                        RemoteEnvelope(
                            id = item.entityId,
                            data = null,
                            updatedAt = effectiveUpdatedAt,
                            deleted = true,
                            deletedAt = effectiveUpdatedAt,
                            deviceId = deviceId
                        )
                    )
                    SyncEntityType.NOTE -> tx.setNote(
                        item.entityId,
                        RemoteEnvelope(
                            id = item.entityId,
                            data = null,
                            updatedAt = effectiveUpdatedAt,
                            deleted = true,
                            deletedAt = effectiveUpdatedAt,
                            deviceId = deviceId
                        )
                    )
                    SyncEntityType.TODO -> tx.setTodo(
                        item.entityId,
                        RemoteEnvelope(
                            id = item.entityId,
                            data = null,
                            updatedAt = effectiveUpdatedAt,
                            deleted = true,
                            deletedAt = effectiveUpdatedAt,
                            deviceId = deviceId
                        )
                    )
                    SyncEntityType.SETTINGS -> Unit
                }
            }
            if (outcome == PushOutcome.APPLIED || outcome == PushOutcome.DROPPED_REMOTE_WINS) {
                syncDao.deleteOutboxById(item.id)
                syncDao.upsertMeta(
                    SyncMetaEntity(
                        entityType = entityType.wireName,
                        entityId = item.entityId,
                        localUpdatedAt = effectiveUpdatedAt,
                        serverUpdatedAt = maxOf(meta?.serverUpdatedAt ?: 0L, effectiveUpdatedAt),
                        deleted = true,
                        pending = false,
                        numberState = NumberState.CONFIRMED.wireValue
                    )
                )
            }
            preferences.setLastSyncAt(System.currentTimeMillis())
            return true
        }

        if (entityType == SyncEntityType.BILL && op == SyncOp.CLAIM) {
            val localEntity = memoDao.getMemoById(item.entityId)
            if (localEntity == null) {
                syncDao.deleteOutboxById(item.id)
                return true
            }
            val domain = localEntity.toDomain()
            val series = NumberSeries.forMemo(domain)
            val provisionalNum = domain.memoNumber.filter { it.isDigit() }.toLongOrNull()
            val mode = if (provisionalNum != null && provisionalNum > 0L) {
                NumberMode.Exact(provisionalNum)
            } else {
                NumberMode.Auto
            }
            val initialCounters = readCombinedLocalCounters()
            return when (
                val claimRes = numberingCoordinator.claimNumberAndSave(
                    bill = domain.toDto().copy(updatedAt = maxOf(domain.updatedAt, effectiveUpdatedAt)),
                    series = series,
                    mode = mode,
                    deviceId = deviceId,
                    localUpdatedAt = maxOf(domain.updatedAt, effectiveUpdatedAt),
                    initialLocalCounters = initialCounters,
                    expectedUiNumber = provisionalNum
                )
            ) {
                is ClaimResult.Saved -> {
                    database.withTransaction {
                        if (domain.memoNumber != claimRes.number.toString()) {
                            memoDao.insertMemo(domain.copy(memoNumber = claimRes.number.toString(), isSynced = true).toEntity())
                        } else {
                            memoDao.markSynced(domain.id, true)
                        }
                        syncDao.deleteOutboxById(item.id)
                        syncDao.upsertMeta(
                            SyncMetaEntity(
                                entityType = SyncEntityType.BILL.wireName,
                                entityId = domain.id,
                                localUpdatedAt = maxOf(domain.updatedAt, effectiveUpdatedAt),
                                serverUpdatedAt = maxOf(domain.updatedAt, effectiveUpdatedAt),
                                deleted = false,
                                pending = false,
                                numberState = NumberState.CONFIRMED.wireValue,
                                claimOwner = ""
                            )
                        )
                    }
                    mirrorNumberAdvance(series, claimRes.number)
                    preferences.setLastSyncAt(System.currentTimeMillis())
                    true
                }
                is ClaimResult.Taken -> {
                    // Keep the local bill with its existing number; mark CONFLICT and drop claim from outbox so queue continues.
                    database.withTransaction {
                        syncDao.deleteOutboxById(item.id)
                        syncDao.upsertMeta(
                            SyncMetaEntity(
                                entityType = SyncEntityType.BILL.wireName,
                                entityId = domain.id,
                                localUpdatedAt = maxOf(domain.updatedAt, effectiveUpdatedAt),
                                serverUpdatedAt = meta?.serverUpdatedAt ?: 0L,
                                deleted = false,
                                pending = false,
                                numberState = NumberState.CONFLICT.wireValue,
                                claimOwner = claimRes.claimedByDeviceId
                            )
                        )
                    }
                    _remoteChangeEvents.tryEmit(
                        RemoteChangeEvent(
                            billId = domain.id,
                            series = series,
                            kind = RemoteChangeKind.CONFLICT
                        )
                    )
                    true
                }
                is ClaimResult.Offline, is ClaimResult.Failed -> {
                    val reason = (claimRes as? ClaimResult.Failed)?.reason ?: "Claim paused while offline"
                    syncDao.updateOutboxAttempt(item.id, item.attempts + 1, reason)
                    _status.value = SyncStatus.NeedsAttention(reason)
                    false
                }
            }
        }

        // Standard UPSERT push
        when (entityType) {
            SyncEntityType.BILL -> {
                if (meta?.numberState == NumberState.CONFLICT.wireValue) {
                    syncDao.deleteOutboxById(item.id)
                    return true
                }
                val localEntity = memoDao.getMemoById(item.entityId)
                if (localEntity == null) {
                    syncDao.deleteOutboxById(item.id)
                    return true
                }
                val domain = localEntity.toDomain()
                val ts = maxOf(domain.updatedAt, effectiveUpdatedAt)
                numberingCoordinator.pushUpsertWithLww(entityType, domain.id, ts, deviceId) { tx ->
                    tx.setBill(
                        domain.id,
                        RemoteEnvelope(
                            id = domain.id,
                            data = domain.toDto().copy(updatedAt = ts),
                            updatedAt = ts,
                            deviceId = deviceId
                        )
                    )
                }
                memoDao.markSynced(domain.id, true)
                markOutboxItemDone(item.id, entityType, domain.id, ts, meta?.serverUpdatedAt ?: 0L)
            }
            SyncEntityType.CUSTOMER -> {
                val localEntity = customerDao.getCustomerById(item.entityId)
                if (localEntity == null) {
                    syncDao.deleteOutboxById(item.id)
                    return true
                }
                val photoEntity = database.customerPhotoDao().getPhoto(localEntity.id)
                val photoBase64 = photoEntity?.imageBytes
                    ?.takeIf { CustomerPhotoCodec.hasValidImageBytesHeader(it) }
                    ?.let { CustomerPhotoCodec.encodeBase64(it) }
                val sanitized = LwwResolver.sanitizeCustomerForRemote(
                    localEntity.toDomain().toDto().copy(photoBase64 = photoBase64)
                )
                val pushTs = maxOf(effectiveUpdatedAt, photoEntity?.updatedAt ?: 0L)
                numberingCoordinator.pushUpsertWithLww(entityType, localEntity.id, pushTs, deviceId) { tx ->
                    tx.setCustomer(
                        localEntity.id,
                        RemoteEnvelope(
                            id = localEntity.id,
                            data = sanitized,
                            updatedAt = pushTs,
                            deviceId = deviceId
                        )
                    )
                }
                markOutboxItemDone(item.id, entityType, localEntity.id, pushTs, meta?.serverUpdatedAt ?: 0L)
            }
            SyncEntityType.PLANT_RATE -> {
                val localEntity = rateDao.getAllRatesOnce().firstOrNull { it.id == item.entityId }
                if (localEntity == null) {
                    syncDao.deleteOutboxById(item.id)
                    return true
                }
                val ts = maxOf(localEntity.updatedAt, effectiveUpdatedAt)
                numberingCoordinator.pushUpsertWithLww(entityType, localEntity.id, ts, deviceId) { tx ->
                    tx.setPlantRate(
                        localEntity.id,
                        RemoteEnvelope(
                            id = localEntity.id,
                            data = localEntity.toDomain().toDto().copy(updatedAt = ts),
                            updatedAt = ts,
                            deviceId = deviceId
                        )
                    )
                }
                markOutboxItemDone(item.id, entityType, localEntity.id, ts, meta?.serverUpdatedAt ?: 0L)
            }
            SyncEntityType.PAYMENT -> {
                val localEntity = paymentDao.getPaymentById(item.entityId)
                if (localEntity == null) {
                    syncDao.deleteOutboxById(item.id)
                    return true
                }
                val ts = maxOf(localEntity.payment.createdAt, effectiveUpdatedAt)
                numberingCoordinator.pushUpsertWithLww(entityType, item.entityId, ts, deviceId) { tx ->
                    tx.setPayment(
                        item.entityId,
                        RemoteEnvelope(
                            id = item.entityId,
                            data = localEntity.toDomain().toDto(),
                            updatedAt = ts,
                            deviceId = deviceId
                        )
                    )
                }
                markOutboxItemDone(item.id, entityType, item.entityId, ts, meta?.serverUpdatedAt ?: 0L)
            }
            SyncEntityType.NOTE -> {
                val localEntity = noteDao.getAllNotesOnce().firstOrNull { it.id == item.entityId }
                if (localEntity == null) {
                    syncDao.deleteOutboxById(item.id)
                    return true
                }
                val ts = maxOf(localEntity.updatedAt, effectiveUpdatedAt)
                numberingCoordinator.pushUpsertWithLww(entityType, localEntity.id, ts, deviceId) { tx ->
                    tx.setNote(
                        localEntity.id,
                        RemoteEnvelope(
                            id = localEntity.id,
                            data = localEntity.toDomain().toDto().copy(updatedAt = ts),
                            updatedAt = ts,
                            deviceId = deviceId
                        )
                    )
                }
                markOutboxItemDone(item.id, entityType, localEntity.id, ts, meta?.serverUpdatedAt ?: 0L)
            }
            SyncEntityType.TODO -> {
                val localEntity = todoDao.getAllTodosOnce().firstOrNull { it.id == item.entityId }
                if (localEntity == null) {
                    syncDao.deleteOutboxById(item.id)
                    return true
                }
                val ts = maxOf(localEntity.updatedAt, effectiveUpdatedAt)
                numberingCoordinator.pushUpsertWithLww(entityType, localEntity.id, ts, deviceId) { tx ->
                    tx.setTodo(
                        localEntity.id,
                        RemoteEnvelope(
                            id = localEntity.id,
                            data = localEntity.toDomain().toDto().copy(updatedAt = ts),
                            updatedAt = ts,
                            deviceId = deviceId
                        )
                    )
                }
                markOutboxItemDone(item.id, entityType, localEntity.id, ts, meta?.serverUpdatedAt ?: 0L)
            }
            SyncEntityType.SETTINGS -> {
                val settings = settingsDataStore.getSettingsOnce()
                val ts = maxOf(preferences.getSettingsUpdatedAt(), effectiveUpdatedAt)
                numberingCoordinator.pushUpsertWithLww(entityType, "shop", ts, deviceId) { tx ->
                    tx.setShopSettings(
                        RemoteEnvelope(
                            id = "shop",
                            data = settings.toShopSettings(),
                            updatedAt = ts,
                            deviceId = deviceId
                        )
                    )
                }
                markOutboxItemDone(item.id, entityType, "shop", ts, meta?.serverUpdatedAt ?: 0L)
            }
        }
        preferences.setLastSyncAt(System.currentTimeMillis())
        return true
    }

    private suspend fun markOutboxItemDone(
        outboxId: Long,
        entityType: SyncEntityType,
        entityId: String,
        localUpdatedAt: Long,
        prevServerUpdatedAt: Long
    ) {
        database.withTransaction {
            syncDao.deleteOutboxById(outboxId)
            syncDao.upsertMeta(
                SyncMetaEntity(
                    entityType = entityType.wireName,
                    entityId = entityId,
                    localUpdatedAt = localUpdatedAt,
                    serverUpdatedAt = maxOf(prevServerUpdatedAt, localUpdatedAt),
                    deleted = false,
                    pending = false,
                    numberState = NumberState.CONFIRMED.wireValue
                )
            )
        }
    }

    private suspend fun saveProvisionalOffline(
        memo: CashMemo,
        series: NumberSeries,
        mode: NumberMode,
        now: Long
    ): ClaimResult {
        val provisionalNumber = resolveLocalNumber(memo, series, mode)
        val provisionalMemo = memo.copy(
            memoNumber = provisionalNumber.toString(),
            isSynced = false,
            updatedAt = now
        )
        val op = if (mode is NumberMode.Keep) SyncOp.UPSERT else SyncOp.CLAIM
        database.withTransaction {
            memoDao.upsertMemoWithItems(provisionalMemo.toEntity(), provisionalMemo.toItemEntities())
            syncDao.enqueueOutboxAndBumpMeta(
                entityType = SyncEntityType.BILL.wireName,
                entityId = provisionalMemo.id,
                op = op.wireValue,
                updatedAt = now,
                numberState = NumberState.PROVISIONAL.wireValue,
                deleted = false
            )
        }
        mirrorNumberAdvance(series, provisionalNumber)
        applier.recalculateAllCustomerLedgers()
        triggerFlush()
        return ClaimResult.Offline
    }

    private suspend fun saveBillLocally(
        memo: CashMemo,
        numberState: NumberState,
        pending: Boolean,
        now: Long
    ) {
        database.withTransaction {
            memoDao.upsertMemoWithItems(memo.toEntity(), memo.toItemEntities())
            syncDao.upsertMeta(
                SyncMetaEntity(
                    entityType = SyncEntityType.BILL.wireName,
                    entityId = memo.id,
                    localUpdatedAt = now,
                    serverUpdatedAt = if (pending) 0L else now,
                    deleted = false,
                    pending = pending,
                    numberState = numberState.wireValue
                )
            )
        }
        applier.recalculateAllCustomerLedgers()
    }

    private suspend fun resolveLocalNumber(
        memo: CashMemo,
        series: NumberSeries,
        mode: NumberMode
    ): Long {
        val counters = readCombinedLocalCounters()
        return when (mode) {
            is NumberMode.Auto -> counters.nextFor(series)
            is NumberMode.Exact -> mode.number.coerceAtLeast(1L)
            is NumberMode.Keep -> memo.memoNumber.filter { it.isDigit() }.toLongOrNull()
                ?: counters.nextFor(series)
        }
    }

    private suspend fun readCombinedLocalCounters(): RemoteCounters {
        val mirrored = preferences.getMirroredCounters()
        val settings = settingsDataStore.getSettingsOnce()
        return RemoteCounters(
            nextMemoNo = maxOf(mirrored.nextMemoNo, settings.nextMemoNumber.toLong()),
            nextOrderNo = maxOf(mirrored.nextOrderNo, settings.nextOrderNumber.toLong())
        )
    }

    private suspend fun mirrorNumberAdvance(series: NumberSeries, assignedNumber: Long) {
        if (assignedNumber <= 0L) return
        val current = readCombinedLocalCounters()
        val updated = current.withNext(series, maxOf(current.nextFor(series), assignedNumber + 1L))
        preferences.updateMirroredCounters(updated) { merged ->
            RemoteSyncApplier.mirrorCountersToLocalSettings(settingsDataStore, merged)
        }
    }

    private fun scheduleRetry() {
        if (!isForeground.value) return
        retryJob?.cancel()
        val exponent = consecutiveFailures.coerceIn(0, 5)
        val delayMs = (2_000L * (1L shl exponent)).coerceAtMost(60_000L)
        retryJob = scope.launch {
            delay(delayMs)
            if (canActOnline()) {
                flushOutboxInternal()
            }
        }
    }

    private suspend fun refreshStatusSnapshot() {
        val enabled = preferences.isSyncEnabled()
        if (!enabled) {
            _status.value = SyncStatus.Off
            return
        }
        val auth = authState.value
        if (auth !is SyncAuthState.SignedIn) {
            val msg = (auth as? SyncAuthState.Error)?.message ?: "Sign in to sync"
            _status.value = SyncStatus.NeedsAttention(msg)
            return
        }
        if (!networkMonitor.isOnline()) {
            _status.value = SyncStatus.NeedsAttention("Offline — changes saved locally")
            return
        }
        val fatal = fatalSyncError.value
        if (fatal != null) {
            _status.value = SyncStatus.NeedsAttention(fatal)
            return
        }
        val queued = syncDao.getOutboxOrdered().size
        _status.value = if (queued > 0) {
            SyncStatus.Syncing(queued)
        } else {
            SyncStatus.Synced(preferences.getLastSyncAt())
        }
    }

    private suspend fun canActOnline(): Boolean {
        return preferences.isSyncEnabled() &&
            authClient.isSignedIn() &&
            networkMonitor.isOnline() &&
            isForeground.value &&
            fatalSyncError.value == null
    }

    private data class OrchestrationState(
        val enabled: Boolean,
        val auth: SyncAuthState,
        val conn: SyncConnectionState,
        val foreground: Boolean
    )

    private data class PulledSnapshot(
        val bills: List<RemoteEnvelope<BillDto>>,
        val customers: List<RemoteEnvelope<CustomerDto>>,
        val rates: List<RemoteEnvelope<PlantRateDto>>,
        val payments: List<RemoteEnvelope<PaymentDto>>,
        val notes: List<RemoteEnvelope<NoteDto>>,
        val todos: List<RemoteEnvelope<TodoDto>>,
        val settings: RemoteEnvelope<com.vishalnursery.cashmemo.domain.sync.ShopSettings>?,
        val counters: RemoteCounters?
    )
}
