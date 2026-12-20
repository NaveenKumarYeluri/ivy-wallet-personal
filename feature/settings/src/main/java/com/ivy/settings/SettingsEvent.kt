package com.ivy.settings

import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.ThemeAccent
import com.ivy.domain.RootScreen

sealed interface SettingsEvent {
    data class SetCurrency(val newCurrency: String) : SettingsEvent
    data class SetName(val newName: String) : SettingsEvent
    data class ExportToCsv(
        val rootScreen: RootScreen,
        val exportRange: ExportDateRange = ExportDateRange()
    ) : SettingsEvent
    data class BackupData(
        val rootScreen: RootScreen,
        val exportRange: ExportDateRange = ExportDateRange()
    ) : SettingsEvent
    data class BackupEncryptedVault(
        val rootScreen: RootScreen,
        val password: String,
        val exportRange: ExportDateRange = ExportDateRange()
    ) : SettingsEvent
    data class RestoreEncryptedVault(
        val context: android.content.Context,
        val vaultUri: android.net.Uri,
        val password: String,
        val overwrite: Boolean = false
    ) : SettingsEvent
    data object SwitchTheme : SettingsEvent
    data class SetTheme(val theme: Theme) : SettingsEvent
    data class SetAccent(val accent: ThemeAccent) : SettingsEvent
    data class SetLockApp(val lockApp: Boolean) : SettingsEvent
    data class SetLockOnlyOnScreenOff(val lockOnlyOnScreenOff: Boolean) : SettingsEvent
    data class SetShowNotifications(val showNotifications: Boolean) : SettingsEvent
    data class SetReminderTime(val hour: Int, val minute: Int) : SettingsEvent
    data object PickReminderTime : SettingsEvent
    data object SendTestReminder : SettingsEvent
    data class SetHideCurrentBalance(val hideCurrentBalance: Boolean) : SettingsEvent
    data class SetHideIncome(val hideIncome: Boolean) : SettingsEvent
    data class SetTransfersAsIncomeExpense(val treatTransfersAsIncomeExpense: Boolean) :
        SettingsEvent
    data class SetShowQuickLog(val showQuickLog: Boolean) : SettingsEvent

    data class SetStartDateOfMonth(val startDate: Int) : SettingsEvent
    data class SaveAutoBackupConfig(
        val enabled: Boolean,
        val frequency: String,
        val customDays: Int,
        val keepCount: Int,
        val directoryUri: String?
    ) : SettingsEvent
    data object RunAutoBackupNow : SettingsEvent
    data class SaveAutoEncryptBackupConfig(
        val enabled: Boolean,
        val frequency: String,
        val customDays: Int,
        val keepCount: Int,
        val directoryUri: String?,
        val password: String
    ) : SettingsEvent
    data object RunAutoEncryptBackupNow : SettingsEvent
    data object DeleteCloudUserData : SettingsEvent
    data object DeleteAllUserData : SettingsEvent
    data object SwitchLanguage : SettingsEvent
}
