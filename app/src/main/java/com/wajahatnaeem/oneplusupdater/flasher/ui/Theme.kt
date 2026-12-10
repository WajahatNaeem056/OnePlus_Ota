package com.wajahatnaeem.oneplusupdater.flasher.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Colour tones close to the iOS Settings app. These names are used directly instead of Material's primary/secondary. */
data class IosPalette(
    val bg: Color,
    val card: Color,
    val ink: Color,
    val mute: Color,
    val sep: Color,
    val fill: Color,
    val bar: Color,
    val seg: Color,
    val blue: Color,
    val onBlue: Color,
    val green: Color,
    val red: Color,
)

private val Light = IosPalette(
    bg = Color(0xFFF2F2F7), card = Color(0xFFFFFFFF), ink = Color(0xFF000000), mute = Color(0xFF85858B),
    sep = Color(0x293C3C43), fill = Color(0x1F767680), bar = Color(0xCCF9F9F9), seg = Color(0xFFFFFFFF),
    blue = Color(0xFF0A8FB8), onBlue = Color.White, green = Color(0xFF34C759), red = Color(0xFFFF3B30),
)
private val Dark = IosPalette(
    bg = Color(0xFF000000), card = Color(0xFF1C1C1E), ink = Color(0xFFFFFFFF), mute = Color(0xFF98989F),
    sep = Color(0x99545458), fill = Color(0x3D767680), bar = Color(0xCC161618), seg = Color(0xFF636366),
    blue = Color(0xFF4FC8F0), onBlue = Color(0xFF052028), green = Color(0xFF30D158), red = Color(0xFFFF453A),
)

val LocalIosPalette = staticCompositionLocalOf { Light }

/** dark == null: follows the system theme. true/false: the user's in-app Dark Mode switch applies. */
@Composable
fun FlasherTheme(dark: Boolean? = null, content: @Composable () -> Unit) {
    val isDark = dark ?: isSystemInDarkTheme()
    val pal = if (isDark) Dark else Light
    val type = Typography(
        bodyLarge = TextStyle(fontSize = 17.sp, color = pal.ink),
        bodyMedium = TextStyle(fontSize = 15.sp, color = pal.ink),
        bodySmall = TextStyle(fontSize = 13.sp, color = pal.ink),
        labelMedium = TextStyle(fontSize = 13.sp, color = pal.ink),
        titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = pal.ink),
    )
    // Material3's default colour scheme assumes dark text (even in dark mode).
    // Here we map the scheme to the iOS palette and fix the text colour too; otherwise in Dark Mode
    // some text without an explicit light colour (titles, alert text, log) stays black.
    val scheme = if (isDark) {
        darkColorScheme(
            background = pal.bg, onBackground = pal.ink, surface = pal.card, onSurface = pal.ink,
            surfaceVariant = pal.card, onSurfaceVariant = pal.ink, primary = pal.blue, onPrimary = pal.onBlue,
            secondaryContainer = pal.fill, onSecondaryContainer = pal.ink, error = pal.red, onError = Color.White,
            outline = pal.sep, outlineVariant = pal.sep,
        )
    } else {
        lightColorScheme(
            background = pal.bg, onBackground = pal.ink, surface = pal.card, onSurface = pal.ink,
            surfaceVariant = pal.card, onSurfaceVariant = pal.ink, primary = pal.blue, onPrimary = pal.onBlue,
            secondaryContainer = pal.fill, onSecondaryContainer = pal.ink, error = pal.red, onError = Color.White,
            outline = pal.sep, outlineVariant = pal.sep,
        )
    }
    CompositionLocalProvider(LocalIosPalette provides pal) {
        MaterialTheme(colorScheme = scheme, typography = type) {
            CompositionLocalProvider(LocalContentColor provides pal.ink, content = content)
        }
    }
}
