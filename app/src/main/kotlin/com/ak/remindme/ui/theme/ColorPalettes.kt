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

package com.ak.remindme.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.ak.remindme.core.model.ColorSeed
import com.ak.remindme.core.model.DarkSurface
import com.ak.remindme.core.model.LockedNoteAccent
import com.ak.remindme.core.model.NoteColor
import com.ak.remindme.core.model.WidgetColor
import com.ak.remindme.core.model.WidgetThemeMode

data class SeedSwatch(val id: ColorSeed, val label: String, val color: Color)

val SEED_SWATCHES: List<SeedSwatch> = listOf(
    SeedSwatch(ColorSeed.IRIS, "Iris", Color(0xFF3B5BA9)),
    SeedSwatch(ColorSeed.SAGE, "Sage", Color(0xFF326942)),
    SeedSwatch(ColorSeed.OCEAN, "Ocean", Color(0xFF006398)),
    SeedSwatch(ColorSeed.ROSE, "Rose", Color(0xFF984062)),
    SeedSwatch(ColorSeed.AMBER, "Amber", Color(0xFFC08700)),
)

object AppPalettes {
    private val sharedLightError = Color(0xFFBA1A1A)
    private val sharedLightOnError = Color(0xFFFFFFFF)
    private val sharedLightErrorContainer = Color(0xFFFFDAD6)
    private val sharedLightOnErrorContainer = Color(0xFF410002)

    private val sharedDarkError = Color(0xFFFFB4AB)
    private val sharedDarkOnError = Color(0xFF690005)
    private val sharedDarkErrorContainer = Color(0xFF93000A)
    private val sharedDarkOnErrorContainer = Color(0xFFFFDAD6)

    val WarningAmber = Color(0xFFD97706)
    val WarningAmberContainer = Color(0x28D97706)
    val WarningAmberBorder = Color(0x80D97706)

    private fun lightIris(): ColorScheme = lightColorScheme(
        primary = Color(0xFF3B5BA9),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDAE2FF),
        onPrimaryContainer = Color(0xFF001849),
        secondary = Color(0xFF565E71),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDAE2F9),
        onSecondaryContainer = Color(0xFF131C2B),
        tertiary = Color(0xFF705574),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFBD7FC),
        onTertiaryContainer = Color(0xFF29132E),
        error = sharedLightError,
        onError = sharedLightOnError,
        errorContainer = sharedLightErrorContainer,
        onErrorContainer = sharedLightOnErrorContainer,
        background = Color(0xFFF8F9FF),
        onBackground = Color(0xFF191B23),
        surface = Color(0xFFF8F9FF),
        onSurface = Color(0xFF191B23),
        surfaceVariant = Color(0xFFE1E2EC),
        onSurfaceVariant = Color(0xFF44464F),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF2F3FA),
        surfaceContainer = Color(0xFFECEDF5),
        surfaceContainerHigh = Color(0xFFE6E7EF),
        surfaceContainerHighest = Color(0xFFE0E2EA),
        outline = Color(0xFF74777F),
        outlineVariant = Color(0xFFC4C6D0),
        inverseSurface = Color(0xFF2E3038),
        inverseOnSurface = Color(0xFFF0F0F8),
        inversePrimary = Color(0xFFB2C5FF),
        scrim = Color(0x6B0C101C),
    )

    private fun lightSage(): ColorScheme = lightColorScheme(
        primary = Color(0xFF326942),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB4F1BE),
        onPrimaryContainer = Color(0xFF00210C),
        secondary = Color(0xFF506352),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD3E8D3),
        onSecondaryContainer = Color(0xFF0E1F12),
        tertiary = Color(0xFF3A656E),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBDEAF5),
        onTertiaryContainer = Color(0xFF001F25),
        error = sharedLightError,
        onError = sharedLightOnError,
        errorContainer = sharedLightErrorContainer,
        onErrorContainer = sharedLightOnErrorContainer,
        background = Color(0xFFF6FBF3),
        onBackground = Color(0xFF181D18),
        surface = Color(0xFFF6FBF3),
        onSurface = Color(0xFF181D18),
        surfaceVariant = Color(0xFFDDE5DA),
        onSurfaceVariant = Color(0xFF414941),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F5ED),
        surfaceContainer = Color(0xFFEAEFE8),
        surfaceContainerHigh = Color(0xFFE4EAE2),
        surfaceContainerHighest = Color(0xFFDEE4DC),
        outline = Color(0xFF717971),
        outlineVariant = Color(0xFFC1C9BF),
        inverseSurface = Color(0xFF2D322C),
        inverseOnSurface = Color(0xFFEDF2EA),
        inversePrimary = Color(0xFF99D4A4),
        scrim = Color(0x6B0C101C),
    )

    private fun lightOcean(): ColorScheme = lightColorScheme(
        primary = Color(0xFF006398),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFCDE5FF),
        onPrimaryContainer = Color(0xFF001D32),
        secondary = Color(0xFF51606F),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD4E4F6),
        onSecondaryContainer = Color(0xFF0D1D2A),
        tertiary = Color(0xFF67587A),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFEEDBFF),
        onTertiaryContainer = Color(0xFF221533),
        error = sharedLightError,
        onError = sharedLightOnError,
        errorContainer = sharedLightErrorContainer,
        onErrorContainer = sharedLightOnErrorContainer,
        background = Color(0xFFF7F9FF),
        onBackground = Color(0xFF181C20),
        surface = Color(0xFFF7F9FF),
        onSurface = Color(0xFF181C20),
        surfaceVariant = Color(0xFFDEE3EB),
        onSurfaceVariant = Color(0xFF41474E),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1F4FA),
        surfaceContainer = Color(0xFFEBEEF4),
        surfaceContainerHigh = Color(0xFFE5E8EE),
        surfaceContainerHighest = Color(0xFFE0E2E8),
        outline = Color(0xFF72787E),
        outlineVariant = Color(0xFFC2C7CE),
        inverseSurface = Color(0xFF2D3135),
        inverseOnSurface = Color(0xFFEEF1F6),
        inversePrimary = Color(0xFF94CCFF),
        scrim = Color(0x6B0C101C),
    )

    private fun lightRose(): ColorScheme = lightColorScheme(
        primary = Color(0xFF984062),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFD9E2),
        onPrimaryContainer = Color(0xFF3E001E),
        secondary = Color(0xFF74565F),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFD9E2),
        onSecondaryContainer = Color(0xFF2B151C),
        tertiary = Color(0xFF7C5635),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDCC1),
        onTertiaryContainer = Color(0xFF2E1500),
        error = sharedLightError,
        onError = sharedLightOnError,
        errorContainer = sharedLightErrorContainer,
        onErrorContainer = sharedLightOnErrorContainer,
        background = Color(0xFFFFF8F8),
        onBackground = Color(0xFF22191C),
        surface = Color(0xFFFFF8F8),
        onSurface = Color(0xFF22191C),
        surfaceVariant = Color(0xFFF2DDE1),
        onSurfaceVariant = Color(0xFF514347),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFCF0F2),
        surfaceContainer = Color(0xFFF6EAED),
        surfaceContainerHigh = Color(0xFFF0E4E7),
        surfaceContainerHighest = Color(0xFFEBDFE1),
        outline = Color(0xFF837377),
        outlineVariant = Color(0xFFD5C2C6),
        inverseSurface = Color(0xFF372E30),
        inverseOnSurface = Color(0xFFFDEDEF),
        inversePrimary = Color(0xFFFFB0C9),
        scrim = Color(0x6B0C101C),
    )

    private fun lightAmber(): ColorScheme = lightColorScheme(
        primary = Color(0xFF7D5800),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDEA6),
        onPrimaryContainer = Color(0xFF271900),
        secondary = Color(0xFF6D5C3F),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF7DFBB),
        onSecondaryContainer = Color(0xFF251A04),
        tertiary = Color(0xFF4E6543),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFD0EBC0),
        onTertiaryContainer = Color(0xFF0C2006),
        error = sharedLightError,
        onError = sharedLightOnError,
        errorContainer = sharedLightErrorContainer,
        onErrorContainer = sharedLightOnErrorContainer,
        background = Color(0xFFFFF9F2),
        onBackground = Color(0xFF201B13),
        surface = Color(0xFFFFF9F2),
        onSurface = Color(0xFF201B13),
        surfaceVariant = Color(0xFFEEE1CF),
        onSurfaceVariant = Color(0xFF4E4539),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFAF2E7),
        surfaceContainer = Color(0xFFF4ECE1),
        surfaceContainerHigh = Color(0xFFEEE7DC),
        surfaceContainerHighest = Color(0xFFE9E1D6),
        outline = Color(0xFF807667),
        outlineVariant = Color(0xFFD1C5B4),
        inverseSurface = Color(0xFF362F26),
        inverseOnSurface = Color(0xFFF7EFE4),
        inversePrimary = Color(0xFFF6BF48),
        scrim = Color(0x6B0C101C),
    )

    private fun darkIris(): ColorScheme = darkColorScheme(
        primary = Color(0xFFB2C5FF),
        onPrimary = Color(0xFF002B73),
        primaryContainer = Color(0xFF1F428F),
        onPrimaryContainer = Color(0xFFDAE2FF),
        secondary = Color(0xFFBEC6DC),
        onSecondary = Color(0xFF283041),
        secondaryContainer = Color(0xFF3E4759),
        onSecondaryContainer = Color(0xFFDAE2F9),
        tertiary = Color(0xFFDDB8E1),
        onTertiary = Color(0xFF3F2844),
        tertiaryContainer = Color(0xFF573E5C),
        onTertiaryContainer = Color(0xFFFBD7FC),
        error = sharedDarkError,
        onError = sharedDarkOnError,
        errorContainer = sharedDarkErrorContainer,
        onErrorContainer = sharedDarkOnErrorContainer,
        background = Color(0xFF11131A),
        onBackground = Color(0xFFE1E2EC),
        surface = Color(0xFF11131A),
        onSurface = Color(0xFFE1E2EC),
        surfaceVariant = Color(0xFF44464F),
        onSurfaceVariant = Color(0xFFC4C6D0),
        surfaceContainerLowest = Color(0xFF0C0E14),
        surfaceContainerLow = Color(0xFF191B23),
        surfaceContainer = Color(0xFF1D2027),
        surfaceContainerHigh = Color(0xFF272A32),
        surfaceContainerHighest = Color(0xFF32353D),
        outline = Color(0xFF8E9099),
        outlineVariant = Color(0xFF44464F),
        inverseSurface = Color(0xFFE1E2EC),
        inverseOnSurface = Color(0xFF2E3038),
        inversePrimary = Color(0xFF3B5BA9),
        scrim = Color(0x9E000000),
    )

    private fun darkSage(): ColorScheme = darkColorScheme(
        primary = Color(0xFF99D4A4),
        onPrimary = Color(0xFF003919),
        primaryContainer = Color(0xFF19512C),
        onPrimaryContainer = Color(0xFFB4F1BE),
        secondary = Color(0xFFB7CCB8),
        onSecondary = Color(0xFF233426),
        secondaryContainer = Color(0xFF394B3B),
        onSecondaryContainer = Color(0xFFD3E8D3),
        tertiary = Color(0xFFA2CED8),
        onTertiary = Color(0xFF01363F),
        tertiaryContainer = Color(0xFF204D56),
        onTertiaryContainer = Color(0xFFBDEAF5),
        error = sharedDarkError,
        onError = sharedDarkOnError,
        errorContainer = sharedDarkErrorContainer,
        onErrorContainer = sharedDarkOnErrorContainer,
        background = Color(0xFF101510),
        onBackground = Color(0xFFDFE4DC),
        surface = Color(0xFF101510),
        onSurface = Color(0xFFDFE4DC),
        surfaceVariant = Color(0xFF414941),
        onSurfaceVariant = Color(0xFFC1C9BF),
        surfaceContainerLowest = Color(0xFF0B0F0B),
        surfaceContainerLow = Color(0xFF181D18),
        surfaceContainer = Color(0xFF1C211C),
        surfaceContainerHigh = Color(0xFF262B26),
        surfaceContainerHighest = Color(0xFF313630),
        outline = Color(0xFF8B9389),
        outlineVariant = Color(0xFF414941),
        inverseSurface = Color(0xFFDFE4DC),
        inverseOnSurface = Color(0xFF2D322C),
        inversePrimary = Color(0xFF326942),
        scrim = Color(0x9E000000),
    )

    private fun darkOcean(): ColorScheme = darkColorScheme(
        primary = Color(0xFF94CCFF),
        onPrimary = Color(0xFF003353),
        primaryContainer = Color(0xFF004A74),
        onPrimaryContainer = Color(0xFFCDE5FF),
        secondary = Color(0xFFB9C8DA),
        onSecondary = Color(0xFF233240),
        secondaryContainer = Color(0xFF394857),
        onSecondaryContainer = Color(0xFFD4E4F6),
        tertiary = Color(0xFFD2BFE7),
        onTertiary = Color(0xFF382A4A),
        tertiaryContainer = Color(0xFF4F4061),
        onTertiaryContainer = Color(0xFFEEDBFF),
        error = sharedDarkError,
        onError = sharedDarkOnError,
        errorContainer = sharedDarkErrorContainer,
        onErrorContainer = sharedDarkOnErrorContainer,
        background = Color(0xFF101418),
        onBackground = Color(0xFFE0E2E8),
        surface = Color(0xFF101418),
        onSurface = Color(0xFFE0E2E8),
        surfaceVariant = Color(0xFF41474E),
        onSurfaceVariant = Color(0xFFC2C7CE),
        surfaceContainerLowest = Color(0xFF0B0F12),
        surfaceContainerLow = Color(0xFF181C20),
        surfaceContainer = Color(0xFF1C2024),
        surfaceContainerHigh = Color(0xFF262A2E),
        surfaceContainerHighest = Color(0xFF313539),
        outline = Color(0xFF8C9198),
        outlineVariant = Color(0xFF41474E),
        inverseSurface = Color(0xFFE0E2E8),
        inverseOnSurface = Color(0xFF2D3135),
        inversePrimary = Color(0xFF006398),
        scrim = Color(0x9E000000),
    )

    private fun darkRose(): ColorScheme = darkColorScheme(
        primary = Color(0xFFFFB0C9),
        onPrimary = Color(0xFF5E1134),
        primaryContainer = Color(0xFF7B294A),
        onPrimaryContainer = Color(0xFFFFD9E2),
        secondary = Color(0xFFE2BDC6),
        onSecondary = Color(0xFF422931),
        secondaryContainer = Color(0xFF5A3F47),
        onSecondaryContainer = Color(0xFFFFD9E2),
        tertiary = Color(0xFFEFBD94),
        onTertiary = Color(0xFF47290B),
        tertiaryContainer = Color(0xFF613F20),
        onTertiaryContainer = Color(0xFFFFDCC1),
        error = sharedDarkError,
        onError = sharedDarkOnError,
        errorContainer = sharedDarkErrorContainer,
        onErrorContainer = sharedDarkOnErrorContainer,
        background = Color(0xFF191113),
        onBackground = Color(0xFFEFDFE2),
        surface = Color(0xFF191113),
        onSurface = Color(0xFFEFDFE2),
        surfaceVariant = Color(0xFF514347),
        onSurfaceVariant = Color(0xFFD5C2C6),
        surfaceContainerLowest = Color(0xFF140C0E),
        surfaceContainerLow = Color(0xFF22191C),
        surfaceContainer = Color(0xFF261D20),
        surfaceContainerHigh = Color(0xFF31282A),
        surfaceContainerHighest = Color(0xFF3C3235),
        outline = Color(0xFF9E8C90),
        outlineVariant = Color(0xFF514347),
        inverseSurface = Color(0xFFEFDFE2),
        inverseOnSurface = Color(0xFF372E30),
        inversePrimary = Color(0xFF984062),
        scrim = Color(0x9E000000),
    )

    private fun darkAmber(): ColorScheme = darkColorScheme(
        primary = Color(0xFFF6BF48),
        onPrimary = Color(0xFF422C00),
        primaryContainer = Color(0xFF5F4100),
        onPrimaryContainer = Color(0xFFFFDEA6),
        secondary = Color(0xFFDAC4A0),
        onSecondary = Color(0xFF3C2E15),
        secondaryContainer = Color(0xFF54452A),
        onSecondaryContainer = Color(0xFFF7DFBB),
        tertiary = Color(0xFFB4CFA6),
        onTertiary = Color(0xFF203619),
        tertiaryContainer = Color(0xFF364D2D),
        onTertiaryContainer = Color(0xFFD0EBC0),
        error = sharedDarkError,
        onError = sharedDarkOnError,
        errorContainer = sharedDarkErrorContainer,
        onErrorContainer = sharedDarkOnErrorContainer,
        background = Color(0xFF17130B),
        onBackground = Color(0xFFECE1D4),
        surface = Color(0xFF17130B),
        onSurface = Color(0xFFECE1D4),
        surfaceVariant = Color(0xFF4E4539),
        onSurfaceVariant = Color(0xFFD1C5B4),
        surfaceContainerLowest = Color(0xFF110D07),
        surfaceContainerLow = Color(0xFF201B13),
        surfaceContainer = Color(0xFF241F17),
        surfaceContainerHigh = Color(0xFF2F2921),
        surfaceContainerHighest = Color(0xFF3A342B),
        outline = Color(0xFF9A8F80),
        outlineVariant = Color(0xFF4E4539),
        inverseSurface = Color(0xFFECE1D4),
        inverseOnSurface = Color(0xFF362F26),
        inversePrimary = Color(0xFF7D5800),
        scrim = Color(0x9E000000),
    )

    fun colorScheme(seed: ColorSeed, dark: Boolean, darkSurface: DarkSurface): ColorScheme {
        if (!dark) {
            return when (seed) {
                ColorSeed.IRIS -> lightIris()
                ColorSeed.SAGE -> lightSage()
                ColorSeed.OCEAN -> lightOcean()
                ColorSeed.ROSE -> lightRose()
                ColorSeed.AMBER -> lightAmber()
            }
        }
        val base = when (seed) {
            ColorSeed.IRIS -> darkIris()
            ColorSeed.SAGE -> darkSage()
            ColorSeed.OCEAN -> darkOcean()
            ColorSeed.ROSE -> darkRose()
            ColorSeed.AMBER -> darkAmber()
        }
        return if (darkSurface == DarkSurface.AMOLED) {
            base.copy(
                background = Color(0xFF000000),
                surface = Color(0xFF000000),
                surfaceContainerLowest = Color(0xFF000000),
                surfaceContainerLow = Color(0xFF0B0B0E),
                surfaceContainer = Color(0xFF121216),
                surfaceContainerHigh = Color(0xFF19191F),
                surfaceContainerHighest = Color(0xFF222229),
                outlineVariant = Color(0xFF2F2F38),
                scrim = Color(0xC7000000),
            )
        } else {
            base
        }
    }

    fun noteSurfaceColor(
        color: NoteColor,
        dark: Boolean,
        darkSurface: DarkSurface,
        defaultFallback: Color,
    ): Color = if (dark) {
        when (color) {
            NoteColor.DEFAULT -> if (darkSurface == DarkSurface.AMOLED) Color(0xFF121216) else defaultFallback
            NoteColor.BUTTER -> Color(0xFF473D14)
            NoteColor.SAGE -> Color(0xFF1E3B25)
            NoteColor.MINT -> Color(0xFF163D3A)
            NoteColor.SKY -> Color(0xFF1A354F)
            NoteColor.LAVENDER -> Color(0xFF35284C)
            NoteColor.CORAL -> Color(0xFF4C2720)
            NoteColor.SAND -> Color(0xFF3E3222)
        }
    } else {
        when (color) {
            NoteColor.DEFAULT -> defaultFallback
            NoteColor.BUTTER -> Color(0xFFFFF3C4)
            NoteColor.SAGE -> Color(0xFFD7F2DB)
            NoteColor.MINT -> Color(0xFFCCF2EE)
            NoteColor.SKY -> Color(0xFFD5E9FF)
            NoteColor.LAVENDER -> Color(0xFFEBE0FF)
            NoteColor.CORAL -> Color(0xFFFFDFD8)
            NoteColor.SAND -> Color(0xFFF4E6D4)
        }
    }

    fun noteContentColor(dark: Boolean): Color =
        if (dark) Color(0xFFECECF4) else Color(0xFF191B23)

    fun seedSwatch(seed: ColorSeed): Color =
        SEED_SWATCHES.firstOrNull { it.id == seed }?.color ?: Color(0xFF3B5BA9)

    fun lockedAccentColor(accent: LockedNoteAccent): Color = when (accent) {
        LockedNoteAccent.IRIS -> Color(0xFF3B5BA9)
        LockedNoteAccent.SAGE -> Color(0xFF326942)
        LockedNoteAccent.OCEAN -> Color(0xFF006398)
        LockedNoteAccent.ROSE -> Color(0xFFB43B68)
        LockedNoteAccent.AMBER -> Color(0xFFC08700)
        LockedNoteAccent.CORAL -> Color(0xFFC2512D)
        LockedNoteAccent.TEAL -> Color(0xFF0F766E)
    }
}

data class ResolvedWidgetColors(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val surface: Color,
    val surfaceInner: Color,
    val onSurface: Color,
    val onMuted: Color,
    val outline: Color,
    val isDark: Boolean,
)

fun resolveWidgetColors(
    widgetColor: WidgetColor,
    widgetThemeMode: WidgetThemeMode,
    appScheme: ColorScheme,
    systemDark: Boolean,
): ResolvedWidgetColors {
    val effectiveDark = when (widgetThemeMode) {
        WidgetThemeMode.SYSTEM -> systemDark
        WidgetThemeMode.LIGHT -> false
        WidgetThemeMode.GREY, WidgetThemeMode.AMOLED -> true
    }

    val (surface, surfaceInner, onSurface, onMuted, outline) = when (widgetThemeMode) {
        WidgetThemeMode.SYSTEM -> SurfaceTuple(
            surface = appScheme.surfaceContainerHigh,
            surfaceInner = appScheme.surfaceContainerLowest,
            onSurface = appScheme.onSurface,
            onMuted = appScheme.onSurfaceVariant,
            outline = appScheme.outlineVariant,
        )
        WidgetThemeMode.LIGHT -> SurfaceTuple(
            surface = Color(0xFFF2F3F8),
            surfaceInner = Color(0xFFFFFFFF),
            onSurface = Color(0xFF191B23),
            onMuted = Color(0xFF4B4F5C),
            outline = Color(0xFFC6C8D3),
        )
        WidgetThemeMode.GREY -> SurfaceTuple(
            surface = Color(0xFF23252D),
            surfaceInner = Color(0xFF2E313B),
            onSurface = Color(0xFFEBEDF5),
            onMuted = Color(0xFFB4B9C8),
            outline = Color(0xFF444957),
        )
        WidgetThemeMode.AMOLED -> SurfaceTuple(
            surface = Color(0xFF000000),
            surfaceInner = Color(0xFF121216),
            onSurface = Color(0xFFF2F3FA),
            onMuted = Color(0xFFA6AAB8),
            outline = Color(0xFF2B2B34),
        )
    }

    val accent = when (widgetColor) {
        WidgetColor.APP -> AccentTuple(
            appScheme.primary,
            appScheme.onPrimary,
            appScheme.primaryContainer,
            appScheme.onPrimaryContainer,
            appScheme.secondaryContainer,
            appScheme.onSecondaryContainer,
            appScheme.tertiaryContainer,
            appScheme.onTertiaryContainer,
        )
        WidgetColor.IRIS -> if (effectiveDark) {
            AccentTuple(Color(0xFFB2C5FF), Color(0xFF002B73), Color(0xFF1F3D7A), Color(0xFFDAE2FF), Color(0xFF2E364A), Color(0xFFDAE2F9), Color(0xFF573E5C), Color(0xFFFBD7FC))
        } else {
            AccentTuple(Color(0xFF3B5BA9), Color(0xFFFFFFFF), Color(0xFFDAE2FF), Color(0xFF001849), Color(0xFFE3E8FB), Color(0xFF131C2B), Color(0xFFFBD7FC), Color(0xFF29132E))
        }
        WidgetColor.SAGE -> if (effectiveDark) {
            AccentTuple(Color(0xFF99D4A4), Color(0xFF003919), Color(0xFF1B4D2A), Color(0xFFB4F1BE), Color(0xFF293C2B), Color(0xFFD3E8D3), Color(0xFF204D56), Color(0xFFBDEAF5))
        } else {
            AccentTuple(Color(0xFF2F6C43), Color(0xFFFFFFFF), Color(0xFFB4F1BE), Color(0xFF00210C), Color(0xFFD3E8D3), Color(0xFF0E1F12), Color(0xFFBDEAF5), Color(0xFF001F25))
        }
        WidgetColor.OCEAN -> if (effectiveDark) {
            AccentTuple(Color(0xFF94CCFF), Color(0xFF003353), Color(0xFF00466E), Color(0xFFCDE5FF), Color(0xFF263847), Color(0xFFD4E4F6), Color(0xFF4F4061), Color(0xFFEEDBFF))
        } else {
            AccentTuple(Color(0xFF006398), Color(0xFFFFFFFF), Color(0xFFCDE5FF), Color(0xFF001D32), Color(0xFFD4E4F6), Color(0xFF0D1D2A), Color(0xFFEEDBFF), Color(0xFF221533))
        }
        WidgetColor.ROSE -> if (effectiveDark) {
            AccentTuple(Color(0xFFFFB0C9), Color(0xFF5E1134), Color(0xFF732343), Color(0xFFFFD9E2), Color(0xFF472E36), Color(0xFFFFD9E2), Color(0xFF613F20), Color(0xFFFFDCC1))
        } else {
            AccentTuple(Color(0xFF984062), Color(0xFFFFFFFF), Color(0xFFFFD9E2), Color(0xFF3E001E), Color(0xFFF9DFE6), Color(0xFF2B151C), Color(0xFFFFDCC1), Color(0xFF2E1500))
        }
        WidgetColor.AMBER -> if (effectiveDark) {
            AccentTuple(Color(0xFFF6BF48), Color(0xFF422C00), Color(0xFF5C3F00), Color(0xFFFFDEA6), Color(0xFF42351F), Color(0xFFF7DFBB), Color(0xFF364D2D), Color(0xFFD0EBC0))
        } else {
            AccentTuple(Color(0xFF7D5800), Color(0xFFFFFFFF), Color(0xFFFFDEA6), Color(0xFF271900), Color(0xFFF7DFBB), Color(0xFF251A04), Color(0xFFD0EBC0), Color(0xFF0C2006))
        }
        WidgetColor.CORAL -> if (effectiveDark) {
            AccentTuple(Color(0xFFFFB4A3), Color(0xFF5D1908), Color(0xFF782715), Color(0xFFFFDAD2), Color(0xFF472A23), Color(0xFFFFDAD2), Color(0xFF55451D), Color(0xFFFADFA6))
        } else {
            AccentTuple(Color(0xFFA63D28), Color(0xFFFFFFFF), Color(0xFFFFDAD2), Color(0xFF3B0800), Color(0xFFF9DFD8), Color(0xFF2D1610), Color(0xFFFADFA6), Color(0xFF241A00))
        }
        WidgetColor.TEAL -> if (effectiveDark) {
            AccentTuple(Color(0xFF7CD6D1), Color(0xFF003735), Color(0xFF004F4D), Color(0xFF9EF2EE), Color(0xFF1F3D3B), Color(0xFFCDE8E6), Color(0xFF314864), Color(0xFFD2E4FF))
        } else {
            AccentTuple(Color(0xFF006A67), Color(0xFFFFFFFF), Color(0xFF9EF2EE), Color(0xFF00201F), Color(0xFFCDE8E6), Color(0xFF05201E), Color(0xFFD2E4FF), Color(0xFF021D35))
        }
    }

    return ResolvedWidgetColors(
        primary = accent.primary,
        onPrimary = accent.onPrimary,
        primaryContainer = accent.primaryContainer,
        onPrimaryContainer = accent.onPrimaryContainer,
        secondaryContainer = accent.secondaryContainer,
        onSecondaryContainer = accent.onSecondaryContainer,
        tertiaryContainer = accent.tertiaryContainer,
        onTertiaryContainer = accent.onTertiaryContainer,
        surface = surface,
        surfaceInner = surfaceInner,
        onSurface = onSurface,
        onMuted = onMuted,
        outline = outline,
        isDark = effectiveDark,
    )
}

private data class SurfaceTuple(
    val surface: Color,
    val surfaceInner: Color,
    val onSurface: Color,
    val onMuted: Color,
    val outline: Color,
)

private data class AccentTuple(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
)
