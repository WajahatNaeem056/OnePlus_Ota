package com.oneplus13rgroup.oneplusupdater.ui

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
import com.oneplus13rgroup.oneplusupdater.flasher.data.MainViewModel as FlasherViewModel
import com.oneplus13rgroup.oneplusupdater.flasher.ui.FlasherIcons
import com.oneplus13rgroup.oneplusupdater.flasher.ui.FlasherOverlays
import com.oneplus13rgroup.oneplusupdater.flasher.ui.FlasherPage
import com.oneplus13rgroup.oneplusupdater.flasher.ui.rememberFlasherNav
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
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
            val scheme = metroColorScheme(dark = dark, amoled = vm.themeMode == 3, accent = vm.accent)
            MaterialTheme(
                colorScheme = scheme,
                typography = metroTypography(vm.font),
                shapes = if (vm.uiStyle == UiStyle.Material3) androidx.compose.material3.Shapes() else metroShapes(),
            ) {
                CompositionLocalProvider(LocalUiStyle provides vm.uiStyle) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        if (vm.uiStyle == UiStyle.LiquidGlass) LiquidGlassBackdrop(Modifier.fillMaxSize())
                        Root(vm)

                        if (showBgPrompt) AlertDialog(
                            shape = RoundedCornerShape(4.dp),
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
    }
}

@Composable
private fun Root(vm: OtaViewModel) {
    // Pages: 0 My phone, 1 Devices, 2 Extract, 3 Flasher Builder (Build), 4 Flasher Builder (Log), 5 Settings.
    // Build and Log share one bar item, so swiping goes Extract <-> Build <-> Log <-> Settings.
    var tab by rememberSaveable { mutableIntStateOf(0) }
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
                        if (abs(dx) > slop && abs(dx) > abs(dy) * 1.2f && abs(v) > flingV) tab = (tab + if (dx < 0) 1 else -1).coerceIn(0, 5)
                        break
                    }
                    tracker.addPosition(c.uptimeMillis, c.position)
                    dx += c.position.x - c.previousPosition.x
                    dy += c.position.y - c.previousPosition.y
                    if (abs(dx) > trigger && abs(dx) > abs(dy) * 1.5f) {
                        tab = (tab + if (dx < 0) 1 else -1).coerceIn(0, 5)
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
            shape = RoundedCornerShape(4.dp),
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
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant),
        shape = RectangleShape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 58.dp).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarItem(0, selected, AppIcons.MyPhone, "My phone", onSelect)
            BarItem(1, selected, AppIcons.Devices, "Devices", onSelect)
            BarItem(2, selected, AppIcons.Extract, "Extract", onSelect)
            BarItem(3, selected, FlasherIcons.Build, "Flasher", onSelect)
            BarItem(4, selected, AppIcons.Settings, "Settings", onSelect)
        }
    }
}

@Composable
private fun RowScope.BarItem(index: Int, selected: Int, icon: ImageVector, label: String, onSelect: (Int) -> Unit) {
    val on = index == selected
    val cs = MaterialTheme.colorScheme
    val fg by animateColorAsState(if (on) cs.primary else cs.onSurfaceVariant, tween(180, easing = FastOutSlowInEasing), label = "fg")
    val noRipple = remember { MutableInteractionSource() }
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(2.dp))
            .clickable(interactionSource = noRipple, indication = null) { onSelect(index) }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
        Text(
            label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
