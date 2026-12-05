package com.example.data.remote

import com.example.data.model.NewsArticle
import com.example.data.model.TransferItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object NewsTranslator {
    private val esCache = ConcurrentHashMap<String, String>()
    private const val SEP_MARKER = "[[FG9182]]"
    private val SEP_SPLIT_REGEX = Regex("\\s*\\[\\[\\s*FG9182\\s*]]\\s*", RegexOption.IGNORE_CASE)

    fun alreadySpanish(text: String): Boolean {
        val t = text.trim()
        if (t.length < 4) return true
        if (Regex("[áéíóúñü¿¡ÁÉÍÓÚÑÜ]").containsMatchIn(t)) {
            val low = " ${t.lowercase(Locale.ROOT)} "
            val enMarkers = listOf(" the ", " with ", " from ", " after ", " against ", " wins ", " scores ", " match ", " coach ", " transfer ")
            if (enMarkers.none { low.contains(it) }) return true
        }
        val low = " ${t.lowercase(Locale.ROOT)} "
        val esHits = listOf(
            " el ", " la ", " los ", " las ", " del ", " con ", " para ", " por ", " una ", " sobre ",
            " partido ", " goles ", " fichaje ", " entrenador ", " selección ", " victoria ", " derrota ", " ante "
        ).count { low.contains(it) }
        val enHits = listOf(
            " the ", " with ", " from ", " for ", " after ", " before ", " against ",
            " wins ", " scores ", " beat ", " match ", " coach ", " boss ", " manager ", " signing "
        ).count { low.contains(it) }
        return esHits >= 2 && enHits == 0
    }

    suspend fun translateNews(articles: List<NewsArticle>, lang: String): List<NewsArticle> = withContext(Dispatchers.Default) {
        if (lang != "es" || articles.isEmpty()) return@withContext articles
        val inputs = articles.flatMap { listOf(it.title, it.description) }
        val translated = translateBatchToSpanish(inputs)
        articles.map { a ->
            a.copy(
                title = translated[a.title]?.takeIf { it.isNotBlank() } ?: a.title,
                description = translated[a.description]?.takeIf { it.isNotBlank() } ?: a.description
            )
        }
    }

    suspend fun translateTransfers(items: List<TransferItem>, lang: String): List<TransferItem> = withContext(Dispatchers.Default) {
        if (lang != "es" || items.isEmpty()) return@withContext items
        val inputs = items.flatMap { listOf(it.title, it.description) }
        val translated = translateBatchToSpanish(inputs)
        items.map { item ->
            item.copy(
                title = translated[item.title]?.takeIf { it.isNotBlank() } ?: item.title,
                description = translated[item.description]?.takeIf { it.isNotBlank() } ?: item.description
            )
        }
    }

    suspend fun translateBatchToSpanish(rawTexts: List<String>): Map<String, String> = withContext(Dispatchers.Default) {
        val result = HashMap<String, String>()
        val toTranslate = LinkedHashSet<String>()
        for (raw in rawTexts) {
            val clean = raw.trim()
            if (clean.isBlank() || alreadySpanish(clean)) {
                result[raw] = raw
                continue
            }
            val cached = esCache[clean]
            if (cached != null) {
                result[raw] = cached
            } else {
                toTranslate.add(clean)
            }
        }
        if (toTranslate.isEmpty()) return@withContext result

        val chunks = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        var currentLen = 0
        for (item in toTranslate) {
            if (current.size >= 8 || (current.isNotEmpty() && currentLen + item.length > 1200)) {
                chunks.add(current)
                current = mutableListOf()
                currentLen = 0
            }
            current.add(item)
            currentLen += item.length + 14
        }
        if (current.isNotEmpty()) chunks.add(current)

        val resolved = HashMap<String, String>()
        chunks.map { chunk ->
            async {
                val joined = chunk.joinToString("\n$SEP_MARKER\n")
                val batchOut = callGoogleGtx(joined)
                val parts = batchOut?.split(SEP_SPLIT_REGEX)?.map { it.trim() }.orEmpty()
                if (parts.size == chunk.size && parts.all { it.isNotBlank() }) {
                    chunk.indices.map { i -> chunk[i] to parts[i] }
                } else {
                    chunk.map { single ->
                        async { single to translateSingleFallback(single) }
                    }.awaitAll()
                }
            }
        }.awaitAll().flatten().forEach { (src, dst) ->
            if (dst.isNotBlank()) {
                if (esCache.size > 600) esCache.clear()
                esCache[src] = dst
                resolved[src] = dst
            }
        }

        for (raw in rawTexts) {
            if (raw !in result) {
                result[raw] = resolved[raw.trim()] ?: raw
            }
        }
        result
    }

    private suspend fun translateSingleFallback(text: String): String {
        callGoogleGtx(text)?.takeIf { it.isNotBlank() }?.let { return it }
        val encoded = runCatching { URLEncoder.encode(text.take(450), "UTF-8") }.getOrNull() ?: return text
        val mm = runCatching {
            HttpClientProvider.fetchJson("https://api.mymemory.translated.net/get?q=$encoded&langpair=en|es")
        }.getOrNull()
        val status = mm?.optInt("responseStatus", 0) ?: 0
        val out = mm?.optJSONObject("responseData")?.optString("translatedText")?.trim().orEmpty()
        return if (status == 200 && out.isNotBlank()) out else text
    }

    private suspend fun callGoogleGtx(text: String): String? = withContext(Dispatchers.Default) {
        val enc = runCatching { URLEncoder.encode(text, "UTF-8") }.getOrNull() ?: return@withContext null
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=es&dt=t&q=$enc"
        val raw = runCatching { HttpClientProvider.fetchText(url) }.getOrNull() ?: return@withContext null
        val root = runCatching { JSONArray(raw) }.getOrNull() ?: return@withContext null
        val segments = root.optJSONArray(0) ?: return@withContext null
        val sb = StringBuilder()
        for (i in 0 until segments.length()) {
            val seg = segments.optJSONArray(i) ?: continue
            val piece = seg.optString(0)
            if (piece.isNotEmpty() && piece != "null") sb.append(piece)
        }
        sb.toString().trim().takeIf { it.isNotBlank() }
    }
}
