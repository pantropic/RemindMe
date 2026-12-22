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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.model.DarkSurface
import com.ak.remindme.core.model.DefaultStartTab
import com.ak.remindme.core.model.ThemeMode
import com.ak.remindme.ui.components.ArchBadge
import com.ak.remindme.ui.components.BlossomBadge
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.components.ScallopBadge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirstRunChooserScreen(
    initialTab: DefaultStartTab,
    initialCloudSyncEnabled: Boolean,
    themeMode: ThemeMode,
    darkSurface: DarkSurface,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDarkSurfaceChange: (DarkSurface) -> Unit,
    onComplete: (DefaultStartTab, Boolean) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    var cloudSyncEnabled by remember { mutableStateOf(initialCloudSyncEnabled) }
    val cs = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
    ) {
        ScallopBadge(
            color = cs.primary.copy(alpha = 0.07f),
            modifier = Modifier
                .size(220.dp)
                .align(Alignment.TopStart),
        )
        ArchBadge(
            color = cs.tertiary.copy(alpha = 0.08f),
            modifier = Modifier
                .size(240.dp)
                .align(Alignment.BottomEnd),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    ScallopBadge(color = cs.primaryContainer, modifier = Modifier.fillMaxSize())
                    Icon(RemindMeIcons.Bell, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(28.dp))
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Welcome to Remind Me!",
                        style = MaterialTheme.typography.headlineLarge,
                        color = cs.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Choose which tab opens first whenever you launch the app. You can change this anytime in Settings.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    TabChoiceCard(
                        title = "Reminders",
                        body = "Start with your upcoming alarms, live countdown widgets, and 30-minute heads-up alerts.",
                        selected = selectedTab == DefaultStartTab.REMINDERS,
                        accent = cs.primary,
                        accentContainer = cs.primaryContainer,
                        onAccent = cs.onPrimary,
                        onAccentContainer = cs.onPrimaryContainer,
                        isNotes = false,
                        onClick = { selectedTab = DefaultStartTab.REMINDERS },
                    )
                    TabChoiceCard(
                        title = "Notes",
                        body = "Jump straight into checklists, rich notes, sketches, labels, and password-locked entries.",
                        selected = selectedTab == DefaultStartTab.NOTES,
                        accent = cs.tertiary,
                        accentContainer = cs.tertiaryContainer,
                        onAccent = cs.onTertiary,
                        onAccentContainer = cs.onTertiaryContainer,
                        isNotes = true,
                        onClick = { selectedTab = DefaultStartTab.NOTES },
                    )
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Appearance", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("System", themeMode == ThemeMode.SYSTEM) {
                                    onThemeModeChange(ThemeMode.SYSTEM)
                                },
                                Triple("Light", themeMode == ThemeMode.LIGHT) {
                                    onThemeModeChange(ThemeMode.LIGHT)
                                },
                                Triple("Dark grey", themeMode == ThemeMode.DARK && darkSurface == DarkSurface.GREY) {
                                    onThemeModeChange(ThemeMode.DARK)
                                    onDarkSurfaceChange(DarkSurface.GREY)
                                },
                                Triple("AMOLED", themeMode == ThemeMode.DARK && darkSurface == DarkSurface.AMOLED) {
                                    onThemeModeChange(ThemeMode.DARK)
                                    onDarkSurfaceChange(DarkSurface.AMOLED)
                                },
                            ).forEach { (label, active, action) ->
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) cs.secondaryContainer else cs.surfaceContainerHighest,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = action),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) cs.onSecondaryContainer else cs.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (cloudSyncEnabled) cs.primaryContainer else cs.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                RemindMeIcons.Cloud,
                                contentDescription = null,
                                tint = if (cloudSyncEnabled) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Cloud Sync?", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text(
                                text = if (cloudSyncEnabled) {
                                    "Enabled — configure Nextcloud, Proton Drive, MEGA, Google Drive, Dropbox, OneDrive, or WebDAV in Settings."
                                } else {
                                    "Off (local-only) — everything stays on this device until you turn Cloud Sync on."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Switch(checked = cloudSyncEnabled, onCheckedChange = { cloudSyncEnabled = it })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(RemindMeIcons.Lock, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Sync files and locked notes use XChaCha20-Poly1305 & ML-KEM-768",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }

                Button(
                    onClick = { onComplete(selectedTab, cloudSyncEnabled) },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text(
                        text = if (selectedTab == DefaultStartTab.NOTES) "Open Notes" else "Open Reminders",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun TabChoiceCard(
    title: String,
    body: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    accentContainer: androidx.compose.ui.graphics.Color,
    onAccent: androidx.compose.ui.graphics.Color,
    onAccentContainer: androidx.compose.ui.graphics.Color,
    isNotes: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = if (selected) accentContainer else cs.surfaceContainerLow,
        border = BorderStroke(2.dp, if (selected) accent else cs.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    val badgeColor = if (selected) accent else cs.surfaceContainerHighest
                    if (isNotes) BlossomBadge(badgeColor, Modifier.fillMaxSize()) else ScallopBadge(badgeColor, Modifier.fillMaxSize())
                    Icon(
                        if (isNotes) RemindMeIcons.Notes else RemindMeIcons.Bell,
                        contentDescription = null,
                        tint = if (selected) onAccent else cs.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (selected) accent else androidx.compose.ui.graphics.Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(RemindMeIcons.Check, contentDescription = null, tint = onAccent, modifier = Modifier.size(16.dp))
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = androidx.compose.ui.graphics.Color.Transparent,
                            border = BorderStroke(2.dp, cs.outline),
                            modifier = Modifier.fillMaxSize(),
                        ) {}
                    }
                }
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = if (selected) onAccentContainer else cs.onSurface)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = (if (selected) onAccentContainer else cs.onSurfaceVariant).copy(alpha = 0.85f))
        }
    }
}
