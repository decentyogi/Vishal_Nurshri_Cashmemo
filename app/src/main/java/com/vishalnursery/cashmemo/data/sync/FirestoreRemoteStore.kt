package com.vishalnursery.cashmemo.data.sync

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.data.remote.dto.TodoDto
import com.vishalnursery.cashmemo.domain.sync.BulkWriteOp
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.RemoteClaim
import com.vishalnursery.cashmemo.domain.sync.RemoteCounters
import com.vishalnursery.cashmemo.domain.sync.RemoteCursor
import com.vishalnursery.cashmemo.domain.sync.RemoteEnvelope
import com.vishalnursery.cashmemo.domain.sync.RemoteStore
import com.vishalnursery.cashmemo.domain.sync.RemoteTransaction
import com.vishalnursery.cashmemo.domain.sync.ShopSettings
import com.vishalnursery.cashmemo.domain.sync.SyncEntityType
import kotlinx.coroutines.tasks.await

interface SyncListenerHandle {
    fun remove()
}

data class ForegroundPullCallbacks(
    val onBills: (List<RemoteEnvelope<BillDto>>) -> Unit,
    val onCustomers: (List<RemoteEnvelope<CustomerDto>>) -> Unit,
    val onPlantRates: (List<RemoteEnvelope<PlantRateDto>>) -> Unit,
    val onPayments: (List<RemoteEnvelope<PaymentDto>>) -> Unit,
    val onNotes: (List<RemoteEnvelope<NoteDto>>) -> Unit,
    val onTodos: (List<RemoteEnvelope<TodoDto>>) -> Unit,
    val onShopSettings: (RemoteEnvelope<ShopSettings>) -> Unit,
    val onCounters: (RemoteCounters) -> Unit,
    val onError: (Throwable) -> Unit
)

/**
 * Cloud Firestore implementation of RemoteStore with offline Firestore disk cache
 * explicitly disabled (Room is the sole source of offline truth).
 */
class FirestoreRemoteStore(
    private val firestore: FirebaseFirestore = createNoCacheFirestore(),
    private val converter: FirestoreMapConverter = FirestoreMapConverter()
) : RemoteStore {

    override suspend fun <T> runTransaction(block: (RemoteTransaction) -> T): T {
        return firestore.runTransaction { tx ->
            block(FirestoreRemoteTransaction(tx, firestore, converter))
        }.await()
    }

    override suspend fun commitBatchChunked(ops: List<BulkWriteOp>, chunkSize: Int) {
        if (ops.isEmpty()) return
        val safeChunk = chunkSize.coerceIn(1, 450)
        ops.chunked(safeChunk).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { op ->
                when (op) {
                    is BulkWriteOp.SetBill -> batch.set(
                        billRef(op.envelope.id),
                        converter.billToMap(op.envelope)
                    )
                    is BulkWriteOp.SetClaim -> batch.set(
                        claimRef(op.claim.series, op.claim.number),
                        converter.claimToMap(op.claim)
                    )
                    is BulkWriteOp.SetCounters -> batch.set(
                        countersRef(),
                        converter.countersToMap(op.counters)
                    )
                    is BulkWriteOp.SetCustomer -> batch.set(
                        customerRef(op.envelope.id),
                        converter.customerToMap(op.envelope)
                    )
                    is BulkWriteOp.SetPlantRate -> batch.set(
                        plantRateRef(op.envelope.id),
                        converter.plantRateToMap(op.envelope)
                    )
                    is BulkWriteOp.SetPayment -> batch.set(
                        paymentRef(op.envelope.id),
                        converter.paymentToMap(op.envelope)
                    )
                    is BulkWriteOp.SetNote -> batch.set(
                        noteRef(op.envelope.id),
                        converter.noteToMap(op.envelope)
                    )
                    is BulkWriteOp.SetTodo -> batch.set(
                        todoRef(op.envelope.id),
                        converter.todoToMap(op.envelope)
                    )
                    is BulkWriteOp.SetShopSettings -> batch.set(
                        shopSettingsRef(),
                        converter.shopSettingsToMap(op.envelope)
                    )
                }
            }
            batch.commit().await()
        }
    }

    override suspend fun fetchCounters(): RemoteCounters? {
        val snap = countersRef().get(Source.SERVER).await()
        return converter.countersFromSnapshot(snap)
    }

    override suspend fun fetchShopSettings(): RemoteEnvelope<ShopSettings>? {
        val snap = shopSettingsRef().get(Source.SERVER).await()
        return converter.envelopeFromSnapshot(snap, ShopSettings::class.java)
    }

    override suspend fun fetchAllBills(includeDeleted: Boolean): List<RemoteEnvelope<BillDto>> =
        fetchAllFromCollection(SyncEntityType.BILL, BillDto::class.java, includeDeleted)

    override suspend fun fetchAllClaims(): List<RemoteClaim> {
        val snaps = firestore.collection("claims").get(Source.SERVER).await()
        return snaps.documents.mapNotNull { converter.claimFromSnapshot(it) }
    }

    suspend fun fetchClaim(series: NumberSeries, number: Long): RemoteClaim? {
        val snap = claimRef(series, number).get(Source.SERVER).await()
        return converter.claimFromSnapshot(snap)
    }

    suspend fun fetchBillById(billId: String): RemoteEnvelope<BillDto>? {
        val snap = billRef(billId).get(Source.SERVER).await()
        return converter.envelopeFromSnapshot(snap, BillDto::class.java)
    }

    override suspend fun fetchAllCustomers(includeDeleted: Boolean): List<RemoteEnvelope<CustomerDto>> =
        fetchAllFromCollection(SyncEntityType.CUSTOMER, CustomerDto::class.java, includeDeleted)

    override suspend fun fetchAllPlantRates(includeDeleted: Boolean): List<RemoteEnvelope<PlantRateDto>> =
        fetchAllFromCollection(SyncEntityType.PLANT_RATE, PlantRateDto::class.java, includeDeleted)

    override suspend fun fetchAllPayments(includeDeleted: Boolean): List<RemoteEnvelope<PaymentDto>> =
        fetchAllFromCollection(SyncEntityType.PAYMENT, PaymentDto::class.java, includeDeleted)

    override suspend fun fetchAllNotes(includeDeleted: Boolean): List<RemoteEnvelope<NoteDto>> =
        fetchAllFromCollection(SyncEntityType.NOTE, NoteDto::class.java, includeDeleted)

    override suspend fun fetchAllTodos(includeDeleted: Boolean): List<RemoteEnvelope<TodoDto>> =
        fetchAllFromCollection(SyncEntityType.TODO, TodoDto::class.java, includeDeleted)

    suspend fun <T> fetchChangesSince(
        type: SyncEntityType,
        cursor: RemoteCursor,
        clazz: Class<T>
    ): List<RemoteEnvelope<T>> {
        val query = buildCursorQuery(type.collectionPath, cursor)
        val snap = query.get(Source.SERVER).await()
        return snap.documents.mapNotNull { converter.envelopeFromSnapshot(it, clazz) }
    }

    fun startForegroundListeners(
        cursors: Map<SyncEntityType, RemoteCursor>,
        callbacks: ForegroundPullCallbacks
    ): SyncListenerHandle {
        val registrations = mutableListOf<ListenerRegistration>()

        registrations += attachCollectionListener(
            collectionPath = SyncEntityType.BILL.collectionPath,
            cursor = cursors[SyncEntityType.BILL] ?: RemoteCursor(),
            clazz = BillDto::class.java,
            onBatch = callbacks.onBills,
            onError = callbacks.onError
        )
        registrations += attachCollectionListener(
            collectionPath = SyncEntityType.CUSTOMER.collectionPath,
            cursor = cursors[SyncEntityType.CUSTOMER] ?: RemoteCursor(),
            clazz = CustomerDto::class.java,
            onBatch = callbacks.onCustomers,
            onError = callbacks.onError
        )
        registrations += attachCollectionListener(
            collectionPath = SyncEntityType.PLANT_RATE.collectionPath,
            cursor = cursors[SyncEntityType.PLANT_RATE] ?: RemoteCursor(),
            clazz = PlantRateDto::class.java,
            onBatch = callbacks.onPlantRates,
            onError = callbacks.onError
        )
        registrations += attachCollectionListener(
            collectionPath = SyncEntityType.PAYMENT.collectionPath,
            cursor = cursors[SyncEntityType.PAYMENT] ?: RemoteCursor(),
            clazz = PaymentDto::class.java,
            onBatch = callbacks.onPayments,
            onError = callbacks.onError
        )
        registrations += attachCollectionListener(
            collectionPath = SyncEntityType.NOTE.collectionPath,
            cursor = cursors[SyncEntityType.NOTE] ?: RemoteCursor(),
            clazz = NoteDto::class.java,
            onBatch = callbacks.onNotes,
            onError = callbacks.onError
        )
        registrations += attachCollectionListener(
            collectionPath = SyncEntityType.TODO.collectionPath,
            cursor = cursors[SyncEntityType.TODO] ?: RemoteCursor(),
            clazz = TodoDto::class.java,
            onBatch = callbacks.onTodos,
            onError = callbacks.onError
        )

        registrations += shopSettingsRef().addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) {
                callbacks.onError(err)
                return@addSnapshotListener
            }
            if (snap != null && !snap.metadata.hasPendingWrites()) {
                val env = converter.envelopeFromSnapshot(snap, ShopSettings::class.java)
                if (env != null && env.serverCursor != null) {
                    callbacks.onShopSettings(env)
                }
            }
        }

        registrations += countersRef().addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) {
                callbacks.onError(err)
                return@addSnapshotListener
            }
            if (snap != null && !snap.metadata.hasPendingWrites()) {
                val counters = converter.countersFromSnapshot(snap)
                if (counters != null) {
                    callbacks.onCounters(counters)
                }
            }
        }

        return object : SyncListenerHandle {
            override fun remove() {
                registrations.forEach { reg -> runCatching { reg.remove() } }
                registrations.clear()
            }
        }
    }

    private fun <T> attachCollectionListener(
        collectionPath: String,
        cursor: RemoteCursor,
        clazz: Class<T>,
        onBatch: (List<RemoteEnvelope<T>>) -> Unit,
        onError: (Throwable) -> Unit
    ): ListenerRegistration {
        val query = buildCursorQuery(collectionPath, cursor)
        return query.addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) {
                onError(err)
                return@addSnapshotListener
            }
            if (snap == null) return@addSnapshotListener
            val items = snap.documentChanges.mapNotNull { change ->
                if (change.type == DocumentChange.Type.REMOVED) return@mapNotNull null
                val doc = change.document
                if (doc.metadata.hasPendingWrites()) return@mapNotNull null
                val env = converter.envelopeFromSnapshot(doc, clazz) ?: return@mapNotNull null
                if (env.serverCursor == null) null else env
            }
            if (items.isNotEmpty()) {
                onBatch(items)
            }
        }
    }

    private suspend fun <T> fetchAllFromCollection(
        type: SyncEntityType,
        clazz: Class<T>,
        includeDeleted: Boolean
    ): List<RemoteEnvelope<T>> {
        val snap = firestore.collection(type.collectionPath).get(Source.SERVER).await()
        return snap.documents.mapNotNull { doc ->
            val env = converter.envelopeFromSnapshot(doc, clazz) ?: return@mapNotNull null
            if (!includeDeleted && env.deleted) null else env
        }
    }

    private fun buildCursorQuery(collectionPath: String, cursor: RemoteCursor): Query {
        val base = firestore.collection(collectionPath)
        return if (cursor.isZero) {
            base
        } else {
            val ts = Timestamp(cursor.seconds, cursor.nanoseconds)
            base.whereGreaterThan("serverUpdatedAt", ts)
                .orderBy("serverUpdatedAt", Query.Direction.ASCENDING)
        }
    }

    private fun billRef(id: String): DocumentReference =
        firestore.collection(SyncEntityType.BILL.collectionPath).document(id)

    private fun customerRef(id: String): DocumentReference =
        firestore.collection(SyncEntityType.CUSTOMER.collectionPath).document(id)

    private fun plantRateRef(id: String): DocumentReference =
        firestore.collection(SyncEntityType.PLANT_RATE.collectionPath).document(id)

    private fun paymentRef(id: String): DocumentReference =
        firestore.collection(SyncEntityType.PAYMENT.collectionPath).document(id)

    private fun noteRef(id: String): DocumentReference =
        firestore.collection(SyncEntityType.NOTE.collectionPath).document(id)

    private fun todoRef(id: String): DocumentReference =
        firestore.collection(SyncEntityType.TODO.collectionPath).document(id)

    private fun shopSettingsRef(): DocumentReference =
        firestore.collection(SyncEntityType.SETTINGS.collectionPath).document("shop")

    private fun countersRef(): DocumentReference =
        firestore.collection("meta").document("counters")

    private fun claimRef(series: NumberSeries, number: Long): DocumentReference =
        firestore.collection("claims").document("${series.id}_${number}")

    companion object {
        fun createNoCacheFirestore(): FirebaseFirestore {
            val db = FirebaseFirestore.getInstance()
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
            db.firestoreSettings = settings
            return db
        }

        fun isTransientError(error: Throwable): Boolean {
            val ffe = error as? FirebaseFirestoreException ?: return true
            return when (ffe.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION -> false
                else -> true
            }
        }

        fun mapFirestoreError(error: Throwable): String {
            val ffe = error as? FirebaseFirestoreException
            return when (ffe?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Firestore permission denied. Verify signed-in email matches your Firestore rules."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Session expired. Sign in again to resume sync."
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                    "Firebase daily quota reached. Changes remain safe locally and will sync later."
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "Cannot reach Firebase right now. Changes are saved offline."
                else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Sync failed. Changes remain saved locally."
            }
        }
    }
}

private class FirestoreRemoteTransaction(
    private val tx: Transaction,
    private val db: FirebaseFirestore,
    private val converter: FirestoreMapConverter
) : RemoteTransaction {

    override fun getCounters(): RemoteCounters? {
        val snap: DocumentSnapshot = tx.get(db.collection("meta").document("counters"))
        return converter.countersFromSnapshot(snap)
    }

    override fun getBill(billId: String): RemoteEnvelope<BillDto>? {
        val snap = tx.get(db.collection(SyncEntityType.BILL.collectionPath).document(billId))
        return converter.envelopeFromSnapshot(snap, BillDto::class.java)
    }

    override fun getClaim(series: NumberSeries, number: Long): RemoteClaim? {
        val snap = tx.get(db.collection("claims").document("${series.id}_${number}"))
        return converter.claimFromSnapshot(snap)
    }

    override fun getEntityMeta(entityType: SyncEntityType, docId: String): RemoteEnvelope<*>? {
        val ref = if (entityType == SyncEntityType.SETTINGS) {
            db.collection(SyncEntityType.SETTINGS.collectionPath).document("shop")
        } else {
            db.collection(entityType.collectionPath).document(docId)
        }
        return converter.metaEnvelopeFromSnapshot(tx.get(ref))
    }

    override fun setCounters(counters: RemoteCounters) {
        tx.set(db.collection("meta").document("counters"), converter.countersToMap(counters))
    }

    override fun setBill(billId: String, envelope: RemoteEnvelope<BillDto>) {
        tx.set(
            db.collection(SyncEntityType.BILL.collectionPath).document(billId),
            converter.billToMap(envelope)
        )
    }

    override fun setClaim(claim: RemoteClaim) {
        tx.set(
            db.collection("claims").document(claim.claimDocId),
            converter.claimToMap(claim)
        )
    }

    override fun setCustomer(id: String, envelope: RemoteEnvelope<CustomerDto>) {
        tx.set(
            db.collection(SyncEntityType.CUSTOMER.collectionPath).document(id),
            converter.customerToMap(envelope)
        )
    }

    override fun setPlantRate(id: String, envelope: RemoteEnvelope<PlantRateDto>) {
        tx.set(
            db.collection(SyncEntityType.PLANT_RATE.collectionPath).document(id),
            converter.plantRateToMap(envelope)
        )
    }

    override fun setPayment(id: String, envelope: RemoteEnvelope<PaymentDto>) {
        tx.set(
            db.collection(SyncEntityType.PAYMENT.collectionPath).document(id),
            converter.paymentToMap(envelope)
        )
    }

    override fun setNote(id: String, envelope: RemoteEnvelope<NoteDto>) {
        tx.set(
            db.collection(SyncEntityType.NOTE.collectionPath).document(id),
            converter.noteToMap(envelope)
        )
    }

    override fun setTodo(id: String, envelope: RemoteEnvelope<TodoDto>) {
        tx.set(
            db.collection(SyncEntityType.TODO.collectionPath).document(id),
            converter.todoToMap(envelope)
        )
    }

    override fun setShopSettings(envelope: RemoteEnvelope<ShopSettings>) {
        tx.set(
            db.collection(SyncEntityType.SETTINGS.collectionPath).document("shop"),
            converter.shopSettingsToMap(envelope)
        )
    }
}
