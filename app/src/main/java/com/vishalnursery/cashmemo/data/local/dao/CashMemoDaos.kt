package com.vishalnursery.cashmemo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.vishalnursery.cashmemo.data.local.entity.CashMemoEntity
import com.vishalnursery.cashmemo.data.local.entity.CustomerEntity
import com.vishalnursery.cashmemo.data.local.entity.CustomerPhotoEntity
import com.vishalnursery.cashmemo.data.local.entity.MemoItemEntity
import com.vishalnursery.cashmemo.data.local.entity.MemoWithItems
import com.vishalnursery.cashmemo.data.local.entity.NoteEntity
import com.vishalnursery.cashmemo.data.local.entity.PaymentAllocationEntity
import com.vishalnursery.cashmemo.data.local.entity.PaymentEntity
import com.vishalnursery.cashmemo.data.local.entity.PaymentWithAllocations
import com.vishalnursery.cashmemo.data.local.entity.PlantRateEntity
import com.vishalnursery.cashmemo.data.local.entity.SyncMetaEntity
import com.vishalnursery.cashmemo.data.local.entity.SyncOutboxEntity
import com.vishalnursery.cashmemo.data.local.entity.TodoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoDao {

    @Transaction
    @Query("SELECT * FROM cash_memos WHERE memoType = 'CASH' ORDER BY createdAt DESC")
    fun observeAllMemos(): Flow<List<MemoWithItems>>

    @Transaction
    @Query("SELECT * FROM cash_memos WHERE memoType = 'CASH' ORDER BY createdAt DESC")
    suspend fun getAllMemosOnce(): List<MemoWithItems>

    @Transaction
    @Query("SELECT * FROM cash_memos WHERE memoType = 'ORDER' ORDER BY createdAt DESC")
    fun observeOrders(): Flow<List<MemoWithItems>>

    @Transaction
    @Query("SELECT * FROM cash_memos WHERE memoType = 'ORDER' ORDER BY createdAt DESC")
    suspend fun getOrdersOnce(): List<MemoWithItems>

    @Transaction
    @Query("SELECT * FROM cash_memos ORDER BY createdAt DESC")
    suspend fun getEverythingOnce(): List<MemoWithItems>

    @Transaction
    @Query("SELECT * FROM cash_memos ORDER BY createdAt DESC")
    fun observeEverything(): Flow<List<MemoWithItems>>

    @Transaction
    @Query("SELECT * FROM cash_memos WHERE memoType = 'ORDER' AND linkedMemoId = :memoId")
    suspend fun getOrdersByLinkedMemoId(memoId: String): List<MemoWithItems>

    @Transaction
    @Query("SELECT * FROM cash_memos WHERE id = :id LIMIT 1")
    suspend fun getMemoById(id: String): MemoWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemo(memo: CashMemoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<MemoItemEntity>)

    @Query("DELETE FROM memo_items WHERE memoId = :memoId")
    suspend fun deleteItemsForMemo(memoId: String)

    @Transaction
    suspend fun upsertMemoWithItems(memo: CashMemoEntity, items: List<MemoItemEntity>) {
        insertMemo(memo)
        deleteItemsForMemo(memo.id)
        if (items.isNotEmpty()) {
            insertItems(items)
        }
    }

    @Query("DELETE FROM cash_memos WHERE id = :id")
    suspend fun deleteMemoById(id: String)

    @Query("DELETE FROM cash_memos WHERE id IN (:ids)")
    suspend fun deleteMemosByIds(ids: List<String>)

    @Query("UPDATE cash_memos SET isSynced = :synced WHERE id = :id")
    suspend fun markSynced(id: String, synced: Boolean)
}

@Dao
interface CustomerDao {

    @Query("SELECT * FROM customers ORDER BY lastTransactionAt DESC")
    fun observeAllCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY lastTransactionAt DESC")
    suspend fun getAllCustomersOnce(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(customers: List<CustomerEntity>)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteCustomerById(id: String)

    @Query("DELETE FROM customers WHERE id IN (:ids)")
    suspend fun deleteCustomersByIds(ids: List<String>)
}

data class CustomerPhotoMeta(
    val customerId: String,
    val updatedAt: Long
)

@Dao
interface CustomerPhotoDao {

    @Query("SELECT customerId, updatedAt FROM customer_photos")
    fun observeAllPhotoMeta(): Flow<List<CustomerPhotoMeta>>

    @Query("SELECT customerId, updatedAt FROM customer_photos")
    suspend fun getAllPhotoMetaOnce(): List<CustomerPhotoMeta>

    @Query("SELECT * FROM customer_photos WHERE customerId = :customerId LIMIT 1")
    suspend fun getPhoto(customerId: String): CustomerPhotoEntity?

    @Query("SELECT * FROM customer_photos")
    suspend fun getAllPhotosOnce(): List<CustomerPhotoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPhoto(photo: CustomerPhotoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(photos: List<CustomerPhotoEntity>)

    @Query("DELETE FROM customer_photos WHERE customerId = :customerId")
    suspend fun deletePhoto(customerId: String)

    @Transaction
    suspend fun migrateCustomerId(oldCustomerId: String, newCustomerId: String) {
        if (oldCustomerId == newCustomerId) return
        val existingOld = getPhoto(oldCustomerId) ?: return
        val existingNew = getPhoto(newCustomerId)
        if (existingNew == null || existingOld.updatedAt > existingNew.updatedAt) {
            upsertPhoto(existingOld.copy(customerId = newCustomerId))
        }
        deletePhoto(oldCustomerId)
    }
}

@Dao
interface PlantRateDao {

    @Query("SELECT * FROM plant_rates ORDER BY name COLLATE NOCASE ASC")
    fun observeAllRates(): Flow<List<PlantRateEntity>>

    @Query("SELECT * FROM plant_rates ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllRatesOnce(): List<PlantRateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRate(rate: PlantRateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rates: List<PlantRateEntity>)

    @Query("DELETE FROM plant_rates WHERE id = :id")
    suspend fun deleteRateById(id: String)

    @Query("DELETE FROM plant_rates WHERE id IN (:ids)")
    suspend fun deleteRatesByIds(ids: List<String>)

    @Query("DELETE FROM plant_rates")
    suspend fun deleteAllRates()
}

@Dao
interface PaymentDao {

    @Transaction
    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    fun observeAllPayments(): Flow<List<PaymentWithAllocations>>

    @Query("SELECT * FROM payment_allocations")
    fun observeAllAllocations(): Flow<List<PaymentAllocationEntity>>

    @Transaction
    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    suspend fun getAllPaymentsOnce(): List<PaymentWithAllocations>

    @Query("SELECT * FROM payment_allocations")
    suspend fun getAllAllocationsOnce(): List<PaymentAllocationEntity>

    @Transaction
    @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
    suspend fun getPaymentById(id: String): PaymentWithAllocations?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllocations(allocations: List<PaymentAllocationEntity>)

    @Query("DELETE FROM payment_allocations WHERE paymentId = :paymentId")
    suspend fun deleteAllocationsForPayment(paymentId: String)

    @Query("DELETE FROM payment_allocations WHERE memoId = :memoId")
    suspend fun deleteAllocationsForMemo(memoId: String)

    @Transaction
    suspend fun upsertPaymentWithAllocations(
        payment: PaymentEntity,
        allocations: List<PaymentAllocationEntity>
    ) {
        insertPayment(payment)
        deleteAllocationsForPayment(payment.id)
        if (allocations.isNotEmpty()) {
            insertAllocations(allocations)
        }
    }

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deletePaymentById(id: String)
}

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)
}

@Dao
interface TodoDao {

    @Query("SELECT * FROM todos ORDER BY isDone ASC, createdAt DESC")
    fun observeAllTodos(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos ORDER BY isDone ASC, createdAt DESC")
    suspend fun getAllTodosOnce(): List<TodoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodo(todo: TodoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(todos: List<TodoEntity>)

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun deleteTodoById(id: String)
}

@Dao
interface SyncDao {

    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observeOutboxCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox ORDER BY createdAt ASC, id ASC")
    suspend fun getOutboxOrdered(): List<SyncOutboxEntity>

    @Query("SELECT * FROM sync_outbox WHERE entityType = :entityType AND entityId = :entityId ORDER BY id ASC")
    suspend fun getOutboxForEntity(entityType: String, entityId: String): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutbox(item: SyncOutboxEntity): Long

    @Query("UPDATE sync_outbox SET attempts = :attempts, lastError = :lastError WHERE id = :id")
    suspend fun updateOutboxAttempt(id: Long, attempts: Int, lastError: String)

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun deleteOutboxById(id: Long)

    @Query("DELETE FROM sync_outbox WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun deleteOutboxForEntity(entityType: String, entityId: String)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearOutbox()

    @Query("SELECT * FROM sync_meta WHERE entityType = :entityType AND entityId = :entityId LIMIT 1")
    suspend fun getMeta(entityType: String, entityId: String): SyncMetaEntity?

    @Query("SELECT * FROM sync_meta WHERE entityType = :entityType")
    suspend fun getMetasByType(entityType: String): List<SyncMetaEntity>

    @Query("SELECT * FROM sync_meta WHERE entityType = 'BILL'")
    fun observeAllBillMetas(): Flow<List<SyncMetaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: SyncMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetas(metas: List<SyncMetaEntity>)

    @Query("DELETE FROM sync_meta")
    suspend fun clearAllMeta()

    @Transaction
    suspend fun enqueueOutboxAndBumpMeta(
        entityType: String,
        entityId: String,
        op: String,
        updatedAt: Long,
        numberState: String,
        deleted: Boolean,
        claimOwner: String = ""
    ) {
        val existingQueue = getOutboxForEntity(entityType, entityId)
        val hasPendingClaim = existingQueue.any { it.op == "CLAIM" }
        val effectiveOp = if (op == "UPSERT" && hasPendingClaim) "CLAIM" else op

        deleteOutboxForEntity(entityType, entityId)
        insertOutbox(
            SyncOutboxEntity(
                entityType = entityType,
                entityId = entityId,
                op = effectiveOp,
                createdAt = updatedAt
            )
        )

        val prevMeta = getMeta(entityType, entityId)
        val resolvedUpdatedAt = maxOf(prevMeta?.localUpdatedAt ?: 0L, updatedAt)
        upsertMeta(
            SyncMetaEntity(
                entityType = entityType,
                entityId = entityId,
                localUpdatedAt = resolvedUpdatedAt,
                serverUpdatedAt = prevMeta?.serverUpdatedAt ?: 0L,
                deleted = deleted,
                pending = true,
                numberState = numberState,
                claimOwner = claimOwner
            )
        )
    }
}
