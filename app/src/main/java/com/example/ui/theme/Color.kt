package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF080C17)
val SurfaceDark = Color(0xFF101829)
val Surface2Dark = Color(0xFF141E33)
val Surface3Dark = Color(0xFF1E2940)
val LineDark = Color(0x14FFFFFF)
val LineStrongDark = Color(0x29FFFFFF)
val TextDark = Color(0xFFEEF2FB)
val TextMutedDark = Color(0xFF9AA6C2)
val TextFaintDark = Color(0xFF66728F)

val BgLight = Color(0xFFF4F1EA)
val SurfaceLight = Color(0xFFFFFFFF)
val Surface2Light = Color(0xFFF0ECE2)
val Surface3Light = Color(0xFFE4DFD3)
val LineLight = Color(0x140B1020)
val LineStrongLight = Color(0x260B1020)
val TextLight = Color(0xFF0B1020)
val TextMutedLight = Color(0xFF4A5368)
val TextFaintLight = Color(0xFF7B8498)

val AccentCoral = Color(0xFFFF4D2E)
val AccentCoralLight = Color(0xFFE63B1C)
val ActivePillCream = Color(0xFFF3EFE6)
val ActivePillDarkText = Color(0xFF090D18)

val LiveGreen = Color(0xFF3DDC84)
val WarnAmber = Color(0xFFFFC23D)
val DangerRose = Color(0xFFFF5470)
val CobaltBlue = Color(0xFF4D8DFF)
val TealGlow = Color(0xFF105E68)
val PitchGreenDark = Color(0xFF0E4B2E)
val PitchGreenLight = Color(0xFF15693F)

@Immutable
data class FgColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val textMuted: Color,
    val textFaint: Color,
    val accent: Color,
    val activePillBg: Color,
    val activePillText: Color,
    val live: Color,
    val warn: Color,
    val danger: Color,
    val blue: Color,
    val tealGlow: Color,
    val dockBg: Color
)

val DarkFgColors = FgColors(
    isDark = true,
    bg = BgDark,
    surface = SurfaceDark,
    surface2 = Surface2Dark,
    surface3 = Surface3Dark,
    line = LineDark,
    lineStrong = LineStrongDark,
    text = TextDark,
    textMuted = TextMutedDark,
    textFaint = TextFaintDark,
    accent = AccentCoral,
    activePillBg = ActivePillCream,
    activePillText = ActivePillDarkText,
    live = LiveGreen,
    warn = WarnAmber,
    danger = DangerRose,
    blue = CobaltBlue,
    tealGlow = TealGlow,
    dockBg = Color(0xF211192B)
)

val LightFgColors = FgColors(
    isDark = false,
    bg = BgLight,
    surface = SurfaceLight,
    surface2 = Surface2Light,
    surface3 = Surface3Light,
    line = LineLight,
    lineStrong = LineStrongLight,
    text = TextLight,
    textMuted = TextMutedLight,
    textFaint = TextFaintLight,
    accent = AccentCoralLight,
    activePillBg = Color(0xFF0E1628),
    activePillText = Color(0xFFFFFFFF),
    live = Color(0xFF0E9F54),
    warn = Color(0xFFC58200),
    danger = Color(0xFFD92647),
    blue = Color(0xFF2364DB),
    tealGlow = Color(0xFF2E8B98),
    dockBg = Color(0xF5FFFFFF)
)

val LocalFgColors = staticCompositionLocalOf { DarkFgColors }
