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

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ak.remindme.R
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.components.ScallopBadge
import java.nio.charset.StandardCharsets

private data class AboutRow(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val external: Boolean = false,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var showFullLicense by remember { mutableStateOf(false) }

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            onToast("Couldn't open the link")
        }
    }

    fun shareApp() {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Remind Me!")
                putExtra(Intent.EXTRA_TEXT, "Set alarms for a specific date in the future with Remind Me! (${AppConstants.ABOUT_URL_SOURCE})")
            }
            context.startActivity(Intent.createChooser(intent, "Share Remind Me!"))
        } catch (_: Exception) {
            onToast("Couldn't open share sheet")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .safeDrawingPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(RemindMeIcons.ArrowBack, contentDescription = "Back", tint = cs.onBackground)
            }
            Text("About", style = MaterialTheme.typography.titleLarge, color = cs.onBackground)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    ScallopBadge(color = cs.primaryContainer, modifier = Modifier.fillMaxSize())
                    Icon(RemindMeIcons.Launcher, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(60.dp))
                }
                Text("Remind Me!", style = MaterialTheme.typography.headlineMedium, color = cs.onBackground)
                Text("Set alarms for a specific date in the future", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Text(
                    "${AppConstants.APP_VERSION} (${AppConstants.APP_VERSION_NAME}) · Copyright (C) 2026 pantropic",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Surface(shape = RoundedCornerShape(24.dp), color = cs.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(RemindMeIcons.Shield, contentDescription = null, tint = cs.onTertiaryContainer, modifier = Modifier.size(32.dp))
                        Column {
                            Text("Private by Design", style = MaterialTheme.typography.titleSmall, color = cs.onTertiaryContainer)
                            Text(
                                "Synced data and locked notes are encrypted with XChaCha20-Poly1305 and ML-KEM-768. No ads or trackers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onTertiaryContainer.copy(alpha = 0.9f),
                            )
                        }
                    }
                }

                Text("Project", style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 8.dp))
                AboutRowGroup(
                    listOf(
                        AboutRow(RemindMeIcons.Info, "Maintainer", "pantropic (fork of RemindMe by VishnuSanal)"),
                        AboutRow(RemindMeIcons.Key, "App ID", AppConstants.APP_ID),
                        AboutRow(RemindMeIcons.Shield, "Vault encryption", "XChaCha20-Poly1305 · ML-KEM-768 post-quantum KEM"),
                        AboutRow(RemindMeIcons.Code, "Source code", "github.com/pantropic/RemindMe", external = true) { openUrl(AppConstants.ABOUT_URL_SOURCE) },
                        AboutRow(RemindMeIcons.Share, "Share the app", "Tell a friend who never misses a thing") { shareApp() },
                    ),
                )

                Text("Legal", style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 8.dp))
                AboutRowGroup(
                    listOf(
                        AboutRow(RemindMeIcons.License, "License (AGPL-3.0)", "GNU AGPL v3.0 — no warranty; source available", external = true) { openUrl(AppConstants.ABOUT_URL_LICENSE) },
                        AboutRow(RemindMeIcons.License, "View full license text", "Read the bundled verbatim GNU AGPL v3.0 & fork header") { showFullLicense = true },
                        AboutRow(RemindMeIcons.History, "Original upstream", "Fork of RemindMe by VishnuSanal (GPL v3.0)", external = true) { openUrl(AppConstants.ABOUT_URL_UPSTREAM) },
                    ),
                )

                Text(
                    "Copyright (C) 2026 pantropic · Licensed under GNU AGPL v3.0\nNo warranty — source code available at github.com/pantropic/RemindMe",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }

    if (showFullLicense) {
        val licenseText = remember {
            try {
                context.resources.openRawResource(R.raw.license_agpl3).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } catch (_: Exception) {
                "See https://www.gnu.org/licenses/agpl-3.0.html"
            }
        }
        AlertDialog(
            onDismissRequest = { showFullLicense = false },
            title = { Text("GNU AGPL v3.0 & Fork Notice") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(licenseText, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullLicense = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun AboutRowGroup(rows: List<AboutRow>) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column {
            rows.forEachIndexed { idx, row ->
                if (idx > 0) {
                    HorizontalDivider(modifier = Modifier.padding(start = 68.dp), color = cs.outlineVariant)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(row.icon, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    if (row.external) {
                        Icon(RemindMeIcons.OpenInNew, contentDescription = "Opens externally", tint = cs.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
