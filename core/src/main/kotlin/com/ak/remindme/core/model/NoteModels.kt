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

package com.ak.remindme.core.model

import com.ak.remindme.core.crypto.LockedNoteEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class NoteColor {
    @SerialName("default")
    DEFAULT,

    @SerialName("butter")
    BUTTER,

    @SerialName("sage")
    SAGE,

    @SerialName("mint")
    MINT,

    @SerialName("sky")
    SKY,

    @SerialName("lavender")
    LAVENDER,

    @SerialName("coral")
    CORAL,

    @SerialName("sand")
    SAND,
}

@Serializable
enum class NoteBlockType {
    @SerialName("paragraph")
    PARAGRAPH,

    @SerialName("heading1")
    HEADING1,

    @SerialName("heading2")
    HEADING2,

    @SerialName("checkbox")
    CHECKBOX,

    @SerialName("bullet")
    BULLET,

    @SerialName("numbered")
    NUMBERED,

    @SerialName("quote")
    QUOTE,

    @SerialName("code")
    CODE,

    @SerialName("divider")
    DIVIDER,

    @SerialName("sketch")
    SKETCH,
}

@Serializable
data class NoteBlock(
    val id: String,
    val type: NoteBlockType,
    val text: String,
    val checked: Boolean? = null,
    val indent: Int? = null,
    val imageData: String? = null,
)

@Serializable
data class Note(
    val id: String,
    val title: String,
    val blocks: List<NoteBlock>,
    val color: NoteColor = NoteColor.DEFAULT,
    val pinned: Boolean = false,
    val labels: List<String> = emptyList(),
    val archived: Boolean = false,
    val trashedAt: Long? = null,
    val locked: Boolean = false,
    val lockedEnvelope: LockedNoteEnvelope? = null,
    val showTitleWhenLocked: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

val DEFAULT_NOTE_LABELS: List<String> = listOf("Personal", "Work", "Ideas", "Journal")
