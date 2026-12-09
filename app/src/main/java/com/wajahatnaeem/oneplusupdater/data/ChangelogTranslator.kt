package com.wajahatnaeem.oneplusupdater.data

import com.wajahatnaeem.oneplusupdater.ServiceLocator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONArray

/** Translates a Chinese changelog to English with the free Google Translate web endpoint. No API key. */
object ChangelogTranslator {
    private const val URL = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t"
    private const val CHUNK = 3500

    private val cache = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>) = size > 100
    }

    fun hasChinese(text: String): Boolean = text.codePoints().anyMatch {
        it in 0x4E00..0x9FFF || it in 0x3400..0x4DBF || it in 0x20000..0x2A6DF
    }

    suspend fun toEnglish(text: String): Result<String> = withContext(Dispatchers.IO) {
        synchronized(cache) { cache[text] }?.let { return@withContext Result.success(it) }
        try {
            val out = StringBuilder()
            for (part in chunks(text)) out.append(translate(part))
            val done = out.toString().trim()
            if (done.isBlank()) error("empty translation")
            synchronized(cache) { cache[text] = done }
            Result.success(done)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Whole lines only, so headings and bullets keep their own lines. */
    private fun chunks(text: String): List<String> {
        val parts = ArrayList<String>()
        val cur = StringBuilder()
        for (line in text.lines()) {
            if (cur.isNotEmpty() && cur.length + line.length + 1 > CHUNK) { parts += cur.toString(); cur.clear() }
            cur.append(line).append('\n')
        }
        if (cur.isNotEmpty()) parts += cur.toString()
        return parts
    }

    private fun translate(q: String): String {
        val req = Request.Builder().url(URL).header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36")
            .post(FormBody.Builder().add("q", q).build()).build()
        val body = ServiceLocator.http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            r.body!!.string()
        }
        val segs = JSONArray(body).getJSONArray(0)
        val sb = StringBuilder()
        for (i in 0 until segs.length()) sb.append(segs.getJSONArray(i).optString(0, ""))
        return sb.toString()
    }
}
