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

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ak.remindme.core.backup.BackupArchive
import com.ak.remindme.core.backup.BackupArchiveInfo
import com.ak.remindme.core.backup.BackupChecksumStatus
import com.ak.remindme.core.backup.BackupInput
import com.ak.remindme.core.backup.CreatedBackupZip
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.LockedNotePayload
import com.ak.remindme.core.logic.markReminderDoneEarly
import com.ak.remindme.core.logic.snoozeReminder
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.DarkSurface
import com.ak.remindme.core.model.DefaultStartTab
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.NoteViewMode
import com.ak.remindme.core.model.RecurrencePattern
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.ThemeMode
import com.ak.remindme.core.sync.CloudSyncConfig
import com.ak.remindme.data.NoteRepository
import com.ak.remindme.data.ReminderRepository
import com.ak.remindme.data.SettingsRepository
import com.ak.remindme.data.VaultStatus
import com.ak.remindme.data.VaultStorage
import com.ak.remindme.data.WidgetRepository
import com.ak.remindme.sync.CloudSecretStore
import com.ak.remindme.ui.screens.ExportConfirmationInfo
import com.ak.remindme.widget.WidgetRefreshHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import com.ak.remindme.alarm.AppEffects
import com.ak.remindme.core.crypto.LockedNoteSession
import com.ak.remindme.core.crypto.RecoveryKeyFiles
import com.ak.remindme.core.sync.SyncCrypto
import com.ak.remindme.core.sync.SyncMerge
import com.ak.remindme.core.sync.SyncSnapshot
import com.ak.remindme.data.AppData
import com.ak.remindme.data.AppStore
import com.ak.remindme.data.SyncEngine
import com.ak.remindme.data.SyncPasswordRequiredException
import com.ak.remindme.data.SyncTarget
import com.ak.remindme.sync.OAuthPkceManager
import com.ak.remindme.sync.SyncWorker
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
enum class AppTab { REMINDERS, NOTES, WIDGETS }

data class SnackbarRequest(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

data class SyncPrompt(val create: Boolean, val target: SyncTarget, val error: String? = null, val busy: Boolean = false)

data class RemindMeUiState(
    val syncPrompt: SyncPrompt? = null,
    val isLoading: Boolean = true,
    val onboardingDone: Boolean = true,
    val activeTab: AppTab = AppTab.REMINDERS,
    val reminders: List<Reminder> = emptyList(),
    val notes: List<Note> = emptyList(),
    val noteLabels: List<String> = emptyList(),
    val unlockedNotes: Map<String, Note> = emptyMap(),
    val widgets: List<HomeWidgetConfig> = emptyList(),
    val settings: AppSettingsSnapshot = AppSettingsSnapshot(),
    val vaultStatus: VaultStatus? = null,
    val cloudSecret: String = "",
    val isSyncing: Boolean = false,
    val syncWarning: String? = null,
    val syncError: String? = null,
    val lastBackupExport: ExportConfirmationInfo? = null,
    val importZipName: String? = null,
    val importZipBytes: ByteArray? = null,
    val importZipInfo: BackupArchiveInfo? = null,
    val importZipError: String? = null,
    val snackbar: SnackbarRequest? = null,
)

class RemindMeViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppStore(application)
    private val reminderRepo = ReminderRepository(application)
    private val noteRepo = NoteRepository(application)
    private val widgetRepo = WidgetRepository(application)
    private val settingsRepo = SettingsRepository(application)
    private val vaultStorage = VaultStorage(application)

    private val _state = MutableStateFlow(RemindMeUiState())
    val state: StateFlow<RemindMeUiState> = _state.asStateFlow()

    private val sessions = mutableMapOf<String, LockedNoteSession>()
    private val noteWrites = Mutex()
    private var pendingNoteWrites = 0
    private var secretBinding: String? = null
    private var lastFolderSync: Long? = null

    init {
        loadAll()
    }

    private val context: Application get() = getApplication()

    private fun loadAll() {
        viewModelScope.launch {
            try {
            store.seedNotesIfNeeded()
            val onboardingDone = settingsRepo.hasCompletedOnboarding()
            val settings = settingsRepo.getSnapshot()
            val initialTab = if (settings.defaultStartTab == DefaultStartTab.NOTES) AppTab.NOTES else AppTab.REMINDERS
            _state.update { it.copy(onboardingDone = onboardingDone, activeTab = initialTab) }
            store.data.collect { data -> onData(data) }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false) }
                showToast(e.message ?: "Couldn't load your data.")
            }
        }
    }

    private suspend fun onData(data: AppData) {
        dropStaleSessions(data.notes)
        _state.update { st ->
            st.copy(
                isLoading = false,
                reminders = data.reminders,
                notes = data.notes,
                noteLabels = data.noteLabels,
                widgets = data.widgets,
                settings = data.settings,
                unlockedNotes = st.unlockedNotes.mapValues { (id, open) ->
                    data.notes.firstOrNull { it.id == id }
                        ?.let { open.copy(pinned = it.pinned, archived = it.archived, trashedAt = it.trashedAt) }
                        ?: open
                },
            )
        }
        val config = data.settings.cloudSyncConfig ?: CloudSyncConfig()
        val binding = CloudSecretStore.binding(config)
        if (binding != secretBinding) {
            secretBinding = binding
            CloudSecretStore.migrateLegacy(context, config)
            val secret = CloudSecretStore.load(context, binding)
            _state.update { it.copy(cloudSecret = secret) }
        }
        if (_state.value.vaultStatus == null) refreshVaultStatus()
    }

    private fun dropStaleSessions(notes: List<Note>) {
        if (pendingNoteWrites > 0) return
        _state.value.unlockedNotes.forEach { (id, open) ->
            val stored = notes.firstOrNull { it.id == id }
            if (stored?.lockedEnvelope?.contentCiphertext != open.lockedEnvelope?.contentCiphertext) wipeUnlockedNote(id)
        }
    }

    private suspend fun refreshVaultStatus() {
        val status = vaultStorage.getStatus(lastFolderSync)
        _state.update { it.copy(vaultStatus = status) }
    }

    private fun launchChange(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                AppEffects.onUserChange(context)
            } catch (e: Exception) {
                showToast(e.message ?: "Something went wrong.")
            }
        }
    }

    fun onForeground() {
        viewModelScope.launch {
            runCatching { SyncEngine.syncFolder(context) }
                .onSuccess { result ->
                    if (result != null) lastFolderSync = System.currentTimeMillis()
                    result?.warning?.let { warning -> _state.update { it.copy(syncWarning = warning) } }
                }
                .onFailure { e -> if (!askForPassword(e)) showToast("Folder sync failed: ${e.message}") }
            refreshVaultStatus()
            SyncWorker.requestSoon(context)
        }
    }

    private fun askForPassword(error: Throwable): Boolean {
        if (error !is SyncPasswordRequiredException) return false
        _state.update { it.copy(syncPrompt = SyncPrompt(create = false, target = error.target)) }
        return true
    }

    private suspend fun offerPassword(target: SyncTarget) {
        if (!SyncEngine.hasPassword(context)) {
            _state.update { it.copy(syncPrompt = SyncPrompt(create = true, target = target)) }
        }
    }

    fun changeSyncPassword() {
        _state.update { it.copy(syncPrompt = SyncPrompt(create = true, target = SyncTarget.FOLDER)) }
    }

    fun dismissSyncPrompt() {
        _state.update { it.copy(syncPrompt = null) }
    }

    fun submitSyncPassword(password: String) {
        val prompt = _state.value.syncPrompt ?: return
        _state.update { it.copy(syncPrompt = prompt.copy(busy = true, error = null)) }
        viewModelScope.launch {
            try {
                if (prompt.create) {
                    SyncEngine.setPassword(context, password)
                    dismissSyncPrompt()
                    showToast("Sync password saved. Use it to connect your other devices.")
                } else {
                    SyncEngine.join(context, prompt.target, password)
                    if (prompt.target == SyncTarget.FOLDER) {
                        SyncEngine.syncFolder(context)
                        lastFolderSync = System.currentTimeMillis()
                    } else {
                        SyncEngine.syncCloud(context)
                    }
                    dismissSyncPrompt()
                    showToast("Connected. This device is now in sync.")
                }
                refreshVaultStatus()
            } catch (e: Exception) {
                if (!askForPassword(e)) {
                    _state.update { it.copy(syncPrompt = prompt.copy(busy = false, error = e.message ?: "That didn't work.")) }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _state.update { it.copy(activeTab = tab) }
    }

    fun completeOnboarding(defaultTab: DefaultStartTab, cloudSyncEnabled: Boolean) {
        launchChange {
            settingsRepo.update {
                it.copy(
                    defaultStartTab = defaultTab,
                    cloudSyncConfig = (it.cloudSyncConfig ?: CloudSyncConfig()).copy(enabled = cloudSyncEnabled),
                )
            }
            settingsRepo.setOnboardingDone(true)
            _state.update {
                it.copy(
                    onboardingDone = true,
                    activeTab = if (defaultTab == DefaultStartTab.NOTES) AppTab.NOTES else AppTab.REMINDERS,
                )
            }
        }
    }

    fun updateSettings(next: AppSettingsSnapshot) = launchChange { settingsRepo.saveSnapshot(next) }

    fun setThemeMode(mode: ThemeMode) = updateSettings(_state.value.settings.copy(themeMode = mode))
    fun setDarkSurface(surface: DarkSurface) = updateSettings(_state.value.settings.copy(darkSurface = surface))
    fun setNoteViewMode(mode: NoteViewMode) = updateSettings(_state.value.settings.copy(noteViewMode = mode))

    fun setCloudSecret(secret: String) {
        _state.update { it.copy(cloudSecret = secret) }
        val config = _state.value.settings.cloudSyncConfig ?: CloudSyncConfig()
        viewModelScope.launch {
            OAuthPkceManager.signOut(context, config.provider)
            CloudSecretStore.save(context, CloudSecretStore.binding(config), secret)
        }
    }

    fun showToast(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        _state.update {
            it.copy(snackbar = SnackbarRequest(message = message, actionLabel = actionLabel, onAction = onAction))
        }
    }

    fun consumeSnackbar() {
        _state.update { it.copy(snackbar = null) }
    }

    fun saveReminder(
        editingId: Long?,
        title: String,
        description: String?,
        dueDate: Long,
        recurrencePattern: RecurrencePattern?,
        recurrenceIntervalMillis: Long?,
    ) = launchChange {
        val existing = editingId?.let { reminderRepo.get(it) }
        val sameSchedule = existing != null && existing.dueDate == dueDate && existing.recurrencePattern == recurrencePattern
        reminderRepo.upsert(
            Reminder(
                id = existing?.id ?: 0L,
                title = title.trim(),
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                dueDate = dueDate,
                recurrencePattern = recurrencePattern,
                recurrenceIntervalMillis = recurrenceIntervalMillis,
                skippedOccurrenceMillis = existing?.skippedOccurrenceMillis ?: emptyList(),
                snoozedUntil = existing?.snoozedUntil?.takeIf { sameSchedule },
                lastFiredAt = if (sameSchedule) existing!!.lastFiredAt else 0L,
            ),
        )
        showToast(if (existing == null) "Reminder created" else "Reminder updated")
    }

    fun strikeOffReminder(reminder: Reminder) = launchChange {
        reminderRepo.modify(reminder.id) {
            if (it.completed) it.copy(completed = false, completedAt = null) else markReminderDoneEarly(it, System.currentTimeMillis())
        }
        val msg = if (reminder.completed) "Reminder reopened" else "Marked done early — alarm cancelled"
        showToast(msg, actionLabel = "Undo") { launchChange { reminderRepo.upsert(reminder) } }
    }

    fun snoozeReminderByMinutes(reminder: Reminder, minutes: Int) = launchChange {
        reminderRepo.modify(reminder.id) { snoozeReminder(it, minutes, System.currentTimeMillis()) }
        showToast("Snoozed for $minutes min")
    }

    fun deleteReminder(reminder: Reminder) = launchChange {
        reminderRepo.delete(reminder.id)
        showToast("Reminder deleted", actionLabel = "Undo") { launchChange { reminderRepo.upsert(reminder) } }
    }

    fun addNoteLabel(label: String) = launchChange { noteRepo.addLabel(label) }

    fun createNote(initialType: NoteBlockType, quickTitle: String, onCreated: (String) -> Unit) = launchChange {
        val (id, all) = noteRepo.create(initialType, quickTitle.trim())
        _state.update { it.copy(notes = all) }
        onCreated(id)
    }

    fun saveNote(draft: Note) {
        val stored = _state.value.notes.firstOrNull { it.id == draft.id } ?: return
        val session = sessions[draft.id]
        if (session == null) {
            if (stored.lockedEnvelope != null) return
            if (draft.lockedEnvelope == null && !draft.locked) launchChange { noteRepo.upsert(draft) }
            return
        }
        val open = _state.value.unlockedNotes[draft.id]
        val hideTitle = draft.lockedEnvelope?.hideTitle == true
        val latest = draft.copy(locked = false, lockedEnvelope = open?.lockedEnvelope, showTitleWhenLocked = !hideTitle)
        if (latest.copy(updatedAt = 0L) == open?.copy(updatedAt = 0L)) return
        _state.update { st -> st.copy(unlockedNotes = st.unlockedNotes + (draft.id to latest)) }
        pendingNoteWrites++
        launchChange {
            try {
                noteWrites.withLock {
                    val sealed = withContext(Dispatchers.Default) {
                        CryptoVault.resealLockedNote(
                            session,
                            LockedNotePayload(title = latest.title, blocks = latest.blocks, labels = latest.labels),
                            hideTitle = hideTitle,
                        )
                    }
                    _state.update { st ->
                        val current = st.unlockedNotes[draft.id] ?: return@update st
                        st.copy(unlockedNotes = st.unlockedNotes + (draft.id to current.copy(lockedEnvelope = sealed)))
                    }
                    noteRepo.upsert(
                        latest.copy(
                            title = if (hideTitle) "" else latest.title,
                            blocks = emptyList(),
                            locked = true,
                            lockedEnvelope = sealed,
                        ),
                    )
                }
            } finally {
                pendingNoteWrites--
            }
        }
    }

    fun toggleNotePin(note: Note) = launchChange { noteRepo.togglePin(note.id) }

    fun toggleNoteCheckbox(note: Note, blockId: String) {
        if (note.lockedEnvelope != null && note.id !in sessions) return
        val updatedBlocks = note.blocks.map { if (it.id == blockId) it.copy(checked = !(it.checked ?: false)) else it }
        saveNote(note.copy(blocks = updatedBlocks))
    }

    fun toggleNoteArchive(note: Note) = launchChange { noteRepo.toggleArchive(note.id) }

    fun duplicateNote(note: Note) = launchChange { noteRepo.duplicate(note.id) }

    fun trashNote(note: Note) = launchChange {
        wipeUnlockedNote(note.id)
        noteWrites.withLock { noteRepo.moveToTrash(note.id) }
    }

    fun restoreNoteFromTrash(note: Note) = launchChange { noteRepo.restoreFromTrash(note.id) }

    fun deleteNotePermanently(note: Note) = launchChange {
        wipeUnlockedNote(note.id)
        noteRepo.deletePermanently(note.id)
    }

    fun emptyTrash() = launchChange {
        noteRepo.emptyTrash()
        showToast("Trash emptied")
    }

    suspend fun lockNote(note: Note, password: String, hideTitle: Boolean) {
        try {
            val kp = vaultStorage.getOrCreateKeypair()
            val effective = _state.value.unlockedNotes[note.id] ?: note
            val envelope = withContext(Dispatchers.Default) {
                CryptoVault.sealLockedNote(
                    noteId = effective.id,
                    payload = LockedNotePayload(title = effective.title, blocks = effective.blocks, labels = effective.labels),
                    password = password,
                    vaultPublicKeyB64 = kp.publicKey,
                    hideTitle = hideTitle,
                )
            }
            wipeUnlockedNote(note.id)
            noteWrites.withLock {
                noteRepo.upsert(
                    effective.copy(
                        title = if (hideTitle) "" else effective.title,
                        blocks = emptyList(),
                        locked = true,
                        lockedEnvelope = envelope,
                        showTitleWhenLocked = !hideTitle,
                    ),
                )
            }
            AppEffects.onUserChange(context)
            showToast("Note locked with XChaCha20-Poly1305 + ML-KEM-768")
        } catch (e: Exception) {
            showToast("Couldn't lock the note: ${e.message}")
        }
    }

    suspend fun unlockNote(note: Note, password: String): String? {
        val env = note.lockedEnvelope ?: return "Missing encryption envelope."
        val chars = password.toCharArray()
        return try {
            val kp = vaultStorage.getOrCreateKeypair()
            val (payload, session) = withContext(Dispatchers.Default) {
                CryptoVault.openLockedNote(note.id, env, chars, kp.publicKey)
            }
            wipeUnlockedNote(note.id)
            sessions[note.id] = session
            val unlocked = note.copy(
                title = payload.title,
                blocks = payload.blocks,
                labels = payload.labels,
                locked = false,
                lockedEnvelope = env,
            )
            _state.update { st -> st.copy(unlockedNotes = st.unlockedNotes + (note.id to unlocked)) }
            null
        } catch (e: Exception) {
            e.message ?: "Incorrect password."
        } finally {
            chars.fill('\u0000')
        }
    }

    fun relockNote(noteId: String, latestDraft: Note) {
        saveNote(latestDraft)
        wipeUnlockedNote(noteId)
    }

    fun relockAll() {
        sessions.keys.toList().forEach(::wipeUnlockedNote)
    }

    suspend fun removeNoteLock(note: Note, password: String): String? {
        val env = note.lockedEnvelope ?: return "Note is not locked."
        val chars = password.toCharArray()
        return try {
            val kp = vaultStorage.getOrCreateKeypair()
            val (payload, session) = withContext(Dispatchers.Default) {
                CryptoVault.openLockedNote(note.id, env, chars, kp.publicKey)
            }
            session.wipe()
            val open = _state.value.unlockedNotes[note.id]
            storeWithoutLock(
                open ?: note,
                open?.let { LockedNotePayload(title = it.title, blocks = it.blocks, labels = it.labels) } ?: payload,
            )
            showToast("Note lock removed")
            null
        } catch (e: Exception) {
            e.message ?: "Incorrect password."
        } finally {
            chars.fill('\u0000')
        }
    }

    suspend fun recoverLockedNote(note: Note, recoveryKeyText: String, recoveryPassword: String): String? {
        val env = note.lockedEnvelope ?: return "Note is not locked."
        val chars = recoveryPassword.toCharArray()
        return try {
            val payload = withContext(Dispatchers.Default) {
                val kp = RecoveryKeyFiles.open(recoveryKeyText, chars)
                CryptoVault.unsealLockedNoteWithPqc(env, kp.secretKey)
            }
            storeWithoutLock(note, payload)
            showToast("Note recovered. Lock it again with a new password.")
            null
        } catch (e: Exception) {
            "This recovery key can't open the note: ${e.message}"
        } finally {
            chars.fill('\u0000')
        }
    }

    private suspend fun storeWithoutLock(note: Note, payload: LockedNotePayload) {
        wipeUnlockedNote(note.id)
        noteWrites.withLock {
            noteRepo.upsert(
                note.copy(
                    title = payload.title,
                    blocks = payload.blocks,
                    labels = payload.labels,
                    locked = false,
                    lockedEnvelope = null,
                    showTitleWhenLocked = true,
                ),
            )
        }
        AppEffects.onUserChange(context)
    }

    private fun wipeUnlockedNote(noteId: String) {
        val session = sessions.remove(noteId)
        _state.update { st -> st.copy(unlockedNotes = st.unlockedNotes - noteId) }
        if (session != null) viewModelScope.launch { noteWrites.withLock { session.wipe() } }
    }

    fun addWidget(config: HomeWidgetConfig) = launchChange { widgetRepo.add(config) }

    fun updateWidget(config: HomeWidgetConfig) = launchChange { widgetRepo.update(config) }

    fun removeWidget(id: String) = launchChange { widgetRepo.remove(id) }

    fun toggleWidgetWide(id: String) = launchChange { widgetRepo.toggleWide(id) }

    fun pinWidgetToLauncher(config: HomeWidgetConfig) {
        val ok = WidgetRefreshHelper.requestPin(context, config)
        showToast(
            if (ok) "Follow your launcher prompt to pin widget"
            else "Launcher pinning isn't supported here — add from the home-screen widget picker",
        )
    }

    fun connectSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            try {
                val label = vaultStorage.connectFolderUri(treeUri)
                val result = SyncEngine.syncFolder(context)
                lastFolderSync = System.currentTimeMillis()
                showToast(result?.warning ?: "Syncing with Remindme/ in $label")
                offerPassword(SyncTarget.FOLDER)
            } catch (e: Exception) {
                if (!askForPassword(e)) showToast("Couldn't sync with that folder: ${e.message}")
            }
            refreshVaultStatus()
        }
    }

    fun disconnectSafFolder() {
        viewModelScope.launch {
            vaultStorage.disconnectFolder()
            lastFolderSync = null
            refreshVaultStatus()
            showToast("Disconnected the sync folder. Its files were left in place.")
        }
    }

    suspend fun buildVaultExportJson(): String {
        val kp = vaultStorage.getOrCreateKeypair()
        return SyncCrypto.seal(store.snapshot(), kp, 0L)
    }

    fun importVaultJson(rawJson: String) {
        viewModelScope.launch {
            try {
                val restored = if (SyncCrypto.looksLikeSyncFile(rawJson)) {
                    SyncCrypto.open(rawJson, vaultStorage.getOrCreateKeypair()).first
                } else {
                    val data = vaultStorage.decryptVaultBundle(rawJson)
                    SyncSnapshot(
                        reminders = data.reminders,
                        notes = data.notes,
                        noteLabels = data.noteLabels.orEmpty(),
                        widgets = data.widgets,
                        settings = data.settings,
                    )
                }
                applyRestored(restored)
                showToast("Imported ${restored.reminders.size} reminders and ${restored.notes.size} notes")
            } catch (e: Exception) {
                showToast("Vault import failed: ${e.message}")
            }
        }
    }

    suspend fun buildRecoveryKeyExportJson(password: String): String = withContext(Dispatchers.Default) {
        vaultStorage.exportRecoveryKey(password.toCharArray())
    }

    fun importRecoveryKeyJson(rawJson: String, password: String) {
        viewModelScope.launch {
            try {
                val kp = vaultStorage.importRecoveryKey(rawJson, password.toCharArray())
                showToast("Imported ML-KEM-768 recovery key (${kp.fingerprint})")
                onForeground()
            } catch (e: Exception) {
                showToast("Recovery key import failed: ${e.message}")
            }
        }
    }

    suspend fun createBackupZip(password: String?, advancedMode: Boolean): Result<CreatedBackupZip> = runCatching {
        require(!password.isNullOrEmpty()) { "Backups need a password." }
        val data = store.snapshot()
        val kp = vaultStorage.getOrCreateKeypair()
        withContext(Dispatchers.Default) {
            BackupArchive.createBackupZip(
                input = BackupInput(
                    reminders = data.reminders,
                    notes = data.notes,
                    noteLabels = data.noteLabels,
                    widgets = data.widgets,
                    settings = data.settings ?: AppSettingsSnapshot(),
                    keypair = kp,
                ),
                password = password,
                advancedMode = advancedMode,
            )
        }
    }

    fun recordBackupExportSuccess(created: CreatedBackupZip) {
        _state.update {
            it.copy(
                lastBackupExport = ExportConfirmationInfo(
                    filename = created.filename,
                    isPasswordProtected = created.isPasswordProtected,
                    checksumFingerprint = created.checksumFingerprint,
                ),
            )
        }
        showToast("Backup exported (${created.checksumFingerprint})")
    }

    fun inspectImportZip(name: String, bytes: ByteArray) {
        viewModelScope.launch {
            try {
                val info = withContext(Dispatchers.Default) {
                    BackupArchive.inspectBackupZip(bytes)
                }
                _state.update {
                    it.copy(importZipName = name, importZipBytes = bytes, importZipInfo = info, importZipError = null)
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        importZipName = name,
                        importZipBytes = null,
                        importZipInfo = null,
                        importZipError = e.message ?: "Invalid backup archive.",
                    )
                }
            }
        }
    }

    fun clearImportZip() {
        _state.update {
            it.copy(importZipName = null, importZipBytes = null, importZipInfo = null, importZipError = null)
        }
    }

    suspend fun restoreImportZip(password: String?, onRestored: () -> Unit): String? {
        val bytes = _state.value.importZipBytes ?: return "Select a backup .zip file first."
        return try {
            val result = withContext(Dispatchers.Default) {
                BackupArchive.restoreBackupZipWithReport(bytes, password)
            }
            val payload = result.payload
            val sk = payload.pqcSecretKey
            if (sk != null && payload.pqcPublicKey.isNotBlank()) {
                vaultStorage.restoreKeypairFromKeys(payload.pqcPublicKey, sk)
            }
            applyRestored(
                SyncSnapshot(
                    reminders = payload.reminders,
                    notes = payload.notes,
                    noteLabels = payload.noteLabels,
                    widgets = payload.widgets,
                    settings = payload.settings,
                ),
            )
            clearImportZip()
            onRestored()
            if (result.checksum.status != BackupChecksumStatus.VERIFIED) {
                showToast("Restored with caution: ${result.checksum.warning ?: "Checksum was not verified."}")
            } else {
                showToast("Backup restored & verified (${result.checksum.actual})")
            }
            null
        } catch (e: Exception) {
            e.message ?: "Restore failed."
        }
    }

    private suspend fun applyRestored(restored: SyncSnapshot) {
        relockAll()
        store.update { current -> SyncMerge.asRestore(current, restored) }
        AppEffects.onUserChange(context)
        refreshVaultStatus()
    }

    fun runCloudSync() {
        val cfg = _state.value.settings.cloudSyncConfig ?: CloudSyncConfig()
        if (!cfg.enabled) {
            _state.update { it.copy(syncError = "Enable Cloud Sync first.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, syncError = null, syncWarning = null) }
            try {
                val result = SyncEngine.syncCloud(context)
                _state.update { it.copy(isSyncing = false, syncWarning = result.warning) }
                showToast(result.warning ?: if (result.uploaded) "Synced" else "Already up to date")
                offerPassword(SyncTarget.CLOUD)
            } catch (e: Exception) {
                askForPassword(e)
                _state.update { it.copy(isSyncing = false, syncError = e.message ?: "Cloud sync failed.") }
            }
        }
    }

    override fun onCleared() {
        sessions.values.forEach { it.wipe() }
        sessions.clear()
        super.onCleared()
    }
}
