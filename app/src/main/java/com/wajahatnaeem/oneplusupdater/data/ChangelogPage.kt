package com.wajahatnaeem.oneplusupdater.data

import androidx.core.text.HtmlCompat
import com.wajahatnaeem.oneplusupdater.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Reads an official changelog page (the changelog_url of a build) and returns it as plain text. */
object ChangelogPage {
    private val cache = HashMap<String, String>()

    suspend fun load(url: String): Result<String> = withContext(Dispatchers.IO) {
        cache[url]?.let { return@withContext Result.success(it) }
        runCatching {
            val html = ServiceLocator.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                if (!r.isSuccessful) error("HTTP ${r.code}")
                r.body!!.string()
            }
            toText(html).also { text -> if (text.isBlank()) error("empty page"); cache[url] = text }
        }
    }

    private fun toText(html: String): String {
        val body = html
            .replace(Regex("(?is)<(script|style|head)[^>]*>.*?</\\1>"), "")
            .replace(Regex("(?i)<br\\s*/?>|</(p|div|li|h[1-6]|tr)>"), "\n")
        return HtmlCompat.fromHtml(body, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
            .lines().joinToString("\n") { it.trim() }
            .replace(Regex("\n{3,}"), "\n\n").trim()
    }
}
