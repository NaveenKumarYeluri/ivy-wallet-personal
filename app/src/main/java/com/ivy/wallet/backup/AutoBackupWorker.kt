package com.ivy.wallet.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.backup.AutoBackupExecutor
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val autoBackupExecutor: AutoBackupExecutor,
    private val sharedPrefs: SharedPrefs
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val UNIQUE_WORK_NAME = "IVY_AUTO_BACKUP_WORK"
        const val UNIQUE_ENCRYPTED_WORK_NAME = "IVY_AUTO_ENCRYPT_BACKUP_WORK"
        const val KEY_BACKUP_TYPE = "backup_type"
        const val TYPE_ZIP = "ZIP"
        const val TYPE_ENCRYPTED = "ENCRYPTED"
    }

    override suspend fun doWork(): Result {
        val backupType = inputData.getString(KEY_BACKUP_TYPE) ?: TYPE_ZIP
        val result = when (backupType) {
            TYPE_ENCRYPTED -> {
                if (!sharedPrefs.getBoolean(SharedPrefs.AUTO_ENCRYPT_BACKUP_ENABLED, false)) {
                    return Result.success()
                }
                autoBackupExecutor.runEncryptedBackup()
            }
            else -> {
                if (!sharedPrefs.getBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, false)) {
                    return Result.success()
                }
                autoBackupExecutor.runZipBackup()
            }
        }
        return if (result.isSuccess) {
            Result.success()
        } else {
            val err = result.exceptionOrNull()
            if (err is SecurityException || err is IllegalStateException) {
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }
}
