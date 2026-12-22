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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ak.remindme.alarm.AlarmAudioPlayer
import com.ak.remindme.alarm.AlarmNotificationHelper
import com.ak.remindme.alarm.AlarmScheduler
import com.ak.remindme.core.logic.parseMillisToDeviceTimeFormat
import com.ak.remindme.core.logic.formatSnoozeMinutes
import com.ak.remindme.core.model.AlarmSoundId
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.ColorSeed
import com.ak.remindme.core.model.DarkSurface
import com.ak.remindme.core.model.DefaultStartTab
import com.ak.remindme.core.model.LockedNoteAccent
import com.ak.remindme.core.model.NoteColorMode
import com.ak.remindme.core.model.NoteViewMode
import com.ak.remindme.core.model.ThemeMode
import com.ak.remindme.core.model.normalizeSnoozePresets
import com.ak.remindme.core.sync.CloudProviderId
import com.ak.remindme.core.sync.CloudSyncConfig
import com.ak.remindme.data.VaultStatus
import com.ak.remindme.ui.components.CloudSyncSection
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.theme.AppPalettes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: AppSettingsSnapshot,
    vaultStatus: VaultStatus?,
    cloudSecret: String,
    isSyncing: Boolean,
    syncWarning: String?,
    syncError: String?,
    onDismiss: () -> Unit,
    onUpdateSettings: (AppSettingsSnapshot) -> Unit,
    onCloudSecretChange: (String) -> Unit,
    onConnectSafFolder: () -> Unit,
    onDisconnectSafFolder: () -> Unit,
    onExportVaultJson: () -> Unit,
    onImportVaultJson: () -> Unit,
    onSyncPassword: () -> Unit,
    onExportRecoveryKey: () -> Unit,
    onImportRecoveryKey: () -> Unit,
    onStartOAuthSignIn: (CloudProviderId) -> Unit,
    onSyncNow: () -> Unit,
    onOpenBackupExport: () -> Unit,
    onOpenBackupImport: () -> Unit,
    onOpenAbout: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newSnoozeInput by remember { mutableStateOf("") }
    var showVaultFiles by remember { mutableStateOf(false) }

    val hasNotifPerm = AlarmNotificationHelper.hasPostNotificationsPermission(context)
    val canExact = AlarmScheduler.canScheduleExactAlarms(context)
    val canFullScreen = AlarmNotificationHelper.canUseFullScreenIntent(context)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)

            SettingsSection("Startup & Navigation") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DefaultStartTab.entries.forEach { tab ->
                        ChoiceChip(
                            label = if (tab == DefaultStartTab.REMINDERS) "Reminders" else "Notes",
                            selected = settings.defaultStartTab == tab,
                            onClick = { onUpdateSettings(settings.copy(defaultStartTab = tab)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            SettingsSection("Appearance") {
                Text("Theme mode", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        ChoiceChip(
                            label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text("Dark surface", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        label = "Dark grey",
                        selected = settings.darkSurface == DarkSurface.GREY,
                        onClick = { onUpdateSettings(settings.copy(darkSurface = DarkSurface.GREY)) },
                        modifier = Modifier.weight(1f),
                    )
                    ChoiceChip(
                        label = "AMOLED",
                        selected = settings.darkSurface == DarkSurface.AMOLED,
                        onClick = { onUpdateSettings(settings.copy(darkSurface = DarkSurface.AMOLED)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Color seed", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorSeed.entries.forEach { seed ->
                        val swatch = AppPalettes.seedSwatch(seed)
                        val selected = settings.colorSeed == seed
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { onUpdateSettings(settings.copy(colorSeed = seed)) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .then(
                                        if (selected) Modifier.border(3.dp, cs.onSurface, CircleShape) else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(RemindMeIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(seed.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            SettingsSection("Notes Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        label = "Unified cards",
                        selected = settings.noteColorMode == NoteColorMode.UNIFIED,
                        onClick = { onUpdateSettings(settings.copy(noteColorMode = NoteColorMode.UNIFIED)) },
                        modifier = Modifier.weight(1f),
                    )
                    ChoiceChip(
                        label = "Custom colors",
                        selected = settings.noteColorMode == NoteColorMode.CUSTOM,
                        onClick = { onUpdateSettings(settings.copy(noteColorMode = NoteColorMode.CUSTOM)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        label = "Grid layout",
                        selected = settings.noteViewMode == NoteViewMode.GRID,
                        onClick = { onUpdateSettings(settings.copy(noteViewMode = NoteViewMode.GRID)) },
                        modifier = Modifier.weight(1f),
                    )
                    ChoiceChip(
                        label = "List layout",
                        selected = settings.noteViewMode == NoteViewMode.LIST,
                        onClick = { onUpdateSettings(settings.copy(noteViewMode = NoteViewMode.LIST)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Locked note accent bar", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LockedNoteAccent.entries.forEach { accent ->
                        val c = AppPalettes.lockedAccentColor(accent)
                        val selected = settings.lockedNoteAccent == accent
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(if (selected) Modifier.border(3.dp, cs.onSurface, CircleShape) else Modifier)
                                .clickable { onUpdateSettings(settings.copy(lockedNoteAccent = accent)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(RemindMeIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .height(36.dp)
                                .background(AppPalettes.lockedAccentColor(settings.lockedNoteAccent)),
                        )
                        Icon(RemindMeIcons.Lock, contentDescription = null, modifier = Modifier.padding(start = 10.dp).size(16.dp))
                        Text("Locked note border preview", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }

            SettingsSection("Alarms & Snooze") {
                Text("Snooze presets (1–4 presets, 1–1440 min)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    settings.snoozePresets.forEach { mins ->
                        Surface(
                            shape = CircleShape,
                            color = cs.secondaryContainer,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            ) {
                                Text(formatSnoozeMinutes(mins), style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer)
                                if (settings.snoozePresets.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 6.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                val updated = normalizeSnoozePresets(settings.snoozePresets.filter { it != mins })
                                                onUpdateSettings(settings.copy(snoozePresets = updated))
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(RemindMeIcons.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                if (settings.snoozePresets.size < AppConstants.MAX_SNOOZE_PRESETS) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newSnoozeInput,
                            onValueChange = { newSnoozeInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Add minutes (1..1440)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(
                            onClick = {
                                val parsed = newSnoozeInput.toIntOrNull()
                                if (parsed != null && parsed in 1..1440) {
                                    onUpdateSettings(settings.copy(snoozePresets = normalizeSnoozePresets(settings.snoozePresets + parsed)))
                                    newSnoozeInput = ""
                                } else {
                                    onToast("Enter a value between 1 and 1440 minutes")
                                }
                            },
                            shape = CircleShape,
                        ) {
                            Text("Add")
                        }
                    }
                }

                Text("Alarm sound", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlarmSoundId.entries.forEach { sound ->
                        val label = when (sound) {
                            AlarmSoundId.DEFAULT -> "Default"
                            AlarmSoundId.CHIME -> "Chime"
                            AlarmSoundId.CLASSIC -> "Classic"
                            AlarmSoundId.SILENT -> "Silent"
                        }
                        ChoiceChip(
                            label = label,
                            selected = settings.alarmSound == sound,
                            onClick = {
                                onUpdateSettings(settings.copy(alarmSound = sound))
                                AlarmAudioPlayer.preview(sound)
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Vibrate during alarm", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = settings.vibrateEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(vibrateEnabled = it)) },
                    )
                }
            }

            SettingsSection("Permissions") {
                PermissionRow(
                    title = "Notifications",
                    granted = hasNotifPerm,
                    actionLabel = "Grant",
                    onAction = onRequestPostNotifications,
                )
                PermissionRow(
                    title = "Exact alarms",
                    granted = canExact,
                    actionLabel = "Open settings",
                    onAction = { AlarmScheduler.openExactAlarmSettings(context) },
                )
                PermissionRow(
                    title = "Full-screen alarm alerts",
                    granted = canFullScreen,
                    actionLabel = "Open settings",
                    onAction = { AlarmNotificationHelper.openFullScreenIntentSettings(context) },
                )
            }

            SettingsSection("Encrypted Backup (.zip)") {
                Text(
                    "Export an opaque, shard-encrypted archive with SHA-256 damage check, or restore from one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenBackupExport, shape = CircleShape, modifier = Modifier.weight(1f)) {
                        Icon(RemindMeIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export .zip")
                    }
                    FilledTonalButton(onClick = onOpenBackupImport, shape = CircleShape, modifier = Modifier.weight(1f)) {
                        Icon(RemindMeIcons.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import .zip")
                    }
                }
            }

            SettingsSection("Cloud Sync") {
                CloudSyncSection(
                    config = settings.cloudSyncConfig ?: CloudSyncConfig(),
                    sessionSecret = cloudSecret,
                    folderConnected = vaultStatus?.folderConnected == true,
                    connectedFolderName = vaultStatus?.connectedParentName,
                    isSyncing = isSyncing,
                    syncWarning = syncWarning,
                    syncError = syncError,
                    onConfigChange = { cfg: CloudSyncConfig -> onUpdateSettings(settings.copy(cloudSyncConfig = cfg)) },
                    onSecretChange = onCloudSecretChange,
                    onConnectFolder = onConnectSafFolder,
                    onStartOAuthSignIn = onStartOAuthSignIn,
                    onSyncNow = onSyncNow,
                    onToast = onToast,
                )
            }

            SettingsSection("Encrypted Remindme/ Vault") {
                vaultStatus?.let { st ->
                    Text(
                        text = "${st.algorithm}\nFingerprint: ${st.fingerprint}\n" +
                            (if (st.folderConnected) "Connected folder: ${st.connectedParentName ?: st.folderName}" else "No sync folder connected") +
                            (st.lastSyncedAt?.let { "\nLast synced: ${parseMillisToDeviceTimeFormat(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = cs.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onConnectSafFolder, shape = CircleShape, modifier = Modifier.weight(1f)) {
                        Icon(RemindMeIcons.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (vaultStatus?.folderConnected == true) "Change folder" else "Connect folder")
                    }
                    if (vaultStatus?.folderConnected == true) {
                        OutlinedButton(onClick = onDisconnectSafFolder, shape = CircleShape) {
                            Text("Disconnect")
                        }
                    }
                }
                vaultStatus?.let { st ->
                    TextButton(onClick = { showVaultFiles = !showVaultFiles }) {
                        Text(if (showVaultFiles) "Hide file tree (${st.fileCount})" else "Inspect file tree (${st.fileCount})")
                    }
                    if (showVaultFiles) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cs.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                st.files.forEach { file ->
                                    Text(
                                        text = "Remindme/$file",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    )
                                }
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSyncPassword, shape = CircleShape) { Text("Set sync password") }
                    OutlinedButton(onClick = onExportVaultJson, shape = CircleShape) { Text("Export vault .json") }
                    OutlinedButton(onClick = onImportVaultJson, shape = CircleShape) { Text("Import vault .json") }
                    OutlinedButton(onClick = onExportRecoveryKey, shape = CircleShape) { Text("Export recovery key") }
                    OutlinedButton(onClick = onImportRecoveryKey, shape = CircleShape) { Text("Import recovery key") }
                }
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAbout),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(RemindMeIcons.Info, contentDescription = null, tint = cs.primary)
                        Column {
                            Text("About Remind Me!", style = MaterialTheme.typography.titleSmall)
                            Text("v${AppConstants.APP_VERSION} · AGPL-3.0 · Source & Legal Notices", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                    Text("→", color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.primary)
            content()
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
        border = BorderStroke(1.dp, if (selected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) cs.onPrimaryContainer else cs.onSurface,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                if (granted) "Allowed" else "Not granted",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) cs.primary else cs.error,
            )
        }
        if (!granted) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
