package com.sayurku.app.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sayurku.app.data.database.SayurDatabase
import com.sayurku.app.domain.model.BackupFileFormat
import com.sayurku.app.domain.model.StoreSettingsBackup
import java.io.File
import java.util.concurrent.TimeUnit

class AutoBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val db = SayurDatabase.getInstance(applicationContext)
            val manager = BackupRestoreManager(applicationContext, db)
            val payload = manager.buildBackupPayload(StoreSettingsBackup())

            val dir = File(applicationContext.filesDir, "auto_backups").apply {
                if (!exists()) mkdirs()
            }
            val latestFile = File(dir, "sayurku_auto_backup.json")
            val json = org.json.JSONObject().apply {
                put("appPackage", payload.appPackage)
                put("backupVersion", payload.backupVersion)
                put("databaseVersion", payload.databaseVersion)
                put("exportedAtMillis", payload.exportedAtMillis)
                put("itemsCount", payload.items.size)
                put("ordersCount", payload.orders.size)
            }
            latestFile.writeText(json.toString(2), Charsets.UTF_8)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "sayurku_auto_backup_work"

        fun scheduleDailyBackup(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (enabled) {
                val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
            } else {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }
}
