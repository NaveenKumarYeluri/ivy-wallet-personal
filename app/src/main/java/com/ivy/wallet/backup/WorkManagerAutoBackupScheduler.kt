package com.ivy.wallet.backup

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.domain.backup.AutoBackupScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerAutoBackupScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sharedPrefs: SharedPrefs
) : AutoBackupScheduler {

    override fun scheduleOrCancel() {
        val workManager = WorkManager.getInstance(context)
        val enabled = sharedPrefs.getBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, false)
        val dirUri = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, null)

        if (!enabled || dirUri.isNullOrBlank()) {
            workManager.cancelUniqueWork(AutoBackupWorker.UNIQUE_WORK_NAME)
            return
        }

        val intervalDays = when (sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_FREQUENCY, "DAILY")) {
            "WEEKLY" -> 7L
            "MONTHLY" -> 30L
            "CUSTOM" -> sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS, 3).coerceAtLeast(1).toLong()
            else -> 1L
        }

        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            intervalDays,
            TimeUnit.DAYS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            AutoBackupWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    override fun runNow() {
        WorkManager.getInstance(context)
            .enqueue(OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
    }
}
