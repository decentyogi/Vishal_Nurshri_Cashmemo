package com.vishalnursery.cashmemo.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vishalnursery.cashmemo.data.local.dao.CustomerDao
import com.vishalnursery.cashmemo.data.local.dao.CustomerPhotoDao
import com.vishalnursery.cashmemo.data.local.dao.MemoDao
import com.vishalnursery.cashmemo.data.local.dao.NoteDao
import com.vishalnursery.cashmemo.data.local.dao.PaymentDao
import com.vishalnursery.cashmemo.data.local.dao.PlantRateDao
import com.vishalnursery.cashmemo.data.local.dao.SyncDao
import com.vishalnursery.cashmemo.data.local.dao.TodoDao
import com.vishalnursery.cashmemo.data.local.entity.CashMemoEntity
import com.vishalnursery.cashmemo.data.local.entity.CustomerEntity
import com.vishalnursery.cashmemo.data.local.entity.CustomerPhotoEntity
import com.vishalnursery.cashmemo.data.local.entity.MemoItemEntity
import com.vishalnursery.cashmemo.data.local.entity.NoteEntity
import com.vishalnursery.cashmemo.data.local.entity.PaymentAllocationEntity
import com.vishalnursery.cashmemo.data.local.entity.PaymentEntity
import com.vishalnursery.cashmemo.data.local.entity.PlantRateEntity
import com.vishalnursery.cashmemo.data.local.entity.SyncMetaEntity
import com.vishalnursery.cashmemo.data.local.entity.SyncOutboxEntity
import com.vishalnursery.cashmemo.data.local.entity.TodoEntity

@Database(
    entities = [
        CashMemoEntity::class,
        MemoItemEntity::class,
        CustomerEntity::class,
        CustomerPhotoEntity::class,
        PlantRateEntity::class,
        PaymentEntity::class,
        PaymentAllocationEntity::class,
        NoteEntity::class,
        TodoEntity::class,
        SyncOutboxEntity::class,
        SyncMetaEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class CashmemoDatabase : RoomDatabase() {
    abstract fun memoDao(): MemoDao
    abstract fun customerDao(): CustomerDao
    abstract fun customerPhotoDao(): CustomerPhotoDao
    abstract fun plantRateDao(): PlantRateDao
    abstract fun paymentDao(): PaymentDao
    abstract fun noteDao(): NoteDao
    abstract fun todoDao(): TodoDao
    abstract fun syncDao(): SyncDao

    companion object {
        @Volatile
        private var INSTANCE: CashmemoDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plant_rates ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cash_memos ADD COLUMN isWholesale INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payments` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `customerId` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `customerMobile` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `method` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payment_allocations` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `paymentId` TEXT NOT NULL,
                        `memoId` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        FOREIGN KEY(`paymentId`) REFERENCES `payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocations_paymentId` ON `payment_allocations` (`paymentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocations_memoId` ON `payment_allocations` (`memoId`)")
                db.execSQL("ALTER TABLE cash_memos ADD COLUMN memoType TEXT NOT NULL DEFAULT 'CASH'")
                db.execSQL("ALTER TABLE cash_memos ADD COLUMN orderStatus TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cash_memos ADD COLUMN linkedMemoId TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `customerId` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `todos` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `dueDate` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `customerId` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `isDone` INTEGER NOT NULL,
                        `doneAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `op` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `lastError` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_entityType_entityId` ON `sync_outbox` (`entityType`, `entityId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_meta` (
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `localUpdatedAt` INTEGER NOT NULL,
                        `serverUpdatedAt` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        `pending` INTEGER NOT NULL,
                        `numberState` TEXT NOT NULL,
                        `claimOwner` TEXT NOT NULL,
                        PRIMARY KEY(`entityType`, `entityId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_meta_numberState` ON `sync_meta` (`numberState`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_meta_pending` ON `sync_meta` (`pending`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_photos` (
                        `customerId` TEXT NOT NULL PRIMARY KEY,
                        `imageBytes` BLOB NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): CashmemoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CashmemoDatabase::class.java,
                    "vishal_cashmemo_db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build().also { INSTANCE = it }
            }
        }
    }
}
