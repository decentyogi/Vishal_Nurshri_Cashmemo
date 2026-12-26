package com.vishalnursery.cashmemo.data.sync

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.data.remote.dto.TodoDto
import com.vishalnursery.cashmemo.domain.sync.LwwResolver
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.RemoteClaim
import com.vishalnursery.cashmemo.domain.sync.RemoteCounters
import com.vishalnursery.cashmemo.domain.sync.RemoteCursor
import com.vishalnursery.cashmemo.domain.sync.RemoteEnvelope
import com.vishalnursery.cashmemo.domain.sync.ShopSettings
import com.vishalnursery.cashmemo.domain.util.BillPagination

/**
 * Converts domain/DTO envelopes <-> Firestore document maps cleanly via Gson,
 * keeping Long vs Double precision intact and never trusting provisional ServerTimestamps.
 */
class FirestoreMapConverter(
    private val gson: Gson = Gson()
) {

    fun billToMap(envelope: RemoteEnvelope<BillDto>): MutableMap<String, Any?> {
        if (envelope.deleted || envelope.data == null) {
            return tombstoneMap(
                id = envelope.id,
                deletedAt = envelope.deletedAt.takeIf { it > 0L } ?: envelope.updatedAt,
                deviceId = envelope.deviceId
            )
        }
        return dtoToMap(envelope.data, envelope.updatedAt, envelope.deviceId)
    }

    fun customerToMap(envelope: RemoteEnvelope<CustomerDto>): MutableMap<String, Any?> {
        if (envelope.deleted || envelope.data == null) {
            return tombstoneMap(
                id = envelope.id,
                deletedAt = envelope.deletedAt.takeIf { it > 0L } ?: envelope.updatedAt,
                deviceId = envelope.deviceId
            )
        }
        val sanitized = LwwResolver.sanitizeCustomerForRemote(envelope.data)
        return dtoToMap(sanitized, envelope.updatedAt, envelope.deviceId)
    }

    fun plantRateToMap(envelope: RemoteEnvelope<PlantRateDto>): MutableMap<String, Any?> {
        if (envelope.deleted || envelope.data == null) {
            return tombstoneMap(
                id = envelope.id,
                deletedAt = envelope.deletedAt.takeIf { it > 0L } ?: envelope.updatedAt,
                deviceId = envelope.deviceId
            )
        }
        return dtoToMap(envelope.data, envelope.updatedAt, envelope.deviceId)
    }

    fun paymentToMap(envelope: RemoteEnvelope<PaymentDto>): MutableMap<String, Any?> {
        if (envelope.deleted || envelope.data == null) {
            return tombstoneMap(
                id = envelope.id,
                deletedAt = envelope.deletedAt.takeIf { it > 0L } ?: envelope.updatedAt,
                deviceId = envelope.deviceId
            )
        }
        return dtoToMap(envelope.data, envelope.updatedAt, envelope.deviceId)
    }

    fun noteToMap(envelope: RemoteEnvelope<NoteDto>): MutableMap<String, Any?> {
        if (envelope.deleted || envelope.data == null) {
            return tombstoneMap(
                id = envelope.id,
                deletedAt = envelope.deletedAt.takeIf { it > 0L } ?: envelope.updatedAt,
                deviceId = envelope.deviceId
            )
        }
        return dtoToMap(envelope.data, envelope.updatedAt, envelope.deviceId)
    }

    fun todoToMap(envelope: RemoteEnvelope<TodoDto>): MutableMap<String, Any?> {
        if (envelope.deleted || envelope.data == null) {
            return tombstoneMap(
                id = envelope.id,
                deletedAt = envelope.deletedAt.takeIf { it > 0L } ?: envelope.updatedAt,
                deviceId = envelope.deviceId
            )
        }
        return dtoToMap(envelope.data, envelope.updatedAt, envelope.deviceId)
    }

    fun shopSettingsToMap(envelope: RemoteEnvelope<ShopSettings>): MutableMap<String, Any?> {
        val data = envelope.data ?: ShopSettings()
        return dtoToMap(data, envelope.updatedAt, envelope.deviceId)
    }

    fun countersToMap(counters: RemoteCounters): MutableMap<String, Any?> = linkedMapOf(
        "nextMemoNo" to counters.nextMemoNo,
        "nextOrderNo" to counters.nextOrderNo,
        "serverUpdatedAt" to FieldValue.serverTimestamp()
    )

    fun claimToMap(claim: RemoteClaim): MutableMap<String, Any?> = linkedMapOf(
        "billId" to claim.billId,
        "series" to claim.series.id,
        "number" to claim.number,
        "deviceId" to claim.deviceId,
        "claimedAt" to FieldValue.serverTimestamp()
    )

    fun tombstoneMap(
        id: String,
        deletedAt: Long,
        deviceId: String
    ): MutableMap<String, Any?> = linkedMapOf(
        "id" to id,
        "updatedAt" to deletedAt,
        "deleted" to true,
        "deletedAt" to deletedAt,
        "deviceId" to deviceId,
        "serverUpdatedAt" to FieldValue.serverTimestamp()
    )

    fun <T> envelopeFromSnapshot(
        snapshot: DocumentSnapshot,
        clazz: Class<T>
    ): RemoteEnvelope<T>? {
        if (!snapshot.exists()) return null
        val deleted = snapshot.getBoolean("deleted") ?: false
        val deletedAt = readLong(snapshot.get("deletedAt"))
        val updatedAt = readLong(snapshot.get("updatedAt"))
        val deviceId = snapshot.getString("deviceId").orEmpty()
        val hasPendingWrites = snapshot.metadata.hasPendingWrites()
        val serverCursor = snapshot
            .getTimestamp("serverUpdatedAt", DocumentSnapshot.ServerTimestampBehavior.NONE)
            ?.let { RemoteCursor(seconds = it.seconds, nanoseconds = it.nanoseconds) }

        val data: T? = if (deleted) {
            null
        } else {
            val cleanMap = LinkedHashMap<String, Any?>()
            snapshot.data?.forEach { (key, value) ->
                if (key != "serverUpdatedAt" && key != "deleted" && key != "deletedAt" && key != "deviceId") {
                    cleanMap[key] = normalizeFirestoreValueForGson(value)
                }
            }
            if (!cleanMap.containsKey("id")) {
                cleanMap["id"] = snapshot.id
            }
            if (clazz == ShopSettings::class.java) {
                if (cleanMap.containsKey("itemsPerPage")) {
                    val sanitized = BillPagination.sanitizeRawItemsPerPage(cleanMap["itemsPerPage"])
                    if (sanitized != null) {
                        cleanMap["itemsPerPage"] = sanitized
                    } else {
                        cleanMap.remove("itemsPerPage")
                    }
                }
                if (cleanMap.containsKey("askItemsPerPageOnExport")) {
                    val sanitized = BillPagination.sanitizeRawBoolean(cleanMap["askItemsPerPageOnExport"])
                    if (sanitized != null) {
                        cleanMap["askItemsPerPageOnExport"] = sanitized
                    } else {
                        cleanMap.remove("askItemsPerPageOnExport")
                    }
                }
            }
            gson.fromJson(gson.toJsonTree(cleanMap), clazz)
        }

        return RemoteEnvelope(
            id = snapshot.id,
            data = data,
            updatedAt = updatedAt,
            deleted = deleted,
            deletedAt = deletedAt,
            deviceId = deviceId,
            serverCursor = serverCursor,
            hasPendingWrites = hasPendingWrites
        )
    }

    fun metaEnvelopeFromSnapshot(snapshot: DocumentSnapshot): RemoteEnvelope<Unit>? {
        if (!snapshot.exists()) return null
        val deleted = snapshot.getBoolean("deleted") ?: false
        val deletedAt = readLong(snapshot.get("deletedAt"))
        val updatedAt = readLong(snapshot.get("updatedAt"))
        val deviceId = snapshot.getString("deviceId").orEmpty()
        val serverCursor = snapshot
            .getTimestamp("serverUpdatedAt", DocumentSnapshot.ServerTimestampBehavior.NONE)
            ?.let { RemoteCursor(seconds = it.seconds, nanoseconds = it.nanoseconds) }

        return RemoteEnvelope(
            id = snapshot.id,
            data = if (deleted) null else Unit,
            updatedAt = updatedAt,
            deleted = deleted,
            deletedAt = deletedAt,
            deviceId = deviceId,
            serverCursor = serverCursor,
            hasPendingWrites = snapshot.metadata.hasPendingWrites()
        )
    }

    fun countersFromSnapshot(snapshot: DocumentSnapshot): RemoteCounters? {
        if (!snapshot.exists()) return null
        val nextMemo = readLong(snapshot.get("nextMemoNo"), 1001L).coerceAtLeast(1L)
        val nextOrder = readLong(snapshot.get("nextOrderNo"), 101L).coerceAtLeast(1L)
        return RemoteCounters(nextMemoNo = nextMemo, nextOrderNo = nextOrder)
    }

    fun claimFromSnapshot(snapshot: DocumentSnapshot): RemoteClaim? {
        if (!snapshot.exists()) return null
        val billId = snapshot.getString("billId").orEmpty()
        if (billId.isBlank()) return null
        val seriesRaw = snapshot.getString("series").orEmpty()
        val series = if (seriesRaw == NumberSeries.ORDER.id) NumberSeries.ORDER else NumberSeries.CASH
        val number = readLong(snapshot.get("number"))
        if (number <= 0L) return null
        val deviceId = snapshot.getString("deviceId").orEmpty()
        val ts = snapshot.getTimestamp("claimedAt", DocumentSnapshot.ServerTimestampBehavior.NONE)
        val claimedAtMillis = ts?.toDate()?.time ?: readLong(snapshot.get("claimedAt"))
        return RemoteClaim(
            billId = billId,
            series = series,
            number = number,
            deviceId = deviceId,
            claimedAtMillis = claimedAtMillis
        )
    }

    private fun dtoToMap(
        dto: Any,
        updatedAt: Long,
        deviceId: String
    ): MutableMap<String, Any?> {
        val root = gson.toJsonTree(dto).asJsonObject
        val result = LinkedHashMap<String, Any?>()
        root.entrySet().forEach { (key, value) ->
            result[key] = jsonElementToFirestoreValue(value)
        }
        result["updatedAt"] = updatedAt
        result["deleted"] = false
        result["deletedAt"] = 0L
        result["deviceId"] = deviceId
        result["serverUpdatedAt"] = FieldValue.serverTimestamp()
        return result
    }

    private fun jsonElementToFirestoreValue(element: JsonElement): Any? = when (element) {
        is JsonNull -> null
        is JsonPrimitive -> when {
            element.isBoolean -> element.asBoolean
            element.isNumber -> {
                when (val num = element.asNumber) {
                    is Double, is Float -> num.toDouble()
                    is Long, is Int, is Short, is Byte -> num.toLong()
                    else -> {
                        val raw = num.toString()
                        if (raw.contains('.') || raw.contains('e', ignoreCase = true)) {
                            num.toDouble()
                        } else {
                            num.toLong()
                        }
                    }
                }
            }
            else -> element.asString
        }
        is JsonArray -> element.map { jsonElementToFirestoreValue(it) }
        is JsonObject -> {
            val map = LinkedHashMap<String, Any?>()
            element.entrySet().forEach { (k, v) ->
                map[k] = jsonElementToFirestoreValue(v)
            }
            map
        }
        else -> null
    }

    private fun normalizeFirestoreValueForGson(value: Any?): Any? = when (value) {
        null -> null
        is Timestamp -> value.toDate().time
        is Map<*, *> -> {
            val map = LinkedHashMap<String, Any?>()
            value.forEach { (k, v) ->
                if (k is String) {
                    map[k] = normalizeFirestoreValueForGson(v)
                }
            }
            map
        }
        is List<*> -> value.map { normalizeFirestoreValueForGson(it) }
        else -> value
    }

    private fun readLong(value: Any?, default: Long = 0L): Long = when (value) {
        is Number -> value.toLong()
        is Timestamp -> value.toDate().time
        is String -> value.toLongOrNull() ?: default
        else -> default
    }
}
