package com.oneplus13rgroup.oneplusupdater.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oneplus13rgroup.oneplusupdater.ServiceLocator
import com.oneplus13rgroup.oneplusupdater.background.UpdateScheduler
import com.oneplus13rgroup.oneplusupdater.data.AppUpdate
import com.oneplus13rgroup.oneplusupdater.data.AppUpdateChecker
import com.oneplus13rgroup.oneplusupdater.data.CatalogDevice
import com.oneplus13rgroup.oneplusupdater.data.DanielRelease
import com.oneplus13rgroup.oneplusupdater.data.forRegion
import com.oneplus13rgroup.oneplusupdater.data.CatalogVariant
import com.oneplus13rgroup.oneplusupdater.data.CheckResult
import com.oneplus13rgroup.oneplusupdater.data.LinkStatus
import com.oneplus13rgroup.oneplusupdater.data.OtaPackage
import com.oneplus13rgroup.oneplusupdater.download.ResumableDownloader
import com.oneplus13rgroup.oneplusupdater.device.DeviceInfo
import com.oneplus13rgroup.oneplusupdater.device.DeviceReader
import com.oneplus13rgroup.oneplusupdater.download.DlJob
import com.oneplus13rgroup.oneplusupdater.download.DownloadCenter
import com.oneplus13rgroup.oneplusupdater.download.DownloadService
import com.oneplus13rgroup.oneplusupdater.download.DownloadStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.File

sealed interface CheckUi {
    data object Idle : CheckUi
    data object Loading : CheckUi
    data class Result(val r: CheckResult) : CheckUi
}

class OtaViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = DownloadStore(app)
    val device = DeviceReader.read()
    val dl = DownloadCenter.state

    // ---- settings (kept on the phone) ------------------------------------------------------------
    private val prefs = app.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    /** 0 = auto (follow the system), 1 = light, 2 = dark, 3 = AMOLED (pure black) */
    var themeMode by mutableIntStateOf(prefs.getInt("theme", 0))
        private set
    /** Accent color name (MetroAccent enum name). */
    var accentName by mutableStateOf(prefs.getString("accent", MetroAccent.Default.name) ?: MetroAccent.Default.name)
        private set
    val accent: MetroAccent get() = MetroAccent.fromName(accentName)

    /** UI style: Metro / Material3 / LiquidGlass. */
    var uiStyleName by mutableStateOf(prefs.getString("ui_style", UiStyle.Default.name) ?: UiStyle.Default.name)
        private set
    val uiStyle: UiStyle get() = UiStyle.fromName(uiStyleName)

    /** Font choice. */
    var fontName by mutableStateOf(prefs.getString("font_style", AppFont.Default.name) ?: AppFont.Default.name)
        private set
    val font: AppFont get() = AppFont.fromName(fontName)
    /** Newer app release found on GitHub (shown as a popup on open); null = none or dismissed. */
    var appUpdate by mutableStateOf<AppUpdate?>(null)
        private set

    /** Background check: on by default (every 6 hours). Turning it off cancels the schedule, so nothing runs. */
    var bgEnabled by mutableStateOf(prefs.getBoolean("bg_enabled", true))
        private set

    /** How often the background check runs, in minutes (one of UpdateScheduler.options, never 0). */
    var bgMinutes by mutableIntStateOf(prefs.getInt("bg_minutes", UpdateScheduler.DEFAULT_MINUTES))
        private set

    init { applyBackgroundCheck() }

    fun changeBgEnabled(on: Boolean) {
        bgEnabled = on; prefs.edit().putBoolean("bg_enabled", on).apply()
        applyBackgroundCheck()
    }

    fun changeBgMinutes(minutes: Int) {
        if (minutes <= 0 || minutes == bgMinutes) return
        bgMinutes = minutes; prefs.edit().putInt("bg_minutes", minutes).apply()
        if (bgEnabled) UpdateScheduler.apply(app, bgMinutes)
    }

    private fun applyBackgroundCheck() {
        if (bgEnabled) { UpdateScheduler.apply(app, bgMinutes); UpdateScheduler.checkNow(app) }
        else UpdateScheduler.apply(app, 0)
    }

    fun setTheme(mode: Int) { themeMode = mode; prefs.edit().putInt("theme", mode).apply() }
    fun setAccent(name: String) { accentName = name; prefs.edit().putString("accent", name).apply() }
    fun setUiStyle(name: String) { uiStyleName = name; prefs.edit().putString("ui_style", name).apply() }
    fun setFont(name: String) { fontName = name; prefs.edit().putString("font_style", name).apply() }

    var checkingApp by mutableStateOf(false)
        private set
    var updateCheckMsg by mutableStateOf<String?>(null)
        private set
    var updateCheckOk by mutableStateOf(false)
        private set
    /** When the app-update check last succeeded (epoch millis), 0 = never. */
    var appLastChecked by mutableLongStateOf(prefs.getLong("app_last_checked", 0L))
        private set

    /** Newer release seen by the last check (stays after the popup is dismissed); null = none found. */
    var appNewerVersion by mutableStateOf<String?>(null)
        private set

    /** Manual app-update check from Settings. A newer release opens the usual update popup. */
    fun checkAppUpdate() {
        if (checkingApp) return
        viewModelScope.launch { runAppCheck(manual = true) }
    }

    /**
     * Asks GitHub for the latest release; the About card shows only what this answer says (nothing is assumed).
     * The check on open is quiet: a network error there shows nothing; a manual check shows the error.
     */
    private suspend fun runAppCheck(manual: Boolean) {
        checkingApp = true
        if (manual) { updateCheckMsg = null; updateCheckOk = false }
        AppUpdateChecker.checkResult(ServiceLocator.http, com.oneplus13rgroup.oneplusupdater.BuildConfig.VERSION_NAME)
            .onSuccess {
                appLastChecked = System.currentTimeMillis(); prefs.edit().putLong("app_last_checked", appLastChecked).apply()
                appNewerVersion = it?.version
                if (it != null) { appUpdate = it; updateCheckMsg = null; updateCheckOk = false }
                else { updateCheckMsg = "Up to date"; updateCheckOk = true }
            }
            .onFailure { if (manual) updateCheckMsg = "Couldn't check. Check your connection and try again." }
        checkingApp = false
    }

    fun openSource() = openUrl("https://github.com/abdul-hubbali/OnePlus_Updater")
    fun openDeveloper() = openUrl("https://github.com/WajahatNaeem056")
    fun openTelegram() = openUrl("https://t.me/JerryTweaks")

    fun dismissAppUpdate() { appUpdate = null; updateError = null }

    /** -1 = not downloading, 0..100 = downloading the new APK. */
    var updateProgress by mutableIntStateOf(-1)
        private set
    var updateError by mutableStateOf<String?>(null)
        private set

    /** Downloads the new APK from the GitHub release and opens the system installer. */
    fun startAppUpdate() {
        val u = appUpdate ?: return
        if (updateProgress >= 0) return
        val apk = u.apkUrl
        if (apk == null) { openUrl(u.url); dismissAppUpdate(); return }
        if (!app.packageManager.canRequestPackageInstalls()) {
            updateError = "Allow \"Install unknown apps\" for this app, then tap Update again."
            openUrl(null, android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                android.net.Uri.parse("package:${app.packageName}")))
            return
        }
        viewModelScope.launch {
            updateError = null; updateProgress = 0
            val file = File(app.cacheDir, "updates/OnePlusUpdater-update.apk")
            val ok = AppUpdateChecker.download(ServiceLocator.http, apk, file) { updateProgress = it }
            updateProgress = -1
            if (ok) {
                val uri = androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                app.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                dismissAppUpdate()
            } else updateError = "Download failed. Check your connection and tap Update again."
        }
    }

    private fun openUrl(url: String?, intent: android.content.Intent? = null) {
        val i = intent ?: android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        runCatching { app.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** null = auto-detect */
    var regionId by mutableStateOf<Int?>(null)
        private set
    /** Only full OTA packages are ever shown (no toggle). */
    val fullOnly = true
    var check by mutableStateOf<CheckUi>(CheckUi.Idle)
        private set
    var message by mutableStateOf<String?>(null)
    /** When the last check finished (epoch ms), for the "Checked just now" label. */
    var checkedAt by mutableLongStateOf(0L)
        private set
    var otherCheckedAt by mutableLongStateOf(0L)
        private set

    // ---- link tools: resolve + verify the link before it is copied / shared / opened -------------------
    var linkFor by mutableStateOf<String?>(null)
        private set
    var linkStatus by mutableStateOf<LinkStatus>(LinkStatus.Idle)
        private set

    /**
     * Always copies a FRESH link: asks the sources again (same device, same region), swaps the new package into the card,
     * resolves OnePlus "/downloadCheck" links to the real direct link, then runs [action].
     * If a fresh link can't be fetched, the current link is used and a message says so.
     */
    fun copyFreshLink(pkg: OtaPackage, other: Boolean, action: (String) -> Unit) {
        viewModelScope.launch {
            linkFor = pkg.url; linkStatus = LinkStatus.Checking
            val spec = if (other) otherSpec else updateSpec
            var use = pkg
            val shown = ((if (other) otherCheck else check) as? CheckUi.Result)?.r as? CheckResult.Found
            if (spec != null) {
                // Only the server that gave this package is asked again, so the link never jumps to another source.
                val res = ServiceLocator.chain.check(spec, fullOnly, only = pkg.source)
                if (res is CheckResult.Found) {
                    // One server was asked, so for the same build keep what the full check already found: changelog, patch date, source log.
                    val sameBuild = res.pkg.version == pkg.version
                    use = if (sameBuild) res.pkg.copy(changelog = res.pkg.changelog ?: pkg.changelog, securityPatch = res.pkg.securityPatch ?: pkg.securityPatch) else res.pkg
                    val result = CheckResult.Found(use, if (sameBuild) shown?.notes ?: res.notes else res.notes)
                    if (other) { otherCheck = CheckUi.Result(result); otherCheckedAt = System.currentTimeMillis() } else { check = CheckUi.Result(result); checkedAt = System.currentTimeMillis() }
                } else message = "Couldn't get a fresh link, copied the last one."
            }
            linkFor = use.url
            val s = if (use.url.contains("/downloadCheck", ignoreCase = true))
                withTimeoutOrNull(COPY_RESOLVE_TIMEOUT_MS) { ServiceLocator.linkResolver.resolve(use.url) } else LinkStatus.Idle
            linkStatus = LinkStatus.Idle
            action((s as? LinkStatus.Live)?.finalUrl ?: use.url)
        }
    }

    init {
        DownloadCenter.restore(store)
        // On open only the app's own update is checked (popup). The OTA check runs when the person presses Check for update.
        viewModelScope.launch { runAppCheck(manual = false) }
    }

    fun setRegion(id: Int?) { regionId = id }

    // ---- Older builds (Daniel Springer's catalog). Chips: Auto (= the normal newest-update check) / Android 17 / 16 / 15 ----
    /** null = Auto. */
    var androidFilter by mutableStateOf<Int?>(null)
        private set
    private var oldAll by mutableStateOf<List<DanielRelease>>(emptyList())
    /** This phone's region only (follows the region override). */
    val oldBuilds: List<DanielRelease> get() = oldAll.forRegion(updateSpec.regionId)
    var oldError by mutableStateOf<String?>(null)
        private set
    private var oldLoading = false

    fun pickAndroid(v: Int?) { androidFilter = v }

    /** Old-build Copy: turns a /downloadCheck link into the real direct link (works in 1DM/browser); other links are copied as listed. */
    fun copyOldLink(url: String, action: (String) -> Unit) {
        if (!url.contains("/downloadCheck", ignoreCase = true)) { action(url); return }
        viewModelScope.launch {
            val s = ServiceLocator.linkResolver.resolve(url)
            if (s is LinkStatus.Live) action(s.finalUrl) else message = "Couldn't get a working link for this build."
        }
    }

    /** A failure just hides the chips. */
    fun loadOldBuilds() {
        if (oldLoading || oldAll.isNotEmpty() || !device.otaSupport.supported) return
        val model = Regex("^[A-Za-z]+\\d+").find(device.model)?.value ?: return
        viewModelScope.launch {
            oldLoading = true; oldError = null
            ServiceLocator.daniel.releases(model)
                .onSuccess { oldAll = it }
                .onFailure { oldError = "Couldn't load older builds (${it.message})" }
            oldLoading = false
        }
    }

    /** True for the catalog row that is this phone: same model number and same region build. */
    fun isMyDevice(v: CatalogVariant): Boolean = !v.conflict && device.isOnePlus &&
        (v.productName.equals(device.product, true) ||
            (v.productModel.equals(device.model, true) && v.regionId == device.regionId))

    /** Device as it will be queried on the Update tab (region override applied). */
    val updateSpec: DeviceInfo get() = device.copy(regionId = regionId ?: device.regionId)

    // ---- "Other" tab: any OnePlus device from the catalog ----------------------------------------
    var catalog by mutableStateOf<List<CatalogDevice>>(emptyList())
        private set
    var catalogLoading by mutableStateOf(false)
        private set
    var catalogError by mutableStateOf<String?>(null)
        private set
    var query by mutableStateOf("")
    var selected by mutableStateOf<CatalogDevice?>(null)
        private set
    var variant by mutableStateOf<CatalogVariant?>(null)
        private set
    var otherCheck by mutableStateOf<CheckUi>(CheckUi.Idle)
        private set

    fun loadCatalog() {
        if (catalogLoading || catalog.isNotEmpty()) return
        viewModelScope.launch {
            catalogLoading = true; catalogError = null
            val cache = File(app.filesDir, "oneplus_catalog.json")
            ServiceLocator.catalog.load(cache) { app.assets.open("oneplus_devices.json").bufferedReader().use { it.readText() } }
                .onSuccess { catalog = it }
                .onFailure { catalogError = "Couldn't load the device list (${it.message}). Check your connection and try again." }
            catalogLoading = false
        }
    }

    fun reloadCatalog() { catalog = emptyList(); loadCatalog() }

    fun select(d: CatalogDevice?) {
        selected = d; variant = d?.variants?.firstOrNull(); otherCheck = CheckUi.Idle; loadOtherOld()
    }

    /** Opens one exact device + region page. */
    fun pick(d: CatalogDevice, v: CatalogVariant) { selected = d; variant = v; otherCheck = CheckUi.Idle; message = null; loadOtherOld() }

    fun selectVariant(v: CatalogVariant) { variant = v; otherCheck = CheckUi.Idle; loadOtherOld() }

    // Older builds for the device picked on the Other tab (same catalog as the Update tab; China variants never use it).
    var otherAndroid by mutableStateOf<Int?>(null)
        private set
    private var otherOldAll by mutableStateOf<List<DanielRelease>>(emptyList())
    /** The picked variant's region only. */
    val otherOld: List<DanielRelease> get() = otherOldAll.forRegion(variant?.regionId ?: 0)

    fun pickOtherAndroid(v: Int?) { otherAndroid = v }

    private fun loadOtherOld() {
        otherAndroid = null; otherOldAll = emptyList()
        val v = variant ?: return
        if (v.conflict) return
        val model = Regex("^[A-Za-z]+\\d+").find(v.productModel)?.value ?: return
        viewModelScope.launch {
            ServiceLocator.daniel.releases(model).onSuccess { if (variant === v) otherOldAll = it }
        }
    }

    val otherSpec: DeviceInfo?
        get() = variant?.let { v -> selected?.let { v.toDeviceInfo(it.name, it.android) } }

    // ---- ARB (anti-rollback) of the found package, read from its xbl_config ----------------------------
    private val arbChecker by lazy { com.oneplus13rgroup.oneplusupdater.extract.arb.ArbChecker(app) }
    /** key = package version; value = text for the chip. */
    var arbText by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun checkArb(pkg: OtaPackage) {
        arbText[pkg.version]?.let { if (it != "ARB N/A") return }
        arbText = arbText + (pkg.version to "ARB …")
        viewModelScope.launch { arbText = arbText + (pkg.version to arbLabel(pkg)) }
    }

    /** Same as [checkArb] but waits for the result, so a list can check its builds one after another. */
    suspend fun checkArbAwait(pkg: OtaPackage) {
        arbText[pkg.version]?.let { if (it != "ARB N/A" && it != "ARB …") return }
        arbText = arbText + (pkg.version to "ARB …")
        arbText = arbText + (pkg.version to arbLabel(pkg))
    }

    private suspend fun arbLabel(pkg: OtaPackage): String {
        val url = if (pkg.url.contains("/downloadCheck", ignoreCase = true))
            (ServiceLocator.linkResolver.resolve(pkg.url) as? LinkStatus.Live)?.finalUrl ?: pkg.url else pkg.url
        val r = arbChecker.check(url)
        return when {
            r == null -> "ARB N/A"
            r.arb == 0 -> "ARB 0 · Safe"
            else -> "ARB ${r.arb} · Protected"
        }
    }

    fun checkOther() {
        otherAndroid = null
        val spec = otherSpec ?: return
        if (variant?.conflict == true) {
            otherCheck = CheckUi.Result(CheckResult.Failed(listOf("The device list assigns this model number to more than one device, so its region can't be confirmed. Not checking it.")))
            otherCheckedAt = System.currentTimeMillis()
            return
        }
        viewModelScope.launch {
            otherCheck = CheckUi.Loading; linkFor = null; linkStatus = LinkStatus.Idle
            val res = ServiceLocator.chain.check(spec, fullOnly)
            otherCheck = CheckUi.Result(res); otherCheckedAt = System.currentTimeMillis()
            (res as? CheckResult.Found)?.let { checkArb(it.pkg) }
        }
    }

    fun checkUpdate() {
        if (!device.otaSupport.supported) return
        androidFilter = null
        viewModelScope.launch {
            check = CheckUi.Loading; linkFor = null; linkStatus = LinkStatus.Idle
            val res = ServiceLocator.chain.check(updateSpec, fullOnly)
            check = CheckUi.Result(res); checkedAt = System.currentTimeMillis()
            (res as? CheckResult.Found)?.let { checkArb(it.pkg) }
        }
    }

    fun download(pkg: OtaPackage, spec: DeviceInfo) {
        val existing = store.load()
        val sameFile = existing != null && existing.pkg.fileName == pkg.fileName
        if (existing != null && !sameFile) ResumableDownloader.deleteAll(store.partFile(existing.pkg))
        // Same file + partial data on disk -> keep it. The download continues from that byte.
        val job = if (sameFile) existing!!.also { it.pkg = pkg; it.spec = spec } else DlJob(pkg, spec = spec)
        store.save(job)
        DownloadService.send(app, DownloadService.ACTION_START)
    }

    /** Retry when nothing was downloaded yet: start the same package again with its original device context. */
    fun restart(pkg: OtaPackage) = download(pkg, store.load()?.spec ?: updateSpec)

    fun resume() = DownloadService.send(app, DownloadService.ACTION_RESUME)
    fun pause() = DownloadService.send(app, DownloadService.ACTION_PAUSE)
    fun cancel() = DownloadService.send(app, DownloadService.ACTION_CANCEL)

    fun copyRawResponse() {
        val raw = ServiceLocator.oplusClient.lastRawJson
        if (raw == null) { message = "No raw OnePlus response yet"; return }
        app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("oplus-raw", raw))
        message = "Raw JSON copied"
    }

    /** Fallback when the automatic copy failed: copies the finished zip into public Downloads/OnePlus Updater. */
    fun exportToDownloads(path: String) {
        viewModelScope.launch {
            val f = File(path)
            message = withContext(Dispatchers.IO) {
                runCatching { "Saved to ${store.exportToDownloads(f)}" }
                    .getOrElse { "Export fail: ${it.message}" }
            }
        }
    }
}

/** Turning the fresh package into the direct link never waits longer than this. */
private const val COPY_RESOLVE_TIMEOUT_MS = 15_000L
