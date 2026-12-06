package com.t20mcq.app.offline

import java.net.URL

/**
 * Pure-Kotlin URL policy matching t20mcq.com's exact routes.
 * Keeps Live Exams & Course Purchase online-only while enabling
 * full offline caching for all other study pages.
 */
object RoutePolicy {
    private val SITE_HOSTS = setOf("t20mcq.com", "www.t20mcq.com")

    private val IN_APP_AUTH_AND_PAYMENT_SUFFIXES = listOf(
        "t20mcq.com",
        "accounts.google.com",
        "accounts.youtube.com",
        "google.com",
        "gstatic.com",
        "googleusercontent.com",
        "googleapis.com",
        "facebook.com",
        "fbcdn.net",
        "bkash.com",
        "bka.sh",
        "mynagad.com",
        "nagad.com.bd"
    )

    private val ONLINE_ONLY_PREFIXES = listOf(
        "/live-exam",
        "/course",
        "/user/purchase-course",
        "/user/packages",
        "/bkash",
        "/nagad",
        "/payment-",
        "/user/points/buy",
        "/user/login",
        "/user/register",
        "/login",
        "/register",
        "/logout",
        "/auth/",
        "/forgot-password",
        "/reset-password",
        "/ai/explain",
        "/admin"
    )

    fun extractHost(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return try {
            (URL(url).host ?: "").lowercase()
        } catch (_: Exception) {
            ""
        }
    }

    fun extractPath(url: String?): String {
        if (url.isNullOrBlank()) return "/"
        return try {
            val p = URL(url).path
            if (p.isNullOrBlank()) "/" else p.lowercase()
        } catch (_: Exception) {
            "/"
        }
    }

    fun isSiteHost(url: String?): Boolean {
        return extractHost(url) in SITE_HOSTS
    }

    fun isAllowedInWebView(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        if (lower.startsWith("about:") || lower.startsWith("data:") || lower.startsWith("javascript:")) {
            return true
        }
        val host = extractHost(url)
        if (host.isEmpty()) return false
        return IN_APP_AUTH_AND_PAYMENT_SUFFIXES.any { suffix ->
            host == suffix || host.endsWith(".$suffix")
        }
    }

    fun isOnlineOnlyRoute(url: String?): Boolean {
        if (!isSiteHost(url)) return false
        val path = extractPath(url)
        return ONLINE_ONLY_PREFIXES.any { prefix ->
            path == prefix || path.startsWith("$prefix/") || path.startsWith(prefix)
        }
    }

    fun isLiveExamRoute(url: String?): Boolean {
        if (!isSiteHost(url)) return false
        val path = extractPath(url)
        return path == "/live-exam" || path.startsWith("/live-exam/")
    }

    fun isCoursePurchaseRoute(url: String?): Boolean {
        if (!isSiteHost(url)) return false
        val path = extractPath(url)
        return path == "/course" ||
            path.startsWith("/course/") ||
            path.startsWith("/user/purchase-course") ||
            path.startsWith("/user/packages") ||
            path.startsWith("/bkash") ||
            path.startsWith("/nagad") ||
            path.startsWith("/user/points/buy")
    }

    fun isLogoutRoute(url: String?): Boolean {
        if (!isSiteHost(url)) return false
        return extractPath(url) == "/logout"
    }

    fun isStaticAsset(url: String?): Boolean {
        val path = extractPath(url)
        return path.startsWith("/build/") ||
            path.startsWith("/asset/") ||
            path.startsWith("/assets/") ||
            path.startsWith("/images/") ||
            path.startsWith("/storage/") ||
            path.endsWith(".css") ||
            path.endsWith(".js") ||
            path.endsWith(".png") ||
            path.endsWith(".jpg") ||
            path.endsWith(".jpeg") ||
            path.endsWith(".webp") ||
            path.endsWith(".svg") ||
            path.endsWith(".woff") ||
            path.endsWith(".woff2") ||
            path.endsWith(".ttf") ||
            path.endsWith(".ico")
    }

    fun isCacheablePage(url: String?): Boolean {
        if (!isSiteHost(url)) return false
        if (isOnlineOnlyRoute(url)) return false
        if (isStaticAsset(url)) return false
        val path = extractPath(url)
        if (path == "/sw.js" || path == "/offline" || path == "/offline-library") return false
        return true
    }

    fun isPaginatedStudyPage(url: String?): Boolean {
        if (!isCacheablePage(url)) return false
        val path = extractPath(url)
        return path.startsWith("/mcq/") ||
            path.startsWith("/question-bank/") ||
            path.startsWith("/notes/") ||
            path.startsWith("/model-test/")
    }

    fun normalizeUrl(url: String): String {
        return try {
            val parsed = URL(url)
            val scheme = (parsed.protocol ?: "https").lowercase()
            val host = (parsed.host ?: "t20mcq.com").lowercase()
            val rawPath = parsed.path?.takeIf { it.isNotEmpty() } ?: "/"
            val path = if (rawPath.length > 1 && rawPath.endsWith("/")) rawPath.dropLast(1) else rawPath
            val query = parsed.query
            val cleanQuery = if (query.isNullOrBlank()) {
                null
            } else {
                val filtered = query.split("&").filterNot { it == "page=1" || it.isBlank() }
                if (filtered.isEmpty()) null else filtered.joinToString("&")
            }
            if (cleanQuery != null) "$scheme://$host$path?$cleanQuery" else "$scheme://$host$path"
        } catch (_: Exception) {
            url.substringBefore("#")
        }
    }

    fun categoryLabel(url: String): String {
        val path = extractPath(url)
        return when {
            path == "/" -> "Home"
            path.startsWith("/mcq") -> "MCQ Practice"
            path.startsWith("/notes") -> "Notes"
            path.startsWith("/question-bank") -> "Question Bank"
            path.startsWith("/model-test") -> "Model Tests"
            path.startsWith("/self-test") -> "Self Tests"
            path.startsWith("/blog") -> "Blog"
            path.startsWith("/video") -> "Videos"
            path.startsWith("/course") -> "Courses"
            else -> "Saved Pages"
        }
    }
}
