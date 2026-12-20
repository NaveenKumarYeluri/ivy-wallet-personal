package com.ivy.settings

import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.ThemeAccent

data class SettingsState(
    val currencyCode: String,
    val name: String,
    val currentTheme: Theme,
    val currentAccent: ThemeAccent,
    val lockApp: Boolean,
    val lockOnlyOnScreenOff: Boolean = false,
    val showNotifications: Boolean,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val hideCurrentBalance: Boolean,
    val hideIncome: Boolean,
    val treatTransfersAsIncomeExpense: Boolean,
    val showQuickLog: Boolean = true,
    val startDateOfMonth: String,
    val progressState: Boolean,
    val languageOptionVisible: Boolean,
    val autoBackupEnabled: Boolean = false,
    val autoBackupFrequency: String = "DAILY",
    val autoBackupCustomDays: Int = 3,
    val autoBackupKeepCount: Int = 5,
    val autoBackupDirectoryUri: String? = null,
    val autoEncryptBackupEnabled: Boolean = false,
    val autoEncryptBackupFrequency: String = "DAILY",
    val autoEncryptBackupCustomDays: Int = 3,
    val autoEncryptBackupKeepCount: Int = 5,
    val autoEncryptBackupDirectoryUri: String? = null,
    val autoEncryptBackupPassword: String = ""
)
