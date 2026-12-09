package com.oneplus13rgroup.oneplusupdater.device

import android.os.Build
import org.json.JSONObject

object SysProps {
    private val getter by lazy {
        runCatching {
            Class.forName("android.os.SystemProperties")
                .getMethod("get", String::class.java, String::class.java)
        }.getOrNull()
    }

    fun get(key: String, def: String = ""): String =
        runCatching { getter?.invoke(null, key, def) as? String ?: def }.getOrDefault(def)
}

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val product: String,
    val marketName: String,
    val otaVersion: String,
    val androidRelease: String,
    val osVersion: String,
    val fingerprint: String,
    val regionId: Int,
    val displayVersion: String = "",
    val reqMode: String = "manual",
    /** ro.build.oplus_nv_id (carrier/region tag). Blank = use the region default. */
    val nvId: String = "",
    /** Catalog devices: try every build letter and keep the newest full package. */
    val probe: Boolean = false,
    /** Full OS version as the phone's own updater shows it, e.g. CPH2691_17.0.0.105(EX01C30P01). Blank = unknown. */
    val fullOsVersion: String = "",
    /** The phone's own patch levels. Blank for catalog devices = not sent. */
    val securityPatch: String = "",
    val securityPatchVendor: String = "",
    /** Build.BRAND. Detection only; whether the app can serve the phone is decided by [otaSupport]. */
    val brand: String = "",
) {
    val isOnePlus: Boolean
        get() = manufacturer.equals("OnePlus", true) || brand.equals("OnePlus", true)

    /** Whether this app has an OTA source for this device. Detection never depends on it. */
    val otaSupport: OtaSupport get() = OtaIntegrations.support(this)

    fun toJson(): JSONObject = JSONObject().put("manufacturer", manufacturer).put("model", model)
        .put("product", product).put("marketName", marketName).put("otaVersion", otaVersion)
        .put("androidRelease", androidRelease).put("osVersion", osVersion)
        .put("fingerprint", fingerprint).put("regionId", regionId)
        .put("displayVersion", displayVersion).put("reqMode", reqMode).put("nvId", nvId)
        .put("fullOsVersion", fullOsVersion)
        .put("securityPatch", securityPatch).put("securityPatchVendor", securityPatchVendor)
        .put("brand", brand)

    companion object {
        fun fromJson(o: JSONObject) = DeviceInfo(
            o.optString("manufacturer"), o.optString("model"), o.optString("product"),
            o.optString("marketName"), o.optString("otaVersion"), o.optString("androidRelease"),
            o.optString("osVersion"), o.optString("fingerprint"), o.optInt("regionId", 0),
            o.optString("displayVersion"),
            o.optString("reqMode").ifBlank { "manual" },
            o.optString("nvId"),
            fullOsVersion = o.optString("fullOsVersion"),
            securityPatch = o.optString("securityPatch"),
            securityPatchVendor = o.optString("securityPatchVendor"),
            brand = o.optString("brand"),
        )
    }
}

object DeviceReader {
    private val CN_MODELS = setOf("PJE110YS", "PHK110YS", "PGKM10", "NE2210", "OPD2404", "OPD2413")

    fun read(): DeviceInfo {
        val regionMark = listOf(
            "ro.vendor.oplus.regionmark", "ro.oplus.regionmark", "persist.sys.oplus.region",
        ).map { SysProps.get(it) }.firstOrNull { it.isNotBlank() }.orEmpty().uppercase()

        val product = SysProps.get("ro.product.name", Build.PRODUCT).uppercase()
        val region = when {
            product.endsWith("EEA") -> 3
            product.endsWith("IN") -> 2
            Regex("^P[A-Z]{2}\\d{3}$").matches(Build.MODEL.uppercase()) -> 1
            Build.MODEL.uppercase() in CN_MODELS || product in CN_MODELS -> 1
            regionMark.startsWith("CN") -> 1
            regionMark.startsWith("IN") -> 2
            regionMark.startsWith("EU") -> 3
            regionMark.startsWith("NA") -> -1
            else -> 0
        }
        return DeviceInfo(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            product = SysProps.get("ro.product.name", Build.PRODUCT),
            marketName = SysProps.get("ro.vendor.oplus.market.name", Build.MODEL),
            otaVersion = SysProps.get("ro.build.version.ota", ""),
            androidRelease = Build.VERSION.RELEASE,
            osVersion = SysProps.get("ro.build.version.oplusrom", ""),
            fingerprint = Build.FINGERPRINT,
            regionId = region,
            displayVersion = SysProps.get("ro.build.display.id").ifBlank { SysProps.get("ro.build.display.ota") }.ifBlank { Build.DISPLAY },
            nvId = SysProps.get("ro.build.oplus_nv_id"),
            // Same source Oxygen Updater uses: this prop = Build.DISPLAY + SOTA info, e.g. CPH2691_17.0.0.105(EX01C30P01).
            fullOsVersion = SysProps.get("persist.sys.oplus.ota_ver_display").ifBlank { Build.DISPLAY },
            securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty(),
            securityPatchVendor = SysProps.get("ro.vendor.build.security_patch"),
            brand = Build.BRAND.orEmpty(),
        )
    }
}
