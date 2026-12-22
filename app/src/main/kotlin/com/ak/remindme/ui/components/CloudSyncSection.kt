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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.parseMillisToDeviceTimeFormat
import com.ak.remindme.core.sync.CloudAuthKind
import com.ak.remindme.core.sync.CloudProviderCategory
import com.ak.remindme.core.sync.CloudProviderId
import com.ak.remindme.core.sync.CloudSyncConfig
import com.ak.remindme.core.sync.CloudSyncConstants
import com.ak.remindme.sync.OAuthPkceManager

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudSyncSection(
    config: CloudSyncConfig,
    sessionSecret: String,
    folderConnected: Boolean,
    connectedFolderName: String?,
    isSyncing: Boolean,
    syncWarning: String?,
    syncError: String?,
    onConfigChange: (CloudSyncConfig) -> Unit,
    onSecretChange: (String) -> Unit,
    onConnectFolder: () -> Unit,
    onStartOAuthSignIn: (CloudProviderId) -> Unit,
    onSyncNow: () -> Unit,
    onToast: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val spec = CloudSyncConstants.getSpec(config.provider)
    var showSecret by remember { mutableStateOf(false) }

    val warningContent = Color(0xFF664D03)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Encrypted Cloud Sync", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Two-way sync of one end-to-end encrypted file. Other devices join with your sync password.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
            )
        }

        if (!config.enabled) {
            Text(
                text = "Cloud Sync is off. Your reminders and notes stay strictly local on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            return@Column
        }

        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

        ProviderGroup(
            title = "Privacy-Oriented",
            providers = CloudSyncConstants.CLOUD_PROVIDERS.filter { it.category == CloudProviderCategory.PRIVACY },
            selected = config.provider,
            onSelect = { onConfigChange(config.copy(provider = it)) },
        )
        ProviderGroup(
            title = "Major Clouds",
            providers = CloudSyncConstants.CLOUD_PROVIDERS.filter { it.category == CloudProviderCategory.MAJOR },
            selected = config.provider,
            onSelect = { onConfigChange(config.copy(provider = it)) },
        )
        ProviderGroup(
            title = "Custom & Local",
            providers = CloudSyncConstants.CLOUD_PROVIDERS.filter { it.category == CloudProviderCategory.CUSTOM },
            selected = config.provider,
            onSelect = { onConfigChange(config.copy(provider = it)) },
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(spec.name, style = MaterialTheme.typography.titleSmall)
                Text(spec.setupHint, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                when (spec.authKind) {
                    CloudAuthKind.FOLDER -> {
                        OutlinedButton(onClick = onConnectFolder, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                            Icon(RemindMeIcons.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (folderConnected) "Connected: ${connectedFolderName ?: "Remindme"}" else "Connect synced folder")
                        }
                    }

                    CloudAuthKind.BRIDGE_OR_FOLDER -> {
                        OutlinedButton(onClick = onConnectFolder, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                            Icon(RemindMeIcons.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (folderConnected) "Connected folder: ${connectedFolderName ?: "Remindme"}" else "Connect local synced folder")
                        }
                        OutlinedTextField(
                            value = config.remoteUrl,
                            onValueChange = { onConfigChange(config.copy(remoteUrl = it)) },
                            label = { Text("Optional local WebDAV bridge URL") },
                            placeholder = { Text(spec.defaultUrlPlaceholder ?: "http://127.0.0.1:8080") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (config.remoteUrl.isNotBlank()) {
                            OutlinedTextField(
                                value = config.username,
                                onValueChange = { onConfigChange(config.copy(username = it)) },
                                label = { Text("Bridge username (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            SecretField(
                                value = sessionSecret,
                                label = "Bridge password / token (Keystore / memory only)",
                                visible = showSecret,
                                onToggleVisible = { showSecret = !showSecret },
                                onValueChange = onSecretChange,
                            )
                        }
                    }

                    CloudAuthKind.WEBDAV -> {
                        OutlinedTextField(
                            value = config.remoteUrl,
                            onValueChange = { onConfigChange(config.copy(remoteUrl = it)) },
                            label = { Text("WebDAV URL (HTTPS required)") },
                            placeholder = { Text(spec.defaultUrlPlaceholder ?: "https://cloud.example.com/dav") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = config.username,
                            onValueChange = { onConfigChange(config.copy(username = it)) },
                            label = { Text("Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecretField(
                            value = sessionSecret,
                            label = "App password / token (never backed up)",
                            visible = showSecret,
                            onToggleVisible = { showSecret = !showSecret },
                            onValueChange = onSecretChange,
                        )
                    }

                    CloudAuthKind.OAUTH_TOKEN -> {
                        if (OAuthPkceManager.isOAuthConfigured(config.provider)) {
                            Button(
                                onClick = { onStartOAuthSignIn(config.provider) },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(RemindMeIcons.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with ${spec.name} (PKCE)")
                            }
                        } else {
                            Text(
                                text = "Paste a short-lived OAuth 2.0 access token below. (PKCE sign-in appears automatically when a client ID is configured in local.properties.)",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onSecretChange("") }) { Text("Forget sign-in and token") }
                        SecretField(
                            value = sessionSecret,
                            label = "OAuth access token (memory / Keystore only)",
                            visible = showSecret,
                            onToggleVisible = { showSecret = !showSecret },
                            onValueChange = onSecretChange,
                        )
                    }
                }

                if (config.provider != CloudProviderId.GOOGLE_DRIVE && config.provider != CloudProviderId.LOCAL_FOLDER) {
                    OutlinedTextField(
                        value = config.remotePath,
                        onValueChange = { onConfigChange(config.copy(remotePath = it)) },
                        label = { Text("Remote folder path") },
                        placeholder = { Text("Remindme") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Button(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(RemindMeIcons.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isSyncing) "Syncing encrypted vault..." else "Sync now")
                }

                config.lastSyncedAt?.let { ts ->
                    Text(
                        text = "Last synced: ${parseMillisToDeviceTimeFormat(ts)}" + (config.lastSyncMessage?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }

                syncWarning?.takeIf { it.isNotBlank() }?.let { warn ->
                    Text(warn, style = MaterialTheme.typography.bodySmall, color = warningContent)
                }
                syncError?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = cs.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderGroup(
    title: String,
    providers: List<com.ak.remindme.core.sync.CloudProviderSpec>,
    selected: CloudProviderId,
    onSelect: (CloudProviderId) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            providers.forEach { spec ->
                val isSelected = spec.id == selected
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) cs.primaryContainer else cs.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (isSelected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.clickable { onSelect(spec.id) },
                ) {
                    Text(
                        text = spec.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) cs.onPrimaryContainer else cs.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SecretField(
    value: String,
    label: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    if (visible) RemindMeIcons.EyeOff else RemindMeIcons.Eye,
                    contentDescription = if (visible) "Hide secret" else "Show secret",
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
