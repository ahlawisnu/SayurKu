package com.sayurku.app

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sayurku.app.data.backup.BackupRestoreManager
import com.sayurku.app.data.database.SayurDatabase
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.domain.model.BackupFileFormat
import com.sayurku.app.domain.model.SayurBackupPayload
import com.sayurku.app.domain.model.StoreSettingsBackup
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BackupRestoreUnitTest {

    private lateinit var context: Context
    private lateinit var db: SayurDatabase
    private lateinit var backupManager: BackupRestoreManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SayurDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = BackupRestoreManager(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `ekspor backup ZIP dan restore dengan deduplikasi ID berhasil`() = runBlocking {
        val sampleItem = VegetableItemEntity(
            id = "veg-1",
            name = "Tomat",
            category = "Sayuran Buah",
            photoUri = null,
            initialStock = 40L,
            stockInTotal = 40L,
            stockReservedTotal = 0L,
            stockReturnedTotal = 0L,
            availableStock = 40L,
            unit = "kg",
            costPrice = 7_000L,
            unitPrice = 10_000L,
            bundlePrice = 45_000L,
            bundleSize = 5L,
            lowStockThreshold = 8L,
            notes = "",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L
        )
        db.vegetableDao().upsertItem(sampleItem)

        val tempFile = File(context.cacheDir, "test_backup_restore.zip")
        val uri = Uri.fromFile(tempFile)

        backupManager.exportBackupToUri(
            targetUri = uri,
            format = BackupFileFormat.ZIP,
            storeSettings = StoreSettingsBackup(storeName = "Toko Sayur Segar")
        ).getOrThrow()

        val validation = backupManager.validateBackupUri(uri)
        assertTrue(validation.isValid)
        val payload = requireNotNull(validation.payload)

        // Masukkan duplikat ID di payload untuk menguji deduplikasi
        val duplicatedPayload: SayurBackupPayload = payload.copy(
            items = payload.items + payload.items.first()
        )

        db.vegetableDao().clearAllItems()
        var restoredName = ""
        backupManager.restoreFromValidatedPayload(duplicatedPayload) { restored ->
            restoredName = restored.storeName
        }.getOrThrow()

        val itemsAfterRestore = db.vegetableDao().getAllItemsOnce()
        assertEquals(1, itemsAfterRestore.size)
        assertEquals("Tomat", itemsAfterRestore.first().name)
        assertEquals("Toko Sayur Segar", restoredName)

        tempFile.delete()
    }

    @Test
    fun `validasi menolak file rusak atau versi database lebih baru`() = runBlocking {
        val invalidFile = File(context.cacheDir, "corrupt_backup.json").apply {
            writeText("{ bukan json valid sayurku }", Charsets.UTF_8)
        }
        val invalidResult = backupManager.validateBackupUri(Uri.fromFile(invalidFile))
        assertFalse(invalidResult.isValid)
        invalidFile.delete()

        val futureDbFile = File(context.cacheDir, "future_db_backup.json").apply {
            writeText(
                """
                {
                  "appPackage": "com.sayurku.app",
                  "backupVersion": 1,
                  "databaseVersion": 999,
                  "exportedAtMillis": 1700000000000,
                  "items": [],
                  "orders": [],
                  "orderItems": [],
                  "stockMovements": []
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
        val futureResult = backupManager.validateBackupUri(Uri.fromFile(futureDbFile))
        assertFalse(futureResult.isValid)
        futureDbFile.delete()
    }
}
