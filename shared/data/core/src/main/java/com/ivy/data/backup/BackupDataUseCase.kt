package com.ivy.data.backup

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.unzip
import com.ivy.base.legacy.zip
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.datastore.dataStore
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TagAssociationDao
import com.ivy.data.db.dao.read.TagDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteBudgetDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.dao.write.WriteTagAssociationDao
import com.ivy.data.db.dao.write.WriteTagDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.file.FileSystem
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.mapper.AccountMapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

// TODO: Legacy code, needs improvements
class BackupDataUseCase @Inject constructor(
    private val accountDao: AccountDao,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val loanRecordDao: LoanRecordDao,
    private val loanDao: LoanDao,
    private val plannedPaymentRuleDao: PlannedPaymentRuleDao,
    private val settingsDao: SettingsDao,
    private val transactionDao: TransactionDao,
    private val transactionWriter: WriteTransactionDao,
    private val sharedPrefs: SharedPrefs,
    private val accountRepository: AccountRepository,
    private val accountMapper: AccountMapper,
    private val categoryWriter: WriteCategoryDao,
    private val settingsWriter: WriteSettingsDao,
    private val budgetWriter: WriteBudgetDao,
    private val loanWriter: WriteLoanDao,
    private val loanRecordWriter: WriteLoanRecordDao,
    private val plannedPaymentRuleWriter: WritePlannedPaymentRuleDao,
    @ApplicationContext
    private val context: Context,
    private val json: Json,
    private val dispatchersProvider: DispatchersProvider,
    private val fileSystem: FileSystem,
    private val dataObserver: DataObserver,
    private val tagsReader: TagDao,
    private val tagAssociationReader: TagAssociationDao,
    private val tagsWriter: WriteTagDao,
    private val tagAssociationWriter: WriteTagAssociationDao
) {
    suspend fun exportToFile(
        zipFileUri: Uri,
        startInstant: Instant? = null,
        endInstant: Instant? = null
    ) {
        val jsonString = generateJsonBackup(
            startInstant = startInstant,
            endInstant = endInstant
        )
        val file = createJsonDataFile(jsonString)
        try {
            zip(context = context, zipFileUri, listOf(file))
        } finally {
            file.delete()
        }
    }

    suspend fun exportEncryptedVault(
        vaultUri: Uri,
        password: CharArray,
        startInstant: Instant? = null,
        endInstant: Instant? = null
    ) = withContext(dispatchersProvider.io) {
        val jsonString = generateJsonBackup(
            startInstant = startInstant,
            endInstant = endInstant
        )
        val plainBytes = jsonString.toByteArray(Charsets.UTF_8)
        val encryptedBytes = CryptoVault.encrypt(plainBytes, password)

        context.contentResolver.openOutputStream(vaultUri)?.use { os ->
            os.write(encryptedBytes)
            os.flush()
        }
    }

    suspend fun importEncryptedVault(
        vaultUri: Uri,
        password: CharArray,
        overwrite: Boolean = false,
        restoreSettings: Boolean = true,
        onProgress: suspend (progressPercent: Double) -> Unit
    ): ImportResult = withContext(dispatchersProvider.io) {
        return@withContext try {
            val encryptedBytes = context.contentResolver.openInputStream(vaultUri)?.use { it.readBytes() }
                ?: throw IllegalArgumentException("Cannot open vault file")

            val decryptedBytes = CryptoVault.decrypt(encryptedBytes, password)
            val jsonString = String(decryptedBytes, Charsets.UTF_8)

            importJson(
                jsonString = jsonString,
                onProgress = onProgress,
                clearCacheDir = false,
                overwrite = overwrite,
                restoreSettings = restoreSettings
            )
        } catch (e: Exception) {
            Timber.e("Vault import error: $e")
            throw e
        } finally {
            dataObserver.post(DataWriteEvent.AllDataChange)
        }
    }

    suspend fun clearAllData(clearSettings: Boolean = true) = withContext(dispatchersProvider.io) {
        transactionWriter.deleteAll()
        accountRepository.deleteAll()
        budgetWriter.deleteAll()
        categoryWriter.deleteAll()
        loanWriter.deleteAll()
        loanRecordWriter.deleteAll()
        plannedPaymentRuleWriter.deleteAll()
        tagsWriter.deleteAll()
        tagAssociationWriter.deleteAll()
        if (clearSettings) {
            settingsWriter.deleteAll()
        }
    }

    private fun createJsonDataFile(jsonString: String): File {
        val fileNamePrefix = "data"
        val fileNameSuffix = ".json"
        val outputDir = context.cacheDir

        val file = File.createTempFile(fileNamePrefix, fileNameSuffix, outputDir)
        FileOutputStream(file).use { it.write(jsonString.toByteArray(Charsets.UTF_16)) }

        return file
    }

    suspend fun generateJsonBackup(
        startInstant: Instant? = null,
        endInstant: Instant? = null
    ): String {
        return withContext(dispatchersProvider.io) {
            val accounts = async { accountDao.findAll() }
            val budgets = async { budgetDao.findAll() }
            val categories = async { categoryDao.findAll() }
            val loanRecords = async { loanRecordDao.findAll() }
            val loans = async { loanDao.findAll() }
            val plannedPaymentRules =
                async { plannedPaymentRuleDao.findAll() }
            val settings = async { settingsDao.findAll() }
            val transactions = async { transactionDao.findAll() }
            val sharedPrefs = async { getSharedPrefsData() }
            val tags = async { tagsReader.findAll() }
            val tagAssociations = async { tagAssociationReader.findAll() }

            val allTransactions = transactions.await()
            val isFiltered = startInstant != null || endInstant != null
            val exportedTransactions = if (!isFiltered) {
                allTransactions
            } else {
                allTransactions.filter { trn ->
                    val ts = trn.dateTime ?: trn.dueDate ?: return@filter false
                    val afterStart = startInstant == null || !ts.isBefore(startInstant)
                    val beforeEnd = endInstant == null || !ts.isAfter(endInstant)
                    afterStart && beforeEnd
                }
            }
            val allTagAssociations = tagAssociations.await()
            val exportedTagAssociations = if (!isFiltered) {
                allTagAssociations
            } else {
                val txIds = exportedTransactions.map { it.id }.toHashSet()
                allTagAssociations.filter { it.associatedId in txIds }
            }

            val completeData = IvyWalletCompleteData(
                accounts = accounts.await(),
                budgets = budgets.await(),
                categories = categories.await(),
                loanRecords = loanRecords.await(),
                loans = loans.await(),
                plannedPaymentRules = plannedPaymentRules.await(),
                settings = settings.await(),
                transactions = exportedTransactions,
                sharedPrefs = sharedPrefs.await(),
                tags = tags.await(),
                tagAssociations = exportedTagAssociations
            )

            json.encodeToString(completeData)
        }
    }

    private companion object {
        private const val DATASTORE_BOOL_PREFIX = "ds_bool:"
        private const val SAVINGS_GOALS_PREFS = "ivy_savings_goals"
        private const val SAVINGS_GOALS_KEY = "savings_goals_list"
        private const val SAVINGS_GOALS_BACKUP_KEY = "savings_goals_json"
    }

    private suspend fun getSharedPrefsData(): HashMap<String, String> {
        val hashmap = HashMap<String, String>()
        hashmap[SharedPrefs.SHOW_NOTIFICATIONS] =
            sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true).toString()
        hashmap[SharedPrefs.REMINDER_HOUR] =
            sharedPrefs.getInt(SharedPrefs.REMINDER_HOUR, 20).toString()
        hashmap[SharedPrefs.REMINDER_MINUTE] =
            sharedPrefs.getInt(SharedPrefs.REMINDER_MINUTE, 0).toString()
        hashmap[SharedPrefs.APP_LOCK_ENABLED] =
            sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false).toString()
        hashmap[SharedPrefs.APP_LOCK_ONLY_ON_SCREEN_OFF] =
            sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ONLY_ON_SCREEN_OFF, false).toString()
        hashmap[SharedPrefs.HIDE_CURRENT_BALANCE] =
            sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false).toString()
        hashmap[SharedPrefs.HIDE_INCOME] =
            sharedPrefs.getBoolean(SharedPrefs.HIDE_INCOME, false).toString()
        hashmap[SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE] =
            sharedPrefs.getBoolean(SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE, false).toString()
        hashmap[SharedPrefs.SHOW_QUICK_LOG] =
            sharedPrefs.getBoolean(SharedPrefs.SHOW_QUICK_LOG, true).toString()
        hashmap[SharedPrefs.START_DATE_OF_MONTH] =
            sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, 1).toString()
        hashmap[SharedPrefs.DATA_BACKUP_COMPLETED] =
            sharedPrefs.getBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, false).toString()

        sharedPrefs.getString(SharedPrefs.THEME_ACCENT_COLOR, null)?.let {
            hashmap[SharedPrefs.THEME_ACCENT_COLOR] = it
        }
        sharedPrefs.getString(SharedPrefs.CATEGORY_SORT_ORDER, null)?.let {
            hashmap[SharedPrefs.CATEGORY_SORT_ORDER] = it
        }
        sharedPrefs.getString(SharedPrefs.QUICK_TRANSACTION_TEMPLATES, null)?.let {
            hashmap[SharedPrefs.QUICK_TRANSACTION_TEMPLATES] = it
        }
        hashmap[SharedPrefs.AUTO_BACKUP_ENABLED] =
            sharedPrefs.getBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, false).toString()
        sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_FREQUENCY, null)?.let {
            hashmap[SharedPrefs.AUTO_BACKUP_FREQUENCY] = it
        }
        hashmap[SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS] =
            sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS, 3).toString()
        hashmap[SharedPrefs.AUTO_BACKUP_KEEP_COUNT] =
            sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_KEEP_COUNT, 5).toString()
        sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, null)?.let {
            hashmap[SharedPrefs.AUTO_BACKUP_DIRECTORY_URI] = it
        }

        // Include DataStore feature toggles (prefix prevents colliding with SharedPrefs keys)
        try {
            val prefs = context.dataStore.data.first()
            prefs.asMap().forEach { (key, value) ->
                if (key.name.startsWith("feature_") && value is Boolean) {
                    hashmap["$DATASTORE_BOOL_PREFIX${key.name}"] = value.toString()
                }
            }
        } catch (e: Exception) {
            Timber.w("Failed to export DataStore feature flags: $e")
        }

        // Include Savings Goals stored in separate SharedPreferences
        try {
            val goalsPrefs = context.getSharedPreferences(SAVINGS_GOALS_PREFS, Context.MODE_PRIVATE)
            goalsPrefs?.getString(SAVINGS_GOALS_KEY, null)?.let {
                hashmap[SAVINGS_GOALS_BACKUP_KEY] = it
            }
        } catch (e: Exception) {
            Timber.w("Failed to export savings goals: $e")
        }

        return hashmap
    }

    private suspend fun restoreSharedPrefsData(prefsMap: Map<String, String>) {
        if (prefsMap.isEmpty()) return

        prefsMap[SharedPrefs.SHOW_NOTIFICATIONS]?.let {
            sharedPrefs.putBoolean(SharedPrefs.SHOW_NOTIFICATIONS, it.toBoolean())
        }
        prefsMap[SharedPrefs.REMINDER_HOUR]?.toIntOrNull()?.let {
            sharedPrefs.putInt(SharedPrefs.REMINDER_HOUR, it)
        }
        prefsMap[SharedPrefs.REMINDER_MINUTE]?.toIntOrNull()?.let {
            sharedPrefs.putInt(SharedPrefs.REMINDER_MINUTE, it)
        }
        prefsMap[SharedPrefs.APP_LOCK_ENABLED]?.let {
            sharedPrefs.putBoolean(SharedPrefs.APP_LOCK_ENABLED, it.toBoolean())
        }
        prefsMap[SharedPrefs.APP_LOCK_ONLY_ON_SCREEN_OFF]?.let {
            sharedPrefs.putBoolean(SharedPrefs.APP_LOCK_ONLY_ON_SCREEN_OFF, it.toBoolean())
        }
        prefsMap[SharedPrefs.HIDE_CURRENT_BALANCE]?.let {
            sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, it.toBoolean())
        }
        prefsMap[SharedPrefs.HIDE_INCOME]?.let {
            sharedPrefs.putBoolean(SharedPrefs.HIDE_INCOME, it.toBoolean())
        }
        prefsMap[SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE]?.let {
            sharedPrefs.putBoolean(SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE, it.toBoolean())
        }
        prefsMap[SharedPrefs.SHOW_QUICK_LOG]?.let {
            sharedPrefs.putBoolean(SharedPrefs.SHOW_QUICK_LOG, it.toBoolean())
        }
        prefsMap[SharedPrefs.START_DATE_OF_MONTH]?.toIntOrNull()?.let {
            sharedPrefs.putInt(SharedPrefs.START_DATE_OF_MONTH, it)
        }
        prefsMap[SharedPrefs.DATA_BACKUP_COMPLETED]?.let {
            sharedPrefs.putBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, it.toBoolean())
        }
        prefsMap[SharedPrefs.THEME_ACCENT_COLOR]?.let {
            sharedPrefs.putString(SharedPrefs.THEME_ACCENT_COLOR, it)
        }
        prefsMap[SharedPrefs.CATEGORY_SORT_ORDER]?.let {
            sharedPrefs.putString(SharedPrefs.CATEGORY_SORT_ORDER, it)
        }
        prefsMap[SharedPrefs.QUICK_TRANSACTION_TEMPLATES]?.let {
            sharedPrefs.putString(SharedPrefs.QUICK_TRANSACTION_TEMPLATES, it)
        }
        prefsMap[SharedPrefs.AUTO_BACKUP_ENABLED]?.let {
            sharedPrefs.putBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, it.toBoolean())
        }
        prefsMap[SharedPrefs.AUTO_BACKUP_FREQUENCY]?.let {
            sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_FREQUENCY, it)
        }
        prefsMap[SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS]?.toIntOrNull()?.let {
            sharedPrefs.putInt(SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS, it)
        }
        prefsMap[SharedPrefs.AUTO_BACKUP_KEEP_COUNT]?.toIntOrNull()?.let {
            sharedPrefs.putInt(SharedPrefs.AUTO_BACKUP_KEEP_COUNT, it)
        }
        prefsMap[SharedPrefs.AUTO_BACKUP_DIRECTORY_URI]?.let {
            sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, it)
        }

        val featureEntries = prefsMap.filterKeys { it.startsWith(DATASTORE_BOOL_PREFIX) }
        if (featureEntries.isNotEmpty()) {
            try {
                context.dataStore.edit { mutablePrefs ->
                    featureEntries.forEach { (prefKey, rawValue) ->
                        val dsKeyName = prefKey.removePrefix(DATASTORE_BOOL_PREFIX)
                        mutablePrefs[booleanPreferencesKey(dsKeyName)] = rawValue.toBoolean()
                    }
                }
            } catch (e: Exception) {
                Timber.w("Failed to restore DataStore feature flags: $e")
            }
        }

        prefsMap[SAVINGS_GOALS_BACKUP_KEY]?.let { goalsJson ->
            try {
                val goalsPrefs = context.getSharedPreferences(SAVINGS_GOALS_PREFS, Context.MODE_PRIVATE)
                goalsPrefs?.edit()?.putString(SAVINGS_GOALS_KEY, goalsJson)?.apply()
            } catch (e: Exception) {
                Timber.w("Failed to restore savings goals: $e")
            }
        }
    }

    suspend fun importBackupFile(
        backupFileUri: Uri,
        overwrite: Boolean = false,
        restoreSettings: Boolean = true,
        onProgress: suspend (progressPercent: Double) -> Unit
    ): ImportResult = withContext(dispatchersProvider.io) {
        return@withContext try {
            val jsonString = try {
                extractAndReadBackupZip(backupFileUri, onProgress)
            } catch (e: Exception) {
                fileSystem.read(backupFileUri, Charsets.UTF_16).getOrNull()
            } ?: ""

            importJson(
                jsonString = jsonString,
                onProgress = onProgress,
                clearCacheDir = true,
                overwrite = overwrite,
                restoreSettings = restoreSettings
            )
        } catch (e: Exception) {
            Timber.e("Import error: $e")
            ImportResult(
                rowsFound = 0,
                transactionsImported = 0,
                accountsImported = 0,
                categoriesImported = 0,
                failedRows = persistentListOf()
            )
        } finally {
            dataObserver.post(DataWriteEvent.AllDataChange)
        }
    }

    private suspend fun extractAndReadBackupZip(
        backupFileUri: Uri,
        onProgress: suspend (progressPercent: Double) -> Unit
    ): String? {
        val folderName = "backup" + System.currentTimeMillis()
        val cacheFolderPath = File(context.cacheDir, folderName)

        unzip(context, backupFileUri, cacheFolderPath)

        val filesArray = cacheFolderPath.listFiles()

        onProgress(0.05)

        if (filesArray == null || filesArray.isEmpty()) {
            error("Couldn't unzip")
        }

        val filesList = filesArray.toList().filter {
            hasJsonExtension(it)
        }

        onProgress(0.1)

        if (filesList.size != 1) {
            error("Didn't unzip exactly one file.")
        }

        return fileSystem.read(filesList[0].toUri(), Charsets.UTF_16).getOrNull()
    }

    suspend fun importJson(
        jsonString: String,
        onProgress: suspend (Double) -> Unit = {},
        clearCacheDir: Boolean = false,
        overwrite: Boolean = false,
        restoreSettings: Boolean = true,
    ): ImportResult {
        val ivyWalletCompleteData = if (overwrite) {
            json.decodeFromString<IvyWalletCompleteData>(jsonString)
        } else {
            val modifiedJsonString = accommodateExistingAccountsAndCategories(jsonString)
            modifiedJsonString?.let {
                json.decodeFromString<IvyWalletCompleteData>(it)
            } ?: error("Failed to parse backup JSON.")
        }

        if (overwrite) {
            clearAllData(clearSettings = true)
        }

        onProgress(0.4)
        insertDataToDb(
            completeData = ivyWalletCompleteData,
            onProgress = onProgress,
            restoreSettings = restoreSettings || overwrite
        )
        onProgress(1.0)

        if (clearCacheDir) {
            clearCacheDir()
        }

        return ImportResult(
            rowsFound = ivyWalletCompleteData.transactions.size,
            transactionsImported = ivyWalletCompleteData.transactions.size,
            accountsImported = ivyWalletCompleteData.accounts.size,
            categoriesImported = ivyWalletCompleteData.categories.size,
            failedRows = persistentListOf()
        )
    }

    private suspend fun accommodateExistingAccountsAndCategories(jsonString: String?): String? {
        if (jsonString == null) return null

        val ivyWalletCompleteData = json.decodeFromString<IvyWalletCompleteData>(jsonString)
        val replacementPairs = getReplacementPairs(ivyWalletCompleteData)

        if (replacementPairs.isEmpty()) return jsonString

        val replacementMap = replacementPairs.associate { "\"${it.first}\"" to "\"${it.second}\"" }
        val pattern = Regex(replacementMap.keys.joinToString("|") { Regex.escape(it) })
        return pattern.replace(jsonString) { match ->
            replacementMap[match.value] ?: match.value
        }
    }

    private suspend fun insertDataToDb(
        completeData: IvyWalletCompleteData,
        onProgress: suspend (progressPercent: Double) -> Unit = {},
        restoreSettings: Boolean = true
    ) {
        withContext(dispatchersProvider.io) {
            transactionWriter.saveMany(completeData.transactions)
            onProgress(0.6)

            val accounts = async {
                val domainAccounts = with(accountMapper) {
                    completeData.accounts.mapNotNull { entity ->
                        entity.toDomain().getOrNull()
                    }
                }
                accountRepository.saveMany(domainAccounts)
            }
            val budgets = async { budgetWriter.saveMany(completeData.budgets) }
            val categories =
                async { categoryWriter.saveMany(completeData.categories) }
            accounts.await()
            budgets.await()
            categories.await()

            onProgress(0.7)

            val loans = async { loanWriter.saveMany(completeData.loans) }
            val loanRecords =
                async { loanRecordWriter.saveMany(completeData.loanRecords) }

            loans.await()
            loanRecords.await()

            onProgress(0.8)

            val tags = async { tagsWriter.save(completeData.tags) }
            val tagAssociations = async { tagAssociationWriter.save(completeData.tagAssociations) }

            val plannedPayments =
                async { plannedPaymentRuleWriter.saveMany(completeData.plannedPaymentRules) }
            val settings = async {
                if (restoreSettings) {
                    settingsWriter.deleteAll()
                    settingsWriter.saveMany(completeData.settings)
                }
            }

            if (restoreSettings) {
                restoreSharedPrefsData(completeData.sharedPrefs)
            }

            plannedPayments.await()
            settings.await()
            tags.await()
            tagAssociations.await()

            onProgress(0.9)
        }
    }

    /** This is used to replace account & category Ids in backup data with existing Ids
     *  This removes the problem of duplicate Accounts & Categories
     *
     *  returns a Pair<A,B> of IDs where A is the UUID that needs to be replaced with B
     */
    private suspend fun getReplacementPairs(
        completeData: IvyWalletCompleteData
    ): List<Pair<UUID, UUID>> {
        return withContext(dispatchersProvider.io) {
            val existingAccountsList = accountDao.findAll()
            val existingCategoryList = categoryDao.findAll()

            val backupAccountsList = completeData.accounts
            val backupCategoryList = completeData.categories

            if (existingAccountsList.isEmpty() && existingCategoryList.isEmpty()) {
                return@withContext emptyList()
            }

            val sumAccountList = existingAccountsList + backupAccountsList
            val sumCategoriesList = existingCategoryList + backupCategoryList

            val accountsReplace = async {
                sumAccountList.groupBy { it.name }.filter { it.value.size == 2 }.map {
                    val accountsZero = it.value[0]
                    val accountsFirst = it.value[1]

                    if (backupAccountsList.contains(accountsZero)) {
                        Pair(accountsZero.id, accountsFirst.id)
                    } else {
                        Pair(accountsFirst.id, accountsZero.id)
                    }
                }
            }

            val categoriesReplace = async {
                sumCategoriesList.groupBy { it.name }.filter { it.value.size == 2 }.map {
                    val categoryZero = it.value[0]
                    val categoryFirst = it.value[1]

                    if (completeData.categories.contains(categoryZero)) {
                        Pair(categoryZero.id, categoryFirst.id)
                    } else {
                        Pair(categoryFirst.id, categoryZero.id)
                    }
                }
            }

            accountsReplace.await() + categoriesReplace.await()
        }
    }

    private fun hasJsonExtension(file: File): Boolean {
        val name = file.name
        val lastIndexOf = name.lastIndexOf(".")
        if (lastIndexOf == -1) {
            return false
        }

        return (name.substring(lastIndexOf).equals(".json", true))
    }

    private fun clearCacheDir() {
        context.cacheDir.deleteRecursively()
    }
}
