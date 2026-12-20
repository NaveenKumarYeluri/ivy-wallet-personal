package com.ivy.settings

import android.net.Uri
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.base.legacy.Theme
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.ivy.base.legacy.ThemeAccent
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.design.l1_buildingBlocks.IconScale
import com.ivy.design.l1_buildingBlocks.IvyIconScaled
import com.ivy.design.utils.thenIf
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.rootScreen
import com.ivy.legacy.utils.drawColoredShadow
import com.ivy.legacy.utils.hasLockScreen
import com.ivy.navigation.FeaturesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.settings.modal.ChooseAccentColorModal
import com.ivy.settings.modal.ChooseThemeModal
import com.ivy.ui.R
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.ui.theme.Gradient
import com.ivy.wallet.ui.theme.GradientPrimary
import com.ivy.wallet.ui.theme.Gray
import com.ivy.wallet.ui.theme.Red
import com.ivy.wallet.ui.theme.White
import com.ivy.wallet.ui.theme.findContrastTextColor
import com.ivy.wallet.ui.theme.components.IvySwitch
import com.ivy.wallet.ui.theme.components.IvyToolbar
import com.ivy.wallet.ui.theme.modal.ChooseStartDateOfMonthModal
import com.ivy.wallet.ui.theme.modal.CurrencyModal
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.NameModal
import com.ivy.wallet.ui.theme.modal.ProgressModal

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.SettingsScreen() {
    val viewModel: SettingsViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()
    val rootScreen = rootScreen()
    val context = LocalContext.current

    UI(
        currencyCode = uiState.currencyCode,
        theme = uiState.currentTheme,
        currentAccent = uiState.currentAccent,
        onSwitchTheme = {
            viewModel.onEvent(SettingsEvent.SwitchTheme)
        },
        onSetTheme = {
            viewModel.onEvent(SettingsEvent.SetTheme(it))
        },
        onSetAccent = {
            viewModel.onEvent(SettingsEvent.SetAccent(it))
        },
        lockApp = uiState.lockApp,
        lockOnlyOnScreenOff = uiState.lockOnlyOnScreenOff,
        showNotifications = uiState.showNotifications,
        reminderHour = uiState.reminderHour,
        reminderMinute = uiState.reminderMinute,
        hideCurrentBalance = uiState.hideCurrentBalance,
        hideIncome = uiState.hideIncome,
        progressState = uiState.progressState,
        treatTransfersAsIncomeExpense = uiState.treatTransfersAsIncomeExpense,
        showQuickLog = uiState.showQuickLog,
        nameLocalAccount = uiState.name,
        startDateOfMonth = uiState.startDateOfMonth.toInt(),
        languageOptionVisible = uiState.languageOptionVisible,
        autoBackupEnabled = uiState.autoBackupEnabled,
        autoBackupFrequency = uiState.autoBackupFrequency,
        autoBackupCustomDays = uiState.autoBackupCustomDays,
        autoBackupKeepCount = uiState.autoBackupKeepCount,
        autoBackupDirectoryUri = uiState.autoBackupDirectoryUri,
        onSaveAutoBackup = { enabled, frequency, customDays, keepCount, dirUri ->
            viewModel.onEvent(
                SettingsEvent.SaveAutoBackupConfig(
                    enabled = enabled,
                    frequency = frequency,
                    customDays = customDays,
                    keepCount = keepCount,
                    directoryUri = dirUri
                )
            )
        },
        onRunAutoBackupNow = {
            viewModel.onEvent(SettingsEvent.RunAutoBackupNow)
        },
        autoEncryptBackupEnabled = uiState.autoEncryptBackupEnabled,
        autoEncryptBackupFrequency = uiState.autoEncryptBackupFrequency,
        autoEncryptBackupCustomDays = uiState.autoEncryptBackupCustomDays,
        autoEncryptBackupKeepCount = uiState.autoEncryptBackupKeepCount,
        autoEncryptBackupDirectoryUri = uiState.autoEncryptBackupDirectoryUri,
        autoEncryptBackupPassword = uiState.autoEncryptBackupPassword,
        onSaveAutoEncryptBackup = { enabled, frequency, customDays, keepCount, dirUri, password ->
            viewModel.onEvent(
                SettingsEvent.SaveAutoEncryptBackupConfig(
                    enabled = enabled,
                    frequency = frequency,
                    customDays = customDays,
                    keepCount = keepCount,
                    directoryUri = dirUri,
                    password = password
                )
            )
        },
        onRunAutoEncryptBackupNow = {
            viewModel.onEvent(SettingsEvent.RunAutoEncryptBackupNow)
        },
        onSetCurrency = {
            viewModel.onEvent(SettingsEvent.SetCurrency(it))
        },
        onSetName = {
            viewModel.onEvent(SettingsEvent.SetName(it))
        },
        onBackupData = { exportRange ->
            viewModel.onEvent(SettingsEvent.BackupData(rootScreen, exportRange))
        },
        onBackupEncryptedVault = { password, exportRange ->
            viewModel.onEvent(SettingsEvent.BackupEncryptedVault(rootScreen, password, exportRange))
        },
        onRestoreEncryptedVault = { vaultUri, password, overwrite ->
            viewModel.onEvent(
                SettingsEvent.RestoreEncryptedVault(
                    context = context,
                    vaultUri = vaultUri,
                    password = password,
                    overwrite = overwrite
                )
            )
        },
        onExportToCSV = { exportRange ->
            viewModel.onEvent(SettingsEvent.ExportToCsv(rootScreen, exportRange))
        },
        onSetLockApp = {
            viewModel.onEvent(SettingsEvent.SetLockApp(it))
        },
        onSetLockOnlyOnScreenOff = {
            viewModel.onEvent(SettingsEvent.SetLockOnlyOnScreenOff(it))
        },
        onSetShowNotifications = {
            viewModel.onEvent(SettingsEvent.SetShowNotifications(it))
        },
        onPickReminderTime = {
            viewModel.onEvent(SettingsEvent.PickReminderTime)
        },
        onSendTestReminder = {
            viewModel.onEvent(SettingsEvent.SendTestReminder)
        },
        onSetHideCurrentBalance = {
            viewModel.onEvent(SettingsEvent.SetHideCurrentBalance(it))
        },
        onSetHideIncome = {
            viewModel.onEvent(SettingsEvent.SetHideIncome(it))
        },
        onSetStartDateOfMonth = {
            viewModel.onEvent(SettingsEvent.SetStartDateOfMonth(it))
        },
        onSetTreatTransfersAsIncExp = {
            viewModel.onEvent(SettingsEvent.SetTransfersAsIncomeExpense(it))
        },
        onSetShowQuickLog = {
            viewModel.onEvent(SettingsEvent.SetShowQuickLog(it))
        },
        onDeleteAllUserData = {
            viewModel.onEvent(SettingsEvent.DeleteAllUserData)
        },
        onDeleteCloudUserData = {
            viewModel.onEvent(SettingsEvent.DeleteCloudUserData)
        },
        onSwitchLanguage = {
            viewModel.onEvent(SettingsEvent.SwitchLanguage)
        }
    )
}

@ExperimentalFoundationApi
@Composable
@Suppress("LongMethod")
private fun BoxWithConstraintsScope.UI(
    currencyCode: String,
    theme: Theme,
    onSwitchTheme: () -> Unit,
    currentAccent: ThemeAccent = ThemeAccent.GREEN,
    onSetTheme: (Theme) -> Unit = {},
    onSetAccent: (ThemeAccent) -> Unit = {},
    lockApp: Boolean,
    lockOnlyOnScreenOff: Boolean = false,
    nameLocalAccount: String?,
    languageOptionVisible: Boolean,
    onSetCurrency: (String) -> Unit,
    startDateOfMonth: Int = 1,
    showNotifications: Boolean = true,
    reminderHour: Int = 20,
    reminderMinute: Int = 0,
    hideCurrentBalance: Boolean = false,
    hideIncome: Boolean = false,
    progressState: Boolean = false,
    treatTransfersAsIncomeExpense: Boolean = false,
    showQuickLog: Boolean = true,
    onSetName: (String) -> Unit = {},
    onBackupData: (ExportDateRange) -> Unit = {},
    onBackupEncryptedVault: (String, ExportDateRange) -> Unit = { _, _ -> },
    onRestoreEncryptedVault: (Uri, String, Boolean) -> Unit = { _, _, _ -> },
    onExportToCSV: (ExportDateRange) -> Unit = {},
    onSetLockApp: (Boolean) -> Unit = {},
    onSetLockOnlyOnScreenOff: (Boolean) -> Unit = {},
    onSetShowNotifications: (Boolean) -> Unit = {},
    onPickReminderTime: () -> Unit = {},
    onSendTestReminder: () -> Unit = {},
    onSetTreatTransfersAsIncExp: (Boolean) -> Unit = {},
    onSetShowQuickLog: (Boolean) -> Unit = {},
    onSetHideCurrentBalance: (Boolean) -> Unit = {},
    onSetHideIncome: (Boolean) -> Unit = {},
    onSetStartDateOfMonth: (Int) -> Unit = {},
    autoBackupEnabled: Boolean = false,
    autoBackupFrequency: String = "DAILY",
    autoBackupCustomDays: Int = 3,
    autoBackupKeepCount: Int = 5,
    autoBackupDirectoryUri: String? = null,
    onSaveAutoBackup: (Boolean, String, Int, Int, String?) -> Unit = { _, _, _, _, _ -> },
    onRunAutoBackupNow: () -> Unit = {},
    autoEncryptBackupEnabled: Boolean = false,
    autoEncryptBackupFrequency: String = "DAILY",
    autoEncryptBackupCustomDays: Int = 3,
    autoEncryptBackupKeepCount: Int = 5,
    autoEncryptBackupDirectoryUri: String? = null,
    autoEncryptBackupPassword: String = "",
    onSaveAutoEncryptBackup: (Boolean, String, Int, Int, String?, String) -> Unit = { _, _, _, _, _, _ -> },
    onRunAutoEncryptBackupNow: () -> Unit = {},
    onDeleteAllUserData: () -> Unit = {},
    onDeleteCloudUserData: () -> Unit = {},
    onSwitchLanguage: () -> Unit = {}
) {
    var currencyModalVisible by remember { mutableStateOf(false) }
    var nameModalVisible by remember { mutableStateOf(false) }
    var chooseStartDateOfMonthVisible by remember { mutableStateOf(false) }
    var themeModalVisible by remember { mutableStateOf(false) }
    var accentModalVisible by remember { mutableStateOf(false) }
    var deleteCloudDataModalVisible by remember { mutableStateOf(false) }
    var deleteAllDataModalVisible by remember { mutableStateOf(false) }
    var deleteAllDataModalFinalVisible by remember { mutableStateOf(false) }
    var vaultModalVisible by remember { mutableStateOf(false) }
    var restoreVaultModalVisible by remember { mutableStateOf(false) }
    var pendingRestoreVaultUri by remember { mutableStateOf<Uri?>(null) }
    var pendingExportAction by remember { mutableStateOf<String?>(null) }
    var pendingVaultExportRange by remember { mutableStateOf(ExportDateRange()) }
    var autoBackupModalVisible by remember { mutableStateOf(false) }
    var autoEncryptBackupModalVisible by remember { mutableStateOf(false) }
    val ivyCtx = com.ivy.legacy.ivyWalletCtx()
    val nav = navigation()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("settings_lazy_column")
    ) {
        stickyHeader {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UI.colors.pure)
            ) {
                IvyToolbar(
                    onBack = { nav.onBackPressed() },
                ) {
                    Spacer(Modifier.weight(1f))

                    val rootScreen = rootScreen()
                    Text(
                        text = "${rootScreen.buildVersionName} (${rootScreen.buildVersionCode})",
                        style = UI.typo.nC.style(
                            color = UI.colors.gray,
                            fontWeight = FontWeight.Bold
                        )
                    )

                    Spacer(Modifier.width(32.dp))
                }
            }
            // onboarding toolbar include paddingBottom 16.dp
        }

        item {
            Spacer(Modifier.height(8.dp))

            Text(
                modifier = Modifier.padding(start = 32.dp),
                text = stringResource(R.string.settings),
                style = UI.typo.h2.style(
                    fontWeight = FontWeight.Black
                )
            )

            Spacer(Modifier.height(24.dp))

            CurrencyButton(currency = currencyCode) {
                currencyModalVisible = true
            }

            Spacer(Modifier.height(12.dp))

            AccountCard(
                nameLocalAccount = nameLocalAccount,
            ) {
                nameModalVisible = true
            }

//            Spacer(Modifier.height(20.dp))
//            Premium()
        }

        item {
            SettingsSectionDivider(text = stringResource(R.string.import_export))

            Spacer(Modifier.height(16.dp))

            val nav = navigation()
            ExportCSV {
                pendingExportAction = "csv"
            }

            Spacer(Modifier.height(12.dp))

            SettingsDefaultButton(
                icon = R.drawable.ic_vue_security_shield,
                text = stringResource(R.string.backup_data),
                iconPadding = 8.dp
            ) {
                pendingExportAction = "zip"
            }

            Spacer(Modifier.height(12.dp))

            val autoBackupDesc = if (autoBackupEnabled) {
                val freqLabel = when (autoBackupFrequency) {
                    "WEEKLY" -> "Weekly"
                    "MONTHLY" -> "Monthly"
                    "CUSTOM" -> "Every $autoBackupCustomDays days"
                    else -> "Daily"
                }
                "$freqLabel • Keep $autoBackupKeepCount"
            } else {
                "Off • Schedule daily, weekly, monthly or custom"
            }

            SettingsDefaultButton(
                icon = R.drawable.ic_vue_security_shield,
                text = "Auto Backup (ZIP)",
                description = autoBackupDesc,
                iconPadding = 8.dp
            ) {
                autoBackupModalVisible = true
            }

            Spacer(Modifier.height(12.dp))

            SettingsDefaultButton(
                icon = R.drawable.ic_vue_security_shield_security,
                text = "Encrypted Vault Backup",
                description = "AES-256 password-protected backup (.ivybkp)",
                iconPadding = 8.dp
            ) {
                pendingExportAction = "vault"
            }

            Spacer(Modifier.height(12.dp))

            val autoEncryptDesc = if (autoEncryptBackupEnabled) {
                val freqLabel = when (autoEncryptBackupFrequency) {
                    "WEEKLY" -> "Weekly"
                    "MONTHLY" -> "Monthly"
                    "CUSTOM" -> "Every $autoEncryptBackupCustomDays days"
                    else -> "Daily"
                }
                "$freqLabel • Keep $autoEncryptBackupKeepCount"
            } else {
                "Off • Schedule encrypted .ivybkp auto backup"
            }

            SettingsDefaultButton(
                icon = R.drawable.ic_vue_security_shield_security,
                text = "Auto Backup (Encrypted)",
                description = autoEncryptDesc,
                iconPadding = 8.dp
            ) {
                autoEncryptBackupModalVisible = true
            }

            Spacer(Modifier.height(12.dp))

            SettingsDefaultButton(
                icon = R.drawable.ic_vue_security_shield_security,
                text = "Restore Encrypted Vault",
                description = "Decrypt & restore from AES-256 backup (.ivybkp)",
                iconPadding = 8.dp
            ) {
                ivyCtx.openFile { uri ->
                    pendingRestoreVaultUri = uri
                    restoreVaultModalVisible = true
                }
            }

            Spacer(Modifier.height(12.dp))

            SettingsPrimaryButton(
                icon = R.drawable.ic_export_csv,
                text = stringResource(R.string.import_data),
                backgroundGradient = GradientPrimary
            ) {
                nav.navigateTo(
                    ImportScreen(
                        launchedFromOnboarding = false
                    )
                )
            }
        }

        item {
            SettingsSectionDivider(text = stringResource(R.string.app_settings))

            Spacer(Modifier.height(16.dp))

            AppThemeButton(
                icon = when (theme) {
                    Theme.LIGHT -> R.drawable.home_more_menu_light_mode
                    Theme.DARK -> R.drawable.home_more_menu_dark_mode
                    Theme.AMOLED_DARK -> R.drawable.home_more_menu_amoled_dark_mode
                    Theme.AUTO -> R.drawable.home_more_menu_auto_mode
                },
                label = when (theme) {
                    Theme.LIGHT -> stringResource(R.string.light_mode)
                    Theme.DARK -> stringResource(R.string.dark_mode)
                    Theme.AMOLED_DARK -> stringResource(R.string.amoled_mode)
                    Theme.AUTO -> stringResource(R.string.auto_mode)
                }
            ) {
                themeModalVisible = true
            }

            Spacer(Modifier.height(12.dp))

            AccentColorButton(
                accent = currentAccent
            ) {
                accentModalVisible = true
            }

            Spacer(Modifier.height(12.dp))

            val nav = navigation()

            if (languageOptionVisible) {
                SettingsDefaultButton(
                    icon = R.drawable.ic_vue_location_global,
                    iconPadding = 6.dp,
                    text = stringResource(R.string.language),
                    description = Locale.getDefault().displayName
                ) {
                    onSwitchLanguage()
                }

                Spacer(Modifier.height(12.dp))
            }

            val settingsContext = LocalContext.current
            AppSwitch(
                lockApp = lockApp,
                onSetLockApp = { enabled ->
                    if (enabled && !hasLockScreen(settingsContext)) {
                        Toast.makeText(
                            settingsContext,
                            "Please set a screen lock (PIN, pattern, or password) in device settings for App Lock to work.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    onSetLockApp(enabled)
                },
                text = stringResource(R.string.lock_app),
                icon = R.drawable.ic_custom_fingerprint_m
            )

            if (lockApp) {
                Spacer(Modifier.height(8.dp))

                AppSwitch(
                    lockApp = lockOnlyOnScreenOff,
                    onSetLockApp = onSetLockOnlyOnScreenOff,
                    text = "Lock only when screen turns off",
                    description = "Stay unlocked when switching apps until screen turns off",
                    icon = R.drawable.ic_custom_fingerprint_m
                )
            }

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = showNotifications,
                onSetLockApp = onSetShowNotifications,
                text = stringResource(R.string.show_notifications),
                icon = R.drawable.ic_notification_m
            )

            if (showNotifications) {
                Spacer(Modifier.height(8.dp))

                val context = LocalContext.current
                val formattedReminderTime = remember(reminderHour, reminderMinute) {
                    val is24 = android.text.format.DateFormat.is24HourFormat(context)
                    val time = LocalTime.of(reminderHour, reminderMinute)
                    val pattern = if (is24) "HH:mm" else "hh:mm a"
                    time.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
                }

                SettingsButtonRow(
                    onClick = onPickReminderTime
                ) {
                    Spacer(Modifier.width(12.dp))

                    IvyIconScaled(
                        icon = R.drawable.ic_clock,
                        tint = UI.colors.primary,
                        iconScale = IconScale.M,
                        padding = 0.dp
                    )

                    Spacer(Modifier.width(8.dp))

                    Column(
                        Modifier
                            .weight(1f)
                            .padding(top = 16.dp, bottom = 16.dp, end = 8.dp)
                    ) {
                        Text(
                            text = "Daily Reminder Time",
                            style = UI.typo.b2.style(
                                color = UI.colors.pureInverse,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Remind to record daily spending",
                            style = UI.typo.nB2.style(
                                color = Gray,
                                fontWeight = FontWeight.Normal
                            ).copy(fontSize = 14.sp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(UI.shapes.rFull)
                            .background(UI.colors.primary.copy(alpha = 0.15f), UI.shapes.rFull)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = formattedReminderTime,
                            style = UI.typo.nB2.style(
                                color = UI.colors.primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(Modifier.width(16.dp))
                }

                Spacer(Modifier.height(8.dp))

                SettingsButtonRow(
                    onClick = {
                        onSendTestReminder()
                        Toast.makeText(
                            context,
                            "Test reminder notification sent!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Spacer(Modifier.width(12.dp))

                    IvyIconScaled(
                        icon = R.drawable.ic_notification_m,
                        tint = UI.colors.pureInverse,
                        iconScale = IconScale.M,
                        padding = 0.dp
                    )

                    Spacer(Modifier.width(8.dp))

                    Column(
                        Modifier
                            .weight(1f)
                            .padding(top = 14.dp, bottom = 14.dp, end = 8.dp)
                    ) {
                        Text(
                            text = "Test Reminder Notification",
                            style = UI.typo.b2.style(
                                color = UI.colors.pureInverse,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    IvyIconScaled(
                        icon = R.drawable.ic_arrow_right,
                        tint = UI.colors.gray,
                        iconScale = IconScale.S,
                        padding = 0.dp
                    )

                    Spacer(Modifier.width(16.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = hideCurrentBalance,
                onSetLockApp = onSetHideCurrentBalance,
                text = stringResource(R.string.hide_balance),
                description = stringResource(R.string.hide_balance_description),
                icon = R.drawable.ic_hide_m
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = hideIncome,
                onSetLockApp = onSetHideIncome,
                text = stringResource(R.string.hide_income),
                description = stringResource(R.string.hide_income_description),
                icon = R.drawable.ic_hide_m
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = treatTransfersAsIncomeExpense,
                onSetLockApp = onSetTreatTransfersAsIncExp,
                text = stringResource(R.string.transfers_as_income_expense),
                description = stringResource(R.string.transfers_as_income_expense_description),
                icon = R.drawable.ic_custom_transfer_m
            )

            Spacer(Modifier.height(12.dp))

            AppSwitch(
                lockApp = showQuickLog,
                onSetLockApp = onSetShowQuickLog,
                text = "Show Quick Log",
                description = "Display quick transaction templates on Home",
                icon = R.drawable.ic_vue_main_flash
            )

            Spacer(Modifier.height(12.dp))

            StartDateOfMonth(
                startDateOfMonth = startDateOfMonth
            ) {
                chooseStartDateOfMonthVisible = true
            }

            Spacer(Modifier.height(12.dp))

            CustomFeatures(
                onClick = { nav.navigateTo(FeaturesScreen) }
            )
        }

        item {
            SettingsSectionDivider(
                text = stringResource(R.string.danger_zone),
                color = Red
            )

            Spacer(Modifier.height(16.dp))

            SettingsPrimaryButton(
                icon = R.drawable.ic_delete,
                text = stringResource(R.string.delete_all_user_data),
                backgroundGradient = Gradient.solid(Red)
            ) {
                deleteAllDataModalVisible = true
            }
        }

        item {
            Spacer(modifier = Modifier.height(120.dp)) // last item spacer
        }
    }

    CurrencyModal(
        title = stringResource(R.string.set_currency),
        initialCurrency = IvyCurrency.fromCode(currencyCode),
        visible = currencyModalVisible,
        dismiss = { currencyModalVisible = false }
    ) {
        onSetCurrency(it)
    }

    NameModal(
        visible = nameModalVisible,
        name = nameLocalAccount ?: "",
        dismiss = { nameModalVisible = false }
    ) {
        onSetName(it)
    }

    AutoBackupModal(
        visible = autoBackupModalVisible,
        title = "Auto Backup (ZIP)",
        requirePassword = false,
        initialEnabled = autoBackupEnabled,
        initialFrequency = autoBackupFrequency,
        initialCustomDays = autoBackupCustomDays,
        initialKeepCount = autoBackupKeepCount,
        initialDirectoryUri = autoBackupDirectoryUri,
        dismiss = { autoBackupModalVisible = false },
        onSave = { enabled, freq, days, keep, dir, _ ->
            onSaveAutoBackup(enabled, freq, days, keep, dir)
        },
        onBackupNow = onRunAutoBackupNow
    )

    AutoBackupModal(
        visible = autoEncryptBackupModalVisible,
        title = "Auto Backup (Encrypted)",
        requirePassword = true,
        initialEnabled = autoEncryptBackupEnabled,
        initialFrequency = autoEncryptBackupFrequency,
        initialCustomDays = autoEncryptBackupCustomDays,
        initialKeepCount = autoEncryptBackupKeepCount,
        initialDirectoryUri = autoEncryptBackupDirectoryUri,
        initialPassword = autoEncryptBackupPassword,
        dismiss = { autoEncryptBackupModalVisible = false },
        onSave = onSaveAutoEncryptBackup,
        onBackupNow = onRunAutoEncryptBackupNow
    )

    ExportRangeModal(
        visible = pendingExportAction != null,
        title = when (pendingExportAction) {
            "csv" -> "Export CSV Range"
            "zip" -> "Backup ZIP Range"
            else -> "Encrypted Vault Range"
        },
        dismiss = { pendingExportAction = null }
    ) { range ->
        when (pendingExportAction) {
            "csv" -> onExportToCSV(range)
            "zip" -> onBackupData(range)
            "vault" -> {
                pendingVaultExportRange = range
                vaultModalVisible = true
            }
        }
        pendingExportAction = null
    }

    VaultPasswordModal(
        visible = vaultModalVisible,
        isRestore = false,
        dismiss = { vaultModalVisible = false }
    ) { password, _ ->
        onBackupEncryptedVault(password, pendingVaultExportRange)
    }

    VaultPasswordModal(
        visible = restoreVaultModalVisible,
        isRestore = true,
        dismiss = {
            restoreVaultModalVisible = false
            pendingRestoreVaultUri = null
        }
    ) { password, overwrite ->
        pendingRestoreVaultUri?.let { uri ->
            onRestoreEncryptedVault(uri, password, overwrite)
        }
        pendingRestoreVaultUri = null
    }

    ChooseStartDateOfMonthModal(
        visible = chooseStartDateOfMonthVisible,
        selectedStartDateOfMonth = startDateOfMonth,
        dismiss = { chooseStartDateOfMonthVisible = false }
    ) {
        onSetStartDateOfMonth(it)
    }

    DeleteModal(
        title = stringResource(R.string.delete_all_user_data_question),
        description = stringResource(
            R.string.delete_all_user_data_warning,
            stringResource(R.string.your_account)
        ),
        visible = deleteAllDataModalVisible,
        dismiss = { deleteAllDataModalVisible = false },
        onDelete = {
            deleteAllDataModalVisible = false
            deleteAllDataModalFinalVisible = true
        }
    )

    DeleteModal(
        title = stringResource(
            R.string.confirm_all_userd_data_deletion,
            stringResource(R.string.all_of_your_data)
        ),
        description = stringResource(R.string.final_deletion_warning),
        visible = deleteAllDataModalFinalVisible,
        dismiss = { deleteAllDataModalFinalVisible = false },
        onDelete = {
            onDeleteAllUserData()
        }
    )

    ChooseThemeModal(
        visible = themeModalVisible,
        currentTheme = theme,
        dismiss = { themeModalVisible = false },
        onThemeSelected = onSetTheme
    )

    ChooseAccentColorModal(
        visible = accentModalVisible,
        currentAccent = currentAccent,
        dismiss = { accentModalVisible = false },
        onAccentSelected = onSetAccent
    )

    ProgressModal(
        title = stringResource(R.string.exporting_data),
        description = stringResource(R.string.exporting_data_description),
        visible = progressState
    )
}

@Composable
private fun StartDateOfMonth(
    startDateOfMonth: Int,
    onClick: () -> Unit
) {
    SettingsButtonRow(
        onClick = onClick
    ) {
        Spacer(Modifier.width(12.dp))

        IvyIconScaled(
            icon = R.drawable.ic_custom_calendar_m,
            tint = UI.colors.pureInverse,
            iconScale = IconScale.M,
            padding = 2.dp
        )

        Spacer(Modifier.width(8.dp))

        Text(
            modifier = Modifier.padding(vertical = 20.dp),
            text = stringResource(R.string.start_date_of_month),
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(Modifier.weight(1f))

        Text(
            text = startDateOfMonth.toString(),
            style = UI.typo.nB2.style(
                fontWeight = FontWeight.ExtraBold,
                color = UI.colors.pureInverse
            )
        )

        Spacer(Modifier.width(32.dp))
    }
}

@Composable
private fun CustomFeatures(
    onClick: () -> Unit
) {
    SettingsButtonRow(
        onClick = onClick
    ) {
        Spacer(Modifier.width(12.dp))

        IvyIconScaled(
            icon = R.drawable.ic_custom_programming_m,
            tint = UI.colors.pureInverse,
            iconScale = IconScale.M,
            padding = 0.dp
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            modifier = Modifier.padding(vertical = 20.dp),
            text = stringResource(R.string.advanced_features),
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun AppThemeButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit
) {
    SettingsPrimaryButton(
        icon = icon,
        text = label,
        backgroundGradient = Gradient.solid(UI.colors.medium),
        textColor = UI.colors.pureInverse,
        iconPadding = 6.dp,
        description = stringResource(R.string.choose_theme),
        onClick = onClick
    )
}

@Composable
private fun AccentColorButton(
    accent: ThemeAccent,
    onClick: () -> Unit
) {
    SettingsButtonRow(
        onClick = onClick
    ) {
        Spacer(Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(accent.colorHex), CircleShape)
                .border(2.dp, UI.colors.pure, CircleShape)
        )

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 18.dp)
        ) {
            Text(
                text = stringResource(R.string.accent_color),
                style = UI.typo.b2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.Bold
                )
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = accent.title,
                style = UI.typo.c.style(
                    color = UI.colors.gray,
                    fontWeight = FontWeight.Medium
                )
            )
        }

        Spacer(Modifier.width(8.dp))

        IvyIconScaled(
            icon = R.drawable.ic_expand_more,
            tint = UI.colors.gray,
            iconScale = IconScale.S,
            padding = 0.dp
        )

        Spacer(Modifier.width(12.dp))
    }
}

@Composable
private fun AppSwitch(
    lockApp: Boolean,
    onSetLockApp: (Boolean) -> Unit,
    text: String,
    icon: Int,
    description: String = "",
) {
    SettingsButtonRow(
        onClick = {
            onSetLockApp(!lockApp)
        }
    ) {
        Spacer(Modifier.width(12.dp))

        IvyIconScaled(
            icon = icon,
            tint = UI.colors.pureInverse,
            iconScale = IconScale.M,
            padding = 0.dp
        )

        Spacer(Modifier.width(8.dp))

        Column(
            Modifier
                .weight(1f)
                .padding(top = 20.dp, bottom = 20.dp, end = 8.dp)
        ) {
            Text(
                text = text,
                style = UI.typo.b2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.Bold
                )
            )
            if (description.isNotEmpty()) {
                Text(
                    modifier = Modifier.padding(end = 8.dp),
                    text = description,
                    style = UI.typo.nB2.style(
                        color = Gray,
                        fontWeight = FontWeight.Normal
                    ).copy(fontSize = 14.sp)
                )
            }
        }

        // Spacer(Modifier.weight(1f))

        IvySwitch(enabled = lockApp)

        Spacer(Modifier.width(16.dp))
    }
}

@Composable
private fun AccountCard(
    nameLocalAccount: String?,
    onCardClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(UI.shapes.r2)
            .background(UI.colors.medium, UI.shapes.r2)
            .clickable {
                onCardClick()
            }
    ) {
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_profile_card"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(24.dp))

            Text(
                text = stringResource(R.string.account_uppercase),
                style = UI.typo.c.style(
                    fontWeight = FontWeight.Black,
                    color = UI.colors.gray
                )
            )
        }

        Spacer(Modifier.height(4.dp))

        AccountCardLocalAccount(
            name = nameLocalAccount,
        )

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AccountCardLocalAccount(
    name: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(20.dp))
        IvyIconScaled(
            icon = R.drawable.ic_local_account,
            iconScale = IconScale.M
        )

        Spacer(Modifier.width(12.dp))

        Text(
            modifier = Modifier
                .weight(1f)
                .testTag("local_account_name"),
            text = if (!name.isNullOrBlank()) name else stringResource(R.string.anonymous),
            style = UI.typo.b2.style(
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(Modifier.width(12.dp))
    }
}

@Composable
private fun ExportCSV(
    onExportToCSV: () -> Unit
) {
    SettingsDefaultButton(
        icon = R.drawable.ic_vue_pc_printer,
        text = stringResource(R.string.export_to_csv),
        iconPadding = 6.dp,
        description = stringResource(R.string.do_not_use_for_backup_purposes)
    ) {
        onExportToCSV()
    }
}

@Composable
private fun SettingsPrimaryButton(
    @DrawableRes icon: Int,
    text: String,
    hasShadow: Boolean = true,
    backgroundGradient: Gradient = Gradient.solid(UI.colors.medium),
    textColor: Color? = null,
    iconPadding: Dp = 0.dp,
    description: String? = null,
    onClick: () -> Unit
) {
    val contrastColor = textColor ?: findContrastTextColor(backgroundGradient.startColor)
    SettingsButtonRow(
        hasShadow = hasShadow,
        backgroundGradient = backgroundGradient,
        onClick = onClick
    ) {
        Spacer(Modifier.width(12.dp))

        IvyIconScaled(
            icon = icon,
            tint = contrastColor,
            iconScale = IconScale.M,
            padding = iconPadding
        )

        Spacer(Modifier.width(8.dp))

        Column(
            Modifier
                .weight(1f)
                .padding(top = 20.dp, bottom = 20.dp, end = 8.dp)
        ) {
            Text(
                text = text,
                style = UI.typo.b2.style(
                    color = contrastColor,
                    fontWeight = FontWeight.Bold,
                )
            )
            if (!description.isNullOrEmpty()) {
                Text(
                    modifier = Modifier.padding(end = 8.dp),
                    text = description,
                    style = UI.typo.nB2.style(
                        color = contrastColor.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Normal
                    ).copy(fontSize = 14.sp)
                )
            }
        }
    }
}

@Composable
private fun SettingsButtonRow(
    onClick: (() -> Unit)?,
    hasShadow: Boolean = false,
    backgroundGradient: Gradient = Gradient.solid(UI.colors.medium),
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .thenIf(hasShadow) {
                drawColoredShadow(color = backgroundGradient.startColor)
            }
            .fillMaxWidth()
            .clip(UI.shapes.r4)
            .background(backgroundGradient.asHorizontalBrush(), UI.shapes.r4)
            .thenIf(onClick != null) {
                clickable {
                    onClick?.invoke()
                }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
private fun AccountCardButton(
    @DrawableRes icon: Int,
    text: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(UI.shapes.rFull)
            .background(UI.colors.pure, UI.shapes.rFull)
            .clickable {
                onClick()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(12.dp))

        IvyIconScaled(
            icon = icon,
            iconScale = IconScale.M
        )

        Spacer(Modifier.width(4.dp))

        Text(
            modifier = Modifier
                .padding(vertical = 10.dp),
            text = text,
            style = UI.typo.b2.style(
                fontWeight = FontWeight.Bold,
                color = UI.colors.pureInverse
            )
        )

        Spacer(Modifier.width(24.dp))
    }
}

@Composable
private fun CurrencyButton(
    currency: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .border(2.dp, UI.colors.medium, UI.shapes.r4)
            .clickable {
                onClick()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(12.dp))

        IvyIconScaled(
            icon = R.drawable.ic_currency,
            iconScale = IconScale.M,
            padding = 0.dp
        )

        Spacer(Modifier.width(8.dp))

        Text(
            modifier = Modifier.padding(vertical = 20.dp),
            text = stringResource(R.string.set_currency),
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(Modifier.weight(1f))

        Text(
            text = currency,
            style = UI.typo.b1.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )

        Spacer(Modifier.height(4.dp))

        IvyIconScaled(
            icon = R.drawable.ic_arrow_right,
            iconScale = IconScale.M
        )

        Spacer(Modifier.width(24.dp))
    }
}

@Composable
private fun SettingsSectionDivider(
    text: String,
    color: Color = Gray
) {
    Column {
        Spacer(Modifier.height(32.dp))

        Text(
            modifier = Modifier.padding(start = 32.dp),
            text = text,
            style = UI.typo.b2.style(
                color = color,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun SettingsDefaultButton(
    @DrawableRes icon: Int,
    text: String,
    iconPadding: Dp = 0.dp,
    description: String? = null,
    onClick: () -> Unit,
) {
    SettingsPrimaryButton(
        icon = icon,
        text = text,
        backgroundGradient = Gradient.solid(UI.colors.medium),
        textColor = UI.colors.pureInverse,
        iconPadding = iconPadding,
        description = description
    ) {
        onClick()
    }
}

@ExperimentalFoundationApi
@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            nameLocalAccount = null,
            theme = Theme.AUTO,
            onSwitchTheme = {},
            lockApp = false,
            currencyCode = "BGN",
            onSetCurrency = {},
            languageOptionVisible = true
        )
    }
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme)
}