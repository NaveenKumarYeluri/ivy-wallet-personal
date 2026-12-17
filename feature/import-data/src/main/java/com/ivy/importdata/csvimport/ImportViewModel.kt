package com.ivy.importdata.csvimport

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.frp.test.TestIdlingResource
import com.ivy.legacy.domain.deprecated.logic.csv.CSVImporter
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.legacy.utils.asLiveData
import com.ivy.base.legacy.getFileName
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.Navigation
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import com.ivy.wallet.domain.deprecated.logic.csv.CSVNormalizer
import com.ivy.data.file.FileSystem
import com.ivy.data.backup.ImportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.crypto.AEADBadTagException
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val ivyContext: com.ivy.legacy.IvyWalletCtx,
    private val nav: Navigation,
    private val fileReader: FileSystem,
    private val csvNormalizer: CSVNormalizer,
    private val csvMapper: CSVMapper,
    private val csvImporter: CSVImporter,
    private val backupDataUseCase: BackupDataUseCase
) : ViewModel() {
    private val _importStep = MutableLiveData<ImportStep>()
    val importStep = _importStep.asLiveData()

    private val _importType = MutableLiveData<ImportType>()
    val importType = _importType.asLiveData()

    private val _importProgressPercent = MutableLiveData<Int>()
    val importProgressPercent = _importProgressPercent.asLiveData()

    private val _importResult = MutableLiveData<ImportResult>()
    val importResult = _importResult.asLiveData()

    private val _overwriteExistingData = MutableLiveData(false)
    val overwriteExistingData = _overwriteExistingData.asLiveData()

    private val _pendingVaultUri = MutableLiveData<Uri?>(null)
    val pendingVaultUri = _pendingVaultUri.asLiveData()

    fun setOverwriteExistingData(overwrite: Boolean) {
        _overwriteExistingData.value = overwrite
    }

    fun dismissVaultPasswordModal() {
        _pendingVaultUri.value = null
    }

    fun selectEncryptedVault() {
        ivyContext.openFile { fileUri ->
            _pendingVaultUri.value = fileUri
        }
    }

    fun importEncryptedVault(
        context: Context,
        vaultUri: Uri,
        password: String,
        overwrite: Boolean,
        launchedFromOnboarding: Boolean
    ) {
        _pendingVaultUri.value = null
        viewModelScope.launch {
            TestIdlingResource.increment()
            _importStep.value = ImportStep.LOADING
            _importProgressPercent.value = 0

            try {
                _importResult.value = backupDataUseCase.importEncryptedVault(
                    vaultUri = vaultUri,
                    password = password.toCharArray(),
                    overwrite = overwrite,
                    restoreSettings = overwrite || launchedFromOnboarding
                ) { progressPercent ->
                    com.ivy.legacy.utils.uiThread {
                        _importProgressPercent.value = (progressPercent * 100).roundToInt()
                    }
                }
                _importStep.value = ImportStep.RESULT
            } catch (e: Exception) {
                Timber.e("Encrypted vault import failed: $e")
                _importStep.value = ImportStep.IMPORT_FROM
                val msg = when {
                    e is AEADBadTagException || e.cause is AEADBadTagException ->
                        "Invalid password or corrupted vault backup."
                    e is SecurityException -> e.message ?: "Authentication failed."
                    else -> "Failed to restore vault: ${e.localizedMessage ?: "Unknown error"}"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            } finally {
                TestIdlingResource.decrement()
            }
        }
    }

    fun start(screen: ImportScreen) {
        nav.onBackPressed[screen] = {
            when (importStep.value) {
                ImportStep.IMPORT_FROM -> false
                ImportStep.INSTRUCTIONS -> {
                    _importStep.value = ImportStep.IMPORT_FROM
                    true
                }

                ImportStep.LOADING -> {
                    // do nothing, disable back
                    true
                }

                ImportStep.RESULT -> {
                    _importStep.value = ImportStep.IMPORT_FROM
                    true
                }

                null -> false
            }
        }
    }

    @ExperimentalStdlibApi
    fun uploadFile(context: Context, launchedFromOnboarding: Boolean = false) {
        val importType = importType.value ?: return
        val overwrite = !launchedFromOnboarding && (_overwriteExistingData.value == true)

        ivyContext.openFile { fileUri ->
            viewModelScope.launch {
                if (hasVaultExtension(context, fileUri)) {
                    _pendingVaultUri.value = fileUri
                    return@launch
                }

                TestIdlingResource.increment()

                _importStep.value = ImportStep.LOADING

                _importResult.value = if (hasCSVExtension(context, fileUri)) {
                    restoreCSVFile(
                        fileUri = fileUri,
                        importType = importType,
                        overwrite = overwrite
                    )
                } else {
                    backupDataUseCase.importBackupFile(
                        backupFileUri = fileUri,
                        overwrite = overwrite,
                        restoreSettings = overwrite || launchedFromOnboarding
                    ) { progressPercent ->
                        com.ivy.legacy.utils.uiThread {
                            _importProgressPercent.value =
                                (progressPercent * 100).roundToInt()
                        }
                    }
                }

                _importStep.value = ImportStep.RESULT

                TestIdlingResource.decrement()
            }
        }
    }

    @ExperimentalStdlibApi
    private suspend fun restoreCSVFile(
        fileUri: Uri,
        importType: ImportType,
        overwrite: Boolean
    ): ImportResult {
        return com.ivy.legacy.utils.ioThread {
            val rawCSV = fileReader.read(
                uri = fileUri,
                charset = when (importType) {
                    ImportType.IVY -> Charsets.UTF_16
                    else -> Charsets.UTF_8
                }
            ).getOrNull()
            if (rawCSV.isNullOrBlank()) {
                return@ioThread ImportResult(
                    rowsFound = 0,
                    transactionsImported = 0,
                    accountsImported = 0,
                    categoriesImported = 0,
                    failedRows = persistentListOf()
                )
            }

            if (overwrite) {
                backupDataUseCase.clearAllData(clearSettings = false)
            }

            val normalizedCSV = csvNormalizer.normalize(
                rawCSV = rawCSV,
                importType = importType
            )

            val mapping = csvMapper.mapping(
                type = importType,
                headerRow = normalizedCSV.split("\n").getOrNull(0)
            )

            return@ioThread try {
                val result = csvImporter.import(
                    csv = normalizedCSV,
                    rowMapping = mapping,
                    onProgress = { progressPercent ->
                        com.ivy.legacy.utils.uiThread {
                            _importProgressPercent.value =
                                (progressPercent * 100).roundToInt()
                        }
                    }
                )

                if (result.failedRows.isNotEmpty()) {
                    Timber.e("Import failed rows: ${result.failedRows}")
                }

                result
            } catch (e: Exception) {
                e.printStackTrace()
                ImportResult(
                    rowsFound = 0,
                    transactionsImported = 0,
                    accountsImported = 0,
                    categoriesImported = 0,
                    failedRows = persistentListOf()
                )
            }
        }
    }

    fun setImportType(importType: ImportType) {
        _importType.value = importType
        _importStep.value = ImportStep.INSTRUCTIONS
    }

    fun skip(
        screen: ImportScreen,
        onboardingViewModel: OnboardingViewModel
    ) {
        if (screen.launchedFromOnboarding) {
            onboardingViewModel.importSkip()
        }

        nav.back()
        resetState()
    }

    fun finish(
        screen: ImportScreen,
        onboardingViewModel: OnboardingViewModel
    ) {
        if (screen.launchedFromOnboarding) {
            val result = importResult.value
            val importSuccess = result != null && (
                result.transactionsImported > 0 ||
                    result.accountsImported > 0 ||
                    result.categoriesImported > 0
                )
            onboardingViewModel.importFinished(
                success = importSuccess
            )
        }

        nav.back()
        resetState()
    }

    private fun resetState() {
        _importStep.value = ImportStep.IMPORT_FROM
    }

    private suspend fun hasCSVExtension(
        context: Context,
        fileUri: Uri
    ): Boolean = com.ivy.legacy.utils.ioThread {
        val fileName = context.getFileName(fileUri)
        fileName?.endsWith(suffix = ".csv", ignoreCase = true) ?: false
    }

    private suspend fun hasVaultExtension(
        context: Context,
        fileUri: Uri
    ): Boolean = com.ivy.legacy.utils.ioThread {
        val fileName = context.getFileName(fileUri)
        fileName?.endsWith(suffix = ".ivybkp", ignoreCase = true) ?: false
    }
}
