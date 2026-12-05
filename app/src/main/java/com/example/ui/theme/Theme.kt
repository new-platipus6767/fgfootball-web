package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.data.model.ThemeColor
import com.example.data.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = AccentCoral,
    onPrimary = Color.White,
    secondary = CobaltBlue,
    onSecondary = Color.White,
    background = BgDark,
    onBackground = TextDark,
    surface = SurfaceDark,
    onSurface = TextDark,
    surfaceVariant = Surface2Dark,
    onSurfaceVariant = TextMutedDark,
    outline = LineStrongDark,
    outlineVariant = LineDark,
    error = DangerRose
)

private val LightColorScheme = lightColorScheme(
    primary = AccentCoralLight,
    onPrimary = Color.White,
    secondary = CobaltBlue,
    onSecondary = Color.White,
    background = BgLight,
    onBackground = TextLight,
    surface = SurfaceLight,
    onSurface = TextLight,
    surfaceVariant = Surface2Light,
    onSurfaceVariant = TextMutedLight,
    outline = LineStrongLight,
    outlineVariant = LineLight,
    error = Color(0xFFD92647)
)

val FgShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

object FgThemeTokens {
    val colors: FgColors
        @Composable
        get() = LocalFgColors.current
}

@Composable
fun FGFootBallTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    themeColor: ThemeColor = ThemeColor.CORAL_RED,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val accent = Color(if (isDark) themeColor.darkHex else themeColor.lightHex)
    val fgColors = (if (isDark) DarkFgColors else LightFgColors).copy(accent = accent)
    val colorScheme = (if (isDark) DarkColorScheme else LightColorScheme).copy(primary = accent)

    CompositionLocalProvider(LocalFgColors provides fgColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FgTypography,
            shapes = FgShapes,
            content = content
        )
    }
}

fun Modifier.fgAmbientBackground(): Modifier = composed {
    val colors = FgThemeTokens.colors
    this.drawWithCache {
        val w = size.width
        val h = size.height
        val warmAlpha = if (colors.isDark) 0.24f else 0.10f
        val blueAlpha = if (colors.isDark) 0.16f else 0.08f
        val tealAlpha = if (colors.isDark) 0.20f else 0.09f

        val bg = colors.bg
        val warmBrush = Brush.radialGradient(
            colors = listOf(colors.accent.copy(alpha = warmAlpha), Color.Transparent),
            center = Offset(w * 0.08f, h * 0.22f),
            radius = maxOf(w, h) * 0.65f
        )
        val blueBrush = Brush.radialGradient(
            colors = listOf(colors.blue.copy(alpha = blueAlpha), Color.Transparent),
            center = Offset(w * 0.18f, h * 0.88f),
            radius = maxOf(w, h) * 0.58f
        )
        val tealBrush = Brush.radialGradient(
            colors = listOf(colors.tealGlow.copy(alpha = tealAlpha), Color.Transparent),
            center = Offset(w * 0.94f, h * 0.25f),
            radius = maxOf(w, h) * 0.60f
        )
        onDrawBehind {
            drawRect(color = bg)
            drawRect(brush = warmBrush)
            drawRect(brush = blueBrush)
            drawRect(brush = tealBrush)
        }
    }
}
