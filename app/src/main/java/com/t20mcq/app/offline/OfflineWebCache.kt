package com.t20mcq.app.offline

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceResponse
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CachedPageMeta(
    val url: String,
    val title: String,
    val category: String,
    val savedAtMillis: Long,
    val sizeBytes: Long
)

data class CachedEntryMeta(
    val url: String,
    val mimeType: String,
    val encoding: String,
    val savedAtMillis: Long
)

/**
 * Native disk cache engine that automatically mirrors visited t20mcq.com pages
 * (and their same-origin CSS/JS/images) so students can browse the exact same
 * mobile website 100% offline—except Live Exams and Course Purchase.
 */
class OfflineWebCache(context: Context) {
    private val gson = Gson()
    private val rootDir = File(context.filesDir, "t20_offline_cache").apply { mkdirs() }
    private val bodyDir = File(rootDir, "bodies").apply { mkdirs() }
    private val metaDir = File(rootDir, "meta").apply { mkdirs() }
    private val pagesIndexFile = File(rootDir, "pages_index.json")

    private val maxAgeMillis = 30L * 24 * 60 * 60 * 1000 // 30 days
    private val indexLock = Any()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun getSavedPages(): List<CachedPageMeta> {
        synchronized(indexLock) {
            if (!pagesIndexFile.exists()) return emptyList()
            return runCatching {
                val type = object : TypeToken<List<CachedPageMeta>>() {}.type
                val list: List<CachedPageMeta> = gson.fromJson(pagesIndexFile.readText(), type) ?: emptyList()
                val now = System.currentTimeMillis()
                list.filter { now - it.savedAtMillis <= maxAgeMillis }
                    .sortedByDescending { it.savedAtMillis }
            }.getOrDefault(emptyList())
        }
    }

    fun getSavedPagesCount(): Int = getSavedPages().size

    fun hasCachedUrl(rawUrl: String): Boolean {
        val norm = RoutePolicy.normalizeUrl(rawUrl)
        val key = sha256(norm)
        val body = File(bodyDir, key)
        val meta = File(metaDir, "$key.json")
        if (!body.exists() || !meta.exists()) return false
        val parsed = runCatching { gson.fromJson(meta.readText(), CachedEntryMeta::class.java) }.getOrNull() ?: return false
        return System.currentTimeMillis() - parsed.savedAtMillis <= maxAgeMillis
    }

    fun getCachedWebResource(rawUrl: String): WebResourceResponse? {
        val norm = RoutePolicy.normalizeUrl(rawUrl)
        val key = sha256(norm)
        val body = File(bodyDir, key)
        val metaFile = File(metaDir, "$key.json")
        if (!body.exists() || !metaFile.exists()) return null

        val meta = runCatching { gson.fromJson(metaFile.readText(), CachedEntryMeta::class.java) }.getOrNull()
            ?: return null

        if (System.currentTimeMillis() - meta.savedAtMillis > maxAgeMillis) {
            body.delete()
            metaFile.delete()
            return null
        }

        return runCatching {
            val headers = mapOf(
                "X-T20-Offline-Cache" to "HIT",
                "Cache-Control" to "public, max-age=2592000"
            )
            WebResourceResponse(
                meta.mimeType,
                meta.encoding,
                200,
                "OK",
                headers,
                FileInputStream(body)
            )
        }.getOrNull()
    }

    /**
     * Silently downloads and stores the HTML page + its same-origin CSS/JS/images
     * using the WebView's active session cookie (so logged-in paid content works offline).
     */
    suspend fun mirrorPageWithAssets(
        url: String,
        pageTitle: String?,
        userAgent: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (!RoutePolicy.isCacheablePage(url)) return@withContext false

        val htmlBytes = fetchAndStoreResource(url, userAgent, recordAsPage = true, pageTitle = pageTitle)
            ?: return@withContext false

        val html = String(htmlBytes, Charsets.UTF_8)
        val assetUrls = extractSameOriginAssets(html, url)
        for (asset in assetUrls) {
            if (!hasCachedUrl(asset)) {
                fetchAndStoreResource(asset, userAgent, recordAsPage = false, pageTitle = null)
            }
        }
        true
    }

    /**
     * Crawls all pages (?page=1..N) of a study list (MCQ / Question Bank / Notes)
     * so the entire chapter is available offline with one tap.
     */
    suspend fun saveFullChapterOffline(
        startUrl: String,
        pageTitle: String?,
        userAgent: String,
        maxPages: Int = 35,
        onProgress: (savedPages: Int) -> Unit = {}
    ): Int = withContext(Dispatchers.IO) {
        if (!RoutePolicy.isCacheablePage(startUrl)) return@withContext 0

        val visited = mutableSetOf<String>()
        var currentUrl: String? = RoutePolicy.normalizeUrl(startUrl)
        var count = 0

        while (currentUrl != null && count < maxPages) {
            val norm = RoutePolicy.normalizeUrl(currentUrl)
            if (visited.contains(norm)) break
            visited.add(norm)

            val htmlBytes = fetchAndStoreResource(
                url = norm,
                userAgent = userAgent,
                recordAsPage = true,
                pageTitle = if (count == 0) pageTitle else "$pageTitle (Page ${count + 1})"
            ) ?: break

            count++
            onProgress(count)

            val html = String(htmlBytes, Charsets.UTF_8)
            val assets = extractSameOriginAssets(html, norm)
            for (asset in assets) {
                if (!hasCachedUrl(asset)) {
                    fetchAndStoreResource(asset, userAgent, recordAsPage = false, pageTitle = null)
                }
            }

            currentUrl = extractNextPaginationUrl(html, norm)
        }
        count
    }

    fun clearAll() {
        synchronized(indexLock) {
            bodyDir.listFiles()?.forEach { it.delete() }
            metaDir.listFiles()?.forEach { it.delete() }
            if (pagesIndexFile.exists()) pagesIndexFile.delete()
        }
    }

    fun buildOfflineNoticeResponse(requestedUrl: String, onlineOnlyBlocked: Boolean): WebResourceResponse {
        val html = buildOfflineHtml(requestedUrl, onlineOnlyBlocked)
        return WebResourceResponse(
            "text/html",
            "UTF-8",
            200,
            "OK",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))
        )
    }

    fun buildOfflineHtml(requestedUrl: String, onlineOnlyBlocked: Boolean): String {
        val saved = getSavedPages()
        val df = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

        val heading = when {
            onlineOnlyBlocked && RoutePolicy.isLiveExamRoute(requestedUrl) ->
                "Internet Required for Live Exams"
            onlineOnlyBlocked && RoutePolicy.isCoursePurchaseRoute(requestedUrl) ->
                "Internet Required for Course Purchase"
            onlineOnlyBlocked ->
                "Internet Required for This Feature"
            else ->
                "You're Offline"
        }

        val subtitle = when {
            onlineOnlyBlocked ->
                "Live Exams, Login, and Course Purchase require an active internet connection. You can still study all your saved offline pages below!"
            saved.isEmpty() ->
                "Connect to the internet once and browse your MCQ, Notes, Model Test, or Question Bank chapters — they will automatically save for offline study."
            else ->
                "This page hasn't been visited while online yet. Tap any of your ${saved.size} saved pages below to keep studying offline:"
        }

        val grouped = saved.groupBy { it.category }
        val listHtml = buildString {
            for ((cat, items) in grouped) {
                append("<h2 class='cat'>${escapeHtml(cat)} (${items.size})</h2>")
                for (item in items) {
                    val dateStr = df.format(Date(item.savedAtMillis))
                    append(
                        """
                        <a class='card' href='${escapeHtml(item.url)}'>
                            <div class='title'>${escapeHtml(item.title)}</div>
                            <div class='meta'>Saved $dateStr</div>
                        </a>
                        """.trimIndent()
                    )
                }
            }
        }

        return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>Offline - T20MCQ</title>
          <style>
            body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; background: #F8FAFC; color: #0F172A; }
            .top { background: #0F294A; color: #fff; padding: 22px 18px; }
            .top h1 { margin: 0 0 6px; font-size: 20px; }
            .top p { margin: 0; font-size: 13px; color: #CBD5E1; line-height: 1.5; }
            .actions { display: flex; gap: 10px; margin-top: 14px; }
            .btn { display: inline-block; padding: 10px 16px; border-radius: 10px; font-weight: 600; font-size: 13px; text-decoration: none; border: none; cursor: pointer; }
            .btn-primary { background: #10B981; color: #fff; }
            .btn-outline { background: rgba(255,255,255,0.14); color: #fff; }
            .wrap { padding: 16px; max-width: 680px; margin: 0 auto; }
            .cat { font-size: 13px; text-transform: uppercase; letter-spacing: .04em; color: #475569; margin: 18px 0 8px; }
            .card { display: block; background: #fff; border: 1px solid #E2E8F0; border-radius: 12px; padding: 14px; margin-bottom: 10px; text-decoration: none; color: inherit; }
            .title { font-weight: 600; font-size: 15px; color: #0F172A; }
            .meta { font-size: 12px; color: #64748B; margin-top: 4px; }
          </style>
        </head>
        <body>
          <div class="top">
            <h1>${escapeHtml(heading)}</h1>
            <p>${escapeHtml(subtitle)}</p>
            <div class="actions">
              <button class="btn btn-primary" onclick="location.reload()">Try Again</button>
              <button class="btn btn-outline" onclick="history.back()">Go Back</button>
              <a class="btn btn-outline" href="https://t20mcq.com/">Home</a>
            </div>
          </div>
          <div class="wrap">
            $listHtml
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    private fun fetchAndStoreResource(
        url: String,
        userAgent: String,
        recordAsPage: Boolean,
        pageTitle: String?
    ): ByteArray? {
        return runCatching {
            val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "*/*")
            if (!cookie.isNullOrBlank()) {
                reqBuilder.header("Cookie", cookie)
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                // If redirected to login, do not overwrite a cached study page with a login page
                val finalUrl = resp.request.url.toString()
                if (recordAsPage && RoutePolicy.isOnlineOnlyRoute(finalUrl)) return null

                val bytes = resp.body?.bytes() ?: return null
                // Safety cap: skip huge video/binary files > 10 MB
                if (bytes.size > 10 * 1024 * 1024) return null

                val contentType = resp.header("Content-Type") ?: "text/html; charset=utf-8"
                val mimeType = contentType.substringBefore(";").trim().ifEmpty { "text/html" }
                val encoding = if (contentType.contains("charset=", ignoreCase = true)) {
                    contentType.substringAfter("charset=").substringBefore(";").trim()
                } else "UTF-8"

                val norm = RoutePolicy.normalizeUrl(url)
                val key = sha256(norm)
                val now = System.currentTimeMillis()

                File(bodyDir, key).writeBytes(bytes)
                File(metaDir, "$key.json").writeText(
                    gson.toJson(CachedEntryMeta(norm, mimeType, encoding, now))
                )

                if (recordAsPage && mimeType.contains("html", ignoreCase = true)) {
                    val cleanTitle = (pageTitle?.takeIf { it.isNotBlank() }
                        ?: extractHtmlTitle(String(bytes, Charsets.UTF_8))
                        ?: RoutePolicy.categoryLabel(norm))
                        .replace(" - T20MCQ", "")
                        .trim()

                    upsertPageMeta(
                        CachedPageMeta(
                            url = norm,
                            title = cleanTitle.ifEmpty { norm },
                            category = RoutePolicy.categoryLabel(norm),
                            savedAtMillis = now,
                            sizeBytes = bytes.size.toLong()
                        )
                    )
                }
                bytes
            }
        }.getOrNull()
    }

    private fun upsertPageMeta(item: CachedPageMeta) {
        synchronized(indexLock) {
            val current = getSavedPages().filterNot { it.url == item.url }.toMutableList()
            current.add(0, item)
            val trimmed = current.take(250)
            pagesIndexFile.writeText(gson.toJson(trimmed))
        }
    }

    private fun extractHtmlTitle(html: String): String? {
        val m = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
        return m?.groupValues?.getOrNull(1)?.trim()?.take(120)
    }

    private fun extractSameOriginAssets(html: String, baseUrl: String): List<String> {
        val found = LinkedHashSet<String>()
        val attrRegex = Regex("""(?:href|src)\s*=\s*["']([^"'#]+)["']""", RegexOption.IGNORE_CASE)
        val base = runCatching { URL(baseUrl) }.getOrNull() ?: return emptyList()

        for (match in attrRegex.findAll(html)) {
            val raw = match.groupValues[1].trim()
            if (raw.startsWith("data:") || raw.startsWith("blob:") || raw.startsWith("javascript:")) continue
            val resolved = runCatching { URL(base, raw).toString() }.getOrNull() ?: continue
            if (RoutePolicy.isSiteHost(resolved) && RoutePolicy.isStaticAsset(resolved)) {
                found.add(RoutePolicy.normalizeUrl(resolved))
            }
        }
        return found.take(80)
    }

    private fun extractNextPaginationUrl(html: String, baseUrl: String): String? {
        val relNext = Regex("""<a[^>]+rel=["']next["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<a[^>]+href=["']([^"']+)["'][^>]+rel=["']next["']""", RegexOption.IGNORE_CASE).find(html)
            ?: return null
        val raw = relNext.groupValues[1].replace("&amp;", "&").trim()
        return runCatching { URL(URL(baseUrl), raw).toString() }.getOrNull()
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }
}
