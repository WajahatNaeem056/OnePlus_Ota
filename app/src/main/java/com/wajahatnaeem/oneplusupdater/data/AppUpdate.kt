package com.wajahatnaeem.oneplusupdater.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/** A newer app release found on GitHub. [apkUrl] is the APK attached to that release (null if none). */
data class AppUpdate(val version: String, val url: String, val apkUrl: String?)

/** Looks up the latest GitHub release of this app, tells if it is newer, and downloads its APK. */
object AppUpdateChecker {
    private const val API = "https://api.github.com/repos/WajahatNaeem056/OnePlus_Updater/releases/latest"
    const val RELEASES_URL = "https://github.com/WajahatNaeem056/OnePlus_Updater/releases/latest"

    /** Returns the update if a newer release exists, otherwise null (also null on any network or parse error). */
    suspend fun check(http: OkHttpClient, current: String): AppUpdate? = checkResult(http, current).getOrNull()

    /**
     * Like [check], but a network or parse error comes back as a failure instead of looking like "no update".
     * First tries the plain github.com redirect (no API rate limit), then falls back to the GitHub API.
     */
    suspend fun checkResult(http: OkHttpClient, current: String): Result<AppUpdate?> = withContext(Dispatchers.IO) {
        runCatching { viaRedirect(http, current) }.recoverCatching { viaApi(http, current) }
    }

    /** github.com/.../releases/latest answers with a redirect to .../releases/tag/<tag>; it has no API rate limit. */
    private fun viaRedirect(http: OkHttpClient, current: String): AppUpdate? {
        val client = http.newBuilder().followRedirects(false).followSslRedirects(false).build()
        val req = Request.Builder().url(RELEASES_URL).head().build()
        client.newCall(req).execute().use { resp ->
            if (resp.code !in 300..399) error("HTTP ${resp.code}")
            val loc = resp.header("Location") ?: error("no redirect")
            // No release yet: it redirects to .../releases, which has no /tag/ part. That means "no update".
            val tag = loc.substringAfter("/releases/tag/", "").substringBefore('?').substringBefore('#').trim('/')
            val version = tag.removePrefix("v").trim()
            if (version.isEmpty() || !isNewer(version, current)) return null
            val base = "https://github.com/WajahatNaeem056/OnePlus_Updater/releases"
            // release.yml publishes the APK as OnePlusUpdater-v<versionName>.apk
            return AppUpdate(version, "$base/tag/$tag", "$base/download/$tag/OnePlusUpdater-v$version.apk")
        }
    }

    private fun viaApi(http: OkHttpClient, current: String): AppUpdate? {
        val req = Request.Builder().url(API).header("Accept", "application/vnd.github+json").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string() ?: error("empty body"))
            val tag = json.optString("tag_name").removePrefix("v").trim()
            if (tag.isEmpty() || !isNewer(tag, current)) return null
            var apk: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apk = a.optString("browser_download_url").ifBlank { null }
                        break
                    }
                }
            }
            return AppUpdate(tag, json.optString("html_url").ifBlank { RELEASES_URL }, apk)
        }
    }

    /** Downloads [url] into [dest], reporting 0..100. Returns false on any failure. */
    suspend fun download(http: OkHttpClient, url: String, dest: File, onProgress: (Int) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                dest.parentFile?.mkdirs()
                http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    val body = resp.body
                    if (!resp.isSuccessful || body == null) return@use false
                    val total = body.contentLength()
                    var done = 0L
                    var last = -1
                    body.byteStream().use { input ->
                        dest.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                if (total > 0) {
                                    val p = (done * 100 / total).toInt().coerceIn(0, 100)
                                    if (p != last) { last = p; onProgress(p) }
                                }
                            }
                        }
                    }
                    total <= 0 || done == total
                }
            }.getOrDefault(false)
        }

    private fun isNewer(latest: String, current: String): Boolean {
        val a = latest.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val b = current.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
