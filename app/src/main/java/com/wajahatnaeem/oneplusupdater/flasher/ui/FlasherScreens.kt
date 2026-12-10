@file:OptIn(ExperimentalMaterial3Api::class)

package com.wajahatnaeem.oneplusupdater.flasher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wajahatnaeem.oneplusupdater.R
import com.wajahatnaeem.oneplusupdater.flasher.Str
import com.wajahatnaeem.oneplusupdater.flasher.data.LocalEngine
import com.wajahatnaeem.oneplusupdater.flasher.data.LocalExport
import com.wajahatnaeem.oneplusupdater.flasher.data.LocalInbox
import com.wajahatnaeem.oneplusupdater.flasher.data.MainViewModel
import com.wajahatnaeem.oneplusupdater.flasher.data.NativeTools
import com.wajahatnaeem.oneplusupdater.flasher.data.Phase
import com.wajahatnaeem.oneplusupdater.flasher.data.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ───────────────────────── Navigation state (embedded in OnePlus Updater) ─────────────────────────

internal enum class Push { None, Kind, Region, Storage }

/** Flasher Builder's own screen state; kept when the tab changes. */
class FlasherNav {
    internal var push by mutableStateOf(Push.None)
    internal var showDevices by mutableStateOf(false)
    internal var sheetDismissed by mutableStateOf(false)
    var sourceMode by mutableStateOf(0)   // 0: link, 1: file
}

@Composable
fun rememberFlasherNav(): FlasherNav = remember { FlasherNav() }

/** Page: 0 = Build, 1 = Log. The title and the Build | Log switch are the same on both. */
@Composable
fun FlasherPage(vm: MainViewModel, nav: FlasherNav, page: Int, onPage: (Int) -> Unit, dark: Boolean?) {
    // Build/Log pages use the app's own Material 3 colours (AMOLED/Dark/Light/dynamic); only the title and
    // the pill switches keep the original Flasher look (they read LocalIosPalette directly).
    val appScheme = MaterialTheme.colorScheme
    val appType = MaterialTheme.typography
    FlasherTheme(dark = dark) {
      MaterialTheme(colorScheme = appScheme, typography = appType) {
       // FlasherTheme's text style carries a fixed colour; MaterialTheme only merges into it, so reset it here,
       // otherwise every Text (button labels too) is forced to that colour.
       CompositionLocalProvider(LocalContentColor provides appScheme.onSurface, LocalTextStyle provides appType.bodyLarge) {
        Box(Modifier.fillMaxSize().background(appScheme.surface)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 180.dp),
            ) {
                LargeTitle(stringResource(R.string.flasher_app_name))
                SegmentedRow(
                    listOf(stringResource(R.string.tab_build) to "build", stringResource(R.string.log_title) to "log"),
                    if (page == 0) "build" else "log",
                ) { onPage(if (it == "build") 0 else 1) }
                Spacer(Modifier.height(14.dp))
                if (page == 0) BuildTabContent(
                    vm, nav, onOpenKind = { nav.push = Push.Kind }, onOpenRegion = { nav.push = Push.Region },
                    onOpenDevices = { nav.showDevices = true },
                ) else LogTabContent(vm)
            }
        }
       }
      }
    }
}

/** Full-screen pages (device picker, kind/region, build page, alerts). Called from Root so they draw above the bottom bar. */
@Composable
fun FlasherOverlays(vm: MainViewModel, nav: FlasherNav, visible: Boolean, dark: Boolean?) {
    val ui by vm.ui.collectAsState()

    LaunchedEffect(ui.phase) { if (ui.phase == Phase.Running) nav.sheetDismissed = false }
    // Extracted images / the moved OTA file change on disk; the list is re-read from disk on every state change.
    LaunchedEffect(ui.phase) { vm.refreshStaged() }

    if (!visible) return
    BackHandler(enabled = nav.push != Push.None || nav.showDevices) {
        if (nav.push != Push.None) nav.push = Push.None else nav.showDevices = false
    }

    val appBackground = MaterialTheme.colorScheme.surface // read before FlasherTheme replaces it
    val appScheme = MaterialTheme.colorScheme
    val appType = MaterialTheme.typography
    FlasherTheme(dark = dark) {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = nav.push != Push.None,
                enter = slideInHorizontally(initialOffsetX = { it }),
                exit = slideOutHorizontally(targetOffsetX = { it }),
            ) {
                AppMaterial(appScheme, appType) { when (nav.push) {
                    Push.Storage -> StorageScreen(vm, onBack = { nav.push = Push.None })
                    Push.Kind -> OptionPushScreen(
                        title = stringResource(R.string.field_kind),
                        options = vm.currentDevice?.types?.map { it.kind }.orEmpty(),
                        current = vm.form.kind, onBack = { nav.push = Push.None },
                    ) { vm.selectKind(it); nav.push = Push.None }
                    Push.Region -> OptionPushScreen(
                        title = stringResource(R.string.field_region),
                        options = vm.currentType?.regions?.map { it.region }.orEmpty(),
                        current = vm.form.region,
                        labelFor = { regionLabel(it) }, onBack = { nav.push = Push.None },
                    ) { vm.selectRegion(it); nav.push = Push.None }
                    Push.None -> {}
                } }
            }

            AnimatedVisibility(
                visible = nav.showDevices,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
            ) { AppMaterial(appScheme, appType) { DeviceSheet(vm, onClose = { nav.showDevices = false }) } }

            val showBuildSheet = (ui.busy && ui.isBuild) || (ui.phase == Phase.Done && !nav.sheetDismissed)
            AnimatedVisibility(
                visible = showBuildSheet,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
            ) { BuildSheet(ui, vm.form.device, regionLabel(vm.form.region), appBackground, onCancel = vm::cancel, onClose = { nav.sheetDismissed = true }) }

            vm.stageProgress?.let { p ->
                CopyProgressCard(p, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))
            }

            if (ui.phase == Phase.Failed) MissingInfoAlert(ui.message, onDismiss = vm::dismissError)
            else vm.stageError?.let { MissingInfoAlert(it, onDismiss = vm::clearStageError) }
        }
    }
}
// ───────────────────────── Shared components ─────────────────────────

@Composable
private fun LargeTitle(text: String) {
    Text(text, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 14.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 34.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SectionHeader(text: String) {
    val pal = LocalIosPalette.current
    Text(text, modifier = Modifier.padding(start = 16.dp, top = 26.dp, bottom = 7.dp), fontSize = 13.sp, color = pal.mute)
}

@Composable
private fun IosCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalIosPalette.current
    Surface(shape = RoundedCornerShape(22.dp), color = pal.card, modifier = modifier.fillMaxWidth()) {
        Column(content = content)
    }
}

@Composable
private fun IosRow(
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    title: String,
    trailingText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    titleColor: Color = LocalIosPalette.current.ink,
) {
    val pal = LocalIosPalette.current
    var base = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    if (onClick != null) base = base.clickable(onClick = onClick)
    Row(base.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        leading?.invoke()
        Text(title, modifier = Modifier.weight(1f), color = titleColor, fontSize = 17.sp)
        trailingText?.let { Text(it, color = pal.mute) }
        trailing?.invoke()
        if (showChevron) Icon(FlasherIcons.ChevronRight, null, tint = pal.mute.copy(alpha = .6f))
    }
}

/** iOS-style 30×30 coloured rounded badge for the icons at the start of rows (Kind, Region…). */
@Composable
private fun IconBadge(color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
    }
}

/** Lays rows out in a card with thin dividers between them (no line before the first or after the last row). */
@Composable
private fun <T> IosRows(items: List<T>, row: @Composable (T) -> Unit) {
    val pal = LocalIosPalette.current
    IosCard {
        items.forEachIndexed { i, item ->
            row(item)
            if (i != items.lastIndex) HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp, color = pal.sep)
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = LocalIosPalette.current.ink, fontSize = 17.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SegmentedRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    // Same pill shape as the original Flasher Builder, coloured from the app's Material 3 theme.
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(99.dp)).background(cs.surfaceContainerHigh).padding(3.dp)) {
        options.forEach { (label, value) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (on) cs.secondaryContainer else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (on) cs.onSecondaryContainer else cs.onSurfaceVariant) }
        }
    }
}

/** Row-style, single-line, borderless text field (long links don't grow, they scroll horizontally). */
@Composable
private fun RowTextField(value: String, onValue: (String) -> Unit, placeholder: String = "") {
    val pal = LocalIosPalette.current
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, color = pal.mute, fontSize = 17.sp)
        BasicTextField(
            value = value, onValueChange = onValue, singleLine = true,
            textStyle = LocalTextStyle.current.copy(color = pal.ink, fontSize = 17.sp),
            cursorBrush = SolidColor(pal.blue),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PillButton(
    text: String, modifier: Modifier = Modifier, enabled: Boolean = true,
    color: Color = LocalIosPalette.current.blue, textColor: Color = LocalIosPalette.current.onBlue,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(99.dp), color = color, modifier = modifier.fillMaxWidth().height(52.dp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text, color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        }
    }
}

// ───────────────────────── Material 3 parts (Build / Log pages) ─────────────────────────

@Composable
private fun M3Header(text: String) {
    Text(text, modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun M3Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(content = content)
    }
}

@Composable
private fun M3Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))

@Composable
private fun M3Row(
    title: String,
    supporting: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: (() -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    chevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    var m = Modifier.fillMaxWidth().heightIn(min = 64.dp)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Row(m.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        icon?.let { Icon(it, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(24.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            supporting?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
        }
        trailing?.invoke()
        if (chevron) Icon(FlasherIcons.ChevronRight, null, tint = cs.onSurfaceVariant)
    }
}

@Composable
private fun M3LinkField(label: String, value: String, onValue: (String) -> Unit) {
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    OutlinedTextField(
        value = value, onValueChange = onValue, singleLine = true,
        label = { Text(label) }, placeholder = { Text("https://") },
        leadingIcon = { Icon(FlasherIcons.Link, null) },
        trailingIcon = {
            // One icon only, follows the field live: empty -> Paste, has text -> Clear (X).
            if (value.isEmpty()) {
                IconButton(onClick = { clip.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let(onValue) }) { Icon(FlasherIcons.Paste, "Paste") }
            } else {
                IconButton(onClick = { onValue("") }) { Icon(FlasherIcons.Close, "Clear") }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(),
    )
}

// Same units as the Extract tab (1024-based, with KB/B for small files), so the sizes match.
private fun sizeLabel(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun regionLabel(code: String): String = when (code) {
    "GLO" -> stringResource(R.string.region_glo)
    "EU" -> stringResource(R.string.region_eu)
    "IN" -> stringResource(R.string.region_in)
    "NA" -> stringResource(R.string.region_na)
    "CN" -> stringResource(R.string.region_cn)
    "APC" -> stringResource(R.string.region_apc)
    "ID" -> stringResource(R.string.region_id)
    "JP" -> stringResource(R.string.region_jp)
    "MX" -> stringResource(R.string.region_mx)
    "MY" -> stringResource(R.string.region_my)
    "SG" -> stringResource(R.string.region_sg)
    "TH" -> stringResource(R.string.region_th)
    "TW" -> stringResource(R.string.region_tw)
    "VN" -> stringResource(R.string.region_vn)
    else -> code
}

// ───────────────────────── Build tab ─────────────────────────

@Composable
private fun BuildTabContent(vm: MainViewModel, nav: FlasherNav, onOpenKind: () -> Unit, onOpenRegion: () -> Unit, onOpenDevices: () -> Unit) {
    val pal = LocalIosPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val form = vm.form
    val scan by vm.scan.collectAsState()
    var sourceMode by nav::sourceMode   // 0: link, 1: file
    val cs = MaterialTheme.colorScheme
    val ui by vm.ui.collectAsState()
    var freeGb by remember { mutableStateOf(0.0) }
    var totalGb by remember { mutableStateOf(0.0) }
    var wsBytes by remember { mutableStateOf(0L) }
    var probes by remember { mutableStateOf<List<NativeTools.Probe>?>(null) }
    // Re-read after every build/phase change and after clearing.
    LaunchedEffect(ui.phase, vm.otaFile, vm.baseFile, vm.images.size, nav.push) {
        withContext(Dispatchers.IO) {
            freeGb = LocalEngine.freeBytes(ctx) / 1e9
            totalGb = android.os.StatFs(LocalEngine.workspace(ctx).path).totalBytes / 1e9
            wsBytes = LocalEngine.workspaceBytes(ctx)
        }
    }

    val otaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) vm.stageFile("OTA", u) }
    val basePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) vm.stageFile("BASE", u) }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) vm.pickImage(u) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.start() }

    SideTaskBanner(ui, onCancel = vm::cancel)

    M3Card {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(FlasherIcons.PhoneAndroid, null, tint = cs.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text("Device", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Text(form.device, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            }
            TextButton(onClick = onOpenDevices) { Text("Change") }
        }
    }

    M3Header(stringResource(R.string.package_header))
    M3Card {
        M3Row(stringResource(R.string.field_kind), form.kind, FlasherIcons.Build, onClick = onOpenKind, chevron = true)
        M3Divider()
        M3Row(stringResource(R.string.field_region), regionLabel(form.region), FlasherIcons.Public, onClick = onOpenRegion, chevron = true)
    }

    if (vm.needsAbl) {
        M3Header(stringResource(R.string.abl_question))
        SegmentedRow(listOf(stringResource(R.string.yes) to "yes", stringResource(R.string.no) to "no"), form.abl) { vm.saveForm(form.copy(abl = it)) }
    }

    M3Header(stringResource(R.string.source_header))
    SegmentedRow(
        listOf(stringResource(R.string.source_link) to "link", stringResource(R.string.source_file) to "file"),
        if (sourceMode == 0) "link" else "file",
    ) { sourceMode = if (it == "link") 0 else 1 }

    SourceBlock(stringResource(R.string.field_ota), sourceMode, form.otaUrl, { vm.saveForm(form.copy(otaUrl = it)) }, vm.otaFile, { otaPicker.launch(arrayOf("*/*")) }, { vm.clearStaged("OTA") })
    if (vm.needsBase) {
        SourceBlock(stringResource(R.string.field_base), sourceMode, form.baseOtaUrl, { vm.saveForm(form.copy(baseOtaUrl = it)) }, vm.baseFile, { basePicker.launch(arrayOf("*/*")) }, { vm.clearStaged("BASE") })
    }

    M3Header(stringResource(R.string.advanced_header))
    M3Card {
        M3Row(stringResource(R.string.img_toggle), icon = FlasherIcons.ImageEdit, onClick = { vm.updateChangeImage(!vm.changeImage) },
            trailing = { Switch(checked = vm.changeImage, onCheckedChange = vm::updateChangeImage, colors = androidx.compose.material3.SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest)) })
    }

    if (vm.changeImage) {
        Text(stringResource(R.string.img_hint), modifier = Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

        if (vm.images.isNotEmpty()) {
            M3Header(stringResource(R.string.img_replacing))
            M3Card {
                vm.images.forEachIndexed { i, img ->
                    if (i > 0) M3Divider()
                    M3Row("${img.name}.img", sizeLabel(img.bytes), FlasherIcons.Image,
                        trailing = { TextButton(onClick = { vm.removeImage(img.name) }) { Text(stringResource(R.string.remove), color = cs.error) } })
                }
            }
        }

        M3Header(stringResource(R.string.source_header) + " · " + stringResource(R.string.img_title_short))
        M3LinkField(stringResource(R.string.img_title_short), form.imageUrl) { vm.saveForm(form.copy(imageUrl = it)) }
        FilledTonalButton(onClick = vm::scanImages, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp), shape = RoundedCornerShape(24.dp)) {
            Text(stringResource(R.string.img_scan_btn))
        }

        scan?.let { list ->
            val offered = list.filter { it.name !in LocalInbox.BLOCKED }
            M3Header(stringResource(R.string.img_list_title))
            M3Card {
                offered.forEachIndexed { i, info ->
                    if (i > 0) M3Divider()
                    M3Row("${info.name}.img", sizeLabel(info.size), onClick = { vm.toggleImage(info.name) },
                        trailing = { Checkbox(checked = info.name in vm.selected, onCheckedChange = { vm.toggleImage(info.name) }) })
                }
            }
            if (vm.selected.isNotEmpty()) {
                Button(onClick = vm::extractSelected, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp), shape = RoundedCornerShape(26.dp)) {
                    Text(stringResource(R.string.img_extract_btn, vm.selected.size))
                }
            }
        }

        OutlinedButton(onClick = { imgPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp), shape = RoundedCornerShape(24.dp)) {
            Icon(FlasherIcons.FolderOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.img_pick_btn))
        }
    }

    M3Header(stringResource(R.string.storage_header))
    M3Card {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(FlasherIcons.Storage, null, tint = cs.onSurfaceVariant)
                Text(stringResource(R.string.free_label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text("%.1f GB".format(freeGb), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
            }
            if (totalGb > 0) {
                LinearProgressIndicator(
                    progress = { (1 - freeGb / totalGb).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                )
            }
        }
        M3Divider()
        M3Row(stringResource(R.string.clear_workspace_action), sizeLabel(wsBytes) + " used", FlasherIcons.DeleteSweep,
            onClick = { nav.push = Push.Storage }, chevron = true)
    }
    Text(stringResource(R.string.local_hint), modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

    M3Header(stringResource(R.string.diagnostics_header))
    M3Card {
        M3Row(stringResource(R.string.probe_btn), onClick = { scope.launch { probes = NativeTools.probe(ctx) } })
        probes?.forEach { r ->
            M3Divider()
            M3Row(
                r.name, supporting = if (r.ok) null else r.detail,
                titleColor = if (r.ok) cs.onSurface else cs.error,
                trailing = if (r.ok) ({ Text(stringResource(R.string.probe_running), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }) else null,
            )
        }
    }

    Spacer(Modifier.height(20.dp))
    Button(
        onClick = {
            if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else vm.start()
        },
        modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
    ) {
        Icon(FlasherIcons.Play, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.start_build))
    }
    Spacer(Modifier.height(40.dp))
}

@Composable
private fun SourceBlock(
    label: String, mode: Int, url: String, onUrl: (String) -> Unit,
    staged: LocalInbox.Staged?, onPick: () -> Unit, onClear: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Spacer(Modifier.height(14.dp))
    when {
        mode == 0 -> M3LinkField(label, url, onUrl)
        staged != null -> M3Card {
            M3Row(staged.name, sizeLabel(staged.bytes), FlasherIcons.Description,
                trailing = { TextButton(onClick = onClear) { Text(stringResource(R.string.remove), color = cs.error) } })
        }
        else -> M3Card { M3Row(stringResource(R.string.pick_zip), label, FlasherIcons.FolderOpen, onClick = onPick, chevron = true) }
    }
}

// ───────────────────────── Log tab ─────────────────────────

@Composable
private fun LogTabContent(vm: MainViewModel) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val log by vm.log.collectAsState()
    if (log.isEmpty()) {
        Text(stringResource(R.string.log_empty), modifier = Modifier.padding(start = 4.dp, top = 4.dp), color = cs.onSurfaceVariant, fontSize = 16.sp)
    } else {
        M3Card {
            Text(log.joinToString("\n"), modifier = Modifier.padding(16.dp), color = cs.onSurface, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = {
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("log", log.joinToString("\n")))
                Toast.makeText(ctx, ctx.getString(R.string.copied), Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp)) { Text(stringResource(R.string.copy_log)) }
            OutlinedButton(onClick = vm::clearLog, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp)) {
                Text(stringResource(R.string.clear_log), color = cs.error)
            }
        }
    }
    Spacer(Modifier.height(40.dp))
}

// ───────────────────────── Device picker (bottom sheet) ─────────────────────────

@Composable
private fun DeviceSheet(vm: MainViewModel, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val pal = LocalIosPalette.current
    var query by remember { mutableStateOf("") }
    var detecting by remember { mutableStateOf(false) }
    var detectMsg by remember { mutableStateOf<String?>(null) }
    val groups = remember(query) { vm.catalog.filter { it.name.contains(query, ignoreCase = true) }.groupBy { it.name.substringBefore(' ') } }
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.device_pick_title), Modifier.weight(1f), color = cs.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                TextButton(onClick = onClose) { Text(stringResource(R.string.close), color = cs.secondary) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                SearchField(query) { query = it }
                M3Header(stringResource(R.string.detect_header))
                M3Card {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .clickable {
                                if (!detecting) {
                                    detecting = true; detectMsg = null
                                    vm.detectDevice { info ->
                                        detecting = false
                                        if (info.matched != null) onClose()
                                        else detectMsg = Str.get(R.string.detect_none, info.marketName.ifEmpty { info.model }.ifEmpty { "?" })
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        IconBadge(pal.green, FlasherIcons.PhoneAndroid)
                        Text(stringResource(if (detecting) R.string.detecting else R.string.detect_device), style = MaterialTheme.typography.bodyLarge, color = cs.secondary, fontWeight = FontWeight.Medium)
                    }
                }
                detectMsg?.let { Text(it, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), color = cs.onSurfaceVariant, fontSize = 13.sp) }
                groups.forEach { (brand, devices) ->
                    M3Header(brand)
                    M3Card {
                        devices.forEachIndexed { i, d ->
                            if (i > 0) M3Divider()
                            M3Row(d.name, onClick = { vm.selectDevice(d.name); onClose() },
                                trailing = { if (d.name == vm.form.device) Icon(FlasherIcons.Check, null, tint = cs.secondary) })
                        }
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onValue: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value, onValueChange = onValue, singleLine = true,
        placeholder = { Text(stringResource(R.string.device_search)) },
        leadingIcon = { Icon(FlasherIcons.Search, null) },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = cs.outlineVariant, focusedBorderColor = cs.primary),
        modifier = Modifier.fillMaxWidth(),
    )
}

// ───────────────────────── Option pages (kind / region / language) ─────────────────────────

@Composable
private fun OptionPushScreen(
    title: String, options: List<String>, current: String, showCode: Boolean = false,
    labelFor: @Composable (String) -> String = { it }, onBack: () -> Unit, onSelect: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp).size(36.dp), shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = cs.surfaceContainer, contentColor = cs.onSurface)) {
                    Icon(FlasherIcons.ArrowBack, stringResource(R.string.back), Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                LargeTitle(title)
                M3Card {
                    options.forEachIndexed { i, opt ->
                        if (i > 0) M3Divider()
                        M3Row(labelFor(opt), onClick = { onSelect(opt) }, trailing = {
                            if (showCode) Text(opt, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
                            if (opt == current) Icon(FlasherIcons.Check, null, tint = cs.secondary)
                        })
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun StorageSizeRow(title: String, bytes: Long) {
    M3Row(title, trailing = {
        Text(sizeLabel(bytes), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    })
}

@Composable
private fun StorageScreen(vm: MainViewModel, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui by vm.ui.collectAsState()
    var usage by remember { mutableStateOf(LocalEngine.WorkspaceUsage(0L, 0L, 0L, 0L)) }
    var askClear by remember { mutableStateOf(false) }
    LaunchedEffect(ui.phase) { usage = withContext(Dispatchers.IO) { LocalEngine.workspaceUsage(ctx) } }

    Box(Modifier.fillMaxSize().background(cs.surface)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp).size(36.dp), shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = cs.surfaceContainer, contentColor = cs.onSurface)) {
                    Icon(FlasherIcons.ArrowBack, stringResource(R.string.back), Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                LargeTitle(stringResource(R.string.storage_header))
                M3Card {
                    StorageSizeRow(stringResource(R.string.storage_workspace), usage.total)
                    M3Divider()
                    StorageSizeRow(stringResource(R.string.storage_bloat), usage.bloat)
                    M3Divider()
                    StorageSizeRow(stringResource(R.string.storage_builds), usage.builds)
                    M3Divider()
                    StorageSizeRow(stringResource(R.string.storage_imported), usage.imported)
                    M3Divider()
                    M3Row(
                        stringResource(R.string.clear_workspace_action), titleColor = cs.error,
                        onClick = { if (!ui.busy && usage.total > 0) askClear = true },
                    )
                }
                Text(
                    stringResource(R.string.workspace_hint),
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (askClear) AlertDialog(
        onDismissRequest = { askClear = false },
        title = { Text(stringResource(R.string.clear_workspace_action)) },
        text = { Text(stringResource(R.string.workspace_hint)) },
        confirmButton = {
            TextButton(onClick = {
                askClear = false
                scope.launch {
                    // Delete on IO (can be many GB), then refresh the Compose state on the main thread.
                    withContext(Dispatchers.IO) { LocalEngine.clearWorkspace(ctx) }
                    vm.refreshStaged()
                    usage = withContext(Dispatchers.IO) { LocalEngine.workspaceUsage(ctx) }
                }
            }) { Text(stringResource(R.string.clear_workspace_action), color = cs.error) }
        },
        dismissButton = { TextButton(onClick = { askClear = false }) { Text("Cancel") } },
    )
}

/** Re-applies the app's own Material 3 theme inside FlasherTheme (same trick as FlasherPage). */
@Composable
private fun AppMaterial(scheme: ColorScheme, type: Typography, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, LocalTextStyle provides type.bodyLarge, content = content)
    }
}

// ───────────────────────── Build page (full screen) ─────────────────────────

@Composable
private fun BuildSheet(ui: Ui, deviceLabel: String, regionLabel: String, background: Color, onCancel: () -> Unit, onClose: () -> Unit) {
    val pal = LocalIosPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportProgress by remember { mutableStateOf<Float?>(null) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val animated by animateFloatAsState(targetValue = ui.progress ?: 0f, label = "progress")
    val fraction = if (ui.busy) animated else 1f
    val stepLogs by LocalEngine.stepLogs.collectAsState()
    var expandedStep by remember { mutableStateOf<Int?>(null) }
    // Rows match the real build steps. If the OTA was picked from the device, it shows "preparing" instead of "downloading".
    val stepLabels = listOf(
        stringResource(R.string.step_bloat),
        stringResource(if (ui.fromFile) R.string.step_ota_file else R.string.step_ota_link),
        stringResource(R.string.step_assets),
        stringResource(R.string.step_extract),
        stringResource(R.string.step_package),
    )

    Box(Modifier.fillMaxSize().background(background)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (ui.phase == Phase.Done) stringResource(R.string.package_ready_title) else stringResource(R.string.generating_title),
                    Modifier.weight(1f), color = pal.ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                )
                if (ui.phase == Phase.Done) TextButton(onClick = onClose) { Text(stringResource(R.string.close), color = pal.blue) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {   // exact square: the ring stays a circle
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = 14.dp.toPx()
                            val diameter = size.minDimension - stroke                    // inset by the stroke width so the edges aren't clipped
                            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                            val arcSize = Size(diameter, diameter)
                            drawArc(color = pal.fill, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke))
                            if (fraction > 0f) {
                                drawArc(
                                    color = if (ui.phase == Phase.Done) pal.green else pal.blue,
                                    startAngle = -90f, sweepAngle = 360f * fraction, useCenter = false,
                                    topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                                )
                            }
                        }
                        Text("${(fraction * 100).toInt()}%", color = pal.ink, fontSize = 52.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text("$deviceLabel, $regionLabel", Modifier.fillMaxWidth(), color = pal.mute, fontSize = 13.sp, textAlign = TextAlign.Center)

                IosCard(Modifier.padding(top = 18.dp)) {
                    stepLabels.forEachIndexed { i, label ->
                        val state = if (i < ui.step) 2 else if (i == ui.step && ui.busy) 1 else 0
                        StepRow(
                            label = label, state = state, expanded = expandedStep == i,
                            onToggle = { expandedStep = if (expandedStep == i) null else i },
                            lines = stepLogs[i].orEmpty(),
                            liveMessage = if (state == 1) ui.message else null,
                        )
                        if (i != stepLabels.lastIndex) HorizontalDivider(Modifier.padding(start = 48.dp), thickness = 0.5.dp, color = pal.sep)
                    }
                }
                ui.message.takeIf { it.isNotBlank() && ui.phase == Phase.Failed }?.let {
                    Text(it, Modifier.fillMaxWidth().padding(top = 10.dp), color = pal.red, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(18.dp))
                when {
                    ui.busy -> PillButton(stringResource(R.string.cancel_build), color = pal.fill, textColor = pal.blue, onClick = onCancel)
                    ui.phase == Phase.Done -> {
                        val zipPath = ui.resultPath
                        val p = exportProgress
                        when {
                            p != null -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                            zipPath != null && zipPath.endsWith(".zip") -> PillButton(stringResource(R.string.export_btn)) {
                                exportProgress = 0f
                                scope.launch {
                                    exportMessage = try {
                                        Str.get(R.string.export_ok, LocalExport.toDownloads(ctx, File(zipPath)) { exportProgress = it })
                                    } catch (e: Exception) {
                                        Str.get(R.string.export_fail, e.message ?: "")
                                    } finally {
                                        exportProgress = null
                                    }
                                }
                            }
                        }
                        exportMessage?.let { Text(it, Modifier.padding(top = 10.dp), color = pal.ink, fontSize = 13.sp) }
                        Text(stringResource(R.string.new_build_hint), Modifier.fillMaxWidth().padding(top = 10.dp), color = pal.mute, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

/** Small progress card at the bottom of the screen while a file picked from the device is being copied. */
@Composable
private fun CopyProgressCard(progress: Float, modifier: Modifier = Modifier) {
    val pal = LocalIosPalette.current
    Surface(shape = RoundedCornerShape(18.dp), color = pal.card, shadowElevation = 10.dp, modifier = modifier.padding(horizontal = 24.dp).fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.staging_title), Modifier.weight(1f), color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (progress > 0f) Text("${(progress * 100).toInt()}%", color = pal.mute, fontSize = 14.sp)
            }
            // If the file size is unknown, an indeterminate bar is shown.
            if (progress > 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = pal.blue, trackColor = pal.fill)
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = pal.blue, trackColor = pal.fill)
        }
    }
}

/** Step row: 0 waiting (empty circle), 1 running (spinner), 2 done (green tick). */
@Composable
private fun StepRow(label: String, state: Int, expanded: Boolean, onToggle: () -> Unit, lines: List<String>, liveMessage: String?) {
    val pal = LocalIosPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onToggle).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(22.dp).clip(CircleShape)
                    .background(if (state == 2) pal.green else Color.Transparent)
                    .border(2.dp, if (state == 2) pal.green else if (state == 1) pal.blue else pal.fill, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                when (state) {
                    2 -> Icon(FlasherIcons.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                    1 -> CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = pal.blue)
                }
            }
            Text(label, Modifier.weight(1f), color = if (state == 0) pal.mute else pal.ink, fontSize = 16.sp)
            Icon(if (expanded) FlasherIcons.ExpandLess else FlasherIcons.ExpandMore, null, tint = pal.mute.copy(alpha = .7f))
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 50.dp, end = 16.dp, bottom = 12.dp)) {
                liveMessage?.takeIf { it.isNotBlank() }?.let { Text(it, color = pal.blue, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp)) }
                if (lines.isEmpty() && liveMessage.isNullOrBlank()) {
                    Text(stringResource(R.string.step_no_details), color = pal.mute, fontSize = 13.sp)
                } else if (lines.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(10.dp)).background(pal.fill).verticalScroll(rememberScrollState()).padding(10.dp)) {
                        Text(lines.joinToString("\n"), color = pal.ink, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    }
}

/** Small status strip at the top for side tasks outside a build (image scan/extract). */
@Composable
private fun SideTaskBanner(ui: Ui, onCancel: () -> Unit) {
    val pal = LocalIosPalette.current
    if (ui.isBuild || ui.message.isBlank()) return
    if (!ui.busy && ui.phase != Phase.Idle) return
    // "Cancelled" is not a success: don't show it with a green tick.
    if (!ui.busy && ui.message == stringResource(R.string.cancelled)) return
    val cs = MaterialTheme.colorScheme
    M3Card(Modifier.padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ui.busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(FlasherIcons.Check, null, tint = pal.green, modifier = Modifier.size(18.dp))
            Text(ui.message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
            if (ui.busy) TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel), color = cs.error) }
        }
        val barValue = ui.progress
        if (ui.busy && barValue != null) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LinearProgressIndicator(progress = { barValue }, modifier = Modifier.weight(1f))
                Text("${(barValue * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

// ───────────────────────── Missing info alert ─────────────────────────

@Composable
private fun MissingInfoAlert(message: String, onDismiss: () -> Unit) {
    val pal = LocalIosPalette.current
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .4f)), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(20.dp), color = pal.card, modifier = Modifier.width(290.dp)) {
            Column(Modifier.padding(22.dp, 22.dp, 22.dp, 16.dp)) {
                Text(stringResource(R.string.missing_info_title), color = pal.ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text(message, Modifier.padding(top = 6.dp, bottom = 18.dp), color = pal.ink, fontSize = 15.sp)
                PillButton(stringResource(R.string.ok_button), onClick = onDismiss)
            }
        }
    }
}
