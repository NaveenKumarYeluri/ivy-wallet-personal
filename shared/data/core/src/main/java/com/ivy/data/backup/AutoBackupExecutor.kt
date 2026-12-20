package com.ivy.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AutoBackupExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupDataUseCase: BackupDataUseCase,
    private val sharedPrefs: SharedPrefs,
    private val dispatchersProvider: DispatchersProvider
) {
    companion object {
        const val ZIP_FILE_PREFIX = "IvyWalletAutoBackup_"
        const val ZIP_FILE_SUFFIX = ".zip"
        const val ENCRYPTED_FILE_PREFIX = "IvyWalletAutoVault_"
        const val ENCRYPTED_FILE_SUFFIX = ".ivybkp"
        private val FILE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
    }

    suspend fun runZipBackup(): Result<String> = withContext(dispatchersProvider.io) {
        val dirUriStr = sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, null)
        if (dirUriStr.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Backup directory not selected."))
        }

        val keepCount = sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_KEEP_COUNT, 5).coerceAtLeast(1)
        executeDirectoryBackup(
            dirUriStr = dirUriStr,
            filePrefix = ZIP_FILE_PREFIX,
            fileSuffix = ZIP_FILE_SUFFIX,
            mimeType = "application/zip",
            keepCount = keepCount,
            lastTimeKey = SharedPrefs.AUTO_BACKUP_LAST_TIME
        ) { targetUri ->
            backupDataUseCase.exportToFile(zipFileUri = targetUri)
        }
    }

    suspend fun runEncryptedBackup(): Result<String> = withContext(dispatchersProvider.io) {
        val dirUriStr = sharedPrefs.getString(SharedPrefs.AUTO_ENCRYPT_BACKUP_DIRECTORY_URI, null)
        if (dirUriStr.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Backup directory not selected."))
        }
        val password = sharedPrefs.getSecretString(SharedPrefs.AUTO_ENCRYPT_BACKUP_PASSWORD, null)
        if (password.isNullOrBlank() || password.length < 4) {
            return@withContext Result.failure(IllegalStateException("Vault password must be at least 4 characters."))
        }

        val keepCount =
            sharedPrefs.getInt(SharedPrefs.AUTO_ENCRYPT_BACKUP_KEEP_COUNT, 5).coerceAtLeast(1)
        executeDirectoryBackup(
            dirUriStr = dirUriStr,
            filePrefix = ENCRYPTED_FILE_PREFIX,
            fileSuffix = ENCRYPTED_FILE_SUFFIX,
            mimeType = "application/octet-stream",
            keepCount = keepCount,
            lastTimeKey = SharedPrefs.AUTO_ENCRYPT_BACKUP_LAST_TIME
        ) { targetUri ->
            backupDataUseCase.exportEncryptedVault(
                vaultUri = targetUri,
                password = password.toCharArray()
            )
        }
    }

    private suspend fun executeDirectoryBackup(
        dirUriStr: String,
        filePrefix: String,
        fileSuffix: String,
        mimeType: String,
        keepCount: Int,
        lastTimeKey: String,
        writeBackup: suspend (Uri) -> Unit
    ): Result<String> {
        return try {
            val treeUri = Uri.parse(dirUriStr)
            val contentResolver = context.contentResolver
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val fileName = "$filePrefix${LocalDateTime.now().format(FILE_TIME_FORMATTER)}$fileSuffix"

            val newFileUri = DocumentsContract.createDocument(
                contentResolver,
                parentDocUri,
                mimeType,
                fileName
            ) ?: return Result.failure(
                IllegalStateException("Could not create backup file in selected folder.")
            )

            writeBackup(newFileUri)

            sharedPrefs.putLong(lastTimeKey, System.currentTimeMillis())
            sharedPrefs.putBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, true)

            pruneOldBackups(
                treeUri = treeUri,
                treeDocId = treeDocId,
                filePrefix = filePrefix,
                fileSuffix = fileSuffix,
                keepCount = keepCount
            )

            Result.success(fileName)
        } catch (e: Exception) {
            Timber.e(e, "Auto-backup failed")
            Result.failure(e)
        }
    }

    private fun pruneOldBackups(
        treeUri: Uri,
        treeDocId: String,
        filePrefix: String,
        fileSuffix: String,
        keepCount: Int
    ) {
        val contentResolver = context.contentResolver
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
                    name.startsWith(filePrefix) && name.endsWith(fileSuffix, ignoreCase = true)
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
