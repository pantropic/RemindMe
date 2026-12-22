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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.model.AppConstants
import kotlinx.coroutines.launch

enum class LockModalMode { LOCK, UNLOCK, REMOVE }

@Composable
fun NoteLockDialog(
    mode: LockModalMode,
    noteTitle: String,
    onDismiss: () -> Unit,
    onConfirmLock: suspend (String, Boolean) -> Unit,
    onConfirmUnlock: suspend (String) -> String?,
    onConfirmRemove: suspend (String) -> String?,
    onForgotPassword: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var hideTitle by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val heading = when (mode) {
        LockModalMode.LOCK -> "Lock note"
        LockModalMode.UNLOCK -> "Unlock note"
        LockModalMode.REMOVE -> "Remove note lock"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (mode == LockModalMode.LOCK) RemindMeIcons.Lock else RemindMeIcons.Unlock,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(heading, style = MaterialTheme.typography.titleLarge)
                        if (noteTitle.isNotBlank()) {
                            Text(noteTitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }

                Text(
                    text = when (mode) {
                        LockModalMode.LOCK -> "Choose any password between ${AppConstants.NOTE_PASSWORD_MIN_LENGTH} and ${AppConstants.NOTE_PASSWORD_MAX_LENGTH} characters. No special rules required."
                        LockModalMode.UNLOCK -> "Enter the password to decrypt this note in memory. Edits will be re-encrypted with fresh nonces."
                        LockModalMode.REMOVE -> "Enter the current password to permanently decrypt and remove protection."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it.take(AppConstants.NOTE_PASSWORD_MAX_LENGTH + 4)
                        error = null
                    },
                    label = { Text(if (mode == LockModalMode.LOCK) "New password" else "Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(if (showPassword) RemindMeIcons.EyeOff else RemindMeIcons.Eye, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (mode == LockModalMode.LOCK) {
                    val lenOk = password.length in AppConstants.NOTE_PASSWORD_MIN_LENGTH..AppConstants.NOTE_PASSWORD_MAX_LENGTH
                    Text(
                        "${password.length} / ${AppConstants.NOTE_PASSWORD_MAX_LENGTH} characters",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (lenOk) cs.primary else cs.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it.take(AppConstants.NOTE_PASSWORD_MAX_LENGTH + 4)
                            error = null
                        },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = hideTitle, onCheckedChange = { hideTitle = it })
                        Text("Also encrypt and hide note title while locked", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (mode == LockModalMode.UNLOCK && onForgotPassword != null) {
                    TextButton(onClick = onForgotPassword) { Text("Forgot password? Use recovery key") }
                }

                Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(RemindMeIcons.Shield, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        Text("XChaCha20-Poly1305 · ML-KEM-768 post-quantum KEM", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }

                error?.let {
                    Surface(shape = RoundedCornerShape(14.dp), color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer, modifier = Modifier.padding(10.dp))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !busy,
                        colors = if (mode == LockModalMode.REMOVE) {
                            ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError)
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        shape = CircleShape,
                        onClick = {
                            if (mode == LockModalMode.LOCK) {
                                val validation = CryptoVault.validateNotePassword(password)
                                if (validation != null) {
                                    error = validation
                                    return@Button
                                }
                                if (password != confirmPassword) {
                                    error = "Passwords do not match."
                                    return@Button
                                }
                                busy = true
                                scope.launch {
                                    try {
                                        onConfirmLock(password, hideTitle)
                                    } catch (e: Exception) {
                                        error = e.message ?: "Unable to lock note."
                                        busy = false
                                    }
                                }
                            } else {
                                if (password.isEmpty()) {
                                    error = "Enter the note password."
                                    return@Button
                                }
                                busy = true
                                scope.launch {
                                    val err = if (mode == LockModalMode.UNLOCK) {
                                        onConfirmUnlock(password)
                                    } else {
                                        onConfirmRemove(password)
                                    }
                                    if (err != null) {
                                        error = err
                                        busy = false
                                    }
                                }
                            }
                        },
                    ) {
                        Text(
                            when {
                                busy -> "Working…"
                                mode == LockModalMode.LOCK -> "Lock note"
                                mode == LockModalMode.UNLOCK -> "Unlock"
                                else -> "Remove lock"
                            },
                        )
                    }
                }
            }
        }
    }
}
