package com.wajahatnaeem.oneplusupdater.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wajahatnaeem.oneplusupdater.flasher.data.MainViewModel as FlasherViewModel
import com.wajahatnaeem.oneplusupdater.flasher.ui.FlasherIcons
import com.wajahatnaeem.oneplusupdater.flasher.ui.FlasherOverlays
import com.wajahatnaeem.oneplusupdater.flasher.ui.FlasherPage
import com.wajahatnaeem.oneplusupdater.flasher.ui.rememberFlasherNav
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.RowScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlin.math.abs
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.pointerInput

class MainActivity : ComponentActivity() {
    private val vm: OtaViewModel by viewModels()
    private var showBgPrompt by mutableStateOf(false)

    // First launch only: without this exemption the system throttles the download once the app is closed.
    private fun maybeAskBackground() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val pm = getSystemService(PowerManager::class.java)
        if (!prefs.getBoolean("bg_prompt_done", false) && !pm.isIgnoringBatteryOptimizations(packageName)) showBgPrompt = true
    }

    private fun closeBgPrompt(request: Boolean) {
        getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("bg_prompt_done", true).apply()
        showBgPrompt = false
        if (!request) return
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The background check is on by default, so ask for notification permission once (Android 13+) unless it was switched off.
        // The background-running prompt comes right after, so the two system dialogs never stack.
        if (Build.VERSION.SDK_INT >= 33 &&
            getSharedPreferences("settings", MODE_PRIVATE).getBoolean("bg_enabled", true) &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { maybeAskBackground() }
                .launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            maybeAskBackground()
        }
        setContent {
            val dark = when (vm.themeMode) { 1 -> false; 2, 3 -> true; else -> isSystemInDarkTheme() }
            val view = LocalView.current
            // Keep status / navigation bar icons readable when the app theme differs from the system theme.
            SideEffect {
                val c = WindowCompat.getInsetsController(window, view)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
            val scheme = appColorScheme(dark, vm.themeMode == 3)
            MaterialTheme(
                colorScheme = scheme,
            ) {
                Surface(Modifier.fillMaxSize()) { Root(vm) }
                if (showBgPrompt) AlertDialog(
                    onDismissRequest = { closeBgPrompt(false) },
                    title = { Text("Allow background running") },
                    text = {
                        Text(
                            "To keep downloads fast after you leave the app, allow OnePlus Updater to run in the background without battery restrictions. " +
                                "Otherwise Android can slow down or stop the download once the app is closed.",
                        )
                    },
                    confirmButton = { TextButton(onClick = { closeBgPrompt(true) }) { Text("Allow") } },
                    dismissButton = { TextButton(onClick = { closeBgPrompt(false) }) { Text("Not now") } },
                )
            }
        }
    }
}

// Moves one bar item left/right; Build and Log are one item, and landing on Flasher opens Build.
private fun swipeTab(tab: Int, dir: Int): Int {
    val bar = when { tab <= 2 -> tab; tab <= 4 -> 3; else -> 4 }
    return when (val next = (bar + dir).coerceIn(0, 4)) { 3 -> if (bar == 3) tab else 3; 4 -> 5; else -> next }
}

@Composable
private fun Root(vm: OtaViewModel) {
    // Pages: 0 My phone, 1 Devices, 2 Extract, 3 Flasher Builder (Build), 4 Flasher Builder (Log), 5 Settings.
    // Swiping follows the bar items: Extract <-> Flasher (Build) <-> Settings. Log opens only from the Build|Log switch.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // A page change (and its slide animation) must never turn a stray touch into a tap on the new page.
    LaunchedEffect(tab) { TapGuard.block(450) }
    val flasherVm: FlasherViewModel = viewModel()
    val flasherNav = rememberFlasherNav()
    val flasherDark: Boolean? = when (vm.themeMode) { 1 -> false; 2, 3 -> true; else -> null }
    // The bar floats over the content (no hard clip line); lists keep bottom padding so the last item scrolls above it.
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.statusBarsPadding().fillMaxSize().pointerInput(Unit) {
            val trigger = 48.dp.toPx()
            val flingV = 500.dp.toPx()
            val slop = viewConfiguration.touchSlop
            // Watched in the Initial pass: the lists underneath grab slightly-diagonal finger drags first, so this never sees them in the Main pass.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var dx = 0f
                var dy = 0f
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val c = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) {
                        val v = tracker.calculateVelocity().x
                        if (abs(dx) > slop && abs(dx) > abs(dy) * 1.2f && abs(v) > flingV) tab = swipeTab(tab, if (dx < 0) 1 else -1)
                        break
                    }
                    tracker.addPosition(c.uptimeMillis, c.position)
                    dx += c.position.x - c.previousPosition.x
                    dy += c.position.y - c.previousPosition.y
                    // Any sideways drag means a swipe, so the lift at its end must not count as a tap.
                    if (abs(dx) > slop && abs(dx) > abs(dy)) TapGuard.block(350)
                    if (abs(dx) > trigger && abs(dx) > abs(dy) * 1.5f) {
                        tab = swipeTab(tab, if (dx < 0) 1 else -1)
                        break
                    }
                }
            }
        }) {
            // Slides in the direction of travel, so swiping and tapping feel the same.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 5 * dir } + fadeIn(tween(140))) togetherWith
                        (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 5 * dir } + fadeOut(tween(90)))
                },
                label = "tabs",
            ) { page ->
                when (page) {
                    0 -> UpdateTab(vm)
                    1 -> OtherTab(vm)
                    2 -> ExtractTab()
                    3, 4 -> FlasherPage(flasherVm, flasherNav, page - 3, { tab = 3 + it }, flasherDark)
                    else -> SettingsTab(vm)
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) {
            FloatingBar(if (tab <= 2) tab else if (tab <= 4) 3 else 4) { tab = when (it) { 3 -> if (tab == 4) 4 else 3; 4 -> 5; else -> it } }
        }
        // Full-screen Flasher Builder pages sit above the bar, like in the original app.
        FlasherOverlays(flasherVm, flasherNav, visible = tab == 3 || tab == 4, dark = flasherDark)
    }
    vm.appUpdate?.let { u ->
        val downloading = vm.updateProgress >= 0
        AlertDialog(
            onDismissRequest = { if (!downloading) vm.dismissAppUpdate() },
            title = { Text("New app update found") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Version ${u.version} is available on GitHub. Update to get the latest fixes and features.")
                    if (downloading) {
                        LinearProgressIndicator(progress = { vm.updateProgress / 100f }, modifier = Modifier.fillMaxWidth())
                        Text("Downloading ${vm.updateProgress}%")
                    }
                    vm.updateError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = vm::startAppUpdate, enabled = !downloading) { Text(if (downloading) "Downloading…" else "Update") } },
            dismissButton = { TextButton(onClick = vm::dismissAppUpdate, enabled = !downloading) { Text("Later") } },
        )
    }
}

@Composable
private fun FloatingBar(selected: Int, onSelect: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp), contentAlignment = Alignment.Center) {
        Surface(Modifier.fillMaxWidth(0.9f), shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, tonalElevation = 3.dp, shadowElevation = 6.dp) {
            Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                BarItem(0, selected, AppIcons.NavPhone, "My phone", onSelect)
                BarItem(1, selected, AppIcons.Devices, "Devices", onSelect)
                BarItem(2, selected, AppIcons.NavExtract, "Extract", onSelect)
                BarItem(3, selected, FlasherIcons.Build, "Flasher", onSelect)
                BarItem(4, selected, AppIcons.Settings, "Settings", onSelect)
            }
        }
    }
}

@Composable
private fun RowScope.BarItem(index: Int, selected: Int, icon: ImageVector, label: String, onSelect: (Int) -> Unit) {
    val on = index == selected
    // All five items share the bar width (selected one gets more), so none is pushed off the edge.
    val w by animateFloatAsState(if (on) 2.4f else 1f, tween(280, easing = FastOutSlowInEasing), label = "w")
    val bg by animateColorAsState(
        if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        tween(280, easing = FastOutSlowInEasing), label = "bg",
    )
    val fg by animateColorAsState(
        if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
        tween(280, easing = FastOutSlowInEasing), label = "fg",
    )
    // No ripple: it was drawing a lighter patch over the selected pill.
    val noRipple = remember { MutableInteractionSource() }
    Row(
        Modifier
            .weight(w)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .clickable(interactionSource = noRipple, indication = null) { onSelect(index) }
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
        // Five tabs would not fit with all labels, so only the selected one shows its name.
        AnimatedVisibility(
            visible = on,
            enter = expandHorizontally(tween(280, easing = FastOutSlowInEasing)) + fadeIn(tween(240, delayMillis = 60)),
            exit = shrinkHorizontally(tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(120)),
        ) {
            Text(label, color = fg, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** Jerry Manager look: exact same Material roles as JerryManager's theme-accent.css / app.css / tokens.css. Fixed colours, no wallpaper (Monet) tinting. */
private val AccentDark = Color(0xFFA8C7FA)
private val OnAccentDark = Color(0xFF062E6F)
private val AccentLight = Color(0xFF1A73E8)

private fun appColorScheme(dark: Boolean, amoled: Boolean): ColorScheme {
    if (!dark) return lightColorScheme(
        primary = AccentLight, onPrimary = Color.White,
        primaryContainer = Color(0xFFDBE9FF), onPrimaryContainer = Color(0xFF0B2A5B),
        secondary = Color(0xFF3F5F9A), onSecondary = Color.White,
        secondaryContainer = Color(0xFFCFE0FF), onSecondaryContainer = Color(0xFF0B2A5B),
        tertiary = Color(0xFF006879), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFA8EDFF),
        background = Color(0xFFF7F7FA), onBackground = Color(0xFF1B1B1F),
        surface = Color(0xFFF7F7FA), onSurface = Color(0xFF1B1B1F),
        surfaceVariant = Color(0xFFEFF1F4), onSurfaceVariant = Color(0xFF5C5C66),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEFF1F4),
        outline = Color(0xFFDEDEE3), outlineVariant = Color(0xFFE4E4E9),
        error = Color(0xFFB91C1C), onError = Color.White,
        errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF7F1D1D),
    )
    val base = darkColorScheme(
        primary = AccentDark, onPrimary = OnAccentDark,
        primaryContainer = Color(0xFF313C4F), onPrimaryContainer = Color(0xFFCFE0FF),
        secondary = Color(0xFFA8C7FA), onSecondary = OnAccentDark,
        secondaryContainer = AccentDark, onSecondaryContainer = OnAccentDark,
        tertiary = Color(0xFF82D3E8), onTertiary = Color(0xFF00363F),
        tertiaryContainer = Color(0xFF004E5D),
        background = Color(0xFF121212), onBackground = Color(0xFFF5F5F5),
        surface = Color(0xFF121212), onSurface = Color(0xFFF5F5F5),
        surfaceVariant = Color(0xFF1E1E1E), onSurfaceVariant = Color(0xFFA0A0A0),
        surfaceContainerLowest = Color(0xFF121212), surfaceContainerLow = Color(0xFF1E1E1E),
        surfaceContainer = Color(0xFF1E1E1E), surfaceContainerHigh = Color(0xFF1E1E1E), surfaceContainerHighest = Color(0xFF252525),
        outline = Color(0xFF2A2A2A), outlineVariant = Color(0xFF2A2A2A),
        error = Color(0xFFE5484D), onError = Color.White,
        errorContainer = Color(0xFF3B1E20), onErrorContainer = Color(0xFFFFB4B6),
    )
    // AMOLED: pure black background, cards lifted just enough to stay readable.
    return if (amoled) base.copy(
        background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF151515), surfaceContainer = Color(0xFF151515),
        surfaceContainerHigh = Color(0xFF151515), surfaceContainerHighest = Color(0xFF1C1C1C),
    ) else base
}
