package com.wajahatnaeem.oneplusota.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ---------------------------------------------------------------------------------------------
 * MUIX: second interface style (the first is plain Material Design).
 * Soft rounded grouped cards, big titles, accent glow hero, floating bottom bar.
 * Every value shown here is read from the phone (DeviceInfo); nothing is hard-coded.
 * ------------------------------------------------------------------------------------------- */

private val Accents = listOf(Color(0xFFF5222D), Color(0xFF34C27A), Color(0xFF3B82F6), Color(0xFFA06BFF))

internal val MuixShapes = Shapes(
    small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(32.dp),
)

internal fun muixColorScheme(dark: Boolean, amoled: Boolean, accentIdx: Int): ColorScheme {
    val a = Accents[accentIdx.coerceIn(0, Accents.lastIndex)]
    return if (dark) {
        val bg = if (amoled) Color.Black else Color(0xFF0E0F11)
        val card = Color(0xFF16171A)
        darkColorScheme(
            primary = a, onPrimary = Color.White,
            primaryContainer = a.copy(alpha = 0.25f).compositeOver(card), onPrimaryContainer = Color.White,
            secondaryContainer = a.copy(alpha = 0.22f).compositeOver(card), onSecondaryContainer = Color.White,
            background = bg, onBackground = Color(0xFFF3F4F7), surface = bg, onSurface = Color(0xFFF3F4F7),
            onSurfaceVariant = Color(0xFF8B909B), outlineVariant = Color(0xFF25272C), error = Color(0xFFFF6B6B),
            surfaceContainerLowest = Color(0xFF101114), surfaceContainerLow = Color(0xFF141518), surfaceContainer = card,
            surfaceContainerHigh = Color(0xFF1D1E22), surfaceContainerHighest = Color(0xFF25272C),
        )
    } else lightColorScheme(
        primary = a, onPrimary = Color.White,
        primaryContainer = a.copy(alpha = 0.14f).compositeOver(Color.White), onPrimaryContainer = Color(0xFF14161A),
        secondaryContainer = a.copy(alpha = 0.12f).compositeOver(Color.White), onSecondaryContainer = Color(0xFF14161A),
        background = Color(0xFFF2F3F6), onBackground = Color(0xFF14161A), surface = Color(0xFFF2F3F6), onSurface = Color(0xFF14161A),
        onSurfaceVariant = Color(0xFF7B808B), outlineVariant = Color(0xFFECEEF2), error = Color(0xFFD93025),
        surfaceContainerLowest = Color(0xFFF7F8FA), surfaceContainerLow = Color.White, surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEEF0F4),
    )
}

/** Shell of the MUIX style: tabs on top, floating bar at the bottom. The app-update popup stays in Root. */
@Composable
internal fun MuixRoot(vm: OtaViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.statusBarsPadding().fillMaxSize()) {
            AnimatedContent(
                targetState = if (vm.device.isOnePlus) tab else 0,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "muixTabs",
            ) { page ->
                when (page) {
                    0 -> UpdateTab(vm, muix = true)
                    1 -> OtherTab(vm, muix = true)
                    2 -> ExtractTab()
                    else -> SettingsTab(vm, muix = true)
                }
            }
        }
        if (vm.device.isOnePlus) Box(Modifier.align(Alignment.BottomCenter)) { MuixBar(tab) { tab = it } }
    }
}

@Composable
private fun MuixBar(selected: Int, onSelect: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(35.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f), shadowElevation = 10.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp)) {
                MuixBarItem(0, selected, AppIcons.MyPhone, "My phone", onSelect)
                MuixBarItem(1, selected, AppIcons.Devices, "Devices", onSelect)
                MuixBarItem(2, selected, AppIcons.Extract, "Extract", onSelect)
                MuixBarItem(3, selected, AppIcons.Settings, "Settings", onSelect)
            }
        }
    }
}

@Composable
private fun RowScope.MuixBarItem(index: Int, selected: Int, icon: ImageVector, label: String, onSelect: (Int) -> Unit) {
    val on = index == selected
    val c by animateColorAsState(
        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, tween(200), label = "barColor")
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(index) }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = label, tint = c, modifier = Modifier.size(24.dp))
        Text(label, color = c, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

/** My phone header: accent glow, orb with the real Android version, device name, installed version, detail rows. */
@Composable
internal fun MuixHero(vm: OtaViewModel) {
    val d = vm.device
    val accent = MaterialTheme.colorScheme.primary
    val android = d.androidRelease.substringBefore('.').ifBlank { "?" }
    val full = d.fullOsVersion.ifBlank { d.displayVersion }.ifBlank { "unknown" }
    Column(
        Modifier.fillMaxWidth().background(Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), radius = 650f))
            .padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(d.marketName.ifBlank { d.model }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier.size(168.dp).shadow(24.dp, CircleShape, ambientColor = accent, spotColor = accent).clip(CircleShape)
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.55f)))),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(android, color = Color.White, fontSize = 68.sp, fontWeight = FontWeight.Light)
                Text("Android", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(full, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, fontSize = 17.sp)
        Text("Installed version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(d.model)
            Chip(regionName(d.regionId))
        }
        Spacer(Modifier.height(18.dp))
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                MuixRow("Android version", d.androidRelease, first = true)
                MuixRow("System version", d.osVersion)
                MuixRow("OTA version", d.otaVersion)
                MuixRow("Security patch", d.securityPatch)
            }
        }
    }
}

/** One label/value line; skipped when the phone gives no value for it. */
@Composable
private fun MuixRow(label: String, value: String, first: Boolean = false) {
    if (value.isBlank()) return
    if (!first) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Accent colour choice, shown in Settings only while MUIX is active. */
@Composable
internal fun MuixAccentPicker(vm: OtaViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Accent colour", style = MaterialTheme.typography.titleLarge, fontSize = 19.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, top = 12.dp))
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Accents.forEachIndexed { i, c ->
                    val picked = vm.oxyAccent == i
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(c)
                            .then(if (picked) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { vm.setOxyAccent(i) },
                    )
                }
            }
        }
    }
}
