@file:OptIn(ExperimentalLayoutApi::class)

package com.oneplus13rgroup.oneplusupdater.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpOffset
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import com.oneplus13rgroup.oneplusupdater.background.UpdateScheduler
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.oneplus13rgroup.oneplusupdater.data.CatalogDevice
import com.oneplus13rgroup.oneplusupdater.data.CatalogVariant
import com.oneplus13rgroup.oneplusupdater.data.LinkStatus
import androidx.compose.ui.unit.dp
import com.oneplus13rgroup.oneplusupdater.data.CheckResult
import com.oneplus13rgroup.oneplusupdater.data.DanielRelease
import com.oneplus13rgroup.oneplusupdater.data.OtaPackage
import com.oneplus13rgroup.oneplusupdater.data.SourceType
import com.oneplus13rgroup.oneplusupdater.device.DeviceInfo
import com.oneplus13rgroup.oneplusupdater.download.DlState

internal fun fmt(b: Long) = if (b <= 0) "?" else if (b >= 1L shl 30) "%.2f GB".format(b / 1073741824.0) else "%.0f MB".format(b / 1048576.0)

/** Asks for notification permission once (Android 13+), then starts the download service via the VM. */
@Composable
internal fun rememberStarter(vm: OtaViewModel): (OtaPackage, DeviceInfo) -> Unit {
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { pkg, spec ->
        if (Build.VERSION.SDK_INT >= 33) perm.launch(Manifest.permission.POST_NOTIFICATIONS)
        vm.download(pkg, spec)
    }
}

// =================================================================================================
// Tab 1: Update (this phone)
// =================================================================================================
@Composable
fun UpdateTab(vm: OtaViewModel) {
    val dl by vm.dl.collectAsState()
    val start = rememberStarter(vm)
    LaunchedEffect(Unit) { vm.loadOldBuilds() }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            MetroHeader(title = "My phone", subtitle = "Official OTA updates")
        }
        run {
            item {
                MetroCard(Modifier.fillMaxWidth().padding(top = 12.dp), shape = RoundedCornerShape(4.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(vm.device.marketName.ifBlank { vm.device.model }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip(vm.device.model)
                            if (vm.device.otaSupport.supported) Chip("Region ${regionName(vm.device.regionId)}")
                        }
                        DeviceInfoRow(AppIcons.Android, "Android version", "Android ${Build.VERSION.RELEASE}", mono = false)
                        DeviceInfoRow(AppIcons.Ring, "OS version", vm.device.fullOsVersion.ifBlank { vm.device.displayVersion }.ifBlank { "unknown" })
                        DeviceInfoRow(AppIcons.Ring, "OTA version", vm.device.otaVersion.ifBlank { "unknown" })
                    }
                }
            }
        }

        if (!vm.device.otaSupport.supported) {
            item {
                MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
                    Text(vm.device.otaSupport.message, Modifier.padding(16.dp))
                }
            }
            return@LazyColumn
        }

        if (vm.oldBuilds.isNotEmpty()) item { AndroidChips(vm.oldBuilds, vm.androidFilter, vm::pickAndroid) }
        item {
            Button(onClick = vm::checkUpdate, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(4.dp),
                enabled = vm.check != CheckUi.Loading) {
                Icon(AppIcons.Refresh, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                Text(if (vm.check == CheckUi.Loading) "Checking across update servers…" else if (vm.check is CheckUi.Result) "Check again" else "Check for update")
            }
        }
        if (vm.androidFilter == null) {
            item { CheckCard(vm, vm.check, false, vm.checkedAt, isCn = vm.updateSpec.regionId == 1, current = vm.device, dl = dl) { start(it, vm.updateSpec) } }
        } else {
            item { OldBuildsCard(vm, vm.oldBuilds, vm.androidFilter, dl) { start(it, vm.updateSpec) } }
        }
        // Progress lives inside the card that shows the file; a separate card only when no visible card does.
        val rowShowsDl = vm.androidFilter != null && vm.oldBuilds.any { it.android == vm.androidFilter && dl.isFor(it.toPackage()) }
        if (!rowShowsDl && (vm.androidFilter != null || vm.check.foundPkg()?.let { dl.isFor(it) } != true)) item { DownloadCard(vm, dl) }
        vm.message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.secondary) } }
        item { androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp)) }
    }
}

internal fun regionName(id: Int) = when (id) { 1 -> "CN"; 2 -> "IN"; 3 -> "EU"; else -> "Global" }


// =================================================================================================
// Tab 2: Other (any OnePlus device)
// =================================================================================================
@Composable
fun OtherTab(vm: OtaViewModel) {
    val dl by vm.dl.collectAsState()
    val start = rememberStarter(vm)
    LaunchedEffect(Unit) { vm.loadCatalog() }
    val sel = vm.selected

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { MetroHeader(title = "Devices", subtitle = "Updates for any OnePlus phone", kicker = "OnePlus Updater") }

        if (sel == null) {
            item {
                OutlinedTextField(
                    value = vm.query, onValueChange = { vm.query = it }, singleLine = true,
                    label = { Text("Search devices") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp),
                    leadingIcon = { Icon(AppIcons.Search, null, Modifier.size(22.dp)) },
                )
            }
            if (vm.catalogLoading) item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() } }
            vm.catalogError?.let { e ->
                item {
                    MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(e, color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = vm::reloadCatalog, shape = RoundedCornerShape(4.dp)) { Text("Retry") }
                        }
                    }
                }
            }
            val q = vm.query.trim().lowercase()
            val order = listOf("GLO", "IN", "EU", "CN")
            // One row per device AND region.
            val rows = vm.catalog.flatMap { d -> d.variants.sortedBy { v -> order.indexOf(v.region.uppercase()).let { if (it < 0) 99 else it } }.map { v -> d to v } }
                .filter { (d, v) ->
                    q.isEmpty() || "${d.name} ${v.code} ${v.label} ${v.productModel} ${v.productName.orEmpty()}".lowercase().contains(q)
                }
            // Your own phone sits in its own group on top; everything else follows below.
            val mine = rows.filter { (_, v) -> vm.isMyDevice(v) }
            val others = rows.filterNot { (_, v) -> vm.isMyDevice(v) }
            if (mine.isNotEmpty()) {
                item { SectionLabel("Your phone") }
                items(mine) { (d, v) -> DeviceRow(vm, d, v, true) }
                if (others.isNotEmpty()) item { SectionLabel("Other devices") }
            }
            items(others) { (d, v) -> DeviceRow(vm, d, v, false) }
            if (!vm.catalogLoading && vm.catalogError == null && rows.isEmpty()) item { Text("No devices found", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            item { OutlinedButton(onClick = { vm.select(null) }, shape = RoundedCornerShape(4.dp)) { Text("← Back to list") } }
            item {
                MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        vm.variant?.let { v ->
                            Text("${sel.name} (${v.code})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("Model ${v.modelShown} · Region: ${v.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (vm.otherOld.isNotEmpty()) item { AndroidChips(vm.otherOld, vm.otherAndroid, vm::pickOtherAndroid) }
            item {
                Button(onClick = vm::checkOther, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp), enabled = vm.otherCheck != CheckUi.Loading) {
                    Text(if (vm.otherCheck == CheckUi.Loading) "Checking across update servers…" else "Find latest full OTA")
                }
            }
            if (vm.otherAndroid == null) {
                item {
                    CheckCard(vm, vm.otherCheck, true, vm.otherCheckedAt, isCn = vm.otherSpec?.regionId == 1, dl = dl) { pkg -> vm.otherSpec?.let { start(pkg, it) } }
                }
            } else {
                item { OldBuildsCard(vm, vm.otherOld, vm.otherAndroid, dl) { pkg -> vm.otherSpec?.let { start(pkg, it) } } }
            }
            val otherRowShowsDl = vm.otherAndroid != null && vm.otherOld.any { it.android == vm.otherAndroid && dl.isFor(it.toPackage()) }
            if (!otherRowShowsDl && (vm.otherAndroid != null || vm.otherCheck.foundPkg()?.let { dl.isFor(it) } != true)) item { DownloadCard(vm, dl) }
            vm.message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.secondary) } }
        }
        item { androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp)) }
    }
}

@Composable
private fun SectionLabel(text: String) {
    MetroSectionLabel(text, Modifier.padding(start = 2.dp))
}

@Composable
private fun DeviceRow(vm: OtaViewModel, d: CatalogDevice, v: CatalogVariant, mine: Boolean) {
    val t = metroTokens()
    val titleColor = if (mine) t.onAccent else t.ink
    val subColor = if (mine) t.onAccent.copy(alpha = 0.75f) else t.mute
    val rowShape = RoundedCornerShape(4.dp)
    Row(Modifier.fillMaxWidth().metroTile(rowShape, accent = mine)
        .clickable { vm.pick(d, v) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(d.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = titleColor)
                Chip(v.code, onAccent = mine)
            }
            Text(v.modelShown, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = subColor)
        }
    }
}

// =================================================================================================
// Tab 3: Settings
// =================================================================================================
@Composable
fun SettingsTab(vm: OtaViewModel) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { MetroHeader(title = "Settings", subtitle = "Theme, updates and about") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsHeader("Theme")
                MetroSurface(shape = RoundedCornerShape(4.dp)) {
                    Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        ThemeOption("AMOLED", vm.themeMode == 3) { vm.setTheme(3) }
                        ThemeOption("Dark", vm.themeMode == 2) { vm.setTheme(2) }
                        ThemeOption("Auto", vm.themeMode == 0) { vm.setTheme(0) }
                        ThemeOption("Light", vm.themeMode == 1) { vm.setTheme(1) }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsHeader("Appearance")
                SettingsCard {
                    val cs = MaterialTheme.colorScheme
                    // UI style dropdown
                    var styleOpen by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().clickable { styleOpen = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("UI style", fontSize = 16.sp, maxLines = 1)
                            Text(vm.uiStyle.label, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
                        }
                        Box {
                            Icon(if (styleOpen) AppIcons.ExpandLess else AppIcons.ExpandMore, null, Modifier.size(22.dp), tint = cs.onSurfaceVariant)
                            DropdownMenu(expanded = styleOpen, onDismissRequest = { styleOpen = false },
                                modifier = Modifier.width(180.dp), offset = DpOffset(0.dp, 8.dp),
                                shape = RoundedCornerShape(4.dp), containerColor = cs.surfaceContainerHigh,
                                border = BorderStroke(1.dp, cs.outlineVariant), shadowElevation = 0.dp) {
                                UiStyle.entries.forEach { opt ->
                                    val on = opt == vm.uiStyle
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp).clip(RoundedCornerShape(4.dp))
                                        .background(if (on) cs.primary else Color.Transparent)
                                        .selectable(selected = on, role = Role.RadioButton) { styleOpen = false; vm.setUiStyle(opt.name) }
                                        .heightIn(min = 38.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(opt.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (on) cs.onPrimary else cs.onSurface, modifier = Modifier.weight(1f))
                                        if (on) Icon(AppIcons.CheckCircle, null, Modifier.size(18.dp), tint = cs.onPrimary)
                                    }
                                }
                            }
                        }
                    }
                    SettingsDivider()
                    // Font dropdown
                    var fontOpen by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().clickable { fontOpen = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Font style", fontSize = 16.sp, maxLines = 1)
                            Text(vm.font.label, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
                        }
                        Box {
                            Icon(if (fontOpen) AppIcons.ExpandLess else AppIcons.ExpandMore, null, Modifier.size(22.dp), tint = cs.onSurfaceVariant)
                            DropdownMenu(expanded = fontOpen, onDismissRequest = { fontOpen = false },
                                modifier = Modifier.width(180.dp), offset = DpOffset(0.dp, 8.dp),
                                shape = RoundedCornerShape(4.dp), containerColor = cs.surfaceContainerHigh,
                                border = BorderStroke(1.dp, cs.outlineVariant), shadowElevation = 0.dp) {
                                AppFont.entries.forEach { opt ->
                                    val on = opt == vm.font
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp).clip(RoundedCornerShape(4.dp))
                                        .background(if (on) cs.primary else Color.Transparent)
                                        .selectable(selected = on, role = Role.RadioButton) { fontOpen = false; vm.setFont(opt.name) }
                                        .heightIn(min = 38.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(opt.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (on) cs.onPrimary else cs.onSurface, modifier = Modifier.weight(1f))
                                        if (on) Icon(AppIcons.CheckCircle, null, Modifier.size(18.dp), tint = cs.onPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsHeader("Accent color")
                MetroSurface(shape = RoundedCornerShape(4.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Choose your accent color", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MetroAccent.entries.forEach { a ->
                                val on = vm.accentName == a.name
                                val border = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(a.color)
                                        .border(if (on) 2.dp else 1.dp, border, RoundedCornerShape(2.dp))
                                        .clickable { vm.setAccent(a.name) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (on) Icon(AppIcons.Check, contentDescription = a.label, tint = a.color.contrastOn(), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(vm.accent.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsHeader("Update checks")
                SettingsCard {
                    SettingsSwitchRow(AppIcons.Bell, "Background check", "Get notified about new OTAs", vm.bgEnabled) {
                        vm.changeBgEnabled(it)
                        if (it && Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    SettingsDivider()
                    IntervalRow(vm.bgMinutes, enabled = vm.bgEnabled) { vm.changeBgMinutes(it) }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsHeader("About")
                SettingsCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            AppLogo(48.dp)
                            Column(Modifier.weight(1f)) {
                                val err = vm.updateCheckMsg?.takeIf { !vm.updateCheckOk }
                                Text("OnePlus Updater", fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Version ${com.oneplus13rgroup.oneplusupdater.BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                Text(err ?: lastCheckedText(vm.appLastChecked), fontSize = 13.sp, lineHeight = 17.sp,
                                    maxLines = if (err != null) 2 else 1, overflow = TextOverflow.Ellipsis,
                                    color = if (err != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(1f)) {
                                when {
                                    vm.appNewerVersion != null -> StatusChip("v${vm.appNewerVersion} available", ok = false)
                                    vm.updateCheckOk -> StatusChip("Up to date", ok = true)
                                }
                            }
                            FilledTonalButton(onClick = { vm.checkAppUpdate() }, enabled = !vm.checkingApp, shape = RoundedCornerShape(4.dp), modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp)) {
                                if (vm.checkingApp) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Icon(AppIcons.Refresh, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (vm.checkingApp) "Checking…" else "Check now", fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsHeader("Links")
                SettingsCard {
                    LinkRow(AppIcons.PersonOutline, "Original developer", "WajahatNaeem056", false) { vm.openDeveloper() }
                    LinkRow(AppIcons.GitHub, "Source code", "GitHub · OnePlus_Updater", true) { vm.openSource() }
                    LinkRow(AppIcons.Telegram, "Telegram", "@JerryTweaks", true) { vm.openTelegram() }
                }
            }
        }
    }
}

/** Small accent label above each Settings group. */
@Composable
private fun SettingsHeader(text: String) {
    MetroSectionLabel(text, Modifier.padding(start = 4.dp, top = 8.dp))
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    MetroSurface(shape = RoundedCornerShape(4.dp)) {
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

/** Icon, title + subtitle and a switch; the whole row toggles. Dimmed when the group is off. */
@Composable
private fun SettingsSwitchRow(icon: ImageVector, title: String, sub: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val alpha = if (enabled) 1f else 0.45f
    Row(Modifier.fillMaxWidth()
        .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
        .padding(horizontal = 16.dp, vertical = 14.dp).alpha(alpha),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MetroSwitch(checked = checked, enabled = enabled)
    }
}

private fun intervalLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes minutes"
    minutes == 60 -> "1 hour"
    else -> "${minutes / 60} hours"
}

/** "Check every" row: opens the same rounded menu style as the Android version picker. */
@Composable
private fun IntervalRow(minutes: Int, enabled: Boolean, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled) { open = true }
        .padding(horizontal = 16.dp, vertical = 14.dp).alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(AppIcons.Schedule, null, Modifier.size(22.dp), tint = cs.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Check every", fontSize = 16.sp, maxLines = 1)
            Text(intervalLabel(minutes), fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
        }
        // The menu is anchored at the chevron so it opens on the right, under the row.
        Box {
            Icon(if (open) AppIcons.ExpandLess else AppIcons.ExpandMore, null, Modifier.size(22.dp), tint = cs.onSurfaceVariant)
            DropdownMenu(
                expanded = open, onDismissRequest = { open = false },
                modifier = Modifier.width(168.dp), offset = DpOffset(0.dp, 8.dp),
                shape = RoundedCornerShape(4.dp), containerColor = cs.surfaceContainerHigh,
                border = BorderStroke(1.dp, cs.outlineVariant), shadowElevation = 0.dp,
            ) {
                UpdateScheduler.choices.forEach { m ->
                    val on = m == minutes
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (on) cs.primary else Color.Transparent)
                        .selectable(selected = on, role = Role.RadioButton) { open = false; onPick(m) }
                        .heightIn(min = 38.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(intervalLabel(m), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) cs.onPrimary else cs.onSurface, modifier = Modifier.weight(1f))
                        if (on) Icon(AppIcons.CheckCircle, null, Modifier.size(18.dp), tint = cs.onPrimary)
                    }
                }
            }
        }
    }
}

/** Result of the real app-update check: green "Up to date" or a red "vX available" tile. Hidden until a check answers. */
@Composable
private fun StatusChip(text: String, ok: Boolean) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    val bg = if (!ok) cs.primary else if (dark) Color(0xFF1E3324) else Color(0xFFDDF3E2)
    val fg = if (!ok) cs.onPrimary else if (dark) Color(0xFFA6E3B5) else Color(0xFF1B5E2E)
    Row(Modifier.clip(RoundedCornerShape(2.dp)).background(bg).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(if (ok) AppIcons.Check else AppIcons.UpdateAvailable, null, Modifier.size(14.dp), tint = fg)
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
    }
}

/** "Last checked today, 8:42 AM" / "Last checked 5 Dec, 8:42 AM" / "Not checked yet". */
private fun lastCheckedText(millis: Long): String {
    if (millis <= 0L) return "Not checked yet"
    val then = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    val now = java.util.Calendar.getInstance()
    val time = java.text.SimpleDateFormat("h:mm a", java.util.Locale.ENGLISH).format(then.time)
    val sameDay = then.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR) &&
        then.get(java.util.Calendar.DAY_OF_YEAR) == now.get(java.util.Calendar.DAY_OF_YEAR)
    return if (sameDay) "Checked today, $time"
    else "Checked ${java.text.SimpleDateFormat("d MMM", java.util.Locale.ENGLISH).format(then.time)}, $time"
}

/** The app mark: a flat accent tile with the white progress ring and download arrow. */
@Composable
private fun AppLogo(size: androidx.compose.ui.unit.Dp) {
    val accent = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(Modifier.size(size).clip(RoundedCornerShape(4.dp)).background(accent)) {
        val w = this.size.width
        val k = w / 72f
        drawArc(Color.White, startAngle = -70f, sweepAngle = 320f, useCenter = false,
            topLeft = Offset(12f * k, 12f * k), size = Size(48f * k, 48f * k), style = Stroke(width = 6f * k, cap = StrokeCap.Round))
        val arrow = Path().apply {
            moveTo(33f * k, 20f * k); lineTo(39f * k, 20f * k); lineTo(39f * k, 36f * k); lineTo(46f * k, 36f * k)
            lineTo(36f * k, 47f * k); lineTo(26f * k, 36f * k); lineTo(33f * k, 36f * k); close()
        }
        drawPath(arrow, Color.White)
    }
}

@Composable
internal fun LinkRow(icon: ImageVector, title: String, sub: String, divider: Boolean, onClick: () -> Unit) {
    if (divider) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 16.sp, maxLines = 1)
            Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(AppIcons.OpenOutward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ThemeOption(name: String, on: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.weight(1f).clip(RoundedCornerShape(4.dp))
            .background(if (on) cs.primary else Color.Transparent)
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.uppercase(),
            color = if (on) cs.onPrimary else cs.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
        )
    }
}

// =================================================================================================
// Shared cards
// =================================================================================================
@Composable
private fun InfoLine(text: String, maxLines: Int = 1) {
    Text(text, fontSize = 12.sp, lineHeight = 17.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun LinkSection(vm: OtaViewModel, pkg: OtaPackage, other: Boolean, ctx: android.content.Context) {
    val status = if (vm.linkFor == pkg.url) vm.linkStatus else LinkStatus.Idle
    val shown = (status as? LinkStatus.Live)?.finalUrl ?: pkg.url

    Text("Download link", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(shown, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(4.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp))
        FilledTonalButton(onClick = { vm.copyFreshLink(pkg, other) { LinkTools.copy(ctx, "Fresh link", it) } },
            enabled = status != LinkStatus.Checking, shape = RoundedCornerShape(4.dp),
            contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.height(48.dp)) {
            Icon(AppIcons.Copy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
            Text(if (status == LinkStatus.Checking) "…" else "Copy")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        pkg.fileName.takeIf { !it.equals("downloadCheck", ignoreCase = true) }?.let { InfoLine("File name: $it") }
        pkg.md5?.let { InfoLine("MD5: $it") }
        InfoLine("Source: ${pkg.source.label} · Link may expire in 15–30 minutes. Tap Check again for a fresh one.", maxLines = 3)
    }
}

@Composable
internal fun Chip(text: String, onAccent: Boolean = false) {
    val bg = if (onAccent) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = if (onAccent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(shape = RoundedCornerShape(3.dp), color = bg, contentColor = fg) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

private fun agoLabel(at: Long, now: Long): String {
    val sec = ((now - at) / 1000).coerceAtLeast(0)
    return when {
        sec < 60 -> "Checked just now"
        sec < 3600 -> "Checked ${sec / 60} min ago"
        else -> "Checked ${sec / 3600} h ago"
    }
}

/** Changelog text: heading lines (## or a short line without end punctuation) become bold titles, the rest is body text. */
@Composable
internal fun ChangelogBody(text: String) {
    val lines = text.lines().map { it.trim() }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lines.forEachIndexed { i, raw ->
            val line = raw.trimStart('#').trim()
            if (line.isBlank()) { if (raw.isBlank()) Spacer(Modifier.height(4.dp)); return@forEachIndexed }
            val next = lines.drop(i + 1).firstOrNull { it.isNotBlank() }
            val isTitle = raw.startsWith("#") || (line.length <= 40 && line.last() !in ".:;,!" &&
                !line.startsWith("•") && !line.startsWith("-") && next != null)
            if (isTitle) Text(line, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = if (i > 0) 10.dp else 0.dp))
            else Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Card with a title row + chevron; the body shows only when opened. */
@Composable
private fun FoldCard(title: String, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().metroTile(RoundedCornerShape(4.dp))) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Icon(if (open) AppIcons.ExpandLess else AppIcons.ExpandMore, null, Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) { content() }
    }
}

internal enum class UpdateState { UpToDate, Available, Unknown }

/** First number group of a version like CPH2691_17.0.0.105(EX01C30P01) -> [17, 0, 0, 105]. The "(EX01...)" tail is ignored. */
private fun versionCore(v: String): List<Long> =
    Regex("\\d+").findAll(v.substringAfter('_').substringBefore('(')).map { it.value.toLongOrNull() ?: 0L }.toList()

/** Is the newest full package newer than what this phone runs? Unknown when either side has no readable version. */
internal fun updateState(dev: DeviceInfo, pkg: OtaPackage): UpdateState {
    if (pkg.otaVersion?.equals(dev.otaVersion, ignoreCase = true) == true) return UpdateState.UpToDate
    val cur = versionCore(dev.fullOsVersion.ifBlank { dev.displayVersion })
    val new = versionCore(pkg.version)
    if (cur.isEmpty() || new.isEmpty()) return UpdateState.Unknown
    for (i in 0 until maxOf(cur.size, new.size)) {
        val c = cur.getOrElse(i) { 0L }; val n = new.getOrElse(i) { 0L }
        if (n != c) return if (n > c) UpdateState.Available else UpdateState.UpToDate
    }
    return UpdateState.UpToDate
}

@Composable
private fun CheckingIndicator() {
    val steps = remember { listOf("Contacting the update server…", "Checking the backup server…", "Comparing versions…", "Almost there…") }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1800); if (step < steps.lastIndex) step++ } }
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CircularProgressIndicator(Modifier.size(56.dp), strokeWidth = 5.dp)
        Text("Searching across servers and versions…", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Crossfade(step, label = "checkStep") {
            Text(steps[it], style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun CheckCard(vm: OtaViewModel, state: CheckUi, other: Boolean, checkedAt: Long, isCn: Boolean = false, current: DeviceInfo? = null, dl: DlState = DlState.Idle, onDownload: (OtaPackage) -> Unit) {
    val ctx = LocalContext.current
    when (state) {
        CheckUi.Idle -> {}
        CheckUi.Loading -> CheckingIndicator()
        is CheckUi.Result -> when (val r = state.r) {
            is CheckResult.Found -> {
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(checkedAt) { now = System.currentTimeMillis(); while (true) { delay(20_000); now = System.currentTimeMillis() } }
                val us = if (other || current == null) UpdateState.Unknown else updateState(current, r.pkg)
                val green = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF4CDE8A) else Color(0xFF00A35C)
                val headColor = if (us == UpdateState.UpToDate) green else MaterialTheme.colorScheme.primary
                val headText = when (us) {
                    UpdateState.UpToDate -> "Your system is up to date"
                    UpdateState.Available -> "New update found"
                    UpdateState.Unknown -> "Update found"
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Status line: plain row, no box
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (us == UpdateState.UpToDate) AppIcons.CheckCircle else AppIcons.UpdateAvailable, null, Modifier.size(22.dp), tint = headColor)
                        Spacer(Modifier.width(10.dp))
                        Text(headText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            color = headColor, modifier = Modifier.weight(1f))
                        if (checkedAt > 0) Text(agoLabel(checkedAt, now), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // Latest package card (version, chips, download)
                    MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
                        Column(Modifier.padding(18.dp)) {
                            Text(r.pkg.version, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            FlowRow(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip(fmt(r.pkg.sizeBytes))
                                Chip(when (r.pkg.source) {
                                    SourceType.OXYGEN_UPDATER -> "Backup"
                                    SourceType.OPLUS_EARLY -> "Official · Early Access" // v6 taste channel: may be staged, not yet for everyone
                                    else -> "Official"
                                })
                                r.pkg.securityPatch?.let { Chip("Patch $it") }
                                vm.arbText[r.pkg.version]?.let { Chip(it) }
                            }
                            if (dl.isFor(r.pkg)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { DownloadBody(vm, dl) }
                            } else Button(onClick = { onDownload(r.pkg) }, shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                Icon(AppIcons.Download, null, Modifier.size(22.dp)); Spacer(Modifier.width(8.dp))
                                Text("Download")
                            }
                        }
                    }
                    // Download link card
                    MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { LinkSection(vm, r.pkg, other, ctx) }
                    }
                    r.pkg.changelog?.let { cl -> FoldCard("Changelog") { ChangelogBody(cl) } }
                    // Official changelog page is mostly Chinese, so only CN builds get the button. IN/EU/Global use the backup-server changelog above.
                    r.pkg.changelogUrl?.takeIf { isCn }?.let { u ->
                        OutlinedButton(onClick = { LinkTools.openWith(ctx, u) }, shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Open official changelog")
                        }
                    }
                    if (r.notes.isNotEmpty()) FoldCard("Source log") {
                        Text(r.notes.joinToString("\n") { "• $it" }, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            is CheckResult.NoPackage, is CheckResult.Failed -> {
                val notes = if (r is CheckResult.NoPackage) r.notes else (r as CheckResult.Failed).notes
                MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (r is CheckResult.NoPackage) "No full package found" else "All sources failed",
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        OutlinedButton(onClick = vm::copyRawResponse, shape = RoundedCornerShape(4.dp)) { Text("Copy raw server response") }
                    }
                }
            }
        }
    }
}

/** Latest = the normal newest-update check; picking an Android version lists older builds of it. */
@Composable
internal fun AndroidChips(builds: List<DanielRelease>, selected: Int?, onPick: (Int?) -> Unit) {
    val versions = builds.mapNotNull { it.android }.distinct().sortedDescending()
    if (versions.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    fun label(v: Int?) = if (v == null) "Latest" else "Android $v"
    Surface(onClick = { open = true }, modifier = Modifier.fillMaxWidth().metroTile(RoundedCornerShape(4.dp)), shape = RoundedCornerShape(4.dp),
        color = Color.Transparent) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Update version", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            // The menu is anchored here so it opens under the value on the right.
            Box {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label(selected), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                    Icon(if (open) AppIcons.ExpandLess else AppIcons.ExpandMore, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                }
                val cs = MaterialTheme.colorScheme
                DropdownMenu(
                    expanded = open, onDismissRequest = { open = false },
                    modifier = Modifier.width(168.dp), offset = DpOffset(0.dp, 8.dp),
                    shape = RoundedCornerShape(4.dp), containerColor = cs.surfaceContainerHigh,
                    border = BorderStroke(1.dp, cs.outlineVariant), shadowElevation = 0.dp,
                ) {
                    (listOf<Int?>(null) + versions).forEach { v ->
                        val on = v == selected
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (on) cs.primary else Color.Transparent)
                            .selectable(selected = on, role = Role.RadioButton) { open = false; onPick(v) }
                            .heightIn(min = 38.dp).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(label(v), style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (on) cs.onPrimary else cs.onSurface, modifier = Modifier.weight(1f))
                            if (on) Icon(AppIcons.CheckCircle, null, Modifier.size(18.dp), tint = cs.onPrimary)
                        }
                    }
                }
            }
        }
    }
}

/** Builds of the chosen Android version as a compact list; tapping a row opens its details (size, dates, source, ARB, download). Links are copied as listed (no re-check, which would swap in the newest build). */
@Composable
internal fun OldBuildsCard(vm: OtaViewModel, builds: List<DanielRelease>, selected: Int?, dl: DlState, onDownload: (OtaPackage) -> Unit) {
    val ctx = LocalContext.current
    val shown = builds.filter { it.android == selected }
    var open by remember(selected) { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme
    // ARB of every listed build, one after another (each one range-reads its OTA, so not all at once).
    LaunchedEffect(shown.map { it.version }) { shown.forEach { vm.checkArbAwait(it.toPackage()) } }
    MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            if (shown.isEmpty()) Text("No Android $selected builds listed for this device", color = cs.onSurfaceVariant, modifier = Modifier.padding(18.dp))
            shown.forEachIndexed { i, r ->
                val pkg = r.toPackage()
                val isOpen = open == r.version
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = cs.outlineVariant.copy(alpha = 0.4f))
                Row(Modifier.fillMaxWidth().clickable { open = if (isOpen) null else r.version }
                    .padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(r.version, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Icon(if (isOpen) AppIcons.ExpandLess else AppIcons.ExpandMore, null, Modifier.size(22.dp), tint = cs.onSurfaceVariant)
                }
                if (isOpen) {
                    Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (r.sizeBytes > 0 && !dl.isFor(pkg)) Chip(fmt(r.sizeBytes))
                            r.securityPatch?.let { Chip("Patch $it") }
                            vm.arbText[r.version]?.let { Chip(it) }
                        }
                        if (dl.isFor(pkg)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { DownloadBody(vm, dl) }
                        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onDownload(pkg) }, shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(AppIcons.Download, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                                Text("Download")
                            }
                            FilledTonalButton(onClick = { vm.copyOldLink(r.url) { LinkTools.copy(ctx, "Link", it) } }, shape = RoundedCornerShape(4.dp), modifier = Modifier.height(48.dp)) {
                                Icon(AppIcons.Copy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                Text("Copy")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DownloadCard(vm: OtaViewModel, s: DlState) {
    if (s is DlState.Idle) return
    MetroCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { DownloadBody(vm, s) }
    }
}

internal fun CheckUi.foundPkg(): OtaPackage? = ((this as? CheckUi.Result)?.r as? CheckResult.Found)?.pkg

internal fun DlState.pkgOrNull(): OtaPackage? = when (this) {
    is DlState.Active -> pkg
    is DlState.Paused -> pkg
    is DlState.Failed -> pkg
    is DlState.Verifying -> pkg
    is DlState.Done -> pkg
    DlState.Idle -> null
}

internal fun DlState.isFor(pkg: OtaPackage) = pkgOrNull()?.version == pkg.version

/** Download progress / result: shown inside the result card, or alone in its own card when no matching result is on screen. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.DownloadBody(vm: OtaViewModel, s: DlState) {
            when (s) {
                is DlState.Active -> {
                    val cs = MaterialTheme.colorScheme
                    val pct = if (s.total > 0) (s.done * 100.0 / s.total).coerceIn(0.0, 100.0) else -1.0
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Text(if (pct >= 0) (if (pct < 1) "%.2f%%" else "%.1f%%").format(pct) else "Downloading…",
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
                        etaText(s.done, s.total, s.bps)?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        }
                    }
                    Progress(s.done, s.total)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${fmt(s.done)} of ${fmt(s.total)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        Text(if (s.bps > 0) "%.1f MB/s".format(s.bps / 1048576.0) else "…", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Text("Saves to Downloads/OnePlus Updater", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                    s.note?.let { Text(it, color = cs.tertiary) }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(onClick = vm::pause, shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text("Pause") }
                        TextButton(onClick = vm::cancel, modifier = Modifier.height(48.dp)) { Text("Cancel", color = cs.error) }
                    }
                }
                is DlState.Paused -> {
                    val cs = MaterialTheme.colorScheme
                    val pct = if (s.total > 0) (s.done * 100.0 / s.total).coerceIn(0.0, 100.0) else -1.0
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Text(if (pct >= 0) (if (pct < 1) "%.2f%%" else "%.1f%%").format(pct) else "Paused",
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
                        Text("Paused", style = MaterialTheme.typography.bodyMedium, color = cs.tertiary)
                    }
                    Progress(s.done, s.total, color = cs.tertiary)
                    Text("${fmt(s.done)} of ${fmt(s.total)} saved · ${s.reason}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text("Saves to Downloads/OnePlus Updater", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = vm::resume, shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text("Resume") }
                        TextButton(onClick = vm::cancel, modifier = Modifier.height(48.dp)) { Text("Cancel", color = cs.error) }
                    }
                }
                is DlState.Failed -> {
                    Text(s.pkg.fileName, style = MaterialTheme.typography.titleSmall)
                    if (s.done > 0) Progress(s.done, s.total)
                    Text(s.message, color = MaterialTheme.colorScheme.error)
                    if (s.done > 0) Text("${fmt(s.done)} is saved. Retry continues from there.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { if (s.done > 0) vm.resume() else vm.restart(s.pkg) }, shape = RoundedCornerShape(4.dp)) { Text("Retry") }
                        OutlinedButton(onClick = vm::cancel, shape = RoundedCornerShape(4.dp)) { Text("Cancel") }
                    }
                }
                is DlState.Verifying -> {
                    Text("Verifying MD5…")
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                is DlState.Done -> {
                    val ctx = LocalContext.current
                    val green = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF4CDE8A) else Color(0xFF00A35C)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.CheckCircle, null, Modifier.size(22.dp), tint = green)
                        Spacer(Modifier.width(8.dp))
                        Text("Download complete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = green)
                    }
                    Text(when (s.md5Ok) { true -> "MD5 verified"; false -> "MD5 mismatch"; null -> "No MD5 available" } +
                        if (s.exported) " · Downloads/OnePlus Updater" else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (s.exported) {
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                runCatching {
                                    ctx.startActivity(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }, shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(AppIcons.Folder, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                                Text("Open Downloads")
                            }
                            FilledTonalButton(onClick = { LinkTools.copy(ctx, "Path", s.path) }, shape = RoundedCornerShape(4.dp), modifier = Modifier.height(48.dp)) {
                                Icon(AppIcons.Copy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                Text("Path")
                            }
                        }
                    } else {
                        Text(s.path, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { vm.exportToDownloads(s.path) }, shape = RoundedCornerShape(4.dp)) { Text("Save to Downloads") }
                    }
                }
                DlState.Idle -> {}
            }
}

internal fun etaText(done: Long, total: Long, bps: Long): String? {
    if (total <= 0 || bps <= 0 || done >= total) return null
    val secs = (total - done) / bps
    val h = secs / 3600
    val m = (secs % 3600) / 60
    return when {
        h > 0 && m > 0 -> "about ${h}h ${m}m left"
        h > 0 -> "about ${h}h left"
        m > 0 -> "about ${m}m left"
        else -> "less than a minute left"
    }
}

@Composable
private fun Progress(done: Long, total: Long, color: Color = MaterialTheme.colorScheme.primary) {
    val m = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(2.dp))
    if (total > 0) LinearProgressIndicator(progress = { (done.toFloat() / total).coerceIn(0f, 1f) }, modifier = m,
        color = color, gapSize = 0.dp, drawStopIndicator = {})
    else LinearProgressIndicator(m, color = color)
}

/** One line of the device card: round icon on the left, small label above the value. */
@Composable
private fun DeviceInfoRow(icon: ImageVector, label: String, value: String, mono: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontFamily = if (mono) FontFamily.Monospace else null, fontSize = if (mono) 13.sp else 14.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
        }
    }
}
