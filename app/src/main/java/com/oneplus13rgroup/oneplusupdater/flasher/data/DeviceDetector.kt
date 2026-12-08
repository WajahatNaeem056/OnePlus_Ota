package com.oneplus13rgroup.oneplusupdater.flasher.data

import android.os.Build

/**
 * Reads the phone's marketing name from system properties and matches it to a device in the catalog.
 * Never guesses: returns a device only on an exact name match (ignoring a "5G" suffix).
 */
object DeviceDetector {
    data class Info(val matched: DeviceEntry?, val marketName: String, val model: String)

    // Tried in order; the first non-empty one is used. OnePlus/OPPO/Realme (ColorOS) keep the marketing name in these properties.
    private val MARKET_PROPS = listOf(
        "ro.vendor.oplus.market.name", "ro.oplus.market.name", "ro.vendor.oplus.market.enname",
        "ro.product.marketname", "ro.product.odm.marketname", "ro.product.vendor.marketname",
        "ro.product.vendor.model", "ro.product.odm.model",
    )

    private fun prop(key: String): String = try {
        val p = ProcessBuilder("getprop", key).redirectErrorStream(true).start()
        p.inputStream.bufferedReader().use { it.readText() }.trim()
    } catch (_: Exception) { "" }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Exact match with the catalog name; only tolerates a "5G" suffix like "OnePlus 13 5G". */
    fun match(candidate: String, catalog: List<DeviceEntry>): DeviceEntry? {
        val n = norm(candidate)
        if (n.isEmpty()) return null
        val n2 = if (n.endsWith("5g")) n.dropLast(2) else n
        return catalog.firstOrNull { norm(it.name) == n || norm(it.name) == n2 }
    }

    /** Call on a background thread (starts getprop processes). */
    fun detect(catalog: List<DeviceEntry>): Info {
        val model = Build.MODEL.orEmpty()
        var firstSeen = ""
        for (key in MARKET_PROPS) {
            val v = prop(key)
            if (v.isEmpty()) continue
            if (firstSeen.isEmpty()) firstSeen = v
            match(v, catalog)?.let { return Info(it, v, model) }
        }
        // Last resort: Build.MODEL sometimes carries the marketing name.
        match(model, catalog)?.let { return Info(it, firstSeen.ifEmpty { model }, model) }
        return Info(null, firstSeen, model)
    }
}
