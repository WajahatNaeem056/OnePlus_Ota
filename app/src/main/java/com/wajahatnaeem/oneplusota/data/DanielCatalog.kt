package com.wajahatnaeem.oneplusota.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** One build from Daniel Springer's public OTA catalog (roms.danielspringer.at/api/ota.php). */
data class DanielRelease(
    val version: String,
    val otaVersion: String?,
    val url: String,
    val securityPatch: String?,
    val builtAt: String,
    val sizeBytes: Long,
    val md5: String?,
) {
    /** Android major taken from the build name: CPH2691_16.0.10.600(EX01) -> 16. */
    val android: Int? get() = Regex("_(\\d+)\\.").find(version)?.groupValues?.get(1)?.toIntOrNull()

    fun toPackage() = OtaPackage(
        version = version, otaVersion = otaVersion, url = url, sizeBytes = sizeBytes, md5 = md5,
        fileName = (otaVersion ?: version).replace(Regex("[^A-Za-z0-9._-]"), "_") + ".zip",
        changelog = null, isFull = true, source = SourceType.ARCHIVE, securityPatch = securityPatch,
    )
}

/** Read-only catalog of older builds. Cached 15 min in memory (the API asks for >= 900 s between polls). */
class DanielCatalog(private val http: OkHttpClient) {
    private val cache = HashMap<String, Pair<Long, List<DanielRelease>>>()

    suspend fun releases(model: String): Result<List<DanielRelease>> = withContext(Dispatchers.IO) {
        runCatching {
            val key = model.uppercase()
            val hit = cache[key]?.takeIf { System.currentTimeMillis() - it.first < CACHE_MS }
            if (hit != null) hit.second else {
                val req = Request.Builder().url("https://roms.danielspringer.at/api/ota.php?model=$key")
                    .header("Accept", "application/json").build()
                val text = http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code}")
                    r.body!!.string()
                }
                parse(text).also { cache[key] = System.currentTimeMillis() to it }
            }
        }
    }

    fun parse(text: String): List<DanielRelease> {
        val arr = JSONObject(text).getJSONArray("releases")
        val out = mutableListOf<DanielRelease>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            fun str(k: String) = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
            val url = str("source_url") ?: continue
            val version = str("version") ?: continue
            out += DanielRelease(
                version = version, otaVersion = str("ota_version"), url = url,
                securityPatch = str("security_patch"), builtAt = str("build_timestamp").orEmpty(),
                sizeBytes = o.optLong("size", 0L), md5 = str("md5"),
            )
        }
        // Newest first; the same build listed twice is kept once.
        return out.distinctBy { it.version }.sortedByDescending { it.builtAt }
    }

    private companion object { const val CACHE_MS = 15 * 60_000L }
}
