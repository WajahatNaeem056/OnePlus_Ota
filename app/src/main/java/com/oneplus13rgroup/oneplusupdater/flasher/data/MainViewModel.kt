package com.oneplus13rgroup.oneplusupdater.flasher.data

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oneplus13rgroup.oneplusupdater.flasher.BuildService
import com.oneplus13rgroup.oneplusupdater.R
import com.oneplus13rgroup.oneplusupdater.flasher.Str
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    val catalog: List<DeviceEntry> = Catalog.load(app)

    var form by mutableStateOf(prefs.loadForm()); private set
    val ui: StateFlow<Ui> = LocalEngine.ui
    val log: StateFlow<List<String>> = LocalEngine.log

    // State derived from the selection (form is Compose state, so the UI updates automatically).
    val currentDevice: DeviceEntry? get() = catalog.firstOrNull { it.name == form.device }
    val currentType: KindEntry? get() = currentDevice?.types?.firstOrNull { it.kind == form.kind }
    val needsBase: Boolean get() = currentType?.regions?.firstOrNull { it.region == form.region }?.needsBase == true
    val needsAbl: Boolean get() = form.device == Catalog.X9U

    // OTA/BASE files picked from the device.
    var otaFile by mutableStateOf<LocalInbox.Staged?>(null); private set
    var baseFile by mutableStateOf<LocalInbox.Staged?>(null); private set
    // Replacement images for the ROM + OTA scan/selection state.
    var images by mutableStateOf<List<LocalInbox.Staged>>(emptyList()); private set
    val scan: StateFlow<List<LocalEngine.ImageInfo>?> = LocalEngine.scan
    var selected by mutableStateOf<Set<String>>(emptySet()); private set
    var changeImage by mutableStateOf(false)      // "Replace images" switch; when off, selected images are not added to the package
    var stageProgress by mutableStateOf<Float?>(null); private set     // null: no copy in progress
    var stageError by mutableStateOf<String?>(null); private set
    private var stageJob: Job? = null

    /** If the user picked a device by hand, auto-detection doesn't override it. */
    private var deviceTouched = false

    init {
        Str.init(app)
        refreshStaged()
        val firstLaunch = form.device.isBlank()
        if (currentType?.regions?.any { it.region == form.region } != true) {
            selectDevice(catalog.firstOrNull { it.name == form.device }?.name ?: catalog.first().name, byUser = false)
        }
        // On first launch (no saved device), detect the phone model and select it.
        if (firstLaunch) viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { DeviceDetector.detect(catalog) }
            info.matched?.let { if (!deviceTouched) selectDevice(it.name, byUser = false) }
        }
    }

    /** "Detect my device" button: returns the result to the caller and selects the device on a match. */
    fun detectDevice(onResult: (DeviceDetector.Info) -> Unit) {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { DeviceDetector.detect(catalog) }
            info.matched?.let { selectDevice(it.name) }
            onResult(info)
        }
    }

    fun clearLog() = LocalEngine.clearLog()

    fun refreshStaged() {
        val app = getApplication<Application>()
        otaFile = LocalInbox.existing(app, "OTA")
        baseFile = LocalInbox.existing(app, "BASE")
        images = LocalInbox.images(app)
    }

    fun stageFile(role: String, uri: Uri) {
        stageJob?.cancel()
        stageError = null
        stageProgress = 0f
        stageJob = viewModelScope.launch {
            try {
                val staged = LocalInbox.stage(getApplication(), uri, role) { stageProgress = it }
                if (role == "OTA") otaFile = staged else baseFile = staged
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                stageError = e.message ?: Str.get(R.string.err_copy_failed)
            } finally {
                stageProgress = null
            }
        }
    }

    fun clearStageError() { stageError = null }

    /** Clears the workspace and syncs the on-screen selected file/image lists with the disk. */
    fun clearWorkspace() {
        LocalEngine.clearWorkspace(getApplication())
        refreshStaged()
    }

    fun clearStaged(role: String) {
        LocalInbox.clear(getApplication(), role)
        if (role == "OTA") otaFile = null else baseFile = null
    }

    fun saveForm(f: Form) { form = f; prefs.saveForm(f) }

    fun selectDevice(name: String, byUser: Boolean = true) {
        if (byUser) deviceTouched = true
        val kind = catalog.firstOrNull { it.name == name }?.types?.firstOrNull() ?: return
        saveForm(form.copy(device = name, kind = kind.kind, region = kind.regions.first().region, baseOtaUrl = "", abl = ""))
    }

    fun selectKind(kind: String) {
        val t = currentDevice?.types?.firstOrNull { it.kind == kind } ?: return
        val region = if (t.regions.any { it.region == form.region }) form.region else t.regions.first().region
        saveForm(form.copy(kind = kind, region = region))
    }

    fun selectRegion(region: String) = saveForm(form.copy(region = region))

    private fun problem(): String? = when {
        currentType == null -> Str.get(R.string.err_pick_valid)
        stageProgress != null -> Str.get(R.string.err_copy_wait)
        otaFile == null && !form.otaUrl.startsWith("http") -> Str.get(R.string.err_need_ota_any)
        needsBase && baseFile == null && !form.baseOtaUrl.startsWith("http") -> Str.get(R.string.err_need_base_any)
        needsAbl && form.abl !in setOf("yes", "no") -> Str.get(R.string.err_abl_choice)
        else -> null
    }

    fun start() {
        problem()?.let { LocalEngine.fail(it); return }
        val app = getApplication<Application>()
        LocalEngine.start(
            app, form,
            ota = otaFile?.path ?: form.otaUrl,
            base = if (needsBase) (baseFile?.path ?: form.baseOtaUrl) else "",
            replacements = if (changeImage) images else emptyList(),
        )
        if (LocalEngine.ui.value.busy) app.startForegroundService(Intent(app, BuildService::class.java))
    }

    /** Scans the images in the OTA link. */
    fun scanImages() {
        val url = form.imageUrl.trim()
        if (!url.startsWith("http")) { LocalEngine.fail(Str.get(R.string.err_img_link)); return }
        selected = emptySet()
        val app = getApplication<Application>()
        LocalEngine.scanImages(app, url)
        if (LocalEngine.ui.value.busy) app.startForegroundService(Intent(app, BuildService::class.java))
    }

    fun updateChangeImage(on: Boolean) { changeImage = on }

    fun toggleImage(name: String) { selected = if (name in selected) selected - name else selected + name }

    /** Extracts the images chosen from the scan out of the link. */
    fun extractSelected() {
        val chosen = scan.value?.filter { it.name in selected }.orEmpty()
        if (chosen.isEmpty()) return
        val app = getApplication<Application>()
        LocalEngine.extractImages(app, form.imageUrl.trim(), chosen.map { it.name }, chosen.sumOf { it.size })
        selected = emptySet()
        if (LocalEngine.ui.value.busy) app.startForegroundService(Intent(app, BuildService::class.java))
    }

    /** Picks an image file from the device (partition name from the file name: odm.img → odm). */
    fun pickImage(uri: Uri) {
        stageJob?.cancel()
        stageError = null
        stageProgress = 0f
        stageJob = viewModelScope.launch {
            try {
                LocalInbox.stageImage(getApplication(), uri) { stageProgress = it }
                refreshStaged()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                stageError = e.message ?: Str.get(R.string.err_copy_failed)
            } finally {
                stageProgress = null
            }
        }
    }

    fun removeImage(name: String) {
        LocalInbox.removeImage(getApplication(), name)
        refreshStaged()
    }

    fun cancel() = LocalEngine.cancel()
    fun dismissError() = LocalEngine.dismiss()
}
