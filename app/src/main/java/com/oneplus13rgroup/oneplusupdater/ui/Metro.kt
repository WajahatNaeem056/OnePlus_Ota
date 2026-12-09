package com.oneplus13rgroup.oneplusupdater.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oneplus13rgroup.oneplusupdater.R

/**
 * Metro / Windows-Phone design language.
 *
 * Flat solid tiles, a single strong accent, square-ish corners, thin hairline borders and
 * big, tight typography. No gradients, no blur, no elevation.
 *
 * Accent palette values ported from DiscoLauncher (MIT, Copyright (c) 2024 @cherryhoax).
 */

/** Accent palette (Metro/DiscoLauncher colors). */
enum class MetroAccent(val label: String, val color: Color) {
    Lime("Lime", Color(0xFFA4C400)),
    Green("Green", Color(0xFF60A917)),
    Emerald("Emerald", Color(0xFF008A00)),
    Teal("Teal", Color(0xFF00ABA9)),
    Cyan("Cyan", Color(0xFF1BA1E2)),
    Cobalt("Cobalt", Color(0xFF3E65FF)),
    Indigo("Indigo", Color(0xFF6A00FF)),
    Violet("Violet", Color(0xFFAA00FF)),
    Pink("Pink", Color(0xFFF472D0)),
    Magenta("Magenta", Color(0xFFD80073)),
    Crimson("Crimson", Color(0xFFA20025)),
    Red("Red", Color(0xFFE51400)),
    Orange("Orange", Color(0xFFFA6800)),
    Amber("Amber", Color(0xFFF0A30A)),
    Yellow("Yellow", Color(0xFFE3C800)),
    Brown("Brown", Color(0xFF825A2C)),
    Olive("Olive", Color(0xFF6D8764)),
    Steel("Steel", Color(0xFF647687)),
    Mauve("Mauve", Color(0xFF76608A)),
    Taupe("Taupe", Color(0xFF87794E)),
    OnePlus("OnePlus", Color(0xFFE4002B));

    companion object {
        val Default = OnePlus
        fun fromName(name: String?): MetroAccent = entries.firstOrNull { it.name == name } ?: Default
    }
}

enum class UiStyle(val label: String) {
    Metro("Metro"),
    Material3("Material 3"),
    LiquidGlass("Liquid Glass");
    companion object {
        val Default = Metro
        fun fromName(name: String?): UiStyle = entries.firstOrNull { it.name == name } ?: Default
    }
}

val LocalUiStyle = compositionLocalOf { UiStyle.Default }

enum class AppFont(val label: String, val family: FontFamily) {
    Outfit("Outfit", FontFamily(Font(R.font.outfit))),
    System("System", FontFamily.Default),
    SansSerif("Sans Serif", FontFamily.SansSerif),
    Serif("Serif", FontFamily.Serif),
    Monospace("Monospace", FontFamily.Monospace);
    companion object {
        val Default = Outfit
        fun fromName(name: String?): AppFont = entries.firstOrNull { it.name == name } ?: Default
    }
}

val MetroRadius: Dp = 4.dp

fun metroTypography(font: AppFont = AppFont.Default): Typography = Typography(
    displayLarge = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Bold, fontSize = 54.sp, lineHeight = 58.sp, letterSpacing = (-1.2).sp),
    displayMedium = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-1).sp),
    displaySmall = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.7).sp),
    headlineMedium = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = font.family, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 27.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = font.family, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = font.family, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = font.family, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = font.family, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = font.family, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.9.sp),
    labelSmall = TextStyle(fontFamily = font.family, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp),
)

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

fun Color.contrastOn(): Color {
    // Relative luminance; threshold chosen so white text is used on mid/dark accents.
    return if (luminance() > 0.55f) Color(0xFF111111) else Color.White
}

private fun Color.mix(other: Color, amount: Float): Color = Color(
    red = red + (other.red - red) * amount,
    green = green + (other.green - green) * amount,
    blue = blue + (other.blue - blue) * amount,
    alpha = alpha,
)

/** Darken/lighten an accent so it stays readable as text on the given background. */
private fun Color.readableOn(bg: Color): Color {
    var c = this
    if (bg.luminance() > 0.5f) {
        var i = 0
        while (c.luminance() > 0.42f && i < 10) { c = c.mix(Color.Black, 0.15f); i++ }
    } else {
        var i = 0
        while (c.luminance() < 0.30f && i < 10) { c = c.mix(Color.White, 0.15f); i++ }
    }
    return c
}

fun metroColorScheme(dark: Boolean, amoled: Boolean = false, accent: MetroAccent = MetroAccent.Default): ColorScheme {
    val a = accent.color
    if (dark) {
        val bg = if (amoled) Color.Black else Color(0xFF0E0E0E)
        val surface = if (amoled) Color.Black else Color(0xFF0E0E0E)
        val lowest = if (amoled) Color.Black else Color(0xFF080808)
        val low = if (amoled) Color(0xFF070707) else Color(0xFF141414)
        val container = if (amoled) Color(0xFF111111) else Color(0xFF1B1B1A)
        val high = if (amoled) Color(0xFF171717) else Color(0xFF232322)
        val highest = if (amoled) Color(0xFF1F1F1F) else Color(0xFF2C2C2A)
        val primary = a.readableOn(bg) // readable as text on dark surfaces
        val onPrimary = primary.contrastOn()
        return darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = a.mix(Color.Black, 0.45f),
            onPrimaryContainer = Color(0xFFF2F2F0),
            secondary = Color(0xFFB9B9B4),
            onSecondary = Color(0xFF1A1A1A),
            secondaryContainer = Color(0xFF2C2C2A),
            onSecondaryContainer = Color(0xFFEDEDEA),
            tertiary = Color(0xFFE9C46A),
            onTertiary = Color(0xFF3A2E00),
            background = bg,
            onBackground = Color(0xFFF2F2F0),
            surface = surface,
            onSurface = Color(0xFFF2F2F0),
            surfaceVariant = Color(0xFF262624),
            onSurfaceVariant = Color(0xFFCFCFCA),
            surfaceContainerLowest = lowest,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            outline = Color(0xFF8A8A85),
            outlineVariant = Color(0xFF3A3A38),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            inverseSurface = Color(0xFFEDEDEA),
            inverseOnSurface = Color(0xFF1A1A1A),
            inversePrimary = a,
        )
    }
    val bg = Color(0xFFF3F3F1)
    val primary = a.readableOn(bg) // readable as text on light surfaces
    return lightColorScheme(
        primary = primary,
        onPrimary = primary.contrastOn(),
        primaryContainer = a.mix(Color.White, 0.82f),
        onPrimaryContainer = Color(0xFF1A1A1A),
        secondary = Color(0xFF5B5B57),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE1E1DD),
        onSecondaryContainer = Color(0xFF1A1A1A),
        tertiary = Color(0xFF8A5A00),
        onTertiary = Color.White,
        background = bg,
        onBackground = Color(0xFF1A1A1A),
        surface = bg,
        onSurface = Color(0xFF1A1A1A),
        surfaceVariant = Color(0xFFE4E4E0),
        onSurfaceVariant = Color(0xFF4E4E4A),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F7F5),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFECECE9),
        surfaceContainerHighest = Color(0xFFE1E1DD),
        outline = Color(0xFF7A7A76),
        outlineVariant = Color(0xFFD2D2CD),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        inverseSurface = Color(0xFF1A1A1A),
        inverseOnSurface = Color(0xFFF3F3F1),
        inversePrimary = a.readableOn(Color(0xFF1A1A1A)),
    )
}

@Immutable
data class MetroTokens(
    val tile: Color,
    val tileAlt: Color,
    val border: Color,
    val ink: Color,
    val mute: Color,
    val accent: Color,
    val onAccent: Color,
    val radius: Dp,
)

@Composable
fun metroTokens(): MetroTokens {
    val cs = MaterialTheme.colorScheme
    return MetroTokens(
        tile = cs.surfaceContainer,
        tileAlt = cs.surfaceContainerHigh,
        border = cs.outlineVariant,
        ink = cs.onSurface,
        mute = cs.onSurfaceVariant,
        accent = cs.primary,
        onAccent = cs.onPrimary,
        radius = MetroRadius,
    )
}

/** Squared-off Material shapes, so every stock component follows the Metro corners. */
fun metroShapes(): Shapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

/** Uppercase group label, used above blocks of tiles. */
@Composable
fun MetroSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(start = 2.dp, top = 6.dp, bottom = 2.dp),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun MetroDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

/** Flat tile fill + hairline border. Use for custom clickable surfaces. */
fun Modifier.metroTile(
    shape: Shape = RoundedCornerShape(MetroRadius),
    accent: Boolean = false,
    tokens: MetroTokens? = null,
): Modifier = composed {
    val t = tokens ?: metroTokens()
    val fill = if (accent) t.accent else t.tile
    clip(shape)
        .background(fill)
        .border(1.dp, if (accent) t.accent else t.border, shape)
}

/** A flat Metro tile. */
@Composable
fun MetroSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(MetroRadius),
    accent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val t = metroTokens()
    val style = LocalUiStyle.current
    if (style == UiStyle.Material3) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = if (accent) t.accent else MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = if (accent) t.onAccent else t.ink,
            tonalElevation = if (accent) 0.dp else 2.dp,
            shadowElevation = 0.dp,
        ) { content() }
        return
    }
    if (style == UiStyle.LiquidGlass) {
        GlassSurface(
            modifier = modifier,
            shape = RoundedCornerShape(24.dp),
        ) {
            Box(
                Modifier
                    .background(if (accent) t.accent.copy(alpha = 0.85f) else Color.Transparent)
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides if (accent) t.onAccent else t.ink
                ) { content() }
            }
        }
        return
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = if (accent) t.accent else t.tile,
        contentColor = if (accent) t.onAccent else t.ink,
        border = BorderStroke(1.dp, if (accent) t.accent else t.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) { content() }
}

/** Metro-styled switch (square thumb, accent track) for readability in all modes. */
@Composable
fun MetroSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val track = if (checked) cs.primary else cs.surfaceContainerHighest
    val border = if (checked) cs.primary else cs.outline
    val thumb = if (checked) cs.onPrimary else cs.onSurfaceVariant
    val shape = RoundedCornerShape(2.dp)
    val toggle = if (onCheckedChange != null) {
        modifier.clickable(enabled = enabled) { onCheckedChange(!checked) }
    } else modifier
    Box(
        toggle
            .size(width = 44.dp, height = 24.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(track)
            .border(1.dp, border, shape)
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(thumb)
        )
    }
}

/** A flat Metro card whose content is stacked vertically. */
@Composable
fun MetroCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(MetroRadius),
    accent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = LocalUiStyle.current
    if (style == UiStyle.Material3) {
        androidx.compose.material3.Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ),
        ) { Column(content = content) }
        return
    }
    if (style == UiStyle.LiquidGlass) {
        GlassCard(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            if (accent) {
                Box(Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) {
                        Column(content = content)
                    }
                }
            } else {
                Column(content = content)
            }
        }
        return
    }
    MetroSurface(modifier, shape, accent) {
        Column(content = content)
    }
}

/** Big, lowercase Metro page title with a small accent kicker. */
@Composable
fun MetroHeader(
    title: String,
    subtitle: String? = null,
    kicker: String = "ONEPLUS UPDATER",
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 2.dp),
    ) {
        Text(
            kicker.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            title.lowercase(),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** Small live tile: uppercase label above a big value. */
@Composable
fun MetroStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val t = metroTokens()
    val shape = RoundedCornerShape(t.radius)
    var m = modifier
        .heightIn(min = 76.dp)
        .clickable(enabled = onClick != null) { onClick?.invoke() }
        .metroTile(shape, accent)
    Column(
        m.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = if (accent) t.onAccent.copy(alpha = 0.72f) else t.mute,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            fontSize = 20.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            color = if (accent) t.onAccent else t.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
