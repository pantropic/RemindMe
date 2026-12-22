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

package com.ak.remindme.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ak.remindme.core.backup.BackupArchive
import com.ak.remindme.core.backup.BackupArchiveInfo
import com.ak.remindme.core.backup.BackupChecksumStatus
import com.ak.remindme.core.logic.parseMillisToDeviceTimeFormat
import com.ak.remindme.ui.components.RemindMeIcons
import kotlinx.coroutines.launch

data class ExportConfirmationInfo(
    val filename: String,
    val isPasswordProtected: Boolean,
    val checksumFingerprint: String,
)

@Composable
fun BackupModal(
    initialTab: Int,
    reminderCount: Int,
    noteCount: Int,
    lockedNoteCount: Int,
    widgetCount: Int,
    lastExport: ExportConfirmationInfo?,
    selectedImportName: String?,
    selectedImportInfo: BackupArchiveInfo?,
    importError: String?,
    onDismiss: () -> Unit,
    onCreateBackup: (password: String?, advancedMode: Boolean) -> Unit,
    onPickImportZip: () -> Unit,
    onRestoreBackup: suspend (password: String?) -> String?,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(initialTab) }

    var advancedMode by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var exportConfirm by remember { mutableStateOf("") }
    var showExportPw by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }

    var importPassword by remember { mutableStateOf("") }
    var showImportPw by remember { mutableStateOf(false) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var isRestoring by remember { mutableStateOf(false) }

    val warningContainer = Color(0xFFFFF3CD)
    val warningContent = Color(0xFF664D03)
    val warningBorder = Color(0xFFFFDA6A)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = 540.dp)
                .heightIn(max = 680.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Encrypted Backup (.zip)", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(RemindMeIcons.Close, contentDescription = "Close")
                    }
                }

                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Export") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Import") })
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (tab == 0) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Includes $reminderCount reminders, $noteCount notes ($lockedNoteCount locked, their content stays locked), $widgetCount widgets, settings, and a SHA-256 damage check.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }

                        Text(
                            "The archive is encrypted with your password and includes your recovery key.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )

                        run {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Advanced password mode", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Allows longer passphrases (at least 8 characters).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                Switch(checked = advancedMode, onCheckedChange = { advancedMode = it; exportError = null })
                            }

                            if (advancedMode) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cs.errorContainer,
                                    border = BorderStroke(1.dp, cs.error.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(RemindMeIcons.Warning, contentDescription = null, tint = cs.onErrorContainer, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "Security warning: Weak or short passwords drastically increase offline guessing risk if this archive is accessed by someone else.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onErrorContainer,
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = exportPassword,
                                onValueChange = { exportPassword = it; exportError = null },
                                label = { Text(if (advancedMode) "Passphrase (8+ characters)" else "Password (12–20 characters)") },
                                singleLine = true,
                                visualTransformation = if (showExportPw) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showExportPw = !showExportPw }) {
                                        Icon(if (showExportPw) RemindMeIcons.EyeOff else RemindMeIcons.Eye, contentDescription = "Toggle password", modifier = Modifier.size(18.dp))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = exportConfirm,
                                onValueChange = { exportConfirm = it; exportError = null },
                                label = { Text("Confirm password") },
                                singleLine = true,
                                visualTransformation = if (showExportPw) VisualTransformation.None else PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        exportError?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
                        }

                        Button(
                            onClick = {
                                run validate@{
                                    val err = BackupArchive.validateBackupPassword(exportPassword, advancedMode)
                                    if (err != null) {
                                        exportError = err
                                        return@Button
                                    }
                                    if (exportPassword != exportConfirm) {
                                        exportError = "Passwords do not match."
                                        return@Button
                                    }
                                    onCreateBackup(exportPassword, advancedMode)
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(RemindMeIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create & Save .zip Backup")
                        }

                        lastExport?.let { exp ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cs.primaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Backup saved", style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer)
                                    Text(exp.filename, style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer)
                                    Text(
                                        "SHA-256 fingerprint: ${exp.checksumFingerprint}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = cs.onPrimaryContainer,
                                    )
                                    Text(
                                        if (exp.isPasswordProtected) "Mode: Password + ML-KEM-768 protected" else "Mode: NOT encrypted. Anyone with this file can read it.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onPrimaryContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                restoreError = null
                                onPickImportZip()
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(RemindMeIcons.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(selectedImportName ?: "Choose .zip backup file")
                        }

                        importError?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
                        }

                        selectedImportInfo?.let { info ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cs.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Archive v${info.version} · ${info.shardCount} encrypted shard(s)", style = MaterialTheme.typography.labelLarge)
                                    Text("Created: ${parseMillisToDeviceTimeFormat(info.createdAt)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    Text(
                                        if (info.isPasswordProtected) "Password protected" else "No password required",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }

                            val chk = info.checksum
                            if (chk.status == BackupChecksumStatus.VERIFIED) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cs.primaryContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(RemindMeIcons.Shield, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                        Column {
                                            Text("Checksum verified", style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer)
                                            Text(
                                                chk.actual,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                color = cs.onPrimaryContainer,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = warningContainer,
                                    border = BorderStroke(1.dp, warningBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(RemindMeIcons.Warning, contentDescription = null, tint = warningContent, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = if (chk.status == BackupChecksumStatus.MISSING) "Embedded checksum missing" else "Checksum mismatch — caution",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = warningContent,
                                            )
                                        }
                                        chk.warning?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall, color = warningContent)
                                        }
                                        if (chk.expected != null) {
                                            Text(
                                                "Expected: ${chk.expected}\nActual:   ${chk.actual}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = warningContent,
                                            )
                                        } else {
                                            Text(
                                                "Computed: ${chk.actual}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = warningContent,
                                            )
                                        }
                                        if (chk.crcMismatches.isNotEmpty()) {
                                            Text(
                                                "Altered entries: ${chk.crcMismatches.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = warningContent,
                                            )
                                        }
                                    }
                                }
                            }

                            if (info.isPasswordProtected) {
                                OutlinedTextField(
                                    value = importPassword,
                                    onValueChange = { importPassword = it; restoreError = null },
                                    label = { Text("Backup password") },
                                    singleLine = true,
                                    visualTransformation = if (showImportPw) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showImportPw = !showImportPw }) {
                                            Icon(if (showImportPw) RemindMeIcons.EyeOff else RemindMeIcons.Eye, contentDescription = "Toggle password", modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            restoreError?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
                            }

                            Button(
                                onClick = {
                                    isRestoring = true
                                    restoreError = null
                                    scope.launch {
                                        val err = onRestoreBackup(if (info.isPasswordProtected) importPassword else null)
                                        isRestoring = false
                                        if (err != null) {
                                            restoreError = err
                                        }
                                    }
                                },
                                enabled = !isRestoring,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(RemindMeIcons.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isRestoring) "Restoring..." else "Restore backup")
                            }
                        }
                    }
                }
            }
        }
    }
}
