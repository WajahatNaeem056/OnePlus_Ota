package com.wajahatnaeem.oneplusota.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.wajahatnaeem.oneplusota.data.CatalogDevice
import com.wajahatnaeem.oneplusota.data.CatalogVariant
import com.wajahatnaeem.oneplusota.data.CheckResult
import com.wajahatnaeem.oneplusota.data.LinkStatus
import com.wajahatnaeem.oneplusota.data.OtaPackage
import com.wajahatnaeem.oneplusota.data.SourceType
import com.wajahatnaeem.oneplusota.download.DlState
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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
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
    var updatePage by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.statusBarsPadding().fillMaxSize()) {
            AnimatedContent(
                targetState = if (vm.device.isOnePlus) tab else 0,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "muixTabs",
            ) { page ->
                when (page) {
                    0 -> MuixUpdateScreen(vm) { updatePage = true }
                    1 -> OtherTab(vm, muix = true)
                    2 -> ExtractTab(muix = true)
                    else -> SettingsTab(vm, muix = true)
                }
            }
        }
        if (vm.device.isOnePlus && !updatePage) Box(Modifier.align(Alignment.BottomCenter)) { MuixBar(tab) { tab = it } }
        AnimatedVisibility(
            visible = updatePage,
            enter = fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 6 },
            exit = fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { it / 6 },
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding().fillMaxSize()) { MuixUpdatePage(vm) { updatePage = false } }
            }
        }
    }
}

/** Thin light rim on glass surfaces ("contour glow"): bright on top, fading toward the bottom. */
private fun muixRim(dark: Boolean): Brush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = if (dark) 0.22f else 0.9f), Color.White.copy(alpha = if (dark) 0.04f else 0.25f)),
)

private class BarItem(val icon: ImageVector, val label: String)

/**
 * Floating glass pill (ColorOS 17 style). Three tabs or fewer: compact pill sized to its content.
 * Four or more: edge-to-edge pill. Pressing or dragging stretches it a little, and dragging a finger
 * across it switches tabs.
 */
@Composable
private fun MuixBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        BarItem(AppIcons.MyPhone, "My phone"), BarItem(AppIcons.Devices, "Devices"),
        BarItem(AppIcons.Extract, "Extract"), BarItem(AppIcons.Settings, "Settings"),
    )
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var dragging by remember { mutableStateOf(false) }
    var barWidth by remember { mutableIntStateOf(1) }
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val stretch by animateFloatAsState(
        if (pressed || dragging) 1.04f else 1f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "barStretch",
    )
    val wide = items.size > 3
    val shape = RoundedCornerShape(34.dp)
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            (if (wide) Modifier.fillMaxWidth() else Modifier)
                .graphicsLayer { scaleX = stretch; scaleY = 1f - (stretch - 1f) * 0.5f }
                .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
                .clip(shape)
                .background(cs.surfaceContainerHigh.copy(alpha = 0.82f))
                .border(1.dp, muixRim(dark), shape)
                .onSizeChanged { barWidth = it.width }
                .pointerInput(items.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        val i = (change.position.x / barWidth * items.size).toInt().coerceIn(0, items.lastIndex)
                        if (i != current) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); select(i) }
                    }
                }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEachIndexed { i, item -> MuixBarItem(i, selected, item, wide, source, onSelect) }
        }
    }
}

@Composable
private fun RowScope.MuixBarItem(
    index: Int, selected: Int, item: BarItem, wide: Boolean, source: MutableInteractionSource, onSelect: (Int) -> Unit,
) {
    val on = index == selected
    val cs = MaterialTheme.colorScheme
    val c by animateColorAsState(if (on) cs.primary else cs.onSurface.copy(alpha = 0.82f), tween(200), label = "barColor")
    Column(
        (if (wide) Modifier.weight(1f) else Modifier.width(76.dp)).clip(RoundedCornerShape(24.dp))
            .clickable(interactionSource = source, indication = null) { onSelect(index) }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(item.icon, contentDescription = item.label, tint = c, modifier = Modifier.size(25.dp))
        Text(item.label, color = c, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

/** Round glass back button for drill-down screens. */
@Composable
internal fun MuixBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.5f
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "backScale",
    )
    Box(
        modifier.size(44.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
            .background(cs.surfaceContainerHigh.copy(alpha = 0.85f))
            .border(1.dp, muixRim(dark), CircleShape)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(AppIcons.ArrowBack, contentDescription = "Back", tint = cs.onSurface, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun MuixGlow(content: @Composable ColumnScope.() -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier.fillMaxWidth().background(Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), radius = 650f)).padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, content = content,
    )
}

@Composable
private fun MuixOrb(size: Dp, main: String, label: String, mainSize: TextUnit) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(size).shadow(24.dp, CircleShape, ambientColor = accent, spotColor = accent).clip(CircleShape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.55f)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(main, color = Color.White, fontSize = mainSize, fontWeight = FontWeight.Light)
            if (label.isNotBlank()) Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** My phone header. With [pkg] it becomes the "update found" header (smaller orb, new version, status). */
@Composable
internal fun MuixHero(vm: OtaViewModel, pkg: OtaPackage? = null, status: String? = null) {
    val d = vm.device
    val cs = MaterialTheme.colorScheme
    val android = d.androidRelease.substringBefore('.').ifBlank { "?" }
    val full = d.fullOsVersion.ifBlank { d.displayVersion }.ifBlank { "unknown" }
    MuixGlow {
        Text(d.marketName.ifBlank { d.model }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        MuixOrb(if (pkg == null) 128.dp else 100.dp, android, "Android", if (pkg == null) 52.sp else 40.sp)
        Spacer(Modifier.height(10.dp))
        if (pkg == null) {
            Text(full.substringAfter('_').substringBefore('(').ifBlank { full }, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
            Text("Installed version", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(d.model)
                Chip(regionName(d.regionId))
            }
            Spacer(Modifier.height(12.dp))
            MuixGroup {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    MuixRow("System version", d.osVersion, first = true)
                    MuixRow("Security patch", d.securityPatch)
                    MuixRow("OTA version", d.otaVersion, stack = true)
                }
            }
        } else {
            Text(pkg.version, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, fontSize = 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp))
            status?.let {
                Surface(Modifier.padding(top = 12.dp), shape = RoundedCornerShape(18.dp), color = cs.primaryContainer) {
                    Text(it, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = cs.onPrimaryContainer, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Header while a download is running: percent inside the orb, size / speed / time left below it. */
@Composable
private fun MuixDlHero(vm: OtaViewModel, s: DlState) {
    val cs = MaterialTheme.colorScheme
    fun pct(done: Long, total: Long) = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else -1
    var main = ""; var label = ""; var l1 = ""; var l2 = ""
    when (s) {
        is DlState.Active -> {
            val p = pct(s.done, s.total)
            main = if (p >= 0) "$p%" else "…"; label = "DOWNLOADING"; l1 = "${fmt(s.done)} of ${fmt(s.total)}"
            l2 = listOfNotNull(if (s.bps > 0) "%.1f MB/s".format(s.bps / 1048576.0) else null, etaText(s.done, s.total, s.bps)).joinToString(" · ")
        }
        is DlState.Paused -> {
            val p = pct(s.done, s.total)
            main = if (p >= 0) "$p%" else "‖"; label = "PAUSED"; l1 = "${fmt(s.done)} of ${fmt(s.total)}"; l2 = s.reason
        }
        is DlState.Verifying -> { main = "…"; label = "VERIFYING"; l1 = "Verifying MD5…" }
        else -> {}
    }
    MuixGlow {
        Text("${vm.device.marketName.ifBlank { vm.device.model }}${s.pkgOrNull()?.let { " · " + it.version.substringAfter('_').substringBefore('(') } ?: ""}",
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp))
        Spacer(Modifier.height(18.dp))
        MuixOrb(150.dp, main, label, 46.sp)
        Spacer(Modifier.height(16.dp))
        Text(l1, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        if (l2.isNotBlank()) Text(l2, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(6.dp))
    }
}

/** One label/value line; skipped when the phone gives no value for it. */
@Composable
private fun MuixRow(label: String, value: String, first: Boolean = false, stack: Boolean = false) {
    if (value.isBlank()) return
    val cs = MaterialTheme.colorScheme
    if (!first) HorizontalDivider(color = cs.outlineVariant)
    if (stack) Column(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(value, fontSize = 11.5.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
    } else Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, color = cs.onSurfaceVariant, maxLines = 1)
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
                            .clickable { vm.changeOxyAccent(i) },
                    )
                }
            }
        }
    }
}

// ---- small building blocks ----------------------------------------------------------------------

@Composable
internal fun MuixGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) { Column(content = content) }
}

@Composable
private fun MuixDivider() = HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun MuixLabel(text: String) = Text(text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = 12.dp, top = 14.dp, bottom = 8.dp))

@Composable
private fun MuixListRow(
    title: String, sub: String? = null, value: String? = null, accentValue: Boolean = false, chevron: Boolean = false,
    onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 13.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.5.sp, fontWeight = FontWeight.Medium)
            sub?.let { Text(it, fontSize = 13.5.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)) }
        }
        value?.let {
            Text(it, fontSize = 15.sp, color = if (accentValue) cs.primary else cs.onSurfaceVariant,
                fontWeight = if (accentValue) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(start = 8.dp))
        }
        trailing?.invoke()
        if (chevron) Text("›", fontSize = 20.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun MuixFold(title: String, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    MuixListRow(title, onClick = { open = !open }, trailing = {
        Text(if (open) "⌄" else "›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    })
    if (open) Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) { content() }
}

@Composable
private fun MuixBtn(text: String, primary: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.5f
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val stretch by animateFloatAsState(
        if (pressed && enabled) 1.035f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "btnStretch",
    )
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier.height(56.dp).graphicsLayer { scaleX = stretch }.clip(shape)
            .background(if (!enabled) cs.surfaceContainerHighest else if (primary) cs.primary else cs.surfaceContainer)
            .border(1.dp, muixRim(dark), shape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (primary && enabled) cs.onPrimary else cs.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
}

@Composable
private fun MuixSeg(options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.5f
    Surface(shape = RoundedCornerShape(26.dp), color = cs.surfaceContainerHighest) {
        Row(Modifier.fillMaxWidth().padding(4.dp)) {
            options.forEachIndexed { i, t ->
                val on = i == selected
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                        .background(if (on) (if (dark) Color(0xFF3A3D45) else cs.surfaceContainer) else Color.Transparent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPick(i) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(t, fontSize = 14.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) cs.onSurface else cs.onSurfaceVariant, maxLines = 1) }
            }
        }
    }
}

// ---- My phone / update / download ---------------------------------------------------------------

private fun statusFor(vm: OtaViewModel, p: OtaPackage): String {
    val src = when (p.source) { SourceType.OXYGEN_UPDATER -> "Backup"; SourceType.OPLUS_EARLY -> "Official · Early Access"; else -> "Official" }
    return when (updateState(vm.device, p)) {
        UpdateState.UpToDate -> "Up to date · $src"
        UpdateState.Available -> "New update · $src"
        UpdateState.Unknown -> "Update found · $src"
    }
}

@Composable
internal fun MuixUpdateScreen(vm: OtaViewModel, onOpenUpdate: () -> Unit) {
    val dl by vm.dl.collectAsState()
    // Set when the person taps check; a fresh result with a newer build then opens the update page.
    var waiting by remember { mutableStateOf(false) }
    val checkState = vm.check
    LaunchedEffect(checkState) {
        if (waiting && checkState is CheckUi.Result) {
            waiting = false
            val f = checkState.foundPkg()
            if (f != null && updateState(vm.device, f) != UpdateState.UpToDate) onOpenUpdate()
        }
    }
    val start = rememberStarter(vm)
    LaunchedEffect(Unit) { vm.loadOldBuilds() }
    val found = vm.check.foundPkg()
    val res = (vm.check as? CheckUi.Result)?.r as? CheckResult.Found
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!vm.device.isOnePlus) {
            item { MuixGroup { Text("This app only works on OnePlus devices. Detected manufacturer: ${vm.device.manufacturer}", Modifier.padding(20.dp)) } }
            return@LazyColumn
        }
        val running = dl is DlState.Active || dl is DlState.Paused || dl is DlState.Verifying
        val browsing = vm.androidFilter != null
        item {
            when {
                running -> MuixDlHero(vm, dl)
                else -> MuixHero(vm)
            }
        }
        if (!running && vm.oldBuilds.isNotEmpty()) item { AndroidChips(vm.oldBuilds, vm.androidFilter, vm::pickAndroid) }
        if (dl !is DlState.Idle) item { MuixDlBody(vm, dl) }
        if (!running) {
            if (browsing) item { OldBuildsCard(vm, vm.oldBuilds, vm.androidFilter, dl) { start(it, vm.updateSpec) } }
            else {
                if (found != null && res != null) item { MuixFoundSummary(vm, found, onOpenUpdate) }
                else item { CheckCard(vm, vm.check, false, vm.checkedAt, isCn = vm.updateSpec.regionId == 1, current = vm.device, dl = dl) { start(it, vm.updateSpec) } }
                item {
                    val loading = vm.check == CheckUi.Loading
                    val available = found != null && updateState(vm.device, found) != UpdateState.UpToDate
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (available) {
                            MuixBtn("Check again", false, Modifier.weight(0.8f), !loading) { waiting = true; vm.checkUpdate() }
                            MuixBtn("View update", true, Modifier.weight(1.2f)) { onOpenUpdate() }
                        } else MuixBtn(
                            if (loading) "Checking…" else if (vm.check is CheckUi.Result) "Check now" else "Check for update",
                            true, Modifier.weight(1f), !loading,
                        ) { waiting = true; vm.checkUpdate() }
                    }
                }
            }
        }
        vm.message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.primary) } }
    }
}

/** Home card after a check: tells whether the phone is current and opens the full update page. */
@Composable
private fun MuixFoundSummary(vm: OtaViewModel, p: OtaPackage, onOpen: () -> Unit) {
    val upToDate = updateState(vm.device, p) == UpdateState.UpToDate
    MuixGroup {
        MuixListRow(if (upToDate) "Your system is up to date" else "New update found", sub = statusFor(vm, p), chevron = true, onClick = onOpen)
        MuixDivider()
        MuixListRow("Latest build", sub = p.version, chevron = true, onClick = onOpen)
    }
}

/** Full page for a found build: version, facts, Download, then link, changelog and source log. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MuixUpdatePage(vm: OtaViewModel, onBack: () -> Unit) {
    val start = rememberStarter(vm)
    val found = vm.check.foundPkg()
    val res = (vm.check as? CheckUi.Result)?.r as? CheckResult.Found
    val cs = MaterialTheme.colorScheme
    BackHandler(onBack = onBack)
    if (found == null || res == null) { LaunchedEffect(Unit) { onBack() }; return }
    val facts = listOfNotNull(fmt(found.sizeBytes), found.source.label, found.securityPatch?.let { "Patch $it" }, vm.arbText[found.version])
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MuixBackButton(onBack) }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(cs.surfaceContainer).padding(20.dp)) {
                Text(statusFor(vm, found), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = cs.primary)
                Text(found.version, fontSize = 26.sp, fontWeight = FontWeight.Normal, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    facts.forEach { Chip(it) }
                }
                MuixBtn("Download", true, Modifier.fillMaxWidth().padding(top = 18.dp)) { start(found, vm.updateSpec); onBack() }
            }
        }
        item { MuixFoundGroup(vm, found, res, showPackage = false) }
    }
}

@Composable
private fun MuixFoundGroup(vm: OtaViewModel, p: OtaPackage, res: CheckResult.Found, showPackage: Boolean = true) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val status = if (vm.linkFor == p.url) vm.linkStatus else LinkStatus.Idle
    val facts = listOfNotNull(fmt(p.sizeBytes), p.securityPatch?.let { "Patch $it" }, vm.arbText[p.version]).joinToString(" · ")
    MuixGroup {
        if (showPackage) { MuixListRow("Package", sub = facts); MuixDivider() }
        MuixListRow("Download link", sub = (status as? LinkStatus.Live)?.finalUrl ?: p.url,
            value = if (status == LinkStatus.Checking) "…" else "Copy", accentValue = true,
            onClick = { vm.copyFreshLink(p, false) { LinkTools.copy(ctx, "Fresh link", it) } })
        MuixDivider()
        MuixFold("File details") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                p.fileName.takeIf { !it.equals("downloadCheck", ignoreCase = true) }?.let { Text("File name: $it", fontSize = 13.sp, color = cs.onSurfaceVariant) }
                p.md5?.let { Text("MD5: $it", fontSize = 13.sp, color = cs.onSurfaceVariant) }
                Text("Source: ${p.source.label} · Link may expire in 15–30 minutes. Tap Check again for a fresh one.", fontSize = 13.sp, color = cs.onSurfaceVariant)
            }
        }
        p.changelog?.let { cl -> MuixDivider(); MuixFold("Changelog") { ChangelogBody(cl) } }
        if (res.notes.isNotEmpty()) {
            MuixDivider()
            MuixFold("Source log") { Text(res.notes.joinToString("\n") { "• $it" }, fontSize = 13.sp, color = cs.onSurfaceVariant) }
        }
        p.changelogUrl?.takeIf { vm.updateSpec.regionId == 1 }?.let { u ->
            MuixDivider(); MuixListRow("Official changelog", chevron = true, onClick = { LinkTools.openWith(ctx, u) })
        }
    }
}

/** Progress, result and action buttons for the current download (any state except Idle). */
@Composable
private fun MuixDlBody(vm: OtaViewModel, s: DlState) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val pkg = s.pkgOrNull() ?: return
    val done: Long; val total: Long
    when (s) {
        is DlState.Active -> { done = s.done; total = s.total }
        is DlState.Paused -> { done = s.done; total = s.total }
        is DlState.Failed -> { done = s.done; total = s.total }
        else -> { done = 0L; total = 0L }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MuixGroup {
            if (total > 0 && s !is DlState.Done) Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (s is DlState.Paused) "Paused" else if (s is DlState.Failed) "Stopped" else "Downloading", fontSize = 14.5.sp, color = cs.onSurfaceVariant)
                    Text("Downloads/OnePlusOTA", fontSize = 14.5.sp, color = cs.onSurfaceVariant)
                }
                LinearProgressIndicator(
                    progress = { (done.toFloat() / total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                    trackColor = cs.surfaceContainerHighest,
                )
                (s as? DlState.Active)?.note?.let { Text(it, fontSize = 13.sp, color = cs.tertiary) }
                if (s is DlState.Failed) Text(s.message, fontSize = 13.sp, color = cs.error)
                if (s is DlState.Failed && done > 0) Text("${fmt(done)} is saved. Retry continues from there.", fontSize = 13.sp, color = cs.onSurfaceVariant)
                if (s is DlState.Paused) Text(s.reason, fontSize = 13.sp, color = cs.onSurfaceVariant)
            }
            if (s is DlState.Failed && total <= 0) Text(s.message, color = cs.error, modifier = Modifier.padding(20.dp))
            if (s is DlState.Done) {
                MuixListRow("Download complete", sub = when (s.md5Ok) { true -> "MD5 verified"; false -> "MD5 mismatch"; null -> "No MD5 available" } +
                    if (s.exported) " · saved to Downloads/OnePlusOTA" else "")
                MuixDivider()
            } else if (total > 0) MuixDivider()
            MuixListRow("MD5 check", value = if (pkg.md5 != null) "After download" else "Not available")
            MuixDivider()
            MuixListRow("Download link", value = "Copy", accentValue = true, onClick = { vm.copyFreshLink(pkg, false) { LinkTools.copy(ctx, "Fresh link", it) } })
        }
        when (s) {
            is DlState.Active -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MuixBtn("Cancel", false, Modifier.weight(0.8f)) { vm.cancel() }; MuixBtn("Pause", true, Modifier.weight(1.2f)) { vm.pause() }
            }
            is DlState.Paused -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MuixBtn("Cancel", false, Modifier.weight(0.8f)) { vm.cancel() }; MuixBtn("Resume", true, Modifier.weight(1.2f)) { vm.resume() }
            }
            is DlState.Failed -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MuixBtn("Cancel", false, Modifier.weight(0.8f)) { vm.cancel() }
                MuixBtn("Retry", true, Modifier.weight(1.2f)) { if (done > 0) vm.resume() else vm.restart(s.pkg) }
            }
            is DlState.Done -> if (s.exported) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MuixBtn("Open Downloads", false, Modifier.weight(1f)) {
                    runCatching { ctx.startActivity(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                MuixBtn("Copy path", true, Modifier.weight(1f)) { LinkTools.copy(ctx, "Path", s.path) }
            } else MuixBtn("Save to Downloads", true, Modifier.fillMaxWidth()) { vm.exportToDownloads(s.path) }
            else -> {}
        }
    }
}

// ---- Devices ------------------------------------------------------------------------------------

internal fun LazyListScope.muixDeviceGroups(vm: OtaViewModel, rows: List<Pair<CatalogDevice, CatalogVariant>>) {
    val mine = rows.filter { (_, v) -> vm.isMyDevice(v) }
    if (mine.isNotEmpty()) item { Column { MuixLabel("Your phone"); MuixDeviceGroup(vm, mine) } }
    if (rows.isNotEmpty()) item { Column { MuixLabel("All devices"); MuixDeviceGroup(vm, rows) } }
}

@Composable
private fun MuixDeviceGroup(vm: OtaViewModel, rows: List<Pair<CatalogDevice, CatalogVariant>>) {
    MuixGroup {
        rows.forEachIndexed { i, (d, v) ->
            if (i > 0) MuixDivider()
            MuixListRow(d.name, sub = v.modelShown, value = v.code, chevron = true, onClick = { vm.pick(d, v) })
        }
    }
}

// ---- Settings -----------------------------------------------------------------------------------

@Composable
internal fun MuixSettingsScreen(vm: OtaViewModel) {
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val themes = listOf("AMOLED" to 3, "Dark" to 2, "Auto" to 0, "Light" to 1)
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 104.dp)) {
        item { Text("Settings", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 4.dp)) }
        item {
            Column {
                MuixLabel("Interface style")
                MuixSeg(listOf("Material Design", "MUIX"), vm.uiStyle) { vm.changeUiStyle(it) }
                MuixLabel("Theme")
                MuixSeg(themes.map { it.first }, themes.indexOfFirst { it.second == vm.themeMode }.coerceAtLeast(0)) { vm.setTheme(themes[it].second) }
                MuixLabel("Accent colour")
                MuixGroup {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Accents.forEachIndexed { i, c ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(c)
                                    .then(if (vm.oxyAccent == i) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable { vm.changeOxyAccent(i) },
                            )
                        }
                    }
                }
                MuixLabel("General")
                MuixGroup {
                    MuixListRow("Background check", sub = "Every 6 hours", trailing = {
                        Switch(checked = vm.bgEnabled, onCheckedChange = {
                            vm.changeBgEnabled(it)
                            if (it && Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                        })
                    })
                    MuixDivider()
                    MuixListRow("Check for updates", sub = vm.updateCheckMsg,
                        value = if (vm.checkingApp) "Checking…" else com.wajahatnaeem.oneplusota.BuildConfig.VERSION_NAME, chevron = true,
                        onClick = { if (!vm.checkingApp) vm.checkAppUpdate() })
                }
                MuixLabel("About")
                MuixGroup {
                    MuixListRow("Source code", sub = "WajahatNaeem056/OnePlus_Ota", chevron = true, onClick = { vm.openSource() })
                    MuixDivider()
                    MuixListRow("Developer", sub = "WajahatNaeem056", chevron = true, onClick = { vm.openDeveloper() })
                    MuixDivider()
                    MuixListRow("Telegram community", sub = "Join the channel", chevron = true, onClick = { vm.openTelegram() })
                }
            }
        }
    }
}
