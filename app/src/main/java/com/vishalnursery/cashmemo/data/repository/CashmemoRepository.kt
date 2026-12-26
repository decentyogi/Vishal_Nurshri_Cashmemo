package com.vishalnursery.cashmemo.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.vishalnursery.cashmemo.data.local.CashmemoDatabase
import com.vishalnursery.cashmemo.data.local.SettingsDataStore
import com.vishalnursery.cashmemo.data.local.entity.CustomerPhotoEntity
import com.vishalnursery.cashmemo.data.remote.DynamicBaseUrlClient
import com.vishalnursery.cashmemo.data.remote.dto.BackupPayloadDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentRequestDto
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import com.vishalnursery.cashmemo.domain.model.PaymentAllocation
import com.vishalnursery.cashmemo.domain.model.PlantRate
import com.vishalnursery.cashmemo.domain.model.round2
import com.vishalnursery.cashmemo.domain.sync.CentralSyncHooks
import com.vishalnursery.cashmemo.domain.util.BillPagination
import com.vishalnursery.cashmemo.domain.util.CustomerLedgerCalculator
import com.vishalnursery.cashmemo.domain.util.CustomerMatcher
import com.vishalnursery.cashmemo.domain.util.CustomerPhotoCodec
import com.vishalnursery.cashmemo.domain.util.PaymentAllocator
import com.vishalnursery.cashmemo.domain.util.PlantNameMatcher
import com.vishalnursery.cashmemo.domain.util.RollForward
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

enum class PlantRateImportPolicy(val label: String) {
    ADD_NEW_AND_UPDATE_EXISTING("Add New + Update Existing"),
    ADD_NEW_ONLY("Add New Only (Keep Existing)"),
    REPLACE_ALL("Replace All Plant Rates")
}

data class PlantRateImportSummary(
    val addedCount: Int,
    val updatedCount: Int,
    val unchangedCount: Int
)

/**
 * Offline-first repository combining Room, Jetpack DataStore, and optional Flask REST sync.
 */
class CashmemoRepository(
    private val database: CashmemoDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val context: Context,
    private val syncHooks: CentralSyncHooks? = null
) {
    private val memoDao = database.memoDao()
    private val customerDao = database.customerDao()
    private val customerPhotoDao = database.customerPhotoDao()
    private val rateDao = database.plantRateDao()
    private val paymentDao = database.paymentDao()
    private val noteDao = database.noteDao()
    private val todoDao = database.todoDao()
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    val syncManager: SyncManager = SyncManager(context, database, settingsDataStore)

    val memosFlow: Flow<List<CashMemo>> = combine(
        memoDao.observeAllMemos(),
        paymentDao.observeAllAllocations()
    ) { memos, allocations ->
        val laterPaidByMemo = allocations
            .groupBy { it.memoId }
            .mapValues { (_, list) -> round2(list.sumOf { it.amount }) }
        memos.map { it.toDomain(laterPaid = laterPaidByMemo[it.memo.id] ?: 0.0) }
    }

    val paymentsFlow: Flow<List<CustomerPayment>> =
        paymentDao.observeAllPayments().map { list -> list.map { it.toDomain() } }

    val ordersFlow: Flow<List<CashMemo>> =
        memoDao.observeOrders().map { list -> list.map { it.toDomain() } }

    val customersFlow: Flow<List<CustomerProfile>> =
        customerDao.observeAllCustomers().map { list -> list.map { it.toDomain() } }

    val customerPhotoMetasFlow: Flow<Map<String, Long>> =
        customerPhotoDao.observeAllPhotoMeta().map { list ->
            list.associate { it.customerId to it.updatedAt }
        }

    suspend fun getCustomerPhotoBytes(customerId: String): ByteArray? = withContext(Dispatchers.IO) {
        customerPhotoDao.getPhoto(customerId)?.imageBytes
    }

    suspend fun setCustomerPhoto(customerId: String, imageBytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            customerDao.getCustomerById(customerId) ?: error("Customer not found")
            require(CustomerPhotoCodec.hasValidImageBytesHeader(imageBytes)) {
                "Invalid or oversized customer photo"
            }
            val now = System.currentTimeMillis()
            customerPhotoDao.upsertPhoto(
                CustomerPhotoEntity(
                    customerId = customerId,
                    imageBytes = imageBytes,
                    updatedAt = now
                )
            )
            syncHooks?.onCustomerSaved(customerId, now)
            Unit
        }
    }

    suspend fun removeCustomerPhoto(customerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            customerDao.getCustomerById(customerId) ?: error("Customer not found")
            val now = System.currentTimeMillis()
            customerPhotoDao.deletePhoto(customerId)
            syncHooks?.onCustomerSaved(customerId, now)
            Unit
        }
    }

    val plantRatesFlow: Flow<List<PlantRate>> =
        rateDao.observeAllRates().map { list -> list.map { it.toDomain() } }

    val settingsFlow: Flow<BusinessSettings> = settingsDataStore.settingsFlow

    suspend fun getSettingsOnce(): BusinessSettings = settingsDataStore.getSettingsOnce()

    suspend fun getMemoById(id: String): CashMemo? = withContext(Dispatchers.IO) {
        memoDao.getMemoById(id)?.toDomain()
    }

    suspend fun linkDeliveredOrderForMemo(orderId: String, memoId: String) = withContext(Dispatchers.IO) {
        val orderEntity = memoDao.getMemoById(orderId)?.memo ?: return@withContext
        if (orderEntity.memoType == MemoType.ORDER.wireValue) {
            val now = System.currentTimeMillis()
            memoDao.insertMemo(
                orderEntity.copy(
                    orderStatus = OrderStatus.DELIVERED.wireValue,
                    linkedMemoId = memoId,
                    updatedAt = now
                )
            )
            memoDao.getMemoById(orderId)?.toDomain()?.let { ord ->
                syncHooks?.onBillSaved(
                    memo = ord,
                    isNewBill = false,
                    numberChanged = false,
                    timestamp = now
                )
            }
        }
    }

    suspend fun saveSettings(settings: BusinessSettings): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            settingsDataStore.saveSettings(settings)
            syncHooks?.onShopSettingsSaved(settings, System.currentTimeMillis())
            val api = if (settings.autoSyncEnabled) {
                DynamicBaseUrlClient.getService(settings.serverBaseUrl)
            } else null
            api?.let {
                runCatching { it.saveSettings(settings.toDto()) }
            }
            Unit
        }
    }

    suspend fun saveMemo(memo: CashMemo, linkedOrderId: String? = null): Result<CashMemo> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            if (memo.isOrder) {
                val previousOrder = memoDao.getMemoById(memo.id)?.toDomain()
                val cleanOrder = memo.copy(
                    memoType = MemoType.ORDER,
                    previousDues = 0.0,
                    updatedAt = now
                )
                memoDao.upsertMemoWithItems(cleanOrder.toEntity(), cleanOrder.toItemEntities())
                settingsDataStore.incrementNextOrderIfNeeded(cleanOrder.memoNumber)
                syncHooks?.onBillSaved(
                    memo = cleanOrder,
                    isNewBill = previousOrder == null,
                    numberChanged = previousOrder != null && previousOrder.memoNumber != cleanOrder.memoNumber,
                    timestamp = now
                )
                return@runCatching cleanOrder
            }

            val cleanMemo = memo.copy(
                memoType = MemoType.CASH,
                updatedAt = now,
                paymentStatusNote = if (memo.balanceDue > 0.009) {
                    memo.paymentStatusNote.ifBlank { "Carry Forward" }
                } else {
                    "Fully Paid"
                }
            )
            val previousVersion = memoDao.getMemoById(cleanMemo.id)?.toDomain()

            memoDao.upsertMemoWithItems(cleanMemo.toEntity(), cleanMemo.toItemEntities())
            settingsDataStore.incrementNextMemoIfNeeded(cleanMemo.memoNumber)

            var updatedLinkedOrder: CashMemo? = null
            if (!linkedOrderId.isNullOrBlank()) {
                val orderEntity = memoDao.getMemoById(linkedOrderId)?.memo
                if (orderEntity != null && orderEntity.memoType == MemoType.ORDER.wireValue) {
                    memoDao.insertMemo(
                        orderEntity.copy(
                            orderStatus = OrderStatus.DELIVERED.wireValue,
                            linkedMemoId = cleanMemo.id,
                            updatedAt = now
                        )
                    )
                    updatedLinkedOrder = memoDao.getMemoById(linkedOrderId)?.toDomain()
                }
            }

            syncHooks?.onBillSaved(
                memo = cleanMemo,
                isNewBill = previousVersion == null,
                numberChanged = previousVersion != null && previousVersion.memoNumber != cleanMemo.memoNumber,
                timestamp = now
            )
            updatedLinkedOrder?.let { ord ->
                syncHooks?.onBillSaved(
                    memo = ord,
                    isNewBill = false,
                    numberChanged = false,
                    timestamp = now
                )
            }

            reconcileCustomerFromMemos(cleanMemo.customerName, cleanMemo.customerMobile, cleanMemo.customerAddress)
            if (previousVersion != null &&
                !sameCustomerKey(previousVersion.customerName, previousVersion.customerMobile, cleanMemo.customerName, cleanMemo.customerMobile)
            ) {
                reconcileCustomerFromMemos(previousVersion.customerName, previousVersion.customerMobile, previousVersion.customerAddress)
            }

            val settings = settingsDataStore.getSettingsOnce()
            var finalMemo = cleanMemo
            if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
                val synced = runCatching {
                    DynamicBaseUrlClient.getService(settings.serverBaseUrl)?.saveBill(cleanMemo.toDto())
                }.isSuccess
                if (synced) {
                    memoDao.markSynced(cleanMemo.id, true)
                    finalMemo = cleanMemo.copy(isSynced = true)
                }
            }
            finalMemo
        }
    }

    suspend fun updateOrderStatus(orderId: String, status: OrderStatus): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val entity = memoDao.getMemoById(orderId)?.memo ?: error("Order not found")
            val updated = entity.copy(
                orderStatus = status.wireValue,
                linkedMemoId = if (status == OrderStatus.PENDING) "" else entity.linkedMemoId,
                updatedAt = now
            )
            memoDao.insertMemo(updated)
            memoDao.getMemoById(orderId)?.toDomain()?.let { ord ->
                syncHooks?.onBillSaved(
                    memo = ord,
                    isNewBill = false,
                    numberChanged = false,
                    timestamp = now
                )
            }
            Unit
        }
    }

    suspend fun deleteMemo(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existingMemo = memoDao.getMemoById(id)?.toDomain()
        if (existingMemo != null && existingMemo.isOrder) {
            memoDao.deleteMemoById(id)
            syncHooks?.onBillDeleted(id, now)
            return@withContext
        }
        val linkedOrders = memoDao.getOrdersByLinkedMemoId(id)
        val revertedOrderIds = mutableListOf<String>()
        if (linkedOrders.isNotEmpty()) {
            for (ord in linkedOrders) {
                memoDao.insertMemo(
                    ord.memo.copy(
                        orderStatus = OrderStatus.PENDING.wireValue,
                        linkedMemoId = "",
                        updatedAt = now
                    )
                )
                revertedOrderIds += ord.memo.id
            }
        }
        paymentDao.deleteAllocationsForMemo(id)
        memoDao.deleteMemoById(id)
        revertedOrderIds.forEach { ordId ->
            memoDao.getMemoById(ordId)?.toDomain()?.let { ord ->
                syncHooks?.onBillSaved(
                    memo = ord,
                    isNewBill = false,
                    numberChanged = false,
                    timestamp = now
                )
            }
        }
        syncHooks?.onBillDeleted(id, now)
        if (existingMemo != null) {
            reconcileCustomerFromMemos(existingMemo.customerName, existingMemo.customerMobile, existingMemo.customerAddress)
        }
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
            runCatching { DynamicBaseUrlClient.getService(settings.serverBaseUrl)?.deleteBill(id) }
        }
    }

    suspend fun saveCustomer(customer: CustomerProfile) = withContext(Dispatchers.IO) {
        customerDao.upsertCustomer(customer.toEntity())
        syncHooks?.onCustomerSaved(customer.id, System.currentTimeMillis())
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
            runCatching { DynamicBaseUrlClient.getService(settings.serverBaseUrl)?.saveCustomer(customer.toDto()) }
        }
    }

    suspend fun recordCustomerPayment(
        customerId: String,
        amountPaid: Double,
        promiseNote: String = "Carry Forward",
        method: String = "Cash",
        date: String = CashMemo.todayFormatted(),
        selectedMemoIds: Set<String>? = null,
        paymentId: String? = null
    ): Result<CustomerPayment> = withContext(Dispatchers.IO) {
        runCatching {
            val customer = customerDao.getCustomerById(customerId)?.toDomain()
                ?: error("Customer not found")
            val resolvedPaymentId = paymentId?.trim()?.takeIf { it.isNotEmpty() }
                ?: "pay_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
            paymentDao.getPaymentById(resolvedPaymentId)?.toDomain()?.let { existingPayment ->
                return@runCatching existingPayment
            }
            val cleanAmount = round2(max(0.0, amountPaid))
            require(cleanAmount > 0.009) { "Payment amount must be greater than zero" }

            val laterPaidByMemo = paymentDao.getAllAllocationsOnce()
                .groupBy { it.memoId }
                .mapValues { (_, list) -> round2(list.sumOf { it.amount }) }
            val customerMemos = memoDao.getAllMemosOnce()
                .map { it.toDomain(laterPaid = laterPaidByMemo[it.memo.id] ?: 0.0) }
                .filter { matchesCustomer(it.customerName, it.customerMobile, customer) }
            val openBills = PaymentAllocator.findOpenBills(customerMemos)
            val targetBills = if (selectedMemoIds != null) {
                openBills.filter { it.id in selectedMemoIds }
            } else {
                openBills
            }
            val allocResult = PaymentAllocator.allocate(targetBills, cleanAmount)
            val now = System.currentTimeMillis()
            val payment = CustomerPayment(
                id = resolvedPaymentId,
                customerId = customer.id,
                customerName = customer.name,
                customerMobile = customer.phoneNumber,
                amount = cleanAmount,
                method = method.ifBlank { "Cash" },
                note = promiseNote.trim(),
                date = date.ifBlank { CashMemo.todayFormatted() },
                createdAt = now,
                allocations = allocResult.allocations.mapIndexed { idx, share ->
                    PaymentAllocation(
                        id = "alloc_${now}_${idx}_${java.util.UUID.randomUUID().toString().take(6)}",
                        paymentId = resolvedPaymentId,
                        memoId = share.memoId,
                        amount = share.amount
                    )
                }
            )
            paymentDao.upsertPaymentWithAllocations(payment.toEntity(), payment.toAllocationEntities())
            reconcileMatchedCustomer(customer, customer.name, customer.phoneNumber, customer.address)
            syncHooks?.onPaymentSaved(payment.id, now)

            val settings = settingsDataStore.getSettingsOnce()
            if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
                runCatching {
                    DynamicBaseUrlClient.getService(settings.serverBaseUrl)
                        ?.recordCustomerPayment(customerId, PaymentRequestDto(cleanAmount, promiseNote))
                }
            }
            payment
        }
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = paymentDao.getPaymentById(paymentId)?.toDomain() ?: return@runCatching
            paymentDao.deletePaymentById(paymentId)
            syncHooks?.onPaymentDeleted(paymentId, System.currentTimeMillis())
            val allCustomers = customerDao.getAllCustomersOnce().map { it.toDomain() }
            val matched = allCustomers.firstOrNull { it.id == existing.customerId }
                ?: CustomerMatcher.findMatch(allCustomers, existing.customerName, existing.customerMobile)
            if (matched != null) {
                reconcileMatchedCustomer(matched, matched.name, matched.phoneNumber, matched.address)
            }
        }
    }

    suspend fun recalculateCustomerFromBills(customerId: String): Result<CustomerProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val matched = customerDao.getCustomerById(customerId)?.toDomain()
                ?: error("Customer not found")
            reconcileMatchedCustomer(matched, matched.name, matched.phoneNumber, matched.address)
            customerDao.getCustomerById(customerId)?.toDomain() ?: matched
        }
    }

    suspend fun deleteCustomer(id: String) = withContext(Dispatchers.IO) {
        customerDao.deleteCustomerById(id)
        customerPhotoDao.deletePhoto(id)
        syncHooks?.onCustomerDeleted(id, System.currentTimeMillis())
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
            runCatching { DynamicBaseUrlClient.getService(settings.serverBaseUrl)?.deleteCustomer(id) }
        }
    }

    suspend fun savePlantRate(rate: PlantRate) = withContext(Dispatchers.IO) {
        val cleanRate = rate.copy(updatedAt = System.currentTimeMillis())
        rateDao.upsertRate(cleanRate.toEntity())
        syncHooks?.onPlantRateSaved(cleanRate.id, cleanRate.updatedAt)
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
            runCatching { DynamicBaseUrlClient.getService(settings.serverBaseUrl)?.saveRate(cleanRate.toDto()) }
        }
    }

    suspend fun deletePlantRate(id: String) = withContext(Dispatchers.IO) {
        rateDao.deleteRateById(id)
        syncHooks?.onPlantRateDeleted(id, System.currentTimeMillis())
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
            runCatching { DynamicBaseUrlClient.getService(settings.serverBaseUrl)?.deleteRate(id) }
        }
    }

    suspend fun exportPlantRatesJson(): String = withContext(Dispatchers.IO) {
        val rates = rateDao.getAllRatesOnce().map { it.toDomain() }
        gson.toJson(rates)
    }

    suspend fun exportPlantRatesCsv(): String = withContext(Dispatchers.IO) {
        val rates = rateDao.getAllRatesOnce().map { it.toDomain() }
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM so Excel opens Hindi characters properly
        sb.appendLine("PlantName,Category,RetailPrice,WholesalePrice")
        for (r in rates) {
            sb.appendLine("${escapeCsvCell(r.name)},${escapeCsvCell(r.category)},${r.retailPrice},${r.wholesalePrice}")
        }
        sb.toString()
    }

    suspend fun importPlantRates(
        rows: List<PlantRate>,
        policy: PlantRateImportPolicy
    ): Result<PlantRateImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val existing = rateDao.getAllRatesOnce().map { it.toDomain() }
            var added = 0
            var updated = 0
            var unchanged = 0

            val savedIds = mutableListOf<String>()
            val deletedIds = mutableListOf<String>()

            when (policy) {
                PlantRateImportPolicy.REPLACE_ALL -> {
                    rateDao.deleteAllRates()
                    val entities = rows.map { it.copy(updatedAt = now).toEntity() }
                    rateDao.upsertAll(entities)
                    val newIds = entities.mapTo(hashSetOf()) { it.id }
                    existing.filter { it.id !in newIds }.forEach { deletedIds += it.id }
                    entities.forEach { savedIds += it.id }
                    added = entities.size
                }
                PlantRateImportPolicy.ADD_NEW_AND_UPDATE_EXISTING -> {
                    for (row in rows) {
                        val match = existing.firstOrNull { PlantNameMatcher.matches(it.name, row.name) }
                        if (match != null) {
                            val pricesEqual = match.retailPrice == row.retailPrice && match.wholesalePrice == row.wholesalePrice
                            if (pricesEqual) {
                                unchanged++
                            } else {
                                val cat = if (match.category.isBlank() && row.category.isNotBlank()) row.category else match.category
                                val updatedRate = match.copy(
                                    retailPrice = row.retailPrice,
                                    wholesalePrice = row.wholesalePrice,
                                    category = cat,
                                    updatedAt = now
                                )
                                rateDao.upsertRate(updatedRate.toEntity())
                                savedIds += updatedRate.id
                                updated++
                            }
                        } else {
                            val addedRate = row.copy(updatedAt = now)
                            rateDao.upsertRate(addedRate.toEntity())
                            savedIds += addedRate.id
                            added++
                        }
                    }
                }
                PlantRateImportPolicy.ADD_NEW_ONLY -> {
                    for (row in rows) {
                        val match = existing.firstOrNull { PlantNameMatcher.matches(it.name, row.name) }
                        if (match == null) {
                            val addedRate = row.copy(updatedAt = now)
                            rateDao.upsertRate(addedRate.toEntity())
                            savedIds += addedRate.id
                            added++
                        } else {
                            unchanged++
                        }
                    }
                }
            }
            deletedIds.forEach { id -> syncHooks?.onPlantRateDeleted(id, now) }
            savedIds.forEach { id -> syncHooks?.onPlantRateSaved(id, now) }
            PlantRateImportSummary(added, updated, unchanged)
        }
    }

    /**
     * Bidirectional sync delegated to SyncManager.
     */
    suspend fun syncWithBackend(serverUrlOverride: String? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = settingsDataStore.getSettingsOnce()
            val targetUrl = serverUrlOverride ?: settings.serverBaseUrl
            require(targetUrl.isNotBlank()) { "Enter a valid server URL" }
            val scopes = SyncScopes(syncBills = true, syncCustomers = true, syncRates = true, syncSettings = false)
            val summary = syncManager.executeSync(SyncMode.BOTH_WAYS, scopes, targetUrl) {}.getOrThrow()
            summary.message
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSettingsOnce()
        val photosByCustomerId = customerPhotoDao.getAllPhotosOnce().associateBy { it.customerId }
        val memos = memoDao.getEverythingOnce().map { it.toDomain().toDto() }
        val customers = customerDao.getAllCustomersOnce().map { c ->
            val photoB64 = photosByCustomerId[c.id]?.imageBytes
                ?.takeIf { CustomerPhotoCodec.hasValidImageBytesHeader(it) }
                ?.let { CustomerPhotoCodec.encodeBase64(it) }
            c.toDomain().toDto().copy(photoBase64 = photoB64)
        }
        val rates = rateDao.getAllRatesOnce().map { it.toDomain().toDto() }
        val payments = paymentDao.getAllPaymentsOnce().map { it.toDomain().toDto() }
        val notes = noteDao.getAllNotesOnce().map { it.toDomain().toDto() }
        val todos = todoDao.getAllTodosOnce().map { it.toDomain().toDto() }
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val payload = BackupPayloadDto(
            version = 7,
            appName = "Vishal_Nurshri_Cashmemo",
            exportDate = isoFormatter.format(Date()),
            settings = settings.toDto(),
            bills = memos,
            customers = customers,
            rates = rates,
            payments = payments,
            notes = notes,
            todos = todos
        )
        gson.toJson(payload)
    }

    suspend fun importBackupJson(json: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = parseValidatedBackupJson(gson, json)
            val importedMemos = payload.bills.orSafeNonNull().map { it.toDomain(synced = false) }
            val rawCustomerDtos = payload.customers.orSafeNonNull()
            val importedCustomers = rawCustomerDtos.map { it.toDomain().toEntity() }
            val importTimeMs = System.currentTimeMillis()
            val importedPhotos = rawCustomerDtos.mapIndexedNotNull { index, dto ->
                val targetId = importedCustomers[index].id
                CustomerPhotoCodec.decodeValidSyncedPhotoBytes(dto.photoBase64)?.let { bytes ->
                    CustomerPhotoEntity(
                        customerId = targetId,
                        imageBytes = bytes,
                        updatedAt = importTimeMs
                    )
                }
            }
            val importedRates = payload.rates.orSafeNonNull().map { it.toDomain().toEntity() }
            val importedPayments = payload.payments.orSafeNonNull().map { it.toDomain() }
            val importedNotes = payload.notes.orSafeNonNull().map { it.toDomain().toEntity() }
            val importedTodos = payload.todos.orSafeNonNull().map { it.toDomain().toEntity() }

            database.withTransaction {
                for (m in importedMemos) {
                    memoDao.upsertMemoWithItems(m.toEntity(), m.toItemEntities())
                }
                if (importedCustomers.isNotEmpty()) {
                    customerDao.upsertAll(importedCustomers)
                }
                if (importedPhotos.isNotEmpty()) {
                    customerPhotoDao.upsertAll(importedPhotos)
                }
                if (importedRates.isNotEmpty()) {
                    rateDao.upsertAll(importedRates)
                }
                for (p in importedPayments) {
                    paymentDao.upsertPaymentWithAllocations(p.toEntity(), p.toAllocationEntities())
                }
                if (importedNotes.isNotEmpty()) {
                    noteDao.upsertAll(importedNotes)
                }
                if (importedTodos.isNotEmpty()) {
                    todoDao.upsertAll(importedTodos)
                }
                reconcileAllInconsistentCustomersLocked()
            }

            val currentSettings = settingsDataStore.getSettingsOnce()
            payload.settings?.let {
                settingsDataStore.saveSettings(it.mergeInto(currentSettings))
            }
            var maxCashImported = 0
            var maxOrderImported = 0
            for (m in importedMemos) {
                val num = m.memoNumber.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (m.isOrder) {
                    if (num > maxOrderImported) maxOrderImported = num
                } else {
                    if (num > maxCashImported) maxCashImported = num
                }
            }
            if (maxCashImported > 0) {
                settingsDataStore.incrementNextMemoIfNeeded(maxCashImported.toString())
            }
            if (maxOrderImported > 0) {
                settingsDataStore.incrementNextOrderIfNeeded(maxOrderImported.toString())
            }

            if (syncHooks?.isEnabledSync() == true) {
                val now = System.currentTimeMillis()
                payload.settings?.let {
                    syncHooks.onShopSettingsSaved(settingsDataStore.getSettingsOnce(), now)
                }
                importedMemos.forEach { memo ->
                    syncHooks.onBillSaved(
                        memo = memo,
                        isNewBill = true,
                        numberChanged = false,
                        timestamp = now
                    )
                }
                importedCustomers.forEach { customer -> syncHooks.onCustomerSaved(customer.id, now) }
                importedRates.forEach { rate -> syncHooks.onPlantRateSaved(rate.id, now) }
                importedPayments.forEach { payment -> syncHooks.onPaymentSaved(payment.id, now) }
                importedNotes.forEach { note -> syncHooks.onNoteSaved(note.id, now) }
                importedTodos.forEach { todo -> syncHooks.onTodoSaved(todo.id, now) }
            }
            "Imported ${importedMemos.size} memos, ${importedCustomers.size} customers, ${importedRates.size} rates, ${importedPayments.size} payments, ${importedNotes.size} notes, ${importedTodos.size} tasks"
        }
    }

    suspend fun exportMemosCsv(): String = withContext(Dispatchers.IO) {
        val laterPaidByMemo = paymentDao.getAllAllocationsOnce()
            .groupBy { it.memoId }
            .mapValues { (_, list) -> round2(list.sumOf { it.amount }) }
        val memos = memoDao.getAllMemosOnce().map {
            it.toDomain(laterPaid = laterPaidByMemo[it.memo.id] ?: 0.0)
        }
        val customers = customerDao.getAllCustomersOnce().map { it.toDomain() }
        val rollForwardTargets = RollForward.computeAcrossMemos(memos, customers)
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM so Excel opens Hindi characters properly
        sb.appendLine("MemoNumber,Date,CustomerName,Mobile,Address,Subtotal,Discount,Tax,PreviousDues,GrandTotal,PaidAmount,BalanceDue,PaymentMethod,Status")
        for (m in memos) {
            val carriedTarget = rollForwardTargets[m.id]
            val effectiveDue = if (carriedTarget != null) 0.0 else m.effectiveDue
            val effectiveStatus = when {
                carriedTarget != null -> "Carried To #${carriedTarget.carriedByMemoNumber}"
                m.hasEffectivePendingDue -> m.paymentStatusNote
                else -> "Fully Paid"
            }
            sb.appendLine(
                listOf(
                    escapeCsvCell(m.memoNumber),
                    escapeCsvCell(m.date),
                    escapeCsvCell(m.customerName),
                    escapeCsvCell(m.customerMobile),
                    escapeCsvCell(m.customerAddress),
                    m.subtotal.toString(),
                    m.discount.toString(),
                    m.taxAmount.toString(),
                    m.previousDues.toString(),
                    m.grandTotal.toString(),
                    m.effectivePaid.toString(),
                    effectiveDue.toString(),
                    escapeCsvCell(m.paymentMethod),
                    escapeCsvCell(effectiveStatus)
                ).joinToString(",")
            )
        }
        sb.toString()
    }

    suspend fun addRegularCustomer(
        name: String,
        phone: String,
        address: String
    ): CustomerProfile = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanAddress = address.trim()
        val existing = customerDao.getAllCustomersOnce().map { it.toDomain() }
        val matched = CustomerMatcher.findMatch(existing, cleanName, cleanPhone)
        if (matched != null) {
            return@withContext matched
        }

        val now = System.currentTimeMillis()
        val newCustomer = CustomerProfile(
            name = cleanName.ifEmpty { "Customer ($cleanPhone)" },
            phoneNumber = cleanPhone,
            address = cleanAddress,
            outstandingBalance = 0.0,
            totalPurchased = 0.0,
            totalPaid = 0.0,
            lastPromiseNote = "Fully Paid",
            lastTransactionAt = now,
            createdAt = now
        )
        customerDao.upsertCustomer(newCustomer.toEntity())
        reconcileCustomerFromMemos(newCustomer.name, newCustomer.phoneNumber, newCustomer.address)

        val finalProfile = customerDao.getCustomerById(newCustomer.id)?.toDomain() ?: newCustomer
        syncHooks?.onCustomerSaved(finalProfile.id, System.currentTimeMillis())

        val settings = settingsDataStore.getSettingsOnce()
        if (settings.autoSyncEnabled && settings.serverBaseUrl.isNotBlank()) {
            runCatching {
                DynamicBaseUrlClient.getService(settings.serverBaseUrl)?.saveCustomer(finalProfile.toDto())
            }
        }
        finalProfile
    }

    private fun sameCustomerKey(nameA: String, phoneA: String, nameB: String, phoneB: String): Boolean {
        return CustomerMatcher.matches(nameA, phoneA, nameB, phoneB)
    }

    private fun matchesCustomer(rawName: String, rawPhone: String, customer: CustomerProfile): Boolean {
        return CustomerMatcher.matches(rawName, rawPhone, customer.name, customer.phoneNumber)
    }

    private suspend fun reconcileCustomerFromMemos(rawName: String, rawPhone: String, rawAddress: String) {
        val name = rawName.trim()
        val phone = rawPhone.trim()
        if (name.isEmpty() && phone.isEmpty()) return

        val allCustomers = customerDao.getAllCustomersOnce().map { it.toDomain() }
        val matchedCustomer = CustomerMatcher.findMatch(allCustomers, name, phone) ?: return
        reconcileMatchedCustomer(matchedCustomer, name, phone, rawAddress)
    }

    private suspend fun reconcileMatchedCustomer(
        matchedCustomer: CustomerProfile,
        rawName: String,
        rawPhone: String,
        rawAddress: String
    ) {
        val name = rawName.trim()
        val phone = rawPhone.trim()
        val customerMemos = memoDao.getAllMemosOnce()
            .map { it.toDomain() }
            .filter { m -> matchesCustomer(m.customerName, m.customerMobile, matchedCustomer) }
        val customerPayments = paymentDao.getAllPaymentsOnce()
            .map { it.toDomain() }
            .filter { p ->
                p.customerId == matchedCustomer.id ||
                    matchesCustomer(p.customerName, p.customerMobile, matchedCustomer)
            }

        if (customerMemos.isEmpty() && customerPayments.isEmpty()) {
            customerDao.upsertCustomer(
                matchedCustomer.copy(
                    name = name.ifEmpty { matchedCustomer.name },
                    phoneNumber = phone.ifEmpty { matchedCustomer.phoneNumber },
                    address = rawAddress.trim().ifEmpty { matchedCustomer.address },
                    outstandingBalance = 0.0,
                    totalPurchased = 0.0,
                    totalPaid = 0.0,
                    lastPromiseNote = "Fully Paid",
                    lastTransactionAt = matchedCustomer.lastTransactionAt
                ).toEntity()
            )
            return
        }

        val summary = CustomerLedgerCalculator.calculate(customerMemos, customerPayments)
        customerDao.upsertCustomer(
            matchedCustomer.copy(
                name = name.ifEmpty { matchedCustomer.name },
                phoneNumber = phone.ifEmpty { matchedCustomer.phoneNumber },
                address = rawAddress.trim().ifEmpty { matchedCustomer.address },
                outstandingBalance = summary.outstanding,
                totalPurchased = summary.totalPurchased,
                totalPaid = summary.totalPaid,
                lastPromiseNote = summary.lastStatusNote,
                lastTransactionAt = if (summary.lastTransactionAt > 0L) summary.lastTransactionAt else matchedCustomer.lastTransactionAt
            ).toEntity()
        )
    }

    /**
     * Repairs any customer ledger rows whose stored summary numbers or status note
     * are inconsistent with the shared carry-forward & Billed - Paid == Outstanding rules.
     */
    suspend fun reconcileInconsistentCustomersOnce() = withContext(Dispatchers.IO) {
        database.withTransaction {
            reconcileAllInconsistentCustomersLocked()
        }
    }

    private suspend fun reconcileAllInconsistentCustomersLocked() {
        val customers = customerDao.getAllCustomersOnce().map { it.toDomain() }
        if (customers.isEmpty()) return
        val needCheck = customers.any { c ->
            val expectedPaid = round2(max(0.0, c.totalPurchased - c.outstandingBalance))
            val paidMismatch = kotlin.math.abs(expectedPaid - round2(c.totalPaid)) > 0.009
            val noteMismatch = (c.outstandingBalance > 0.009 && c.lastPromiseNote.equals("Fully Paid", ignoreCase = true)) ||
                (c.outstandingBalance <= 0.009 && !c.lastPromiseNote.equals("Fully Paid", ignoreCase = true))
            c.totalPaid > c.totalPurchased + 0.009 || paidMismatch || noteMismatch
        }
        if (!needCheck) return

        val allMemos = memoDao.getAllMemosOnce().map { it.toDomain() }
        val allPayments = paymentDao.getAllPaymentsOnce().map { it.toDomain() }
        if (allMemos.isEmpty() && allPayments.isEmpty()) return

        for (customer in customers) {
            val custMemos = allMemos.filter { matchesCustomer(it.customerName, it.customerMobile, customer) }
            val custPayments = allPayments.filter { p ->
                p.customerId == customer.id || matchesCustomer(p.customerName, p.customerMobile, customer)
            }
            if (custMemos.isEmpty() && custPayments.isEmpty()) continue
            val summary = CustomerLedgerCalculator.calculate(custMemos, custPayments)
            val changed = kotlin.math.abs(summary.outstanding - round2(customer.outstandingBalance)) > 0.009 ||
                kotlin.math.abs(summary.totalPurchased - round2(customer.totalPurchased)) > 0.009 ||
                kotlin.math.abs(summary.totalPaid - round2(customer.totalPaid)) > 0.009 ||
                summary.lastStatusNote != customer.lastPromiseNote
            if (changed) {
                customerDao.upsertCustomer(
                    customer.copy(
                        outstandingBalance = summary.outstanding,
                        totalPurchased = summary.totalPurchased,
                        totalPaid = summary.totalPaid,
                        lastPromiseNote = summary.lastStatusNote,
                        lastTransactionAt = if (summary.lastTransactionAt > 0L) {
                            summary.lastTransactionAt
                        } else {
                            customer.lastTransactionAt
                        }
                    ).toEntity()
                )
            }
        }
    }
}

internal fun escapeCsvCell(value: String): String {
    val formulaStarters = charArrayOf('=', '+', '-', '@', '\t', '\r')
    val first = value.firstOrNull()
    val trimmedFirst = value.trimStart().firstOrNull()
    val needsPrefix = (first != null && first in formulaStarters) ||
        (trimmedFirst != null && trimmedFirst in formulaStarters)
    val safe = if (needsPrefix) "'$value" else value
    return "\"${safe.replace("\"", "\"\"")}\""
}

internal fun <T : Any> List<T>?.orSafeNonNull(): List<T> =
    this?.filter {
        @Suppress("SENSELESS_COMPARISON")
        (it != null)
    }.orEmpty()

internal fun parseValidatedBackupJson(gson: Gson, json: String): BackupPayloadDto {
    require(json.isNotBlank()) { "Backup file is empty" }
    val element = runCatching { JsonParser.parseString(json) }
        .getOrElse { throw IllegalArgumentException("Invalid backup JSON format", it) }
    val obj = element.takeIf { it.isJsonObject }?.asJsonObject
        ?: throw IllegalArgumentException("Invalid backup JSON: expected a JSON object")
    val knownKeys = listOf("settings", "bills", "customers", "rates", "payments", "notes", "todos")
    require(knownKeys.any { obj.has(it) }) { "Unrecognized backup file: missing data sections" }
    sanitizeImportedSettingsJson(obj)
    return gson.fromJson(obj, BackupPayloadDto::class.java)
        ?: throw IllegalArgumentException("Invalid backup JSON payload")
}

private fun sanitizeImportedSettingsJson(root: JsonObject) {
    val settingsObj = root.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject ?: return
    if (settingsObj.has("itemsPerPage")) {
        val el = settingsObj.get("itemsPerPage")
        val raw: Any? = when {
            el == null || el.isJsonNull || !el.isJsonPrimitive -> null
            el.asJsonPrimitive.isBoolean -> null
            el.asJsonPrimitive.isNumber -> el.asJsonPrimitive.asString
            el.asJsonPrimitive.isString -> el.asJsonPrimitive.asString
            else -> null
        }
        val sanitized = BillPagination.sanitizeRawItemsPerPage(raw)
        if (sanitized != null) {
            settingsObj.addProperty("itemsPerPage", sanitized)
        } else {
            settingsObj.remove("itemsPerPage")
        }
    }
    if (settingsObj.has("askItemsPerPageOnExport")) {
        val el = settingsObj.get("askItemsPerPageOnExport")
        val raw: Any? = when {
            el == null || el.isJsonNull || !el.isJsonPrimitive -> null
            el.asJsonPrimitive.isBoolean -> el.asJsonPrimitive.asBoolean
            el.asJsonPrimitive.isString -> el.asJsonPrimitive.asString
            else -> null
        }
        val sanitized = BillPagination.sanitizeRawBoolean(raw)
        if (sanitized != null) {
            settingsObj.addProperty("askItemsPerPageOnExport", sanitized)
        } else {
            settingsObj.remove("askItemsPerPageOnExport")
        }
    }
}
