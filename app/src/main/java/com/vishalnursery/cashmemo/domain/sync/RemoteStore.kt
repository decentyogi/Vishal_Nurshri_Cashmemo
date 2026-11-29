package com.vishalnursery.cashmemo.domain.sync

import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.data.remote.dto.TodoDto

interface RemoteTransaction {
    fun getCounters(): RemoteCounters?
    fun getBill(billId: String): RemoteEnvelope<BillDto>?
    fun getClaim(series: NumberSeries, number: Long): RemoteClaim?
    fun getEntityMeta(entityType: SyncEntityType, docId: String): RemoteEnvelope<*>?

    fun setCounters(counters: RemoteCounters)
    fun setBill(billId: String, envelope: RemoteEnvelope<BillDto>)
    fun setClaim(claim: RemoteClaim)
    fun setCustomer(id: String, envelope: RemoteEnvelope<CustomerDto>)
    fun setPlantRate(id: String, envelope: RemoteEnvelope<PlantRateDto>)
    fun setPayment(id: String, envelope: RemoteEnvelope<PaymentDto>)
    fun setNote(id: String, envelope: RemoteEnvelope<NoteDto>)
    fun setTodo(id: String, envelope: RemoteEnvelope<TodoDto>)
    fun setShopSettings(envelope: RemoteEnvelope<ShopSettings>)
}

sealed interface BulkWriteOp {
    data class SetBill(val envelope: RemoteEnvelope<BillDto>) : BulkWriteOp
    data class SetClaim(val claim: RemoteClaim) : BulkWriteOp
    data class SetCounters(val counters: RemoteCounters) : BulkWriteOp
    data class SetCustomer(val envelope: RemoteEnvelope<CustomerDto>) : BulkWriteOp
    data class SetPlantRate(val envelope: RemoteEnvelope<PlantRateDto>) : BulkWriteOp
    data class SetPayment(val envelope: RemoteEnvelope<PaymentDto>) : BulkWriteOp
    data class SetNote(val envelope: RemoteEnvelope<NoteDto>) : BulkWriteOp
    data class SetTodo(val envelope: RemoteEnvelope<TodoDto>) : BulkWriteOp
    data class SetShopSettings(val envelope: RemoteEnvelope<ShopSettings>) : BulkWriteOp
}

interface RemoteStore {
    suspend fun <T> runTransaction(block: (RemoteTransaction) -> T): T
    suspend fun commitBatchChunked(ops: List<BulkWriteOp>, chunkSize: Int = 450)
    suspend fun fetchCounters(): RemoteCounters?
    suspend fun fetchShopSettings(): RemoteEnvelope<ShopSettings>?
    suspend fun fetchAllBills(includeDeleted: Boolean = false): List<RemoteEnvelope<BillDto>>
    suspend fun fetchAllClaims(): List<RemoteClaim>
    suspend fun fetchAllCustomers(includeDeleted: Boolean = false): List<RemoteEnvelope<CustomerDto>>
    suspend fun fetchAllPlantRates(includeDeleted: Boolean = false): List<RemoteEnvelope<PlantRateDto>>
    suspend fun fetchAllPayments(includeDeleted: Boolean = false): List<RemoteEnvelope<PaymentDto>>
    suspend fun fetchAllNotes(includeDeleted: Boolean = false): List<RemoteEnvelope<NoteDto>>
    suspend fun fetchAllTodos(includeDeleted: Boolean = false): List<RemoteEnvelope<TodoDto>>
}
