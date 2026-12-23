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

package com.ak.remindme.ui

import android.os.Environment
import android.provider.DocumentsContract
import java.io.File
import com.ak.remindme.core.crypto.RecoveryKeyFiles
import com.ak.remindme.ui.components.AlarmPermissionBanner
import com.ak.remindme.ui.components.QuickAddButtons
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.ui.components.RecoveryPasswordDialog
import com.ak.remindme.ui.components.SyncPasswordDialog
import com.ak.remindme.core.sync.CloudProviderId
import com.ak.remindme.core.model.Note
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.BackHandler
import android.view.WindowManager
import android.app.Activity
import android.Manifest
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ak.remindme.core.backup.BackupArchive
import com.ak.remindme.core.backup.CreatedBackupZip
import com.ak.remindme.core.logic.getHeadsUpReminders
import com.ak.remindme.core.logic.noteToMarkdown
import com.ak.remindme.core.logic.notesToMarkdownBundle
import com.ak.remindme.core.logic.toMarkdownFilename
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.sync.OAuthPkceManager
import com.ak.remindme.ui.components.HeadsUpBanner
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.components.ReminderBottomSheet
import com.ak.remindme.ui.components.ReminderCard
import com.ak.remindme.ui.components.ScallopBadge
import com.ak.remindme.ui.components.WidgetPreviewCard
import com.ak.remindme.ui.screens.AboutScreen
import com.ak.remindme.ui.screens.BackupModal
import com.ak.remindme.ui.screens.FirstRunChooserScreen
import com.ak.remindme.ui.screens.NotesScreen
import com.ak.remindme.ui.screens.SettingsSheet
import com.ak.remindme.ui.screens.WidgetsScreen
import com.ak.remindme.ui.theme.RemindMeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

private enum class PendingCreateKind { BACKUP_ZIP, VAULT_JSON, RECOVERY_KEY_JSON, MARKDOWN }
private enum class PendingOpenKind { BACKUP_ZIP, VAULT_JSON, RECOVERY_KEY_JSON, NOTE_RECOVERY_KEY }

@Composable
fun RemindMeRoot(
    openPostponeReminderId: Long? = null,
    onConsumeOpenPostpone: () -> Unit = {},
    vm: RemindMeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showBackupModal by remember { mutableStateOf(false) }
    var backupInitialTab by remember { mutableIntStateOf(0) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var showReminderSheet by remember { mutableStateOf(false) }
    var autoOpenNoteId by remember { mutableStateOf<String?>(null) }
    var noteEditorOpen by remember { mutableStateOf(false) }

    var pendingCreateKind by remember { mutableStateOf<PendingCreateKind?>(null) }
    var pendingCreateBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingBackupRecord by remember { mutableStateOf<CreatedBackupZip?>(null) }
    var pendingOpenKind by remember { mutableStateOf<PendingOpenKind?>(null) }

    var oauthProvider by rememberSaveable { mutableStateOf<String?>(null) }
    var exportKeyDialog by remember { mutableStateOf(false) }
    var importKeyText by remember { mutableStateOf<String?>(null) }
    var recoveryNote by remember { mutableStateOf<Note?>(null) }
    var recoveryKeyText by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onForeground()
                Lifecycle.Event.ON_STOP -> vm.relockAll()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val window = (context as? Activity)?.window
    val secure = state.unlockedNotes.isNotEmpty()
    SideEffect {
        if (secure) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    LaunchedEffect(openPostponeReminderId, state.reminders) {
        if (openPostponeReminderId != null && !state.isLoading) {
            val match = state.reminders.firstOrNull { it.id == openPostponeReminderId }
            if (match != null) {
                vm.selectTab(AppTab.REMINDERS)
                editingReminder = match
                showReminderSheet = true
            }
            onConsumeOpenPostpone()
        }
    }

    LaunchedEffect(state.snackbar) {
        val req = state.snackbar ?: return@LaunchedEffect
        val res = snackbarHostState.showSnackbar(
            message = req.message,
            actionLabel = req.actionLabel,
            duration = if (req.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (res == SnackbarResult.ActionPerformed) {
            req.onAction?.invoke()
        }
        vm.consumeSnackbar()
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        vm.showToast(if (granted) "Notifications enabled" else "Notification permission denied")
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) vm.connectSafFolder(uri)
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        val kind = pendingCreateKind
        val bytes = pendingCreateBytes
        val backupMeta = pendingBackupRecord
        pendingCreateKind = null
        pendingCreateBytes = null
        pendingBackupRecord = null
        if (uri != null && bytes != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    when (kind) {
                        PendingCreateKind.BACKUP_ZIP -> backupMeta?.let { vm.recordBackupExportSuccess(it) }
                        PendingCreateKind.VAULT_JSON -> vm.showToast("Encrypted vault JSON exported")
                        PendingCreateKind.RECOVERY_KEY_JSON -> vm.showToast("ML-KEM-768 recovery key exported")
                        PendingCreateKind.MARKDOWN -> vm.showToast("Markdown exported")
                        null -> Unit
                    }
                } else {
                    vm.showToast("Failed to write selected file")
                }
            }
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val kind = pendingOpenKind
        pendingOpenKind = null
        if (uri != null && kind != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = queryDisplayName(context, uri) ?: "file"
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("Couldn't read selected file.")
                        name to bytes
                    }
                }
                result.onSuccess { (name, bytes) ->
                    when (kind) {
                        PendingOpenKind.BACKUP_ZIP -> vm.inspectImportZip(name, bytes)
                        PendingOpenKind.VAULT_JSON -> vm.importVaultJson(String(bytes, StandardCharsets.UTF_8))
                        PendingOpenKind.RECOVERY_KEY_JSON -> importKeyText = String(bytes, StandardCharsets.UTF_8)
                        PendingOpenKind.NOTE_RECOVERY_KEY -> recoveryKeyText = String(bytes, StandardCharsets.UTF_8)
                    }
                }.onFailure { err ->
                    vm.showToast(err.message ?: "Failed to read file")
                }
            }
        }
    }

    val oauthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val provider = oauthProvider?.let { name -> CloudProviderId.entries.firstOrNull { it.name == name } }
            ?: return@rememberLauncherForActivityResult
        scope.launch {
            try {
                OAuthPkceManager.handleAuthResult(context, provider, res.data)
                vm.showToast("Signed in via OAuth 2.0 PKCE")
            } catch (e: Exception) {
                vm.showToast(e.message ?: "OAuth sign-in failed")
            }
        }
    }

    fun launchSaveFile(kind: PendingCreateKind, suggestedName: String, bytes: ByteArray, backupMeta: CreatedBackupZip? = null) {
        pendingCreateKind = kind
        pendingCreateBytes = bytes
        pendingBackupRecord = backupMeta
        createDocLauncher.launch(suggestedName)
    }

    RemindMeTheme(
        themeMode = state.settings.themeMode,
        darkSurface = state.settings.darkSurface,
        colorSeed = state.settings.colorSeed,
    ) {
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                ScallopBadge(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(64.dp))
            }
            return@RemindMeTheme
        }

        if (!state.onboardingDone) {
            FirstRunChooserScreen(
                initialTab = state.settings.defaultStartTab,
                initialCloudSyncEnabled = state.settings.cloudSyncConfig?.enabled ?: false,
                themeMode = state.settings.themeMode,
                darkSurface = state.settings.darkSurface,
                onAppearanceChange = vm::setAppearance,
                onComplete = { tab, cloudEnabled ->
                    vm.completeOnboarding(tab, cloudEnabled)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
            return@RemindMeTheme
        }

        if (showAbout) {
            BackHandler { showAbout = false }
            AboutScreen(
                onBack = { showAbout = false },
                onToast = { vm.showToast(it) },
            )
            return@RemindMeTheme
        }

        val addReminder = {
            editingReminder = null
            showReminderSheet = true
        }
        val addNote = {
            vm.selectTab(AppTab.NOTES)
            vm.createNote(NoteBlockType.PARAGRAPH, "") { id -> autoOpenNoteId = id }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (!useRail && state.activeTab != AppTab.WIDGETS && !(state.activeTab == AppTab.NOTES && noteEditorOpen)) {
                        QuickAddButtons(onAddReminder = addReminder, onAddNote = addNote)
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = state.activeTab == AppTab.REMINDERS,
                                onClick = { vm.selectTab(AppTab.REMINDERS) },
                                icon = { Icon(RemindMeIcons.Alarm, contentDescription = null) },
                                label = { Text("Reminders") },
                            )
                            NavigationBarItem(
                                selected = state.activeTab == AppTab.NOTES,
                                onClick = { vm.selectTab(AppTab.NOTES) },
                                icon = { Icon(RemindMeIcons.Notes, contentDescription = null) },
                                label = { Text("Notes") },
                            )
                            NavigationBarItem(
                                selected = state.activeTab == AppTab.WIDGETS,
                                onClick = { vm.selectTab(AppTab.WIDGETS) },
                                icon = { Icon(RemindMeIcons.Widgets, contentDescription = null) },
                                label = { Text("Widgets") },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .safeDrawingPadding(),
                            header = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 8.dp),
                                ) {
                                    ScallopBadge(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    QuickAddButtons(onAddReminder = addReminder, onAddNote = addNote)
                                }
                            },
                        ) {
                            Spacer(Modifier.height(12.dp))
                            NavigationRailItem(
                                selected = state.activeTab == AppTab.REMINDERS,
                                onClick = { vm.selectTab(AppTab.REMINDERS) },
                                icon = { Icon(RemindMeIcons.Alarm, contentDescription = null) },
                                label = { Text("Reminders") },
                            )
                            NavigationRailItem(
                                selected = state.activeTab == AppTab.NOTES,
                                onClick = { vm.selectTab(AppTab.NOTES) },
                                icon = { Icon(RemindMeIcons.Notes, contentDescription = null) },
                                label = { Text("Notes") },
                            )
                            NavigationRailItem(
                                selected = state.activeTab == AppTab.WIDGETS,
                                onClick = { vm.selectTab(AppTab.WIDGETS) },
                                icon = { Icon(RemindMeIcons.Widgets, contentDescription = null) },
                                label = { Text("Widgets") },
                            )
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.padding(bottom = 12.dp),
                            ) {
                                Icon(RemindMeIcons.Settings, contentDescription = "Settings")
                            }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (state.activeTab) {
                            AppTab.REMINDERS -> RemindersScreen(
                                reminders = state.reminders,
                                notes = state.notes,
                                widgets = state.widgets,
                                snoozePresets = state.settings.snoozePresets,
                                now = nowMillis,
                                showSettingsIcon = !useRail,
                                onOpenSettings = { showSettings = true },
                                onNewReminder = {
                                    editingReminder = null
                                    showReminderSheet = true
                                },
                                onEditReminder = {
                                    editingReminder = it
                                    showReminderSheet = true
                                },
                                onStrikeOff = vm::strikeOffReminder,
                                onSnooze = vm::snoozeReminderByMinutes,
                                onDelete = vm::deleteReminder,
                            )

                            AppTab.NOTES -> NotesScreen(
                                notes = state.notes,
                                labels = state.noteLabels,
                                unlockedNotes = state.unlockedNotes,
                                noteColorMode = state.settings.noteColorMode,
                                noteViewMode = state.settings.noteViewMode,
                                lockedNoteAccent = state.settings.lockedNoteAccent,
                                autoOpenNoteId = autoOpenNoteId,
                                onEditorOpenChange = { noteEditorOpen = it },
                                onConsumeAutoOpen = { autoOpenNoteId = null },
                                onNoteViewModeChange = vm::setNoteViewMode,
                                onAddLabel = vm::addNoteLabel,
                                onCreateNote = { type, title ->
                                    vm.createNote(type, title) { id -> autoOpenNoteId = id }
                                },
                                onSaveNote = vm::saveNote,
                                onTogglePin = vm::toggleNotePin,
                                onToggleCheckbox = vm::toggleNoteCheckbox,
                                onToggleArchive = vm::toggleNoteArchive,
                                onDuplicate = vm::duplicateNote,
                                onTrash = vm::trashNote,
                                onRestoreFromTrash = vm::restoreNoteFromTrash,
                                onDeletePermanently = vm::deleteNotePermanently,
                                onEmptyTrash = vm::emptyTrash,
                                onLockNote = vm::lockNote,
                                onUnlockNote = vm::unlockNote,
                                onRelockNote = vm::relockNote,
                                onRemoveLock = vm::removeNoteLock,
                                onRecoverNote = { note ->
                                    recoveryNote = note
                                    pendingOpenKind = PendingOpenKind.NOTE_RECOVERY_KEY
                                    openDocLauncher.launch(arrayOf("text/plain", "application/json", "*/*"))
                                },
                                onExportNoteMd = { note ->
                                    val md = noteToMarkdown(note)
                                    launchSaveFile(
                                        PendingCreateKind.MARKDOWN,
                                        toMarkdownFilename(note.title),
                                        md.toByteArray(StandardCharsets.UTF_8),
                                    )
                                },
                                onExportAllMd = { allNotes ->
                                    val md = notesToMarkdownBundle(allNotes)
                                    launchSaveFile(
                                        PendingCreateKind.MARKDOWN,
                                        "remindme-notes.md",
                                        md.toByteArray(StandardCharsets.UTF_8),
                                    )
                                },
                            )

                            AppTab.WIDGETS -> WidgetsScreen(
                                widgets = state.widgets,
                                reminders = state.reminders,
                                notes = state.notes,
                                now = nowMillis,
                                onAddWidget = vm::addWidget,
                                onUpdateWidget = vm::updateWidget,
                                onRemoveWidget = vm::removeWidget,
                                onToggleWide = vm::toggleWidgetWide,
                                onPinToLauncher = vm::pinWidgetToLauncher,
                                onStrikeOff = vm::strikeOffReminder,
                                onOpenReminder = {
                                    editingReminder = it
                                    showReminderSheet = true
                                },
                            )
                        }
                    }
                }
            }
        }

        if (showReminderSheet) {
            ReminderBottomSheet(
                reminder = editingReminder,
                onDismiss = {
                    showReminderSheet = false
                    editingReminder = null
                },
                onSave = { title, desc, due, pattern, interval, persistent ->
                    vm.saveReminder(editingReminder?.id, title, desc, due, pattern, interval, persistent)
                    showReminderSheet = false
                    editingReminder = null
                },
            )
        }

        if (showSettings) {
            SettingsSheet(
                settings = state.settings,
                vaultStatus = state.vaultStatus,
                cloudSecret = state.cloudSecret,
                isSyncing = state.isSyncing,
                syncWarning = state.syncWarning,
                syncError = state.syncError,
                onDismiss = { showSettings = false },
                onUpdateSettings = vm::updateSettings,
                onCloudSecretChange = vm::setCloudSecret,
                onConnectSafFolder = { safFolderLauncher.launch(prepareRemindMeFolder()) },
                onDisconnectSafFolder = vm::disconnectSafFolder,
                onExportVaultJson = {
                    scope.launch {
                        val json = vm.buildVaultExportJson()
                        launchSaveFile(
                            PendingCreateKind.VAULT_JSON,
                            "remindme-vault.enc.json",
                            json.toByteArray(StandardCharsets.UTF_8),
                        )
                    }
                },
                onImportVaultJson = {
                    pendingOpenKind = PendingOpenKind.VAULT_JSON
                    openDocLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onExportRecoveryKey = { exportKeyDialog = true },
                onImportRecoveryKey = {
                    pendingOpenKind = PendingOpenKind.RECOVERY_KEY_JSON
                    openDocLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onStartOAuthSignIn = { provider ->
                    runCatching {
                        oauthProvider = provider.name
                        val intent = OAuthPkceManager.buildAuthIntent(context, provider)
                        oauthLauncher.launch(intent)
                    }.onFailure { err ->
                        vm.showToast(err.message ?: "OAuth sign-in unavailable")
                    }
                },
                onSyncNow = vm::runCloudSync,
                onOpenBackupExport = {
                    showSettings = false
                    backupInitialTab = 0
                    showBackupModal = true
                },
                onOpenBackupImport = {
                    showSettings = false
                    backupInitialTab = 1
                    showBackupModal = true
                },
                onOpenAbout = {
                    showSettings = false
                    showAbout = true
                },
                onRequestPostNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onToast = { vm.showToast(it) },
            )
        }

        if (exportKeyDialog) {
            RecoveryPasswordDialog(
                creating = true,
                onDismiss = { exportKeyDialog = false },
                onConfirm = { password ->
                    exportKeyDialog = false
                    scope.launch {
                        runCatching { vm.buildRecoveryKeyExportJson(password) }
                            .onSuccess { json ->
                                launchSaveFile(
                                    PendingCreateKind.RECOVERY_KEY_JSON,
                                    "remindme-pqc-recovery-key.json",
                                    json.toByteArray(StandardCharsets.UTF_8),
                                )
                            }
                            .onFailure { vm.showToast(it.message ?: "Couldn't export the recovery key") }
                    }
                },
            )
        }

        importKeyText?.let { text ->
            RecoveryPasswordDialog(
                creating = false,
                onDismiss = { importKeyText = null },
                onConfirm = { password ->
                    importKeyText = null
                    vm.importRecoveryKeyJson(text, password)
                },
            )
        }

        val noteToRecover = recoveryNote
        val keyForNote = recoveryKeyText
        if (noteToRecover != null && keyForNote != null) {
            fun done() {
                recoveryNote = null
                recoveryKeyText = null
            }
            if (!RecoveryKeyFiles.isProtected(keyForNote)) {
                LaunchedEffect(noteToRecover.id, keyForNote) {
                    vm.recoverLockedNote(noteToRecover, keyForNote, "")?.let { vm.showToast(it) }
                    done()
                }
            } else RecoveryPasswordDialog(
                creating = false,
                onDismiss = { done() },
                onConfirm = { password ->
                    done()
                    scope.launch {
                        vm.recoverLockedNote(noteToRecover, keyForNote, password)?.let { vm.showToast(it) }
                    }
                },
            )
        }

        state.syncPrompt?.let { prompt ->
            SyncPasswordDialog(
                creating = prompt.create,
                busy = prompt.busy,
                error = prompt.error,
                onDismiss = vm::dismissSyncPrompt,
                onConfirm = vm::submitSyncPassword,
            )
        }

        if (showBackupModal) {
            BackupModal(
                initialTab = backupInitialTab,
                reminderCount = state.reminders.size,
                noteCount = state.notes.size,
                lockedNoteCount = state.notes.count { it.locked || it.lockedEnvelope != null },
                widgetCount = state.widgets.size,
                lastExport = state.lastBackupExport,
                selectedImportName = state.importZipName,
                selectedImportInfo = state.importZipInfo,
                importError = state.importZipError,
                onDismiss = {
                    showBackupModal = false
                    vm.clearImportZip()
                },
                onCreateBackup = { pw, adv ->
                    scope.launch {
                        vm.createBackupZip(pw, adv)
                            .onSuccess { created ->
                                launchSaveFile(PendingCreateKind.BACKUP_ZIP, created.filename, created.bytes, created)
                            }
                            .onFailure { err ->
                                vm.showToast(err.message ?: "Failed to create backup")
                            }
                    }
                },
                onPickImportZip = {
                    pendingOpenKind = PendingOpenKind.BACKUP_ZIP
                    openDocLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                },
                onRestoreBackup = { pw ->
                    vm.restoreImportZip(pw) {
                        showBackupModal = false
                    }
                },
            )
        }
    }
}

@Composable
private fun RemindersScreen(
    reminders: List<Reminder>,
    notes: List<com.ak.remindme.core.model.Note>,
    widgets: List<com.ak.remindme.core.model.HomeWidgetConfig>,
    snoozePresets: List<Int>,
    now: Long,
    showSettingsIcon: Boolean,
    onOpenSettings: () -> Unit,
    onNewReminder: () -> Unit,
    onEditReminder: (Reminder) -> Unit,
    onStrikeOff: (Reminder) -> Unit,
    onSnooze: (Reminder, Int) -> Unit,
    onDelete: (Reminder) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val headsUp = remember(reminders, now) { getHeadsUpReminders(reminders, now) }
    val upcoming = reminders.filter { !it.completed }
    val completed = reminders.filter { it.completed }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Remind Me!", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${upcoming.size} active · ${completed.size} done",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (showSettingsIcon) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(RemindMeIcons.Settings, contentDescription = "Settings")
                    }
                }
            }
        }

        item { AlarmPermissionBanner() }

        items(headsUp, key = { "hu-${it.reminder.id}" }) { entry ->
            HeadsUpBanner(
                reminder = entry.reminder,
                triggerAt = entry.triggerAt,
                remainingMs = entry.remainingMs,
                snoozePresets = snoozePresets,
                onMarkComplete = onStrikeOff,
                onPostpone = onEditReminder,
                onSnooze = onSnooze,
            )
        }

        if (widgets.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    widgets.take(2).forEach { w ->
                        WidgetPreviewCard(
                            kind = w.kind,
                            reminders = reminders,
                            notes = notes,
                            now = now,
                            shape = w.shape,
                            design = w.design,
                            color = w.color,
                            themeMode = w.themeMode,
                            noteId = w.noteId,
                            wide = w.wide,
                            onStrikeOff = onStrikeOff,
                            onOpenReminder = onEditReminder,
                        )
                    }
                }
            }
        }

        if (upcoming.isEmpty() && completed.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = cs.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(RemindMeIcons.Bell, contentDescription = null, tint = cs.primary, modifier = Modifier.size(36.dp))
                        Text("No reminders yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap + to schedule your first alarm or recurring reminder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (upcoming.isNotEmpty()) {
            item {
                Text("Upcoming", style = MaterialTheme.typography.titleSmall, color = cs.primary, modifier = Modifier.padding(top = 4.dp))
            }
            items(upcoming, key = { it.id }) { reminder ->
                ReminderCard(
                    reminder = reminder,
                    now = now,
                    onClick = { onEditReminder(reminder) },
                    onStrikeOff = { onStrikeOff(reminder) },
                    onDelete = { onDelete(reminder) },
                )
            }
        }

        if (completed.isNotEmpty()) {
            item {
                Text("Done early", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
            items(completed, key = { "done-${it.id}" }) { reminder ->
                ReminderCard(
                    reminder = reminder,
                    now = now,
                    onClick = { onEditReminder(reminder) },
                    onStrikeOff = { onStrikeOff(reminder) },
                    onDelete = { onDelete(reminder) },
                )
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()

private fun prepareRemindMeFolder(): Uri {
    runCatching {
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "RemindMe").mkdirs()
    }
    return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents/RemindMe")
}