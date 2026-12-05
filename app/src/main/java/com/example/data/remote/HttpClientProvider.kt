package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object HttpClientProvider {
    private const val APP_USER_AGENT = "FGFootBall/1.0 (Android; https://fgfootball.app)"
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

    fun normalizeHttps(url: String?): String {
        val clean = url?.trim().orEmpty()
        if (clean.isBlank()) return ""
        return when {
            clean.startsWith("https://", ignoreCase = true) -> clean
            clean.startsWith("http://", ignoreCase = true) -> "https://" + clean.substring(7)
            clean.startsWith("//") -> "https:$clean"
            else -> clean
        }
    }

    private fun buildDispatcher(maxReq: Int, maxPerHost: Int): Dispatcher = Dispatcher().apply {
        maxRequests = maxReq
        maxRequestsPerHost = maxPerHost
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(buildDispatcher(maxReq = 32, maxPerHost = 10))
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val imageClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(buildDispatcher(maxReq = 16, maxPerHost = 6))
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request()
                val host = req.url.host.lowercase()
                val builder = req.newBuilder()
                if (host.contains("wikimedia.org") || host.contains("wikipedia.org")) {
                    builder.header("User-Agent", APP_USER_AGENT)
                } else {
                    builder.header("User-Agent", BROWSER_USER_AGENT)
                }
                if (host.contains("fotmob.com")) {
                    builder.header("Referer", "https://www.fotmob.com/")
                }
                chain.proceed(builder.build())
            }
            .build()
    }

    fun buildCoilImageLoader(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .okHttpClient(imageClient)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "fgfootball_image_cache"))
                    .maxSizeBytes(24L * 1024L * 1024L)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.RGB_565)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }

    suspend fun fetchText(url: String, customHeaders: Map<String, String> = emptyMap()): String? =
        withContext(Dispatchers.IO) {
            val safeUrl = normalizeHttps(url)
            if (safeUrl.isBlank()) return@withContext null
            val defaultUa = if (safeUrl.contains("wikipedia.org") || safeUrl.contains("wikidata.org")) {
                APP_USER_AGENT
            } else {
                BROWSER_USER_AGENT
            }
            val builder = Request.Builder()
                .url(safeUrl)
                .header("User-Agent", defaultUa)
                .header("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
            customHeaders.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.build()).execute().use { response ->
                if (response.code == 404) return@withContext null
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body?.string()
            }
        }

    private val urlExistsCache = ConcurrentHashMap<String, Boolean>()
    private val urlExistsSemaphore = Semaphore(6)

    suspend fun urlExists(url: String): Boolean = withContext(Dispatchers.IO) {
        val clean = normalizeHttps(url)
        if (!clean.startsWith("https://")) {
            return@withContext false
        }
        urlExistsCache[clean]?.let { return@withContext it }

        urlExistsSemaphore.withPermit {
            urlExistsCache[clean]?.let { return@withPermit it }
            val result: Boolean? = runCatching<Boolean?> {
                val headReq = Request.Builder().url(clean).head().build()
                val headVerdict: Boolean? = imageClient.newCall(headReq).execute().use { resp ->
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    val cl = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    when {
                        resp.isSuccessful -> {
                            val imageLike = ct.isBlank() || ct.startsWith("image/") || ct.contains("octet-stream")
                            imageLike && cl != 0L
                        }
                        resp.code == 404 || resp.code == 410 -> false
                        else -> null // 403/405/429/5xx -> retry with GET or treat as transient
                    }
                }
                if (headVerdict != null) return@runCatching headVerdict

                val getReq = Request.Builder().url(clean).header("Range", "bytes=0-1").build()
                imageClient.newCall(getReq).execute().use { resp ->
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    when {
                        resp.isSuccessful -> ct.isBlank() || ct.startsWith("image/") || ct.contains("octet-stream")
                        resp.code == 404 || resp.code == 410 -> false
                        else -> null // transient 403/429/5xx -> don't negative-cache
                    }
                }
            }.getOrNull()

            if (result != null) {
                if (urlExistsCache.size > 600) urlExistsCache.clear()
                urlExistsCache[clean] = result
            }
            result ?: false
        }
    }

    suspend fun fetchJson(url: String, customHeaders: Map<String, String> = emptyMap()): JSONObject? {
        val raw = fetchText(url, customHeaders) ?: return null
        return withContext(Dispatchers.Default) {
            runCatching { JSONObject(raw) }.getOrNull()
        }
    }
}
