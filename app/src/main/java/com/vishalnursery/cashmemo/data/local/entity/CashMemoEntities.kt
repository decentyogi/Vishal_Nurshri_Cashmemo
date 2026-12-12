package com.vishalnursery.cashmemo.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "cash_memos")
data class CashMemoEntity(
    @PrimaryKey val id: String,
    val memoNumber: String,
    val date: String,
    val dueDate: String,
    val customerName: String,
    val customerMobile: String,
    val customerAddress: String,
    val customerGstin: String,
    val discount: Double,
    val discountType: String,
    val taxPercentage: Double,
    val taxAmount: Double,
    val previousDues: Double,
    val subtotal: Double,
    val grandTotal: Double,
    val paidAmount: Double,
    val balanceDue: Double,
    val paymentMethod: String,
    val paymentStatusNote: String,
    val notes: String,
    val rawOcrText: String,
    val sourceImageUri: String,
    @ColumnInfo(defaultValue = "0") val isWholesale: Boolean = false,
    val isSynced: Boolean,
    @ColumnInfo(defaultValue = "'CASH'") val memoType: String = "CASH",
    @ColumnInfo(defaultValue = "''") val orderStatus: String = "",
    @ColumnInfo(defaultValue = "''") val linkedMemoId: String = "",
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "memo_items",
    foreignKeys = [
        ForeignKey(
            entity = CashMemoEntity::class,
            parentColumns = ["id"],
            childColumns = ["memoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["memoId"])]
)
data class MemoItemEntity(
    @PrimaryKey val id: String,
    val memoId: String,
    val serialNo: Int,
    val description: String,
    val quantity: Double,
    val rate: Double
)

data class MemoWithItems(
    @Embedded val memo: CashMemoEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "memoId"
    )
    val items: List<MemoItemEntity>
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phoneNumber: String,
    val address: String,
    val outstandingBalance: Double,
    val totalPurchased: Double,
    val totalPaid: Double,
    val lastPromiseNote: String,
    val lastTransactionAt: Long,
    val createdAt: Long
)

@Entity(tableName = "customer_photos")
data class CustomerPhotoEntity(
    @PrimaryKey val customerId: String,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val imageBytes: ByteArray,
    val updatedAt: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CustomerPhotoEntity) return false
        return customerId == other.customerId &&
            updatedAt == other.updatedAt &&
            imageBytes.contentEquals(other.imageBytes)
    }

    override fun hashCode(): Int {
        var result = customerId.hashCode()
        result = 31 * result + imageBytes.contentHashCode()
        result = 31 * result + updatedAt.hashCode()
        return result
    }
}

@Entity(tableName = "plant_rates")
data class PlantRateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val retailPrice: Double,
    val wholesalePrice: Double,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0L
)

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey val id: String,
    val customerId: String,
    val customerName: String,
    val customerMobile: String,
    val amount: Double,
    val method: String,
    val note: String,
    val date: String,
    val createdAt: Long
)

@Entity(
    tableName = "payment_allocations",
    foreignKeys = [
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["paymentId"]),
        Index(value = ["memoId"])
    ]
)
data class PaymentAllocationEntity(
    @PrimaryKey val id: String,
    val paymentId: String,
    val memoId: String,
    val amount: Double
)

data class PaymentWithAllocations(
    @Embedded val payment: PaymentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "paymentId"
    )
    val allocations: List<PaymentAllocationEntity>
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val customerId: String,
    val customerName: String,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dueDate: String,
    val priority: String,
    val customerId: String,
    val customerName: String,
    val isDone: Boolean,
    val doneAt: Long,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "sync_outbox",
    indices = [Index(value = ["entityType", "entityId"])]
)
data class SyncOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entityType: String,
    val entityId: String,
    val op: String, // UPSERT | DELETE | CLAIM
    val createdAt: Long,
    val attempts: Int = 0,
    val lastError: String = ""
)

@Entity(
    tableName = "sync_meta",
    primaryKeys = ["entityType", "entityId"],
    indices = [
        Index(value = ["numberState"]),
        Index(value = ["pending"])
    ]
)
data class SyncMetaEntity(
    val entityType: String,
    val entityId: String,
    val localUpdatedAt: Long,
    val serverUpdatedAt: Long,
    val deleted: Boolean,
    val pending: Boolean,
    val numberState: String, // CONFIRMED | PROVISIONAL | CONFLICT
    val claimOwner: String = ""
)
