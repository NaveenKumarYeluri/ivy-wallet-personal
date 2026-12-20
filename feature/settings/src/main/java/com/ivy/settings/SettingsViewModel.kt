package com.ivy.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.ThemeAccent
import com.ivy.base.legacy.refreshWidget
import com.ivy.data.backup.AutoBackupExecutor
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.model.primitive.AssetCode
import com.ivy.domain.RootScreen
import com.ivy.domain.backup.AutoBackupScheduler
import com.ivy.domain.usecase.csv.ExportCsvUseCase
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.frp.monad.Res
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.LogoutLogic
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.legacy.utils.getISOFormattedDateTime
import com.ivy.legacy.utils.ioThread
import com.ivy.legacy.utils.timeNowUTC
import com.ivy.legacy.utils.uiThread
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.global.UpdateStartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic

@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDao: SettingsDao,
    private val ivyContext: IvyWalletCtx,
    private val logoutLogic: LogoutLogic,
    private val sharedPrefs: SharedPrefs,
    private val backupDataUseCase: BackupDataUseCase,
    private val startDayOfMonthAct: StartDayOfMonthAct,
    private val updateStartDayOfMonthAct: UpdateStartDayOfMonthAct,
    private val syncExchangeRatesUseCase: SyncExchangeRatesUseCase,
    private val settingsAct: SettingsAct,
    private val updateSettingsAct: UpdateSettingsAct,
    private val settingsWriter: WriteSettingsDao,
    private val exportCsvUseCase: ExportCsvUseCase,
    private val transactionReminderLogic: TransactionReminderLogic,
    private val autoBackupScheduler: AutoBackupScheduler,
    private val autoBackupExecutor: AutoBackupExecutor,
    @ApplicationContext private val context: Context
) : ComposeViewModel<SettingsState, SettingsEvent>() {

    private val currencyCode = mutableStateOf("")
    private val name = mutableStateOf("")
    private val currentTheme = mutableStateOf<Theme>(Theme.AUTO)
    private val currentAccent = mutableStateOf<ThemeAccent>(ThemeAccent.GREEN)
    private val lockApp = mutableStateOf(false)
    private val lockOnlyOnScreenOff = mutableStateOf(false)
    private val showNotifications = mutableStateOf(true)
    private val reminderHour = mutableIntStateOf(20)
    private val reminderMinute = mutableIntStateOf(0)
    private val hideCurrentBalance = mutableStateOf(false)
    private val hideIncome = mutableStateOf(false)
    private val treatTransfersAsIncomeExpense = mutableStateOf(false)
    private val showQuickLog = mutableStateOf(true)
    private val startDateOfMonth = mutableIntStateOf(1)
    private val progressState = mutableStateOf(false)
    private val autoBackupEnabled = mutableStateOf(false)
    private val autoBackupFrequency = mutableStateOf("DAILY")
    private val autoBackupCustomDays = mutableIntStateOf(3)
    private val autoBackupKeepCount = mutableIntStateOf(5)
    private val autoBackupDirectoryUri = mutableStateOf<String?>(null)
    private val autoEncryptBackupEnabled = mutableStateOf(false)
    private val autoEncryptBackupFrequency = mutableStateOf("DAILY")
    private val autoEncryptBackupCustomDays = mutableIntStateOf(3)
    private val autoEncryptBackupKeepCount = mutableIntStateOf(5)
    private val autoEncryptBackupDirectoryUri = mutableStateOf<String?>(null)
    private val autoEncryptBackupPassword = mutableStateOf("")

    @Composable
    override fun uiState(): SettingsState {
        LaunchedEffect(Unit) {
            onStart()
        }

        return SettingsState(
            currencyCode = getCurrencyCode(),
            name = getName(),
            currentTheme = getCurrentTheme(),
            currentAccent = getCurrentAccent(),
            lockApp = getLockApp(),
            lockOnlyOnScreenOff = lockOnlyOnScreenOff.value,
            showNotifications = getShowNotifications(),
            reminderHour = reminderHour.intValue,
            reminderMinute = reminderMinute.intValue,
            hideCurrentBalance = getHideCurrentBalance(),
            treatTransfersAsIncomeExpense = getTreatTransfersAsIncomeExpense(),
            showQuickLog = showQuickLog.value,
            startDateOfMonth = getStartDateOfMonth(),
            progressState = getProgressState(),
            hideIncome = getHideIncome(),
            languageOptionVisible = isLanguageOptionVisible(),
            autoBackupEnabled = autoBackupEnabled.value,
            autoBackupFrequency = autoBackupFrequency.value,
            autoBackupCustomDays = autoBackupCustomDays.intValue,
            autoBackupKeepCount = autoBackupKeepCount.intValue,
            autoBackupDirectoryUri = autoBackupDirectoryUri.value,
            autoEncryptBackupEnabled = autoEncryptBackupEnabled.value,
            autoEncryptBackupFrequency = autoEncryptBackupFrequency.value,
            autoEncryptBackupCustomDays = autoEncryptBackupCustomDays.intValue,
            autoEncryptBackupKeepCount = autoEncryptBackupKeepCount.intValue,
            autoEncryptBackupDirectoryUri = autoEncryptBackupDirectoryUri.value,
            autoEncryptBackupPassword = autoEncryptBackupPassword.value
        )
    }

    private suspend fun onStart() {
        initializeCurrency()
        initializeName()
        initializeCurrentTheme()
        initializeCurrentAccent()
        initializeLockApp()
        initializeShowNotifications()
        initializeHideCurrentBalance()
        initializeHideIncome()
        initializeTransfersAsIncomeExpense()
        initializeShowQuickLog()
        initializeStartDateOfMonth()
        initializeAutoBackup()
    }

    private fun initializeAutoBackup() {
        autoBackupEnabled.value = sharedPrefs.getBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, false)
        autoBackupFrequency.value =
            sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_FREQUENCY, "DAILY") ?: "DAILY"
        autoBackupCustomDays.intValue =
            sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS, 3)
        autoBackupKeepCount.intValue =
            sharedPrefs.getInt(SharedPrefs.AUTO_BACKUP_KEEP_COUNT, 5)
        autoBackupDirectoryUri.value =
            sharedPrefs.getString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, null)
        autoEncryptBackupEnabled.value =
            sharedPrefs.getBoolean(SharedPrefs.AUTO_ENCRYPT_BACKUP_ENABLED, false)
        autoEncryptBackupFrequency.value =
            sharedPrefs.getString(SharedPrefs.AUTO_ENCRYPT_BACKUP_FREQUENCY, "DAILY") ?: "DAILY"
        autoEncryptBackupCustomDays.intValue =
            sharedPrefs.getInt(SharedPrefs.AUTO_ENCRYPT_BACKUP_CUSTOM_DAYS, 3)
        autoEncryptBackupKeepCount.intValue =
            sharedPrefs.getInt(SharedPrefs.AUTO_ENCRYPT_BACKUP_KEEP_COUNT, 5)
        autoEncryptBackupDirectoryUri.value =
            sharedPrefs.getString(SharedPrefs.AUTO_ENCRYPT_BACKUP_DIRECTORY_URI, null)
        autoEncryptBackupPassword.value =
            sharedPrefs.getSecretString(SharedPrefs.AUTO_ENCRYPT_BACKUP_PASSWORD, "") ?: ""
    }

    private suspend fun initializeCurrency() {
        val settings = ioThread {
            settingsDao.findFirst()
        }

        currencyCode.value = settings.currency
    }

    private suspend fun initializeName() {
        val settings = ioThread {
            settingsDao.findFirst()
        }

        name.value = settings.name
    }

    private suspend fun initializeCurrentTheme() {
        currentTheme.value = settingsAct(Unit).theme
    }

    private fun initializeCurrentAccent() {
        val accentName = sharedPrefs.getString(SharedPrefs.THEME_ACCENT_COLOR, ThemeAccent.GREEN.name)
        currentAccent.value = ThemeAccent.fromName(accentName)
    }

    private fun initializeLockApp() {
        lockApp.value = sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false)
        lockOnlyOnScreenOff.value =
            sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ONLY_ON_SCREEN_OFF, false)
    }

    private fun initializeShowNotifications() {
        showNotifications.value = sharedPrefs.getBoolean(
            SharedPrefs.SHOW_NOTIFICATIONS, true
        )
        reminderHour.intValue = sharedPrefs.getInt(SharedPrefs.REMINDER_HOUR, 20)
        reminderMinute.intValue = sharedPrefs.getInt(SharedPrefs.REMINDER_MINUTE, 0)
    }

    private fun initializeHideCurrentBalance() {
        hideCurrentBalance.value =
            sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
    }

    private fun initializeHideIncome() {
        hideIncome.value =
            sharedPrefs.getBoolean(SharedPrefs.HIDE_INCOME, false)
    }

    private fun initializeTransfersAsIncomeExpense() {
        treatTransfersAsIncomeExpense.value =
            sharedPrefs.getBoolean(SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE, false)
    }

    private fun initializeShowQuickLog() {
        showQuickLog.value = sharedPrefs.getBoolean(SharedPrefs.SHOW_QUICK_LOG, true)
    }

    private suspend fun initializeStartDateOfMonth() {
        startDateOfMonth.intValue = startDayOfMonthAct(Unit)
    }

    @Composable
    private fun getCurrencyCode(): String {
        return currencyCode.value
    }

    @Composable
    private fun getName(): String {
        return name.value
    }

    @Composable
    private fun getCurrentTheme(): Theme {
        return currentTheme.value
    }

    @Composable
    private fun getCurrentAccent(): ThemeAccent {
        return currentAccent.value
    }

    @Composable
    private fun getLockApp(): Boolean {
        return lockApp.value
    }

    @Composable
    private fun getShowNotifications(): Boolean {
        return showNotifications.value
    }

    @Composable
    private fun getHideCurrentBalance(): Boolean {
        return hideCurrentBalance.value
    }

    @Composable
    private fun getHideIncome(): Boolean {
        return hideIncome.value
    }

    @Composable
    private fun getTreatTransfersAsIncomeExpense(): Boolean {
        return treatTransfersAsIncomeExpense.value
    }

    @Composable
    private fun getStartDateOfMonth(): String {
        return startDateOfMonth.intValue.toString()
    }

    @Composable
    private fun getProgressState(): Boolean {
        return progressState.value
    }

    private fun isLanguageOptionVisible(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }

    override fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.SetCurrency -> setCurrency(event.newCurrency)
            is SettingsEvent.SetName -> setName(event.newName)
            is SettingsEvent.ExportToCsv -> exportToCSV(event.rootScreen, event.exportRange)
            is SettingsEvent.BackupData -> exportToZip(event.rootScreen, event.exportRange)
            is SettingsEvent.BackupEncryptedVault -> exportToEncryptedVault(
                event.rootScreen,
                event.password,
                event.exportRange
            )
            is SettingsEvent.RestoreEncryptedVault -> restoreEncryptedVault(
                context = event.context,
                vaultUri = event.vaultUri,
                password = event.password,
                overwrite = event.overwrite
            )
            SettingsEvent.SwitchTheme -> switchTheme()
            is SettingsEvent.SetTheme -> setTheme(event.theme)
            is SettingsEvent.SetAccent -> setAccent(event.accent)
            is SettingsEvent.SetLockApp -> setLockApp(event.lockApp)
            is SettingsEvent.SetLockOnlyOnScreenOff -> setLockOnlyOnScreenOff(event.lockOnlyOnScreenOff)
            is SettingsEvent.SetShowNotifications -> setShowNotifications(event.showNotifications)
            is SettingsEvent.SetReminderTime -> setReminderTime(event.hour, event.minute)
            SettingsEvent.PickReminderTime -> pickReminderTime()
            SettingsEvent.SendTestReminder -> sendTestReminder()
            is SettingsEvent.SetHideCurrentBalance -> setHideCurrentBalance(
                event.hideCurrentBalance
            )

            is SettingsEvent.SetHideIncome -> setHideIncome(
                event.hideIncome
            )

            is SettingsEvent.SetTransfersAsIncomeExpense -> setTransfersAsIncomeExpense(
                event.treatTransfersAsIncomeExpense
            )

            is SettingsEvent.SetShowQuickLog -> setShowQuickLog(event.showQuickLog)

            is SettingsEvent.SetStartDateOfMonth -> setStartDateOfMonth(event.startDate)
            is SettingsEvent.SaveAutoBackupConfig -> saveAutoBackupConfig(
                enabled = event.enabled,
                frequency = event.frequency,
                customDays = event.customDays,
                keepCount = event.keepCount,
                directoryUri = event.directoryUri
            )
            SettingsEvent.RunAutoBackupNow -> runAutoBackupNow()
            is SettingsEvent.SaveAutoEncryptBackupConfig -> saveAutoEncryptBackupConfig(
                enabled = event.enabled,
                frequency = event.frequency,
                customDays = event.customDays,
                keepCount = event.keepCount,
                directoryUri = event.directoryUri,
                password = event.password
            )
            SettingsEvent.RunAutoEncryptBackupNow -> runAutoEncryptBackupNow()

            SettingsEvent.DeleteCloudUserData -> deleteCloudUserData()
            SettingsEvent.DeleteAllUserData -> deleteAllUserData()
            SettingsEvent.SwitchLanguage -> switchLanguage()
        }
    }

    private fun setCurrency(newCurrency: String) {
        currencyCode.value = newCurrency

        viewModelScope.launch {
            ioThread {
                settingsWriter.save(
                    settingsDao.findFirst().copy(
                        currency = newCurrency
                    )
                )
            }
        }
    }

    private fun setName(newName: String) {
        name.value = newName

        viewModelScope.launch {
            ioThread {
                settingsWriter.save(
                    settingsDao.findFirst().copy(
                        name = newName
                    )
                )
            }
        }
    }

    private fun exportToCSV(rootScreen: RootScreen, exportRange: ExportDateRange) {
        ivyContext.createNewFile(
            "IvyWalletExport${exportRange.fileSuffix}_${
                timeNowUTC().getISOFormattedDateTime()
            }.csv"
        ) { fileUri ->
            viewModelScope.launch {
                val start = exportRange.startInstant
                val end = exportRange.endInstant
                exportCsvUseCase.exportToFile(
                    outputFile = fileUri,
                    exportScope = {
                        if (start != null && end != null) {
                            findAllBetween(startDate = start, endDate = end)
                        } else {
                            findAll()
                        }
                    }
                )

                rootScreen.shareCSVFile(
                    fileUri = fileUri
                )
            }
        }
    }

    private fun exportToZip(rootScreen: RootScreen, exportRange: ExportDateRange) {
        ivyContext.createNewFile(
            "IvyWalletBackup${exportRange.fileSuffix}_${
                timeNowUTC().getISOFormattedDateTime()
            }.zip"
        ) { fileUri ->
            viewModelScope.launch(Dispatchers.IO) {
                progressState.value = true
                backupDataUseCase.exportToFile(
                    zipFileUri = fileUri,
                    startInstant = exportRange.startInstant,
                    endInstant = exportRange.endInstant
                )
                progressState.value = false

                sharedPrefs.putBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, true)
                ivyContext.dataBackupCompleted = true

                uiThread {
                    rootScreen.shareZipFile(
                        fileUri = fileUri
                    )
                }
            }
        }
    }

    private fun exportToEncryptedVault(
        rootScreen: RootScreen,
        password: String,
        exportRange: ExportDateRange
    ) {
        ivyContext.createNewFile(
            "IvyWalletVault${exportRange.fileSuffix}_${
                timeNowUTC().getISOFormattedDateTime()
            }.ivybkp"
        ) { fileUri ->
            viewModelScope.launch(Dispatchers.IO) {
                progressState.value = true
                backupDataUseCase.exportEncryptedVault(
                    vaultUri = fileUri,
                    password = password.toCharArray(),
                    startInstant = exportRange.startInstant,
                    endInstant = exportRange.endInstant
                )
                progressState.value = false

                sharedPrefs.putBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, true)
                ivyContext.dataBackupCompleted = true

                uiThread {
                    rootScreen.shareZipFile(
                        fileUri = fileUri
                    )
                }
            }
        }
    }

    private fun restoreEncryptedVault(
        context: Context,
        vaultUri: Uri,
        password: String,
        overwrite: Boolean
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                progressState.value = true
                val result = backupDataUseCase.importEncryptedVault(
                    vaultUri = vaultUri,
                    password = password.toCharArray(),
                    overwrite = overwrite,
                    restoreSettings = overwrite
                ) {
                }
                if (overwrite) {
                    onStart()
                    ivyContext.initStartDayOfMonthInMemory(sharedPrefs = sharedPrefs)
                }
                progressState.value = false
                sharedPrefs.putBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, true)
                ivyContext.dataBackupCompleted = true

                uiThread {
                    if (overwrite) {
                        ivyContext.switchTheme(currentTheme.value)
                        ivyContext.switchAccent(currentAccent.value)
                    }
                    android.widget.Toast.makeText(
                        context,
                        "Vault restored successfully! (${result.transactionsImported} transactions, ${result.accountsImported} accounts)",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                progressState.value = false
                e.printStackTrace()
                uiThread {
                    val msg = when {
                        e is javax.crypto.AEADBadTagException || e.cause is javax.crypto.AEADBadTagException ->
                            "Invalid password or corrupted vault backup."
                        e is SecurityException -> e.message ?: "Authentication failed."
                        else -> "Failed to restore vault: ${e.localizedMessage ?: "Unknown error"}"
                    }
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun switchTheme() {
        viewModelScope.launch {
            settingsAct.getSettingsWithNextTheme().run {
                updateSettingsAct(this)
                ivyContext.switchTheme(this.theme)
                currentTheme.value = this.theme
            }
        }
    }

    private fun setTheme(newTheme: Theme) {
        currentTheme.value = newTheme
        ivyContext.switchTheme(newTheme)
        viewModelScope.launch {
            ioThread {
                val current = settingsDao.findFirst()
                settingsWriter.save(
                    current.copy(theme = newTheme)
                )
            }
        }
    }

    private fun setAccent(newAccent: ThemeAccent) {
        currentAccent.value = newAccent
        sharedPrefs.putString(SharedPrefs.THEME_ACCENT_COLOR, newAccent.name)
        ivyContext.switchAccent(newAccent)
    }

    private fun setLockApp(lock: Boolean) {
        lockApp.value = lock

        viewModelScope.launch {
            sharedPrefs.putBoolean(SharedPrefs.APP_LOCK_ENABLED, lock)
            refreshWidget(WalletBalanceWidgetReceiver::class.java)
        }
    }

    private fun setLockOnlyOnScreenOff(screenOffOnly: Boolean) {
        lockOnlyOnScreenOff.value = screenOffOnly

        viewModelScope.launch {
            sharedPrefs.putBoolean(SharedPrefs.APP_LOCK_ONLY_ON_SCREEN_OFF, screenOffOnly)
        }
    }

    private fun setShowNotifications(notificationsShow: Boolean) {
        showNotifications.value = notificationsShow

        viewModelScope.launch {
            sharedPrefs.putBoolean(SharedPrefs.SHOW_NOTIFICATIONS, notificationsShow)
            if (notificationsShow) {
                transactionReminderLogic.scheduleReminder(
                    hour = reminderHour.intValue,
                    minute = reminderMinute.intValue,
                    replace = true
                )
            } else {
                transactionReminderLogic.cancelReminder()
            }
        }
    }

    private fun setReminderTime(hour: Int, minute: Int) {
        reminderHour.intValue = hour
        reminderMinute.intValue = minute

        viewModelScope.launch {
            sharedPrefs.putInt(SharedPrefs.REMINDER_HOUR, hour)
            sharedPrefs.putInt(SharedPrefs.REMINDER_MINUTE, minute)
            if (showNotifications.value) {
                transactionReminderLogic.scheduleReminder(
                    hour = hour,
                    minute = minute,
                    replace = true
                )
            }
        }
    }

    private fun pickReminderTime() {
        ivyContext.timePicker(
            initialTime = LocalTime.of(reminderHour.intValue, reminderMinute.intValue)
        ) { pickedTime ->
            setReminderTime(pickedTime.hour, pickedTime.minute)
        }
    }

    private fun sendTestReminder() {
        transactionReminderLogic.sendTestNotification()
    }

    private fun setHideCurrentBalance(hideBalance: Boolean) {
        hideCurrentBalance.value = hideBalance

        viewModelScope.launch {
            sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, hideBalance)
        }
    }

    private fun setHideIncome(isHideIncome: Boolean) {
        hideIncome.value = isHideIncome

        viewModelScope.launch {
            sharedPrefs.putBoolean(SharedPrefs.HIDE_INCOME, isHideIncome)
        }
    }

    private fun setTransfersAsIncomeExpense(setTransfersAsIncomeExpense: Boolean) {
        treatTransfersAsIncomeExpense.value = setTransfersAsIncomeExpense

        viewModelScope.launch {
            sharedPrefs.putBoolean(
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
                treatTransfersAsIncomeExpense.value
            )
        }
    }

    private fun setShowQuickLog(show: Boolean) {
        showQuickLog.value = show

        viewModelScope.launch {
            sharedPrefs.putBoolean(SharedPrefs.SHOW_QUICK_LOG, show)
        }
    }

    private fun runAutoBackupNow() {
        viewModelScope.launch(Dispatchers.IO) {
            progressState.value = true
            val result = autoBackupExecutor.runZipBackup()
            progressState.value = false
            uiThread {
                val msg = result.fold(
                    onSuccess = { fileName -> "Auto backup saved: $fileName" },
                    onFailure = { err ->
                        "Auto backup failed: ${err.localizedMessage ?: "Check folder permissions"}"
                    }
                )
                android.widget.Toast.makeText(
                    context,
                    msg,
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun runAutoEncryptBackupNow() {
        viewModelScope.launch(Dispatchers.IO) {
            progressState.value = true
            val result = autoBackupExecutor.runEncryptedBackup()
            progressState.value = false
            uiThread {
                val msg = result.fold(
                    onSuccess = { fileName -> "Encrypted auto backup saved: $fileName" },
                    onFailure = { err ->
                        "Encrypted auto backup failed: ${err.localizedMessage ?: "Check folder permissions"}"
                    }
                )
                android.widget.Toast.makeText(
                    context,
                    msg,
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun saveAutoEncryptBackupConfig(
        enabled: Boolean,
        frequency: String,
        customDays: Int,
        keepCount: Int,
        directoryUri: String?,
        password: String
    ) {
        autoEncryptBackupEnabled.value = enabled
        autoEncryptBackupFrequency.value = frequency
        autoEncryptBackupCustomDays.intValue = customDays.coerceAtLeast(1)
        autoEncryptBackupKeepCount.intValue = keepCount.coerceAtLeast(1)
        autoEncryptBackupDirectoryUri.value = directoryUri
        autoEncryptBackupPassword.value = password

        sharedPrefs.putBoolean(SharedPrefs.AUTO_ENCRYPT_BACKUP_ENABLED, enabled)
        sharedPrefs.putString(SharedPrefs.AUTO_ENCRYPT_BACKUP_FREQUENCY, frequency)
        sharedPrefs.putInt(SharedPrefs.AUTO_ENCRYPT_BACKUP_CUSTOM_DAYS, customDays.coerceAtLeast(1))
        sharedPrefs.putInt(SharedPrefs.AUTO_ENCRYPT_BACKUP_KEEP_COUNT, keepCount.coerceAtLeast(1))
        sharedPrefs.putString(SharedPrefs.AUTO_ENCRYPT_BACKUP_DIRECTORY_URI, directoryUri)
        sharedPrefs.putSecretString(SharedPrefs.AUTO_ENCRYPT_BACKUP_PASSWORD, password)
        autoBackupScheduler.scheduleEncryptedOrCancel()
    }

    private fun saveAutoBackupConfig(
        enabled: Boolean,
        frequency: String,
        customDays: Int,
        keepCount: Int,
        directoryUri: String?
    ) {
        autoBackupEnabled.value = enabled
        autoBackupFrequency.value = frequency
        autoBackupCustomDays.intValue = customDays.coerceAtLeast(1)
        autoBackupKeepCount.intValue = keepCount.coerceAtLeast(1)
        autoBackupDirectoryUri.value = directoryUri

        sharedPrefs.putBoolean(SharedPrefs.AUTO_BACKUP_ENABLED, enabled)
        sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_FREQUENCY, frequency)
        sharedPrefs.putInt(SharedPrefs.AUTO_BACKUP_CUSTOM_DAYS, customDays.coerceAtLeast(1))
        sharedPrefs.putInt(SharedPrefs.AUTO_BACKUP_KEEP_COUNT, keepCount.coerceAtLeast(1))
        sharedPrefs.putString(SharedPrefs.AUTO_BACKUP_DIRECTORY_URI, directoryUri)
        autoBackupScheduler.scheduleOrCancel()
    }

    private fun setStartDateOfMonth(startDate: Int) {
        viewModelScope.launch {
            when (val res = updateStartDayOfMonthAct(startDate)) {
                is Res.Err -> {}
                is Res.Ok -> {
                    startDateOfMonth.intValue = res.data
                }
            }
        }
    }

    private fun deleteCloudUserData() {
        viewModelScope.launch {
            cloudLogout()
        }
    }

    private fun cloudLogout() {
        viewModelScope.launch {
            logoutLogic.cloudLogout()
        }
    }

    private fun deleteAllUserData() {
        viewModelScope.launch {
            logout()
        }
    }

    private fun logout() {
        viewModelScope.launch {
            logoutLogic.logout()
        }
    }

    private fun switchLanguage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS)
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.data = Uri.fromParts("package", context.packageName, null)
            context.applicationContext.startActivity(intent)
        }
    }
}
