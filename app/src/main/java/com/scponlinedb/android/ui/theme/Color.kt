package com.scponlinedb.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class ScpPalette(
    val isDark: Boolean,
    val bgApp: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val bgInput: Color,
    val border: Color,
    val borderStrong: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val crimson: Color,
    val crimsonSoft: Color,
    val clearanceAmber: Color,
    val clearanceAmberSoft: Color,
    val statusGreen: Color,
    val statusGreenSoft: Color,
    val statusRed: Color
)

/** RAISA Obsidian Terminal (Dark Mode) */
val DarkScpPalette = ScpPalette(
    isDark = true,
    bgApp = Color(0xFF0E1013),
    bgSurface = Color(0xFF15181E),
    bgElevated = Color(0xFF1C212A),
    bgInput = Color(0xFF0B0D10),
    border = Color(0xFF262D38),
    borderStrong = Color(0xFF394352),
    inkPrimary = Color(0xFFE6E9EE),
    inkSecondary = Color(0xFF9AA3B2),
    inkMuted = Color(0xFF6B7484),
    crimson = Color(0xFFD6323F),
    crimsonSoft = Color(0x28D6323F),
    clearanceAmber = Color(0xFFD49635),
    clearanceAmberSoft = Color(0x26D49635),
    statusGreen = Color(0xFF36A360),
    statusGreenSoft = Color(0x2436A360),
    statusRed = Color(0xFFE5534B)
)

/** Archival Dossier Paper (Light Mode) */
val LightScpPalette = ScpPalette(
    isDark = false,
    bgApp = Color(0xFFF2F1ED),
    bgSurface = Color(0xFFFAF9F6),
    bgElevated = Color(0xFFE9E7E0),
    bgInput = Color(0xFFFFFFFF),
    border = Color(0xFFCECBC2),
    borderStrong = Color(0xFFAFA99C),
    inkPrimary = Color(0xFF16181C),
    inkSecondary = Color(0xFF4F5661),
    inkMuted = Color(0xFF747B86),
    crimson = Color(0xFF9E1420),
    crimsonSoft = Color(0x189E1420),
    clearanceAmber = Color(0xFF9A6310),
    clearanceAmberSoft = Color(0x1A9A6310),
    statusGreen = Color(0xFF1B7A43),
    statusGreenSoft = Color(0x1A1B7A43),
    statusRed = Color(0xFFC42029)
)
