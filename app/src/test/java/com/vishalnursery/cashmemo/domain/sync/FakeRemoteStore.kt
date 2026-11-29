package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.data.remote.dto.TodoDto

/**
 * In-memory RemoteStore double for pure JVM tests.
 * Enforces Firestore's strict "all transaction reads before all transaction writes" rule.
 */
class FakeRemoteStore : RemoteStore {

    var counters: RemoteCounters? = null
    var shopSettings: RemoteEnvelope<ShopSettings>? = null
    val bills = linkedMapOf<String, RemoteEnvelope<BillDto>>()
    val claims = linkedMapOf<String, RemoteClaim>()
    val customers = linkedMapOf<String, RemoteEnvelope<CustomerDto>>()
    val plantRates = linkedMapOf<String, RemoteEnvelope<PlantRateDto>>()
    val payments = linkedMapOf<String, RemoteEnvelope<PaymentDto>>()
    val notes = linkedMapOf<String, RemoteEnvelope<NoteDto>>()
    val todos = linkedMapOf<String, RemoteEnvelope<TodoDto>>()

    var transactionFailure: Throwable? = null
    private val lock = Any()

    override suspend fun <T> runTransaction(block: (RemoteTransaction) -> T): T {
        synchronized(lock) {
            transactionFailure?.let { throw it }

            var pendingCounters = counters
            var countersDirty = false
            var pendingSettings = shopSettings
            var settingsDirty = false

            val stagedBills = linkedMapOf<String, RemoteEnvelope<BillDto>>()
            val stagedClaims = linkedMapOf<String, RemoteClaim>()
            val stagedCustomers = linkedMapOf<String, RemoteEnvelope<CustomerDto>>()
            val stagedRates = linkedMapOf<String, RemoteEnvelope<PlantRateDto>>()
            val stagedPayments = linkedMapOf<String, RemoteEnvelope<PaymentDto>>()
            val stagedNotes = linkedMapOf<String, RemoteEnvelope<NoteDto>>()
            val stagedTodos = linkedMapOf<String, RemoteEnvelope<TodoDto>>()

            var hasWritten = false
            fun assertReadBeforeWrite() {
                check(!hasWritten) {
                    "Firestore transaction violation: attempted read after write inside transaction"
                }
            }

            val tx = object : RemoteTransaction {
                override fun getCounters(): RemoteCounters? {
                    assertReadBeforeWrite()
                    return pendingCounters
                }

                override fun getBill(billId: String): RemoteEnvelope<BillDto>? {
                    assertReadBeforeWrite()
                    return bills[billId]
                }

                override fun getClaim(series: NumberSeries, number: Long): RemoteClaim? {
                    assertReadBeforeWrite()
                    return claims["${series.id}_$number"]
                }

                override fun getEntityMeta(entityType: SyncEntityType, docId: String): RemoteEnvelope<*>? {
                    assertReadBeforeWrite()
                    return when (entityType) {
                        SyncEntityType.BILL -> bills[docId]
                        SyncEntityType.CUSTOMER -> customers[docId]
                        SyncEntityType.PLANT_RATE -> plantRates[docId]
                        SyncEntityType.PAYMENT -> payments[docId]
                        SyncEntityType.NOTE -> notes[docId]
                        SyncEntityType.TODO -> todos[docId]
                        SyncEntityType.SETTINGS -> shopSettings
                    }
                }

                override fun setCounters(counters: RemoteCounters) {
                    hasWritten = true
                    pendingCounters = counters
                    countersDirty = true
                }

                override fun setBill(billId: String, envelope: RemoteEnvelope<BillDto>) {
                    hasWritten = true
                    stagedBills[billId] = envelope
                }

                override fun setClaim(claim: RemoteClaim) {
                    hasWritten = true
                    stagedClaims[claim.claimDocId] = claim
                }

                override fun setCustomer(id: String, envelope: RemoteEnvelope<CustomerDto>) {
                    hasWritten = true
                    stagedCustomers[id] = envelope
                }

                override fun setPlantRate(id: String, envelope: RemoteEnvelope<PlantRateDto>) {
                    hasWritten = true
                    stagedRates[id] = envelope
                }

                override fun setPayment(id: String, envelope: RemoteEnvelope<PaymentDto>) {
                    hasWritten = true
                    stagedPayments[id] = envelope
                }

                override fun setNote(id: String, envelope: RemoteEnvelope<NoteDto>) {
                    hasWritten = true
                    stagedNotes[id] = envelope
                }

                override fun setTodo(id: String, envelope: RemoteEnvelope<TodoDto>) {
                    hasWritten = true
                    stagedTodos[id] = envelope
                }

                override fun setShopSettings(envelope: RemoteEnvelope<ShopSettings>) {
                    hasWritten = true
                    pendingSettings = envelope
                    settingsDirty = true
                }
            }

            val result = block(tx)
            if (countersDirty) counters = pendingCounters
            if (settingsDirty) shopSettings = pendingSettings
            bills.putAll(stagedBills)
            claims.putAll(stagedClaims)
            customers.putAll(stagedCustomers)
            plantRates.putAll(stagedRates)
            payments.putAll(stagedPayments)
            notes.putAll(stagedNotes)
            todos.putAll(stagedTodos)
            return result
        }
    }

    override suspend fun commitBatchChunked(ops: List<BulkWriteOp>, chunkSize: Int) {
        synchronized(lock) {
            ops.chunked(chunkSize.coerceIn(1, 450)).forEach { chunk ->
                chunk.forEach { op ->
                    when (op) {
                        is BulkWriteOp.SetBill -> bills[op.envelope.id] = op.envelope
                        is BulkWriteOp.SetClaim -> claims[op.claim.claimDocId] = op.claim
                        is BulkWriteOp.SetCounters -> counters = op.counters
                        is BulkWriteOp.SetCustomer -> customers[op.envelope.id] = op.envelope
                        is BulkWriteOp.SetPlantRate -> plantRates[op.envelope.id] = op.envelope
                        is BulkWriteOp.SetPayment -> payments[op.envelope.id] = op.envelope
                        is BulkWriteOp.SetNote -> notes[op.envelope.id] = op.envelope
                        is BulkWriteOp.SetTodo -> todos[op.envelope.id] = op.envelope
                        is BulkWriteOp.SetShopSettings -> shopSettings = op.envelope
                    }
                }
            }
        }
    }

    override suspend fun fetchCounters(): RemoteCounters? = counters
    override suspend fun fetchShopSettings(): RemoteEnvelope<ShopSettings>? = shopSettings

    override suspend fun fetchAllBills(includeDeleted: Boolean): List<RemoteEnvelope<BillDto>> =
        bills.values.filter { includeDeleted || !it.deleted }

    override suspend fun fetchAllClaims(): List<RemoteClaim> = claims.values.toList()

    override suspend fun fetchAllCustomers(includeDeleted: Boolean): List<RemoteEnvelope<CustomerDto>> =
        customers.values.filter { includeDeleted || !it.deleted }

    override suspend fun fetchAllPlantRates(includeDeleted: Boolean): List<RemoteEnvelope<PlantRateDto>> =
        plantRates.values.filter { includeDeleted || !it.deleted }

    override suspend fun fetchAllPayments(includeDeleted: Boolean): List<RemoteEnvelope<PaymentDto>> =
        payments.values.filter { includeDeleted || !it.deleted }

    override suspend fun fetchAllNotes(includeDeleted: Boolean): List<RemoteEnvelope<NoteDto>> =
        notes.values.filter { includeDeleted || !it.deleted }

    override suspend fun fetchAllTodos(includeDeleted: Boolean): List<RemoteEnvelope<TodoDto>> =
        todos.values.filter { includeDeleted || !it.deleted }
}
