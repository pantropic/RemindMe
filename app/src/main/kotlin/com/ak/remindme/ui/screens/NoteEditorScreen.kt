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

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.remindme.core.crypto.Base64Codec
import com.ak.remindme.core.logic.formatDateMillis
import com.ak.remindme.core.logic.formatTimeMillis
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.LockedNoteAccent
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlock
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.NoteColor
import com.ak.remindme.core.model.NoteColorMode
import com.ak.remindme.core.model.createNoteBlock
import com.ak.remindme.ui.components.LockModalMode
import com.ak.remindme.ui.components.NoteLockDialog
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.components.SketchPadDialog
import com.ak.remindme.ui.theme.AppPalettes
import com.ak.remindme.ui.theme.LocalDarkSurface
import com.ak.remindme.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay

private data class SlashCommand(val id: String, val label: String, val hint: String, val blockType: NoteBlockType?)

private val SLASH_COMMANDS = listOf(
    SlashCommand("checkbox", "Checklist item", "Tick box", NoteBlockType.CHECKBOX),
    SlashCommand("h1", "Heading 1", "Large title", NoteBlockType.HEADING1),
    SlashCommand("h2", "Heading 2", "Section", NoteBlockType.HEADING2),
    SlashCommand("bullet", "Bullet list", "Dot item", NoteBlockType.BULLET),
    SlashCommand("numbered", "Numbered list", "1. 2. 3.", NoteBlockType.NUMBERED),
    SlashCommand("quote", "Quote", "Callout", NoteBlockType.QUOTE),
    SlashCommand("code", "Code block", "Monospace", NoteBlockType.CODE),
    SlashCommand("divider", "Divider", "Horizontal line", NoteBlockType.DIVIDER),
    SlashCommand("sketch", "Sketch", "Draw pad", NoteBlockType.SKETCH),
    SlashCommand("date", "Today's date", "Insert date", null),
    SlashCommand("time", "Current time", "Insert time", null),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    note: Note,
    allLabels: List<String>,
    noteColorMode: NoteColorMode,
    lockedNoteAccent: LockedNoteAccent,
    onAddLabel: (String) -> Unit,
    onSaveDraft: (Note) -> Unit,
    onClose: () -> Unit,
    onToggleArchive: (Note) -> Unit,
    onDuplicate: (Note) -> Unit,
    onTrash: (Note) -> Unit,
    onRestoreFromTrash: (Note) -> Unit,
    onDeletePermanently: (Note) -> Unit,
    onLockNote: suspend (Note, String, Boolean) -> Unit,
    onRelockSession: (String, Note) -> Unit,
    onRemoveLock: suspend (Note, String) -> String?,
    onExportMarkdown: (Note) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val darkSurface = LocalDarkSurface.current

    var title by remember(note.id) { mutableStateOf(note.title) }
    var blocks by remember(note.id) { mutableStateOf(note.blocks.ifEmpty { listOf(createNoteBlock(NoteBlockType.PARAGRAPH, "")) }) }
    var color by remember(note.id) { mutableStateOf(note.color) }
    var pinned by remember(note.id) { mutableStateOf(note.pinned) }
    var labels by remember(note.id) { mutableStateOf(note.labels) }
    var hideChecked by remember { mutableStateOf(false) }
    var showLabels by remember { mutableStateOf(false) }
    var newLabelText by remember { mutableStateOf("") }
    var showSketch by remember { mutableStateOf(false) }
    var lockMode by remember { mutableStateOf<LockModalMode?>(null) }
    var slashBlockId by remember { mutableStateOf<String?>(null) }
    var slashQuery by remember { mutableStateOf("") }
    var activeBlockId by remember(note.id) { mutableStateOf<String?>(null) }
    var sketchAfterId by remember(note.id) { mutableStateOf<String?>(null) }
    var finished by remember(note.id) { mutableStateOf(false) }

    val isTrashed = note.trashedAt != null
    val wasUnlockedFromVault = note.lockedEnvelope != null && !note.locked
    val hasLockAccent = note.locked || note.lockedEnvelope != null
    val lockAccentColor = Color(AppConstants.getLockedNoteAccentArgb(lockedNoteAccent))

    val latestNote by rememberUpdatedState(note)

    fun currentDraft(): Note = latestNote.copy(
        title = title,
        blocks = blocks,
        color = color,
        pinned = pinned,
        labels = labels,
        updatedAt = System.currentTimeMillis(),
    )

    LaunchedEffect(title, blocks, color, pinned, labels) {
        if (note.locked) return@LaunchedEffect
        delay(350L)
        if (!finished) onSaveDraft(currentDraft())
    }

    fun flush() {
        if (!finished && !latestNote.locked && latestNote.trashedAt == null) onSaveDraft(currentDraft())
    }

    fun close() {
        flush()
        finished = true
        onClose()
    }

    BackHandler { close() }

    val latestFlush by rememberUpdatedState(::flush)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(note.id, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) latestFlush()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            latestFlush()
        }
    }

    val useCustomColor = noteColorMode == NoteColorMode.CUSTOM
    val bgColor = if (useCustomColor) AppPalettes.noteSurfaceColor(color, isDark, darkSurface, cs.background) else cs.background
    val fgColor = if (useCustomColor) AppPalettes.noteContentColor(isDark) else cs.onBackground

    val wordCount = remember(title, blocks) {
        val all = (listOf(title) + blocks.map { it.text }).joinToString(" ").trim()
        if (all.isEmpty()) 0 else all.split(Regex("\\s+")).size
    }
    val checkboxTotal = blocks.count { it.type == NoteBlockType.CHECKBOX }
    val checkboxDone = blocks.count { it.type == NoteBlockType.CHECKBOX && it.checked == true }

    fun updateBlock(id: String, transform: (NoteBlock) -> NoteBlock) {
        blocks = blocks.map { if (it.id == id) transform(it) else it }
    }

    fun insertBlockAfter(id: String, type: NoteBlockType, text: String = "", imageData: String? = null) {
        val fresh = createNoteBlock(type = type, text = text, imageData = imageData)
        val idx = blocks.indexOfFirst { it.id == id }
        blocks = if (idx == -1) blocks + fresh else blocks.toMutableList().apply { add(idx + 1, fresh) }
        activeBlockId = fresh.id
    }

    fun removeBlock(id: String) {
        blocks = if (blocks.size <= 1) listOf(createNoteBlock(NoteBlockType.PARAGRAPH, "")) else blocks.filter { it.id != id }
    }

    fun wrapFormat(wrapper: String) {
        val targetId = activeBlockId ?: blocks.lastOrNull()?.id ?: return
        updateBlock(targetId) { b ->
            val nextText = if (b.text.isEmpty()) "${wrapper}text$wrapper" else "${b.text} ${wrapper}text$wrapper"
            b.copy(text = nextText)
        }
    }

    fun withoutSlashToken(text: String) = text.replace(Regex("(^|\\s)/[^\\s]*$"), "$1")

    fun applySlash(cmd: SlashCommand) {
        val targetId = slashBlockId ?: blocks.lastOrNull()?.id ?: return
        slashBlockId = null
        slashQuery = ""
        when (cmd.id) {
            "sketch" -> {
                updateBlock(targetId) { it.copy(text = withoutSlashToken(it.text)) }
                sketchAfterId = targetId
                showSketch = true
            }
            "date" -> {
                val stamp = formatDateMillis(System.currentTimeMillis())
                updateBlock(targetId) { it.copy(text = withoutSlashToken(it.text) + "$stamp ") }
            }
            "time" -> {
                val stamp = formatTimeMillis(System.currentTimeMillis())
                updateBlock(targetId) { it.copy(text = withoutSlashToken(it.text) + "$stamp ") }
            }
            "divider" -> {
                val rest = withoutSlashToken(blocks.firstOrNull { it.id == targetId }?.text.orEmpty()).trimEnd()
                if (rest.isEmpty()) {
                    updateBlock(targetId) { it.copy(type = NoteBlockType.DIVIDER, text = "") }
                    insertBlockAfter(targetId, NoteBlockType.PARAGRAPH)
                } else {
                    updateBlock(targetId) { it.copy(text = rest) }
                    insertBlockAfter(targetId, NoteBlockType.DIVIDER)
                }
            }
            else -> {
                val nextType = cmd.blockType ?: NoteBlockType.PARAGRAPH
                updateBlock(targetId) { it.copy(type = nextType, text = withoutSlashToken(it.text).trimEnd()) }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding(),
    ) {
        if (hasLockAccent) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(5.dp)
                    .background(lockAccentColor)
                    .align(Alignment.CenterStart),
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = fgColor.copy(alpha = 0.08f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { close() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(RemindMeIcons.ArrowBack, contentDescription = "Back", tint = fgColor, modifier = Modifier.size(16.dp))
                        Text("Notes", style = MaterialTheme.typography.labelLarge, color = fgColor)
                    }
                }

                if (!isTrashed) {
                    IconButton(onClick = { pinned = !pinned }) {
                        Icon(RemindMeIcons.Pin, contentDescription = if (pinned) "Unpin" else "Pin", tint = if (pinned) cs.primary else fgColor, modifier = Modifier.size(20.dp))
                    }

                    if (wasUnlockedFromVault) {
                        Surface(
                            shape = CircleShape,
                            color = cs.primaryContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val draft = currentDraft()
                                    finished = true
                                    onRelockSession(note.id, draft)
                                },
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(RemindMeIcons.Lock, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(14.dp))
                                Text("Lock now", style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = fgColor.copy(alpha = 0.08f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { lockMode = LockModalMode.REMOVE },
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(RemindMeIcons.Unlock, contentDescription = null, tint = fgColor, modifier = Modifier.size(14.dp))
                                Text("Remove lock", style = MaterialTheme.typography.labelMedium, color = fgColor)
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = fgColor.copy(alpha = 0.08f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    onSaveDraft(currentDraft())
                                    lockMode = LockModalMode.LOCK
                                },
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(RemindMeIcons.Lock, contentDescription = null, tint = fgColor, modifier = Modifier.size(14.dp))
                                Text("Lock", style = MaterialTheme.typography.labelMedium, color = fgColor)
                            }
                        }
                    }

                    IconButton(onClick = { showLabels = !showLabels }) {
                        Icon(RemindMeIcons.Label, contentDescription = "Labels", tint = if (showLabels) cs.primary else fgColor, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { flush(); onToggleArchive(currentDraft()) }) {
                        Icon(RemindMeIcons.Archive, contentDescription = "Archive", tint = fgColor, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { onSaveDraft(currentDraft()); onDuplicate(currentDraft()) }) {
                        Icon(RemindMeIcons.Copy, contentDescription = "Duplicate", tint = fgColor, modifier = Modifier.size(20.dp))
                    }
                }

                IconButton(onClick = { onExportMarkdown(currentDraft()) }) {
                    Icon(RemindMeIcons.Download, contentDescription = "Export .md", tint = fgColor, modifier = Modifier.size(20.dp))
                }

                if (isTrashed) {
                    Button(onClick = { onRestoreFromTrash(note) }, shape = CircleShape) { Text("Restore") }
                    Button(onClick = { finished = true; onDeletePermanently(note); onClose() }, shape = CircleShape) { Text("Delete") }
                } else {
                    IconButton(onClick = { flush(); finished = true; onTrash(note); onClose() }) {
                        Icon(RemindMeIcons.Delete, contentDescription = "Move to trash", tint = cs.error, modifier = Modifier.size(20.dp))
                    }
                }
            }

            HorizontalDivider(color = fgColor.copy(alpha = 0.1f))

            if (isTrashed) {
                Surface(color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "This note is in Trash. Restore it to continue editing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (showLabels) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(fgColor.copy(alpha = 0.05f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allLabels.forEach { lbl ->
                            val active = lbl in labels
                            Surface(
                                shape = CircleShape,
                                color = if (active) cs.primary else fgColor.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        labels = if (active) labels.filter { it != lbl } else labels + lbl
                                    },
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) cs.onPrimary else fgColor, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newLabelText,
                            onValueChange = { newLabelText = it },
                            placeholder = { Text("New label") },
                            singleLine = true,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val clean = newLabelText.trim().take(AppConstants.MAX_LABEL_LENGTH)
                                if (clean.isNotEmpty()) {
                                    onAddLabel(clean)
                                    if (clean !in labels) labels = labels + clean
                                    newLabelText = ""
                                }
                            },
                            shape = CircleShape,
                        ) { Text("Add") }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BasicTextField(
                        value = title,
                        enabled = !isTrashed,
                        onValueChange = { title = it },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(color = fgColor),
                        cursorBrush = SolidColor(cs.primary),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box {
                                if (title.isEmpty()) {
                                    Text("Title", style = MaterialTheme.typography.headlineLarge, color = fgColor.copy(alpha = 0.35f))
                                }
                                inner()
                            }
                        },
                    )

                    Text(
                        text = buildString {
                            append("Edited ${formatDateMillis(note.updatedAt)} · ${formatTimeMillis(note.updatedAt)} · $wordCount ${if (wordCount == 1) "word" else "words"}")
                            if (labels.isNotEmpty()) append(" · ${labels.joinToString(", ")}")
                            if (wasUnlockedFromVault) append(" · Unlocked (re-encrypts on save)")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = fgColor.copy(alpha = 0.6f),
                    )

                    if (checkboxTotal > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LinearProgressIndicator(
                                progress = { checkboxDone.toFloat() / checkboxTotal.toFloat() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape),
                            )
                            Text("$checkboxDone/$checkboxTotal done", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = fgColor.copy(alpha = 0.75f))
                            if (checkboxDone > 0) {
                                Text(
                                    text = if (hideChecked) "Show checked" else "Hide checked",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.primary,
                                    modifier = Modifier.clickable { hideChecked = !hideChecked },
                                )
                            }
                        }
                    }

                    var numberedCounter = 0
                    blocks.forEach { block ->
                        if (block.type == NoteBlockType.NUMBERED) numberedCounter++ else numberedCounter = 0
                        if (hideChecked && block.type == NoteBlockType.CHECKBOX && block.checked == true) return@forEach

                        val indentDp = ((block.indent ?: 0).coerceIn(0, 3) * 24).dp

                        if (block.type == NoteBlockType.DIVIDER) {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = fgColor.copy(alpha = 0.25f))
                                if (!isTrashed) {
                                    IconButton(onClick = { removeBlock(block.id) }, modifier = Modifier.size(28.dp)) {
                                        Icon(RemindMeIcons.Close, contentDescription = "Remove divider", tint = fgColor.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        } else if (block.type == NoteBlockType.SKETCH && block.imageData != null) {
                            val bmp = remember(block.imageData) {
                                runCatching {
                                    val b64 = block.imageData!!.removePrefix("data:image/png;base64,")
                                    val bytes = Base64Codec.decode(b64)
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                }.getOrNull()
                            }
                            if (bmp != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Hand-drawn sketch",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (!isTrashed) {
                                        IconButton(
                                            onClick = { removeBlock(block.id) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.6f)),
                                        ) {
                                            Icon(RemindMeIcons.Close, contentDescription = "Remove sketch", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = indentDp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                when (block.type) {
                                    NoteBlockType.CHECKBOX -> Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (block.checked == true) cs.primary else Color.Transparent,
                                        border = androidx.compose.foundation.BorderStroke(
                                            2.dp,
                                            if (block.checked == true) cs.primary else fgColor.copy(alpha = 0.5f),
                                        ),
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .size(20.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = !isTrashed) {
                                                updateBlock(block.id) { it.copy(checked = !(it.checked ?: false)) }
                                            },
                                    ) {
                                        if (block.checked == true) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(RemindMeIcons.Check, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                    NoteBlockType.BULLET -> Box(
                                        modifier = Modifier
                                            .padding(top = 10.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(fgColor.copy(alpha = 0.75f)),
                                    )
                                    NoteBlockType.NUMBERED -> Text(
                                        "$numberedCounter.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = fgColor.copy(alpha = 0.7f),
                                        modifier = Modifier.padding(top = 3.dp).width(22.dp),
                                    )
                                    else -> Unit
                                }

                                val blockStyle = when (block.type) {
                                    NoteBlockType.HEADING1 -> TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = fgColor)
                                    NoteBlockType.HEADING2 -> TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = fgColor)
                                    NoteBlockType.QUOTE -> TextStyle(fontSize = 15.sp, fontStyle = FontStyle.Italic, color = fgColor.copy(alpha = 0.85f))
                                    NoteBlockType.CODE -> TextStyle(fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = fgColor)
                                    else -> TextStyle(
                                        fontSize = 15.sp,
                                        color = fgColor,
                                        textDecoration = if (block.checked == true) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                }

                                val blockBgMod = when (block.type) {
                                    NoteBlockType.CODE, NoteBlockType.QUOTE -> Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(fgColor.copy(alpha = 0.08f))
                                        .padding(10.dp)
                                    else -> Modifier.padding(vertical = 2.dp)
                                }

                                BasicTextField(
                                    value = block.text,
                                    enabled = !isTrashed,
                                    onValueChange = { value ->
                                        activeBlockId = block.id
                                        if (block.type == NoteBlockType.PARAGRAPH) {
                                            when (value) {
                                                "[] ", "[ ] " -> { updateBlock(block.id) { it.copy(type = NoteBlockType.CHECKBOX, text = "", checked = false) }; return@BasicTextField }
                                                "# " -> { updateBlock(block.id) { it.copy(type = NoteBlockType.HEADING1, text = "") }; return@BasicTextField }
                                                "## " -> { updateBlock(block.id) { it.copy(type = NoteBlockType.HEADING2, text = "") }; return@BasicTextField }
                                                "- ", "* " -> { updateBlock(block.id) { it.copy(type = NoteBlockType.BULLET, text = "") }; return@BasicTextField }
                                                "1. " -> { updateBlock(block.id) { it.copy(type = NoteBlockType.NUMBERED, text = "") }; return@BasicTextField }
                                                "> " -> { updateBlock(block.id) { it.copy(type = NoteBlockType.QUOTE, text = "") }; return@BasicTextField }
                                                "```" -> { updateBlock(block.id) { it.copy(type = NoteBlockType.CODE, text = "") }; return@BasicTextField }
                                                "---" -> { updateBlock(block.id) { it.copy(type = NoteBlockType.DIVIDER, text = "") }; insertBlockAfter(block.id, NoteBlockType.PARAGRAPH); return@BasicTextField }
                                            }
                                        }
                                        updateBlock(block.id) { it.copy(text = value) }
                                        val slashMatch = Regex("(?:^|\\s)/([a-z0-9]*)$", RegexOption.IGNORE_CASE).find(value)
                                        if (slashMatch != null && block.type != NoteBlockType.CODE) {
                                            slashBlockId = block.id
                                            slashQuery = slashMatch.groupValues[1]
                                        } else if (slashBlockId == block.id) {
                                            slashBlockId = null
                                        }
                                    },
                                    textStyle = blockStyle,
                                    cursorBrush = SolidColor(cs.primary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .alpha(if (block.checked == true) 0.55f else 1f)
                                        .then(blockBgMod),
                                    decorationBox = { inner ->
                                        Box {
                                            if (block.text.isEmpty()) {
                                                val hint = when (block.type) {
                                                    NoteBlockType.HEADING1 -> "Heading 1"
                                                    NoteBlockType.HEADING2 -> "Heading 2"
                                                    NoteBlockType.CHECKBOX -> "List item"
                                                    NoteBlockType.QUOTE -> "Quote"
                                                    NoteBlockType.CODE -> "Write code snippet…"
                                                    else -> "Write anything, or type / for commands…"
                                                }
                                                Text(hint, style = blockStyle.copy(color = fgColor.copy(alpha = 0.38f)))
                                            }
                                            inner()
                                        }
                                    },
                                )

                                if (!isTrashed && (block.type == NoteBlockType.CHECKBOX || block.type == NoteBlockType.BULLET || block.type == NoteBlockType.NUMBERED)) {
                                    Text(
                                        text = "⇥",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fgColor.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .clickable {
                                                val next = ((block.indent ?: 0) + 1) % 4
                                                updateBlock(block.id) { it.copy(indent = next) }
                                            },
                                    )
                                }

                                if (!isTrashed && blocks.size > 1) {
                                    IconButton(onClick = { removeBlock(block.id) }, modifier = Modifier.size(26.dp)) {
                                        Icon(RemindMeIcons.Close, contentDescription = "Remove block", tint = fgColor.copy(alpha = 0.45f), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }

                        if (slashBlockId == block.id) {
                            val filtered = SLASH_COMMANDS.filter {
                                slashQuery.isEmpty() || it.label.contains(slashQuery, ignoreCase = true) || it.id.contains(slashQuery, ignoreCase = true)
                            }
                            if (filtered.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHighest, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                                    FlowRow(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        filtered.forEach { cmd ->
                                            Surface(
                                                shape = CircleShape,
                                                color = cs.primaryContainer,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { applySlash(cmd) },
                                            ) {
                                                Text("${cmd.label}", style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            if (!isTrashed) {
                HorizontalDivider(color = fgColor.copy(alpha = 0.1f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(fgColor.copy(alpha = 0.03f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val lastId = blocks.last().id
                        listOf(
                            "Task" to { insertBlockAfter(lastId, NoteBlockType.CHECKBOX) },
                            "H1" to { insertBlockAfter(lastId, NoteBlockType.HEADING1) },
                            "H2" to { insertBlockAfter(lastId, NoteBlockType.HEADING2) },
                            "• List" to { insertBlockAfter(lastId, NoteBlockType.BULLET) },
                            "1. List" to { insertBlockAfter(lastId, NoteBlockType.NUMBERED) },
                            "Quote" to { insertBlockAfter(lastId, NoteBlockType.QUOTE) },
                            "Code" to { insertBlockAfter(lastId, NoteBlockType.CODE) },
                            "B" to { wrapFormat("**") },
                            "I" to { wrapFormat("*") },
                            "S" to { wrapFormat("~~") },
                            "Sketch" to { showSketch = true },
                            "/ menu" to { slashBlockId = lastId; slashQuery = "" },
                        ).forEach { (label, action) ->
                            Surface(
                                shape = CircleShape,
                                color = fgColor.copy(alpha = 0.09f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = action),
                            ) {
                                Text(label, style = MaterialTheme.typography.labelLarge, color = fgColor, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (useCustomColor) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                NoteColor.entries.forEach { c ->
                                    val active = c == color
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(AppPalettes.noteSurfaceColor(c, isDark, darkSurface, cs.surfaceContainerLowest))
                                            .border(if (active) 2.dp else 1.dp, if (active) cs.primary else fgColor.copy(alpha = 0.25f), CircleShape)
                                            .clickable { color = c },
                                    )
                                }
                            }
                        } else {
                            Text("Unified theme · Settings → Notes", style = MaterialTheme.typography.bodySmall, color = fgColor.copy(alpha = 0.55f))
                        }

                        Button(onClick = { insertBlockAfter(blocks.last().id, NoteBlockType.PARAGRAPH) }, shape = CircleShape) {
                            Icon(RemindMeIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Block")
                        }
                    }
                }
            }
        }
    }

    if (showSketch) {
        SketchPadDialog(
            onDismiss = { showSketch = false },
            onSave = { dataUrl ->
                showSketch = false
                insertBlockAfter(sketchAfterId ?: activeBlockId ?: blocks.last().id, NoteBlockType.SKETCH, imageData = dataUrl)
                sketchAfterId = null
            },
        )
    }

    lockMode?.let { mode ->
        NoteLockDialog(
            mode = mode,
            noteTitle = title,
            onDismiss = { lockMode = null },
            onConfirmLock = { pw, hideTitle ->
                val draft = currentDraft()
                finished = true
                onLockNote(draft, pw, hideTitle)
                lockMode = null
                onClose()
            },
            onConfirmUnlock = { null },
            onConfirmRemove = { pw ->
                flush()
                val err = onRemoveLock(currentDraft(), pw)
                if (err == null) lockMode = null
                err
            },
        )
    }
}
