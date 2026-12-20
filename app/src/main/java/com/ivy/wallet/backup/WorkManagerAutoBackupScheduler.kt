package com.ivy.wallet.backup

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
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
        schedulePeriodic(
            workName = AutoBackupWorker.UNIQUE_WORK_NAME,
            backupType = AutoBackupWorker.TYPE_ZIP,
            enabled = sharedPrefs.getBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, false),
            dirUri = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, null),
            frequency = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_FREQUENCY, "DAILY"),
            customDays = sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS, 3)
        )
    }

    override fun scheduleEncryptedOrCancel() {
        val password = sharedPrefs.getSecretString(SharedPrefs.AUTO_ENCRYPT_BACKUP_PASSWORD, null)
        val hasPassword = !password.isNullOrBlank() && password.length >= 4
        schedulePeriodic(
            workName = AutoBackupWorker.UNIQUE_ENCRYPTED_WORK_NAME,
            backupType = AutoBackupWorker.TYPE_ENCRYPTED,
            enabled = sharedPrefs.getBoolean(SharedPrefs.AUTO_ENCRYPT_BACKUP_ENABLED, false) && hasPassword,
            dirUri = sharedPrefs.getString(SharedPrefs.AUTO_ENCRYPT_BACKUP_DIRECTORY_URI, null),
            frequency = sharedPrefs.getString(SharedPrefs.AUTO_ENCRYPT_BACKUP_FREQUENCY, "DAILY"),
            customDays = sharedPrefs.getInt(SharedPrefs.AUTO_ENCRYPT_BACKUP_CUSTOM_DAYS, 3)
        )
    }

    private fun schedulePeriodic(
        workName: String,
        backupType: String,
        enabled: Boolean,
        dirUri: String?,
        frequency: String?,
        customDays: Int
    ) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled || dirUri.isNullOrBlank()) {
            workManager.cancelUniqueWork(workName)
            return
        }

        val intervalDays = when (frequency) {
            "WEEKLY" -> 7L
            "MONTHLY" -> 30L
            "CUSTOM" -> customDays.coerceAtLeast(1).toLong()
            else -> 1L
        }

        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            intervalDays,
            TimeUnit.DAYS
        )
            .setInputData(workDataOf(AutoBackupWorker.KEY_BACKUP_TYPE to backupType))
            .build()

        workManager.enqueueUniquePeriodicWork(
            workName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    override fun runNow() {
        WorkManager.getInstance(context)
            .enqueue(OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
    }
}
