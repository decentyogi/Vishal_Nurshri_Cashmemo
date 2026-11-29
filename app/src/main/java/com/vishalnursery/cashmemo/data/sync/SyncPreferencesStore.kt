package com.vishalnursery.cashmemo.data.sync

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vishalnursery.cashmemo.domain.sync.LwwResolver
import com.vishalnursery.cashmemo.domain.sync.RemoteCounters
import com.vishalnursery.cashmemo.domain.sync.RemoteCursor
import com.vishalnursery.cashmemo.domain.sync.SyncEntityType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.centralSyncDataStore by preferencesDataStore(name = "vishal_central_sync_prefs")

/**
 * Isolated DataStore for Firebase Central Sync metadata.
 * Kept strictly separate from BusinessSettings / SettingsDataStore so sync flags,
 * device IDs, and pull cursors never leak into settings/shop or backups.
 */
class SyncPreferencesStore(private val context: Context) {

    private object Keys {
        val SYNC_ENABLED = booleanPreferencesKey("sync_enabled")
        val INITIAL_SETUP_DONE = booleanPreferencesKey("initial_setup_done")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val SETTINGS_UPDATED_AT = longPreferencesKey("settings_updated_at")
        val MIRRORED_NEXT_MEMO = longPreferencesKey("mirrored_next_memo")
        val MIRRORED_NEXT_ORDER = longPreferencesKey("mirrored_next_order")

        val CURSOR_BILL_SEC = longPreferencesKey("cursor_bill_sec")
        val CURSOR_BILL_NANO = intPreferencesKey("cursor_bill_nano")
        val CURSOR_CUSTOMER_SEC = longPreferencesKey("cursor_customer_sec")
        val CURSOR_CUSTOMER_NANO = intPreferencesKey("cursor_customer_nano")
        val CURSOR_RATE_SEC = longPreferencesKey("cursor_rate_sec")
        val CURSOR_RATE_NANO = intPreferencesKey("cursor_rate_nano")
        val CURSOR_PAYMENT_SEC = longPreferencesKey("cursor_payment_sec")
        val CURSOR_PAYMENT_NANO = intPreferencesKey("cursor_payment_nano")
        val CURSOR_NOTE_SEC = longPreferencesKey("cursor_note_sec")
        val CURSOR_NOTE_NANO = intPreferencesKey("cursor_note_nano")
        val CURSOR_TODO_SEC = longPreferencesKey("cursor_todo_sec")
        val CURSOR_TODO_NANO = intPreferencesKey("cursor_todo_nano")
        val CURSOR_SETTINGS_SEC = longPreferencesKey("cursor_settings_sec")
        val CURSOR_SETTINGS_NANO = intPreferencesKey("cursor_settings_nano")
    }

    val syncEnabledFlow: Flow<Boolean> = context.centralSyncDataStore.data.map { prefs ->
        prefs[Keys.SYNC_ENABLED] ?: false
    }

    val initialSetupDoneFlow: Flow<Boolean> = context.centralSyncDataStore.data.map { prefs ->
        prefs[Keys.INITIAL_SETUP_DONE] ?: false
    }

    val lastSyncAtFlow: Flow<Long> = context.centralSyncDataStore.data.map { prefs ->
        prefs[Keys.LAST_SYNC_AT] ?: 0L
    }

    val mirroredCountersFlow: Flow<RemoteCounters> = context.centralSyncDataStore.data.map { prefs ->
        RemoteCounters(
            nextMemoNo = prefs[Keys.MIRRORED_NEXT_MEMO] ?: 1001L,
            nextOrderNo = prefs[Keys.MIRRORED_NEXT_ORDER] ?: 101L
        )
    }

    suspend fun isSyncEnabled(): Boolean = syncEnabledFlow.first()

    suspend fun setSyncEnabled(enabled: Boolean) {
        context.centralSyncDataStore.edit { prefs ->
            prefs[Keys.SYNC_ENABLED] = enabled
        }
    }

    suspend fun setInitialSetupDone(done: Boolean) {
        context.centralSyncDataStore.edit { prefs ->
            prefs[Keys.INITIAL_SETUP_DONE] = done
        }
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.centralSyncDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val created = "dev_${UUID.randomUUID()}"
        context.centralSyncDataStore.edit { prefs ->
            if (prefs[Keys.DEVICE_ID].isNullOrBlank()) {
                prefs[Keys.DEVICE_ID] = created
            }
        }
        return context.centralSyncDataStore.data.first()[Keys.DEVICE_ID] ?: created
    }

    suspend fun getCursor(type: SyncEntityType): RemoteCursor {
        val prefs = context.centralSyncDataStore.data.first()
        val (secKey, nanoKey) = cursorKeys(type)
        return RemoteCursor(
            seconds = prefs[secKey] ?: 0L,
            nanoseconds = prefs[nanoKey] ?: 0
        )
    }

    suspend fun getAllCursors(): Map<SyncEntityType, RemoteCursor> {
        val prefs = context.centralSyncDataStore.data.first()
        return SyncEntityType.entries.associateWith { type ->
            val (secKey, nanoKey) = cursorKeys(type)
            RemoteCursor(
                seconds = prefs[secKey] ?: 0L,
                nanoseconds = prefs[nanoKey] ?: 0
            )
        }
    }

    suspend fun advanceCursor(type: SyncEntityType, candidate: RemoteCursor) {
        if (candidate.isZero) return
        val (secKey, nanoKey) = cursorKeys(type)
        context.centralSyncDataStore.edit { prefs ->
            val current = RemoteCursor(
                seconds = prefs[secKey] ?: 0L,
                nanoseconds = prefs[nanoKey] ?: 0
            )
            if (candidate > current) {
                prefs[secKey] = candidate.seconds
                prefs[nanoKey] = candidate.nanoseconds
            }
        }
    }

    suspend fun resetAllCursors() {
        context.centralSyncDataStore.edit { prefs ->
            SyncEntityType.entries.forEach { type ->
                val (secKey, nanoKey) = cursorKeys(type)
                prefs[secKey] = 0L
                prefs[nanoKey] = 0
            }
        }
    }

    suspend fun getLastSyncAt(): Long = lastSyncAtFlow.first()

    suspend fun setLastSyncAt(epochMillis: Long) {
        context.centralSyncDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_AT] = epochMillis
        }
    }

    suspend fun getSettingsUpdatedAt(): Long =
        context.centralSyncDataStore.data.first()[Keys.SETTINGS_UPDATED_AT] ?: 0L

    suspend fun setSettingsUpdatedAt(updatedAt: Long) {
        context.centralSyncDataStore.edit { prefs ->
            val prev = prefs[Keys.SETTINGS_UPDATED_AT] ?: 0L
            prefs[Keys.SETTINGS_UPDATED_AT] = maxOf(prev, updatedAt)
        }
    }

    suspend fun getMirroredCounters(): RemoteCounters = mirroredCountersFlow.first()

    suspend fun updateMirroredCounters(
        incoming: RemoteCounters,
        onAdvanceLocalCounters: (suspend (RemoteCounters) -> Unit)? = null
    ): RemoteCounters {
        var resolved = incoming
        context.centralSyncDataStore.edit { prefs ->
            val currentMemo = prefs[Keys.MIRRORED_NEXT_MEMO] ?: 1001L
            val currentOrder = prefs[Keys.MIRRORED_NEXT_ORDER] ?: 101L
            val nextMemo = LwwResolver.resolveMergedCounter(currentMemo, incoming.nextMemoNo)
            val nextOrder = LwwResolver.resolveMergedCounter(currentOrder, incoming.nextOrderNo)
            prefs[Keys.MIRRORED_NEXT_MEMO] = nextMemo
            prefs[Keys.MIRRORED_NEXT_ORDER] = nextOrder
            resolved = RemoteCounters(nextMemoNo = nextMemo, nextOrderNo = nextOrder)
        }
        onAdvanceLocalCounters?.invoke(resolved)
        return resolved
    }

    private fun cursorKeys(type: SyncEntityType) = when (type) {
        SyncEntityType.BILL -> Keys.CURSOR_BILL_SEC to Keys.CURSOR_BILL_NANO
        SyncEntityType.CUSTOMER -> Keys.CURSOR_CUSTOMER_SEC to Keys.CURSOR_CUSTOMER_NANO
        SyncEntityType.PLANT_RATE -> Keys.CURSOR_RATE_SEC to Keys.CURSOR_RATE_NANO
        SyncEntityType.PAYMENT -> Keys.CURSOR_PAYMENT_SEC to Keys.CURSOR_PAYMENT_NANO
        SyncEntityType.NOTE -> Keys.CURSOR_NOTE_SEC to Keys.CURSOR_NOTE_NANO
        SyncEntityType.TODO -> Keys.CURSOR_TODO_SEC to Keys.CURSOR_TODO_NANO
        SyncEntityType.SETTINGS -> Keys.CURSOR_SETTINGS_SEC to Keys.CURSOR_SETTINGS_NANO
    }
}
