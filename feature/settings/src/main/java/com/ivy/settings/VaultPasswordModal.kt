package com.ivy.settings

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
import com.ivy.wallet.ui.theme.Red
import com.ivy.wallet.ui.theme.White
import com.ivy.wallet.ui.theme.components.IvyTitleTextField
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalSave
import java.util.UUID

@Composable
fun BoxWithConstraintsScope.VaultPasswordModal(
    visible: Boolean,
    isRestore: Boolean = false,
    dismiss: () -> Unit,
    onPasswordConfirmed: (password: String, overwrite: Boolean) -> Unit
) {
    val modalId = remember { UUID.randomUUID() }
    var password by remember(visible) { mutableStateOf(TextFieldValue("")) }
    var confirmPassword by remember(visible) { mutableStateOf(TextFieldValue("")) }
    var overwrite by remember(visible) { mutableStateOf(false) }
    var errorMessage by remember(visible) { mutableStateOf<String?>(null) }

    val passwordKeyboardOptions = remember {
        KeyboardOptions(
            autoCorrect = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            capitalization = KeyboardCapitalization.None
        )
    }

    IvyModal(
        id = modalId,
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSave {
                if (password.text.length < 4) {
                    errorMessage = "Password must be at least 4 characters"
                } else if (!isRestore && password.text != confirmPassword.text) {
                    errorMessage = "Passwords do not match"
                } else {
                    errorMessage = null
                    onPasswordConfirmed(password.text, isRestore && overwrite)
                    dismiss()
                }
            }
        }
    ) {
        Spacer(Modifier.height(32.dp))

        Text(
            modifier = Modifier.padding(start = 32.dp),
            text = if (isRestore) "Decrypt Vault Backup" else "Set Vault Password",
            style = UI.typo.b1.style(
                fontWeight = FontWeight.ExtraBold,
                color = UI.colors.pureInverse
            )
        )

        Spacer(Modifier.height(8.dp))

        Text(
            modifier = Modifier.padding(horizontal = 32.dp),
            text = if (isRestore) {
                "Enter your AES-256 password to decrypt and restore your Ivy Wallet vault backup (.ivybkp)."
            } else {
                "Your data will be encrypted with AES-256-GCM. Make sure to remember this password, as it cannot be recovered without it."
            },
            style = UI.typo.c.style(
                color = UI.colors.gray
            )
        )

        if (isRestore) {
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(UI.shapes.rFull)
                        .background(if (!overwrite) UI.colors.primary else UI.colors.medium)
                        .clickable { overwrite = false }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Append",
                        style = UI.typo.b2.style(
                            color = if (!overwrite) White else UI.colors.pureInverse,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(UI.shapes.rFull)
                        .background(if (overwrite) Red else UI.colors.medium)
                        .clickable { overwrite = true }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Overwrite",
                        style = UI.typo.b2.style(
                            color = if (overwrite) White else UI.colors.pureInverse,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            if (overwrite) {
                Spacer(Modifier.height(8.dp))
                Text(
                    modifier = Modifier.padding(horizontal = 32.dp),
                    text = "Existing data and settings will be replaced with this backup.",
                    style = UI.typo.c.style(
                        color = Red,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Column(modifier = Modifier.padding(horizontal = 32.dp)) {
            IvyTitleTextField(
                value = password,
                hint = "Enter vault password",
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = passwordKeyboardOptions
            ) {
                password = it
            }

            if (!isRestore) {
                Spacer(Modifier.height(16.dp))

                IvyTitleTextField(
                    value = confirmPassword,
                    hint = "Confirm vault password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = passwordKeyboardOptions
                ) {
                    confirmPassword = it
                }
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMessage ?: "",
                    style = UI.typo.c.style(
                        color = Red,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}
