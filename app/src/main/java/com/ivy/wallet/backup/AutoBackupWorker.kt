package com.ivy.wallet.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.backup.BackupDataUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val backupDataUseCase: BackupDataUseCase,
    private val sharedPrefs: SharedPrefs
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val UNIQUE_WORK_NAME = "IVY_AUTO_BACKUP_WORK"
        private const val FILE_PREFIX = "IvyWalletAutoBackup_"
        private const val FILE_SUFFIX = ".zip"
        private val FILE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
    }

    override suspend fun doWork(): Result {
        val enabled = sharedPrefs.getBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, false)
        val dirUriStr = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, null)
        if (!enabled || dirUriStr.isNullOrBlank()) {
            return Result.success()
        }

        val treeUri = try {
            Uri.parse(dirUriStr)
        } catch (e: Exception) {
            Timber.e(e, "Invalid auto-backup directory URI")
            return Result.failure()
        }

        val contentResolver = applicationContext.contentResolver
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val fileName = "$FILE_PREFIX${LocalDateTime.now().format(FILE_TIME_FORMATTER)}$FILE_SUFFIX"

            val newFileUri = DocumentsContract.createDocument(
                contentResolver,
                parentDocUri,
                "application/zip",
                fileName
            ) ?: return Result.retry()

            backupDataUseCase.exportToFile(zipFileUri = newFileUri)

            sharedPrefs.putLong(SharedPrefs.AUTO_BACKUP_LAST_TIME, System.currentTimeMillis())
            sharedPrefs.putBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, true)

            val keepCount = sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_KEEP_COUNT, 5).coerceAtLeast(1)
            pruneOldBackups(treeUri, treeDocId, keepCount)

            Result.success()
        } catch (e: SecurityException) {
            Timber.e(e, "Missing SAF permission for auto-backup directory")
            Result.failure()
        } catch (e: Exception) {
            Timber.e(e, "Auto-backup failed")
            Result.retry()
        }
    }

    private fun pruneOldBackups(treeUri: Uri, treeDocId: String, keepCount: Int) {
        val contentResolver = applicationContext.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        data class BackupDoc(val docId: String, val lastModified: Long)

        val backupDocs = mutableListOf<BackupDoc>()
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                val lastMod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                if (docId != null && name != null &&
                    name.startsWith(FILE_PREFIX) && name.endsWith(FILE_SUFFIX, ignoreCase = true)
                ) {
                    backupDocs.add(BackupDoc(docId = docId, lastModified = lastMod))
                }
            }
        }

        if (backupDocs.size <= keepCount) return

        val toDelete = backupDocs
            .sortedByDescending { it.lastModified }
            .drop(keepCount)

        for (oldDoc in toDelete) {
            try {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, oldDoc.docId)
                DocumentsContract.deleteDocument(contentResolver, docUri)
            } catch (e: Exception) {
                Timber.w(e, "Failed to delete old auto-backup: ${oldDoc.docId}")
            }
        }
    }
}
