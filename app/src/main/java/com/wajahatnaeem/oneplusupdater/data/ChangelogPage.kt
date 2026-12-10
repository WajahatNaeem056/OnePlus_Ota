package com.wajahatnaeem.oneplusupdater.data

import androidx.core.text.HtmlCompat
import com.wajahatnaeem.oneplusupdater.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Reads an official changelog page (the panelUrl of a build) and returns it as changelog text:
 * "## Heading" lines, "• item" lines and "1. item" lines for numbered lists, sections split by a blank line.
 */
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

    private val noise = Regex("(?is)<(script|style|head)[^>]*>.*?</\\1>")
    /** Blocks the page keeps hidden: <div style="display:none">…</div> and the #custom block (class customDs). */
    private val hiddenDiv = Regex("(?is)<div[^>]*display\\s*:\\s*none[^>]*>[^<]*</div>")
    private val customBlock = Regex("(?is)<div[^>]*\\bcustomDs\\b[^>]*>.*?</div>\\s*</div>")
    /** Section titles (dt, h1–h6), section items (dd, li, p) and the "view more" note with its link. */
    private val block = Regex(
        "(?is)<(dt|dd|h[1-6]|li|p)\\b[^>]*>(.*?)</\\1>|" +
            "<div[^>]*class=\"more\"[^>]*>\\s*<div[^>]*>(.*?)</div>\\s*<a[^>]*href=\"([^\"]+)\""
    )
    private val numbered = Regex("^\\d{1,2}[.)、](?!\\d)")
    private val leadingBullet = Regex("^[•·\\-*●▪◦]+\\s*")

    internal fun toText(html: String): String {
        val body = html.replace(noise, "").replace(hiddenDiv, "").replace(customBlock, "")
        val out = ArrayList<String>()
        for (m in block.findAll(body)) {
            val tag = m.groupValues[1].lowercase()
            if (tag.isEmpty()) {
                // "To view more or join a discussion, %s" + link: the page never fills %s, so the link goes in its place.
                val note = lines(m.groupValues[3]).joinToString(" ")
                val link = m.groupValues[4].trim()
                val text = if ("%s" in note) note.replace("%s", link) else "$note $link"
                if (text.isNotBlank()) { section(out); out += text.trim() }
                continue
            }
            val items = lines(m.groupValues[2])
            if (items.isEmpty()) continue
            when {
                tag == "dt" || tag.startsWith("h") -> { section(out); out += "## " + items.joinToString(" ") }
                tag == "p" -> out += items
                else -> items.forEach { line ->
                    out += if (numbered.containsMatchIn(line)) line else "• " + line.replace(leadingBullet, "")
                }
            }
        }
        return if (out.isEmpty()) plain(body) else out.joinToString("\n").trim()
    }

    /** Blank line before a new section, unless it's the first one. */
    private fun section(out: MutableList<String>) { if (out.isNotEmpty() && out.last().isNotEmpty()) out += "" }

    /** Inner HTML -> one trimmed line per <br> or newline (dd uses white-space: pre-line), tags and entities removed. */
    private fun lines(inner: String): List<String> =
        inner.replace(Regex("(?i)<br\\s*/?>"), "\n").split('\n')
            .map { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().replace(' ', ' ').trim() }
            .filter { it.isNotEmpty() }

    /** Fallback for pages without the usual dt/dd layout: whole page as plain text. */
    private fun plain(body: String): String =
        HtmlCompat.fromHtml(
            body.replace(Regex("(?i)<br\\s*/?>|</(p|div|li|dd|dt|h[1-6]|tr)>"), "<br>"),
            HtmlCompat.FROM_HTML_MODE_LEGACY,
        ).toString()
            .lines().joinToString("\n") { it.trim() }
            .replace(Regex("\n{3,}"), "\n\n").trim()
}
