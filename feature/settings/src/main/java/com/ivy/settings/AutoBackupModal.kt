package com.ivy.settings

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.legacy.ivyWalletCtx
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.White
import com.ivy.wallet.ui.theme.components.IvyTitleTextField
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalPositiveButton
import com.ivy.wallet.ui.theme.modal.ModalTitle
import java.util.UUID

@Composable
fun BoxWithConstraintsScope.AutoBackupModal(
    visible: Boolean,
    title: String = "Auto Backup (ZIP)",
    requirePassword: Boolean = false,
    initialEnabled: Boolean,
    initialFrequency: String,
    initialCustomDays: Int,
    initialKeepCount: Int,
    initialDirectoryUri: String?,
    initialPassword: String = "",
    dismiss: () -> Unit,
    onSave: (
        enabled: Boolean,
        frequency: String,
        customDays: Int,
        keepCount: Int,
        directoryUri: String?,
        password: String
    ) -> Unit,
    onBackupNow: () -> Unit
) {
    val modalId = remember { UUID.randomUUID() }
    val ivyContext = ivyWalletCtx()

    var enabled by remember(visible) { mutableStateOf(initialEnabled) }
    var frequency by remember(visible) { mutableStateOf(initialFrequency) }
    var customDays by remember(visible) {
        mutableStateOf(TextFieldValue(initialCustomDays.coerceAtLeast(1).toString()))
    }
    var keepPreset by remember(visible) {
        mutableStateOf(
            when (initialKeepCount) {
                5 -> "5"
                10 -> "10"
                else -> "CUSTOM"
            }
        )
    }
    var customKeepCount by remember(visible) {
        mutableStateOf(TextFieldValue(initialKeepCount.coerceAtLeast(1).toString()))
    }
    var directoryUri by remember(visible) { mutableStateOf(initialDirectoryUri) }
    var password by remember(visible) { mutableStateOf(TextFieldValue(initialPassword)) }

    val numericKeyboard = remember {
        KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done
        )
    }
    val passwordKeyboard = remember {
        KeyboardOptions(
            autoCorrect = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            capitalization = KeyboardCapitalization.None
        )
    }

    val resolvedCustomDays = customDays.text.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val resolvedKeepCount = when (keepPreset) {
        "5" -> 5
        "10" -> 10
        else -> customKeepCount.text.toIntOrNull()?.coerceAtLeast(1) ?: 5
    }
    val passwordValid = !requirePassword || password.text.length >= 4
    val canSave = !enabled || (!directoryUri.isNullOrBlank() && passwordValid)

    IvyModal(
        id = modalId,
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            ModalPositiveButton(
                text = "Save",
                iconStart = R.drawable.ic_check,
                enabled = canSave
            ) {
                onSave(
                    enabled,
                    frequency,
                    resolvedCustomDays,
                    resolvedKeepCount,
                    directoryUri,
                    password.text
                )
                dismiss()
            }
        }
    ) {
        Spacer(Modifier.height(32.dp))

        ModalTitle(text = title)

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Enable / Disable row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(UI.shapes.r3)
                    .background(UI.colors.medium)
                    .clickable { enabled = !enabled }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enable Auto Backup",
                        style = UI.typo.b2.style(
                            color = UI.colors.pureInverse,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (requirePassword) {
                            "Automatically save encrypted .ivybkp backups on schedule"
                        } else {
                            "Automatically save ZIP backups on schedule"
                        },
                        style = UI.typo.c.style(color = UI.colors.gray)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(UI.shapes.rFull)
                        .background(if (enabled) UI.colors.primary else UI.colors.pure)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (enabled) "ON" else "OFF",
                        style = UI.typo.c.style(
                            color = if (enabled) White else UI.colors.pureInverse,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }
            }

            // Frequency selector
            Text(
                modifier = Modifier.padding(horizontal = 4.dp),
                text = "Schedule Frequency",
                style = UI.typo.c.style(
                    color = UI.colors.gray,
                    fontWeight = FontWeight.Bold
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "DAILY" to "Daily",
                    "WEEKLY" to "Weekly",
                    "MONTHLY" to "Monthly",
                    "CUSTOM" to "Custom"
                ).forEach { (key, label) ->
                    val selected = frequency == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(UI.shapes.rFull)
                            .background(if (selected) UI.colors.primary else UI.colors.medium)
                            .clickable { frequency = key }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = UI.typo.c.style(
                                color = if (selected) White else UI.colors.pureInverse,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            if (frequency == "CUSTOM") {
                IvyTitleTextField(
                    value = customDays,
                    hint = "Repeat every N days",
                    keyboardOptions = numericKeyboard
                ) {
                    val digitsOnly = it.text.filter(Char::isDigit)
                    customDays = it.copy(text = digitsOnly)
                }
            }

            // Retention selector
            Text(
                modifier = Modifier.padding(horizontal = 4.dp),
                text = "Keep Backups (oldest deleted automatically)",
                style = UI.typo.c.style(
                    color = UI.colors.gray,
                    fontWeight = FontWeight.Bold
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "5" to "Keep 5",
                    "10" to "Keep 10",
                    "CUSTOM" to "Custom"
                ).forEach { (key, label) ->
                    val selected = keepPreset == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(UI.shapes.rFull)
                            .background(if (selected) UI.colors.primary else UI.colors.medium)
                            .clickable { keepPreset = key }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = UI.typo.c.style(
                                color = if (selected) White else UI.colors.pureInverse,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            if (keepPreset == "CUSTOM") {
                IvyTitleTextField(
                    value = customKeepCount,
                    hint = "Number of backups to keep",
                    keyboardOptions = numericKeyboard
                ) {
                    val digitsOnly = it.text.filter(Char::isDigit)
                    customKeepCount = it.copy(text = digitsOnly)
                }
            }

            // Backup directory picker
            Text(
                modifier = Modifier.padding(horizontal = 4.dp),
                text = "Backup Directory",
                style = UI.typo.c.style(
                    color = UI.colors.gray,
                    fontWeight = FontWeight.Bold
                )
            )

            val folderLabel = remember(directoryUri) {
                val raw = directoryUri
                if (raw.isNullOrBlank()) {
                    "Tap to choose backup folder"
                } else {
                    val decoded = Uri.decode(raw)
                    decoded.substringAfterLast(':').ifBlank { decoded }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(UI.shapes.r3)
                    .background(UI.colors.medium)
                    .clickable {
                        ivyContext.openDirectory { uri ->
                            directoryUri = uri.toString()
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = folderLabel,
                    style = UI.typo.b2.style(
                        color = if (directoryUri.isNullOrBlank()) UI.colors.gray else UI.colors.pureInverse,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "Choose",
                    style = UI.typo.c.style(
                        color = UI.colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            if (requirePassword) {
                Text(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    text = "Vault Password (min 4 characters)",
                    style = UI.typo.c.style(
                        color = UI.colors.gray,
                        fontWeight = FontWeight.Bold
                    )
                )

                IvyTitleTextField(
                    value = password,
                    hint = "Enter vault password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = passwordKeyboard
                ) {
                    password = it
                }
            }

            if (!directoryUri.isNullOrBlank() && passwordValid) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(UI.shapes.rFull)
                        .background(UI.colors.primary.copy(alpha = 0.14f))
                        .clickable {
                            onSave(
                                true,
                                frequency,
                                resolvedCustomDays,
                                resolvedKeepCount,
                                directoryUri,
                                password.text
                            )
                            enabled = true
                            onBackupNow()
                            dismiss()
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Back up now",
                        style = UI.typo.b2.style(
                            color = UI.colors.primary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
