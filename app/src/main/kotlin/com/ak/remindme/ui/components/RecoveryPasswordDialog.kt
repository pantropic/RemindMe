/*
 * Remind Me! – set alarms and notes for specific future dates.
 * Copyright (C) 2026 pantropic
 * Fork of RemindMe by VishnuSanal (GPL-3.0).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.ak.remindme.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.model.AppConstants
import java.security.SecureRandom

@Composable
fun RecoveryPasswordDialog(creating: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val min = AppConstants.RECOVERY_PASSWORD_MIN_LENGTH
    val valid = if (creating) password.length >= min && password == repeat else true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "Protect recovery key" else "Recovery key password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (creating) {
                        "This key can open all your synced data and locked notes. Use at least $min characters and keep the password safe."
                    } else {
                        "Enter the password chosen when the file was exported. Leave empty for a key exported by an older version."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                if (creating) {
                    OutlinedTextField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onConfirm(password) }) { Text("Continue") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private const val CODE_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"

private fun suggestPassword(): String {
    val random = SecureRandom()
    return List(4) { String(CharArray(4) { CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)] }) }.joinToString("-")
}

@Composable
fun SyncPasswordDialog(
    creating: Boolean,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val min = AppConstants.NOTE_PASSWORD_MIN_LENGTH
    val max = AppConstants.NOTE_PASSWORD_MAX_LENGTH
    val valid = !busy && if (creating) password.length in min..max && password == repeat else password.isNotEmpty()
    val transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "Create your password" else "Enter your password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (creating) {
                        "Your other devices only need this password. Use $min to $max characters and write it down: " +
                            "anyone who has it and your sync files can read your data."
                    } else {
                        "This data is already synced from another device. Type the password you chose there."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = transformation,
                )
                if (creating) {
                    PasswordStrengthBar(password)
                    OutlinedTextField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = transformation,
                    )
                    TextButton(
                        onClick = {
                            password = suggestPassword()
                            repeat = password
                            visible = true
                        },
                    ) { Text("Suggest a strong one") }
                }
                TextButton(onClick = { visible = !visible }) { Text(if (visible) "Hide" else "Show") }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(password) }) { Text(if (busy) "Working…" else "Continue") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}