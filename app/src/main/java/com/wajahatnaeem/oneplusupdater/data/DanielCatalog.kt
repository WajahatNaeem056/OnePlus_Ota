package com.wajahatnaeem.oneplusupdater.data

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
    /** Daniel's region label (CN, IN, GLO, EU, ...). */
    val region: String? = null,
    /** Official changelog page of this build (API field changelog_url). */
    val changelogUrl: String? = null,
) {
    /** Android major taken from the build name: CPH2691_16.0.10.600(EX01) -> 16. */
    val android: Int? get() = Regex("_(\\d+)\\.").find(version)?.groupValues?.get(1)?.toIntOrNull()

    fun toPackage() = OtaPackage(
        version = version, otaVersion = otaVersion, url = url, sizeBytes = sizeBytes, md5 = md5,
        fileName = (otaVersion ?: version).replace(Regex("[^A-Za-z0-9._-]"), "_") + ".zip",
        changelog = null, isFull = true, source = SourceType.ARCHIVE, securityPatch = securityPatch,
        changelogUrl = changelogUrl,
    )
}

/**
 * Some model numbers are sold in several regions (e.g. CPH2653 = EU + GLO + IN) and the API is asked by model only.
 * When the list mixes regions, keep the builds of this phone's region (ids: 0 GLO, 1 CN, 2 IN, 3 EU);
 * if none carries that label the list is left as it is. A build listed under two regions is shown once.
 */
fun List<DanielRelease>.forRegion(regionId: Int): List<DanielRelease> {
    val name = when (regionId) { 1 -> "CN"; 2 -> "IN"; 3 -> "EU"; else -> "GLO" }
    val mixed = mapNotNull { it.region?.uppercase() }.distinct().size > 1
    val mine = if (mixed) filter { it.region.equals(name, ignoreCase = true) } else emptyList()
    return (if (mine.isEmpty()) this else mine).distinctBy { it.version }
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
                sizeBytes = o.optLong("size", 0L), md5 = str("md5"), region = str("region"),
                changelogUrl = str("changelog_url"),
            )
        }
        // Newest first; the same build listed twice is kept once.
        return out.distinctBy { it.region to it.version }.sortedByDescending { it.builtAt }
    }

    private companion object { const val CACHE_MS = 15 * 60_000L }
}
