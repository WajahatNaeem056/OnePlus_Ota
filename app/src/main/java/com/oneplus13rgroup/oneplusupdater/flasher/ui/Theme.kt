package com.oneplus13rgroup.oneplusupdater.flasher.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.oneplus13rgroup.oneplusupdater.ui.metroColorScheme
import com.oneplus13rgroup.oneplusupdater.ui.metroShapes
import com.oneplus13rgroup.oneplusupdater.ui.metroTypography

/** Flat Metro tones used by the Flasher Builder pages. */
data class MetroPalette(
    val bg: Color,
    val card: Color,
    val ink: Color,
    val mute: Color,
    val sep: Color,
    val fill: Color,
    val bar: Color,
    val seg: Color,
    val accent: Color,
    val green: Color,
    val red: Color,
)

private val DefaultPalette = MetroPalette(
    bg = Color(0xFFF3F3F1), card = Color.White, ink = Color(0xFF1A1A1A), mute = Color(0xFF5B5B57),
    sep = Color(0xFFD2D2CD), fill = Color(0xFFE4E4E0), bar = Color.White, seg = Color(0xFFE1E1DD),
    accent = Color(0xFFE4002B), green = Color(0xFF1E8E3E), red = Color(0xFFBA1A1A),
)

val LocalMetroPalette = staticCompositionLocalOf { DefaultPalette }

/** dark == null: follows the system theme. true/false: the user's in-app theme setting applies. */
@Composable
fun FlasherTheme(dark: Boolean? = null, content: @Composable () -> Unit) {
    val isDark = dark ?: isSystemInDarkTheme()
    val scheme = metroColorScheme(dark = isDark)
    val pal = MetroPalette(
        bg = scheme.surface,
        card = scheme.surfaceContainer,
        ink = scheme.onSurface,
        mute = scheme.onSurfaceVariant,
        sep = scheme.outlineVariant,
        fill = scheme.surfaceVariant,
        bar = scheme.surfaceContainerHigh,
        seg = scheme.surfaceContainerHighest,
        accent = scheme.primary,
        green = if (isDark) Color(0xFF81C995) else Color(0xFF1E8E3E),
        red = scheme.error,
    )
    CompositionLocalProvider(LocalMetroPalette provides pal) {
        MaterialTheme(colorScheme = scheme, typography = metroTypography(), shapes = metroShapes()) {
            CompositionLocalProvider(LocalContentColor provides pal.ink, content = content)
        }
    }
}
