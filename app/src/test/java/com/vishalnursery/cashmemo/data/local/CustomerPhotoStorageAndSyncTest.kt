package com.vishalnursery.cashmemo.data.local

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.vishalnursery.cashmemo.data.local.entity.CustomerEntity
import com.vishalnursery.cashmemo.data.local.entity.CustomerPhotoEntity
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.repository.CashmemoRepository
import com.vishalnursery.cashmemo.data.sync.FirestoreMapConverter
import com.vishalnursery.cashmemo.data.sync.RemoteSyncApplier
import com.vishalnursery.cashmemo.data.sync.SyncPreferencesStore
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.sync.RemoteEnvelope
import com.vishalnursery.cashmemo.domain.util.CustomerPhotoCodec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CustomerPhotoStorageAndSyncTest {

    private fun fakeJpegBytes(tag: Byte = 1): ByteArray = ByteArray(128) { idx ->
        when (idx) {
            0 -> 0xFF.toByte()
            1 -> 0xD8.toByte()
            2 -> 0xFF.toByte()
            3 -> 0xE0.toByte()
            else -> tag
        }
    }

    @Test
    fun migration5To6PreservesExistingCustomersAndEnablesPhotoTable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_5_6_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        try {
            // Seed a real Room v5 SQLite database manually
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            createV5Schema(db)
                            db.execSQL(
                                """
                                INSERT INTO customers (id, name, phoneNumber, address, outstandingBalance, totalPurchased, totalPaid, lastPromiseNote, lastTransactionAt, createdAt)
                                VALUES ('cust_v5', 'Seeded Buyer', '9000000001', 'Green Road', 500.0, 1500.0, 1000.0, 'Carry Forward', 1000, 1000)
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            helper.writableDatabase.close()

            val migratedDb = Room.databaseBuilder(context, CashmemoDatabase::class.java, dbName)
                .addMigrations(
                    CashmemoDatabase.MIGRATION_1_2,
                    CashmemoDatabase.MIGRATION_2_3,
                    CashmemoDatabase.MIGRATION_3_4,
                    CashmemoDatabase.MIGRATION_4_5,
                    CashmemoDatabase.MIGRATION_5_6
                )
                .allowMainThreadQueries()
                .build()
            try {
                val customers = migratedDb.customerDao().getAllCustomersOnce()
                assertEquals(1, customers.size)
                assertEquals("Seeded Buyer", customers.first().name)

                val photoBytes = fakeJpegBytes(9)
                migratedDb.customerPhotoDao().upsertPhoto(
                    CustomerPhotoEntity("cust_v5", photoBytes, 2000L)
                )
                val loaded = migratedDb.customerPhotoDao().getPhoto("cust_v5")
                assertNotNull(loaded)
                assertTrue(loaded!!.imageBytes.contentEquals(photoBytes))
            } finally {
                migratedDb.close()
            }
        } finally {
            File("${dbFile.absolutePath}").delete()
            File("${dbFile.absolutePath}-wal").delete()
            File("${dbFile.absolutePath}-shm").delete()
        }
    }

    @Test
    fun editProfileRecalculateAndDeleteCustomerKeepOrCleanPhotosCorrectly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CashmemoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = CashmemoRepository(db, SettingsDataStore(context), context)
            val customer = CustomerProfile(
                id = "c1",
                name = "Sample Buyer",
                phoneNumber = "9000000010",
                address = "Line 1"
            )
            repo.saveCustomer(customer)
            repo.saveMemo(
                CashMemo(
                    id = "m1",
                    memoNumber = "1001",
                    customerName = "Sample Buyer",
                    customerMobile = "9000000010",
                    items = listOf(MemoItem(description = "Mango", quantity = 2.0, rate = 150.0)),
                    grandTotal = 300.0,
                    subtotal = 300.0,
                    paidAmount = 100.0,
                    balanceDue = 200.0
                )
            )
            val photoBytes = fakeJpegBytes(42)
            assertTrue(repo.setCustomerPhoto("c1", photoBytes).isSuccess)

            // Meta flow emits lightweight (customerId -> updatedAt)
            val metas = repo.customerPhotoMetasFlow.first()
            assertTrue(metas.containsKey("c1"))

            // Edit Profile via saveCustomer MUST preserve the photo
            repo.saveCustomer(customer.copy(address = "Updated Address"))
            assertNotNull(repo.getCustomerPhotoBytes("c1"))
            assertTrue(repo.getCustomerPhotoBytes("c1")!!.contentEquals(photoBytes))

            // Recalculate From Bills MUST preserve the photo
            assertTrue(repo.recalculateCustomerFromBills("c1").isSuccess)
            assertNotNull(repo.getCustomerPhotoBytes("c1"))

            // Deleting customer deletes its photo row
            repo.deleteCustomer("c1")
            assertNull(repo.getCustomerPhotoBytes("c1"))
            assertFalse("c1" in repo.customerPhotoMetasFlow.first())
        } finally {
            db.close()
        }
    }

    @Test
    fun syncApplierAndMapConverterRoundTripWithAndWithoutPhoto() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CashmemoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val converter = FirestoreMapConverter()
            val bytes = fakeJpegBytes(77)
            val b64 = CustomerPhotoCodec.encodeBase64(bytes)

            val mapWithPhoto = converter.customerToMap(
                RemoteEnvelope(
                    id = "c_sync",
                    data = CustomerDto(
                        id = "c_sync",
                        name = "Remote Buyer",
                        phoneNumber = "9000000020",
                        photoBase64 = b64
                    ),
                    updatedAt = 5000L,
                    deviceId = "dev_remote"
                )
            )
            assertEquals(b64, mapWithPhoto["photoBase64"])

            val mapWithoutPhoto = converter.customerToMap(
                RemoteEnvelope(
                    id = "c_plain",
                    data = CustomerDto(
                        id = "c_plain",
                        name = "Plain Buyer",
                        photoBase64 = null
                    ),
                    updatedAt = 5000L,
                    deviceId = "dev_remote"
                )
            )
            assertFalse(mapWithoutPhoto.containsKey("photoBase64"))

            val applier = RemoteSyncApplier(db, SettingsDataStore(context), SyncPreferencesStore(context))
            // Push photo via remote update
            applier.applyBatch(
                customers = listOf(
                    RemoteEnvelope(
                        id = "c_sync",
                        data = CustomerDto(id = "c_sync", name = "Remote Buyer", photoBase64 = b64),
                        updatedAt = 6000L,
                        deviceId = "dev_remote"
                    )
                )
            )
            assertTrue(db.customerPhotoDao().getPhoto("c_sync")!!.imageBytes.contentEquals(bytes))

            // Corrupt remote photo bytes do not crash and preserve valid existing photo
            applier.applyBatch(
                customers = listOf(
                    RemoteEnvelope(
                        id = "c_sync",
                        data = CustomerDto(id = "c_sync", name = "Remote Buyer", photoBase64 = "not-valid-base64!!!"),
                        updatedAt = 6500L,
                        deviceId = "dev_remote"
                    )
                )
            )
            assertTrue(db.customerPhotoDao().getPhoto("c_sync")!!.imageBytes.contentEquals(bytes))

            // Remote removal (photoBase64 = null on newer LWW version) removes local photo live
            applier.applyBatch(
                customers = listOf(
                    RemoteEnvelope(
                        id = "c_sync",
                        data = CustomerDto(id = "c_sync", name = "Remote Buyer", photoBase64 = null),
                        updatedAt = 7000L,
                        deviceId = "dev_remote"
                    )
                )
            )
            assertNull(db.customerPhotoDao().getPhoto("c_sync"))
        } finally {
            db.close()
        }
    }

    @Test
    fun backupExportImportAndCsvRollForwardRoundTripCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CashmemoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = CashmemoRepository(db, SettingsDataStore(context), context)
            val cust = CustomerProfile(id = "cb1", name = "Backup Buyer", phoneNumber = "9000000033")
            repo.saveCustomer(cust)
            val photoBytes = fakeJpegBytes(88)
            repo.setCustomerPhoto("cb1", photoBytes)

            // Add two bills (bill 1 carried to bill 2) to verify CSV roll-forward status + due
            repo.saveMemo(
                CashMemo(
                    id = "m1",
                    memoNumber = "1038",
                    customerName = "Backup Buyer",
                    customerMobile = "9000000033",
                    grandTotal = 2059.0,
                    subtotal = 2059.0,
                    paidAmount = 1350.0,
                    balanceDue = 709.0,
                    createdAt = 100L
                )
            )
            repo.saveMemo(
                CashMemo(
                    id = "m2",
                    memoNumber = "1039",
                    customerName = "Backup Buyer",
                    customerMobile = "9000000033",
                    grandTotal = 2180.0,
                    subtotal = 2180.0,
                    previousDues = 709.0,
                    paidAmount = 2309.0,
                    balanceDue = 580.0,
                    createdAt = 200L
                )
            )

            val csv = repo.exportMemosCsv()
            assertTrue(csv.contains("Carried To #1039"))

            val jsonWithPhoto = repo.exportBackupJson()
            assertTrue(jsonWithPhoto.contains("photoBase64"))

            // Wipe and restore with photo
            db.customerPhotoDao().deletePhoto("cb1")
            db.customerDao().deleteCustomerById("cb1")
            assertTrue(repo.importBackupJson(jsonWithPhoto).isSuccess)
            assertTrue(repo.getCustomerPhotoBytes("cb1")!!.contentEquals(photoBytes))

            // Legacy backup import WITHOUT photoBase64 succeeds and preserves existing local photos
            val legacyJson = """{"version":7,"customers":[{"id":"cb1","name":"Backup Buyer"}]}"""
            assertTrue(repo.importBackupJson(legacyJson).isSuccess)
            assertTrue(repo.getCustomerPhotoBytes("cb1")!!.contentEquals(photoBytes))
        } finally {
            db.close()
        }
    }

    private fun createV5Schema(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `cash_memos` (`id` TEXT NOT NULL, `memoNumber` TEXT NOT NULL, `date` TEXT NOT NULL, `dueDate` TEXT NOT NULL, `customerName` TEXT NOT NULL, `customerMobile` TEXT NOT NULL, `customerAddress` TEXT NOT NULL, `customerGstin` TEXT NOT NULL, `discount` REAL NOT NULL, `discountType` TEXT NOT NULL, `taxPercentage` REAL NOT NULL, `taxAmount` REAL NOT NULL, `previousDues` REAL NOT NULL, `subtotal` REAL NOT NULL, `grandTotal` REAL NOT NULL, `paidAmount` REAL NOT NULL, `balanceDue` REAL NOT NULL, `paymentMethod` TEXT NOT NULL, `paymentStatusNote` TEXT NOT NULL, `notes` TEXT NOT NULL, `rawOcrText` TEXT NOT NULL, `sourceImageUri` TEXT NOT NULL, `isWholesale` INTEGER NOT NULL DEFAULT 0, `isSynced` INTEGER NOT NULL, `memoType` TEXT NOT NULL DEFAULT 'CASH', `orderStatus` TEXT NOT NULL DEFAULT '', `linkedMemoId` TEXT NOT NULL DEFAULT '', `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `memo_items` (`id` TEXT NOT NULL, `memoId` TEXT NOT NULL, `serialNo` INTEGER NOT NULL, `description` TEXT NOT NULL, `quantity` REAL NOT NULL, `rate` REAL NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`memoId`) REFERENCES `cash_memos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_memo_items_memoId` ON `memo_items` (`memoId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `phoneNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `outstandingBalance` REAL NOT NULL, `totalPurchased` REAL NOT NULL, `totalPaid` REAL NOT NULL, `lastPromiseNote` TEXT NOT NULL, `lastTransactionAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `plant_rates` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `retailPrice` REAL NOT NULL, `wholesalePrice` REAL NOT NULL, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `payments` (`id` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `customerMobile` TEXT NOT NULL, `amount` REAL NOT NULL, `method` TEXT NOT NULL, `note` TEXT NOT NULL, `date` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `payment_allocations` (`id` TEXT NOT NULL, `paymentId` TEXT NOT NULL, `memoId` TEXT NOT NULL, `amount` REAL NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`paymentId`) REFERENCES `payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocations_paymentId` ON `payment_allocations` (`paymentId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocations_memoId` ON `payment_allocations` (`memoId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `isPinned` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `todos` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `dueDate` TEXT NOT NULL, `priority` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `isDone` INTEGER NOT NULL, `doneAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `sync_outbox` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `op` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `attempts` INTEGER NOT NULL, `lastError` TEXT NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_entityType_entityId` ON `sync_outbox` (`entityType`, `entityId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `sync_meta` (`entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `localUpdatedAt` INTEGER NOT NULL, `serverUpdatedAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `pending` INTEGER NOT NULL, `numberState` TEXT NOT NULL, `claimOwner` TEXT NOT NULL, PRIMARY KEY(`entityType`, `entityId`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_meta_numberState` ON `sync_meta` (`numberState`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_meta_pending` ON `sync_meta` (`pending`)")
    }
}
