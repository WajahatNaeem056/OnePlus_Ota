package com.oneplus13rgroup.oneplusupdater.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid-glass design tokens.
 *
 * Compose has no true backdrop blur on every API level, so the effect is built from layered
 * translucent gradients, a bright rim and a top sheen drawn over the animated [LiquidGlassBackdrop].
 */
data class GlassTokens(
    val fillTop: Color,
    val fillBottom: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val sheen: Color,
)

@Composable
fun glassTokens(): GlassTokens {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val amoled = scheme.background.luminance() < 0.02f
    return if (dark) {
        GlassTokens(
            fillTop = Color.White.copy(alpha = if (amoled) 0.10f else 0.13f),
            fillBottom = Color.White.copy(alpha = if (amoled) 0.03f else 0.05f),
            rimTop = Color.White.copy(alpha = 0.45f),
            rimBottom = Color.White.copy(alpha = 0.08f),
            sheen = Color.White.copy(alpha = 0.14f),
        )
    } else {
        GlassTokens(
            fillTop = Color.White.copy(alpha = 0.62f),
            fillBottom = Color.White.copy(alpha = 0.34f),
            rimTop = Color.White.copy(alpha = 0.95f),
            rimBottom = Color.White.copy(alpha = 0.28f),
            sheen = Color.White.copy(alpha = 0.55f),
        )
    }
}

/**
 * Draws a frosted, lightly refracting glass panel behind the content of this modifier.
 * Pair it with a colourful background (see [LiquidGlassBackdrop]) so the tint shows through.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    tokens: GlassTokens? = null,
    borderWidth: Dp = 1.dp,
): Modifier = composed {
    val t = tokens ?: glassTokens()
    clip(shape)
        .background(Brush.linearGradient(listOf(t.fillTop, t.fillBottom)))
        .background(
            Brush.verticalGradient(
                0f to t.sheen,
                0.55f to Color.Transparent,
                1f to Color.Transparent,
            ),
        )
        .border(BorderStroke(borderWidth, Brush.linearGradient(listOf(t.rimTop, t.rimBottom))), shape)
}

/** Glass card: a transparent Material card whose surface is drawn by [liquidGlass], with a soft lift. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .shadow(12.dp, shape, clip = false)
            .liquidGlass(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content,
    )
}

/** Glass surface for non-card containers (settings groups, segmented controls, the floating bar). */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .shadow(12.dp, shape, clip = false)
            .liquidGlass(shape),
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        content = content,
    )
}

/**
 * Soft, slowly drifting colour field that gives the glass something to refract.
 * Reads its animation state only from the draw phase, so it does not recompose the tree.
 */
@Composable
fun LiquidGlassBackdrop(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val base = scheme.background
    val baseTop = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest
    val transition = rememberInfiniteTransition(label = "liquid-glass")
    val t1 by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "t1",
    )
    val t2 by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(23_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "t2",
    )
    val t3 by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(29_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "t3",
    )
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(baseTop, base)))

        fun glow(cx: Float, cy: Float, radius: Float, color: Color, alpha: Float) {
            if (radius <= 0f) return
            val center = Offset(cx, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        if (dark) {
            glow(w * (0.10f + 0.30f * t1), h * (0.10f + 0.18f * t2), w * 0.95f, Color(0xFF2F6BFF), 0.30f)
            glow(w * (0.92f - 0.25f * t2), h * (0.26f + 0.20f * t1), w * 0.85f, Color(0xFF8B5CF6), 0.26f)
            glow(w * (0.22f + 0.20f * t3), h * (0.82f - 0.15f * t1), w * 0.90f, Color(0xFF06B6D4), 0.22f)
        } else {
            glow(w * (0.10f + 0.30f * t1), h * (0.08f + 0.16f * t2), w * 0.95f, Color(0xFF93C5FD), 0.80f)
            glow(w * (0.92f - 0.25f * t2), h * (0.24f + 0.20f * t1), w * 0.85f, Color(0xFFC4B5FD), 0.75f)
            glow(w * (0.24f + 0.20f * t3), h * (0.82f - 0.15f * t1), w * 0.90f, Color(0xFFFBCFE8), 0.70f)
        }
    }
}
