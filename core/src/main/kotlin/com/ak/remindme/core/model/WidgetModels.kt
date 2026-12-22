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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class WidgetKind {
    @SerialName("today")
    TODAY,

    @SerialName("week")
    WEEK,

    @SerialName("combined")
    COMBINED,

    @SerialName("timer")
    TIMER,

    @SerialName("note")
    NOTE,
}

@Serializable
enum class WidgetShape {
    @SerialName("rounded")
    ROUNDED,

    @SerialName("pill")
    PILL,

    @SerialName("scallop")
    SCALLOP,

    @SerialName("clover")
    CLOVER,

    @SerialName("arch")
    ARCH,

    @SerialName("slanted")
    SLANTED,

    @SerialName("blob")
    BLOB,

    @SerialName("gem")
    GEM,
}

@Serializable
enum class WidgetDesign {
    @SerialName("expressive")
    EXPRESSIVE,

    @SerialName("tonal")
    TONAL,

    @SerialName("outlined")
    OUTLINED,

    @SerialName("split")
    SPLIT,
}

@Serializable
enum class WidgetColor {
    @SerialName("app")
    APP,

    @SerialName("iris")
    IRIS,

    @SerialName("sage")
    SAGE,

    @SerialName("ocean")
    OCEAN,

    @SerialName("rose")
    ROSE,

    @SerialName("amber")
    AMBER,

    @SerialName("coral")
    CORAL,

    @SerialName("teal")
    TEAL,
}

@Serializable
enum class WidgetThemeMode {
    @SerialName("system")
    SYSTEM,

    @SerialName("light")
    LIGHT,

    @SerialName("grey")
    GREY,

    @SerialName("amoled")
    AMOLED,
}

@Serializable
data class HomeWidgetConfig(
    val id: String,
    val kind: WidgetKind,
    val addedAt: Long = 0L,
    val updatedAt: Long = 0L,
    val wide: Boolean = false,
    val shape: WidgetShape = WidgetShape.ROUNDED,
    val design: WidgetDesign = WidgetDesign.EXPRESSIVE,
    val color: WidgetColor = WidgetColor.APP,
    val themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    val noteId: String? = null,
)

data class WidgetShapeOption(val id: WidgetShape, val label: String, val desc: String)
data class WidgetDesignOption(val id: WidgetDesign, val label: String)
data class WidgetColorOption(val id: WidgetColor, val label: String, val swatchArgb: Long?)
data class WidgetThemeModeOption(val id: WidgetThemeMode, val label: String)

object WidgetCatalog {
    val shapes: List<WidgetShapeOption> = listOf(
        WidgetShapeOption(WidgetShape.ROUNDED, "Squircle", "Classic M3"),
        WidgetShapeOption(WidgetShape.PILL, "Pill", "Soft stadium"),
        WidgetShapeOption(WidgetShape.ARCH, "Arch", "Domed top"),
        WidgetShapeOption(WidgetShape.SCALLOP, "Scallop", "Cookie frame"),
        WidgetShapeOption(WidgetShape.CLOVER, "Clover", "4-lobe bloom"),
        WidgetShapeOption(WidgetShape.SLANTED, "Ticket", "Angled edge"),
        WidgetShapeOption(WidgetShape.BLOB, "Pebble", "Organic curve"),
        WidgetShapeOption(WidgetShape.GEM, "Gem", "Chamfered cut"),
    )

    val designs: List<WidgetDesignOption> = listOf(
        WidgetDesignOption(WidgetDesign.EXPRESSIVE, "Expressive"),
        WidgetDesignOption(WidgetDesign.TONAL, "Tonal"),
        WidgetDesignOption(WidgetDesign.OUTLINED, "Outlined"),
        WidgetDesignOption(WidgetDesign.SPLIT, "Split"),
    )

    val colors: List<WidgetColorOption> = listOf(
        WidgetColorOption(WidgetColor.APP, "App theme", null),
        WidgetColorOption(WidgetColor.IRIS, "Iris", 0xFF3B5BA9L),
        WidgetColorOption(WidgetColor.SAGE, "Sage", 0xFF326942L),
        WidgetColorOption(WidgetColor.OCEAN, "Ocean", 0xFF006398L),
        WidgetColorOption(WidgetColor.ROSE, "Rose", 0xFF984062L),
        WidgetColorOption(WidgetColor.AMBER, "Amber", 0xFFC08700L),
        WidgetColorOption(WidgetColor.CORAL, "Coral", 0xFFC7523AL),
        WidgetColorOption(WidgetColor.TEAL, "Teal", 0xFF006B6AL),
    )

    val themeModes: List<WidgetThemeModeOption> = listOf(
        WidgetThemeModeOption(WidgetThemeMode.SYSTEM, "Follow system"),
        WidgetThemeModeOption(WidgetThemeMode.LIGHT, "Light"),
        WidgetThemeModeOption(WidgetThemeMode.GREY, "Dark grey"),
        WidgetThemeModeOption(WidgetThemeMode.AMOLED, "AMOLED"),
    )
}
