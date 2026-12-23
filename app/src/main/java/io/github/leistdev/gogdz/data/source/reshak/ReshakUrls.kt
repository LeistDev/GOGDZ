package io.github.leistdev.gogdz.data.source.reshak

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.SourceId
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * URL-политика reshak.ru: только https и доверенные хосты, только разрешённые robots.txt
 * разделы (/tag/, /reshebniki/, /otvet/ и картинки /reshebniki/, /pic/).
 */
object ReshakUrls {
    const val SOURCE_ID = "reshak"
    const val DOMAIN = "reshak.ru"
    const val BASE_URL = "https://reshak.ru"

    val SOURCE = Source(
        id = SourceId(SOURCE_ID),
        displayName = "Решак",
        domain = DOMAIN,
        baseUrl = BASE_URL,
    )

    private val trustedHosts = setOf("reshak.ru", "www.reshak.ru")
    private val rootBookPath = Regex("^/[a-z0-9_-]+/index\\.(html|php)$")

    /** Основные запреты из robots.txt, актуального на 23.12.2026. */
    private val forbiddenPrefixes = listOf(
        "/engine/",
        "/user/",
        "/newposts/",
        "/statistics.html",
        "/d/",
        "/catalog/",
        "/lastnews/",
        "/download/",
        "/skachat_free.php",
        "/print.html",
        "/task.html",
        "/add.html",
        "/zakaz.php",
        "/change.html",
        "/dictionary.html",
        "/error.html",
        "/err404.html",
        "/feadback.html",
        "/information.htm",
        "/teoria.htm",
        "/zakaz.htm",
        "/price.htm",
        "/news.htm",
        "/create.html",
        "/advocacy.html",
        "/otvet/otvet1.php",
        "/otvet/otvet2.php",
        "/otvet/otvet3.php",
        "/otvet/otvet1-x.php",
        "/otvet/otvet2-x.php",
        "/otvet/otvet3-x.php",
    )

    fun normalize(url: String?): String? {
        val parsed = parse(url) ?: return null
        if (isForbidden(parsed.encodedPath)) return null
        return buildString {
            append(BASE_URL)
            append(parsed.encodedPath)
            parsed.encodedQuery?.let { append('?').append(it) }
        }
    }

    fun path(url: String?): String? {
        val parsed = parse(url) ?: return null
        return parsed.encodedPath.ifEmpty { "/" }
    }

    fun query(url: String?): String? = parse(url)?.encodedQuery

    fun pageUrl(path: String): String = BASE_URL + path

    fun assetUrl(raw: String?): String? {
        val normalized = normalize(raw) ?: return null
        val path = path(normalized) ?: return null
        if (!path.startsWith("/reshebniki/") && !path.startsWith("/pic/")) return null
        return normalized
    }

    fun textbookId(path: String): String = "$SOURCE_ID:$path"

    fun taskId(url: String?): String? {
        val normalized = normalize(url) ?: return null
        val path = path(normalized) ?: return null
        if (!isTaskPath(path)) return null
        val query = query(normalized)
        return buildString {
            append(SOURCE_ID).append(':').append(path)
            if (!query.isNullOrEmpty()) append('?').append(query)
        }
    }

    fun taskUrl(raw: String?): String? {
        val normalized = normalize(raw) ?: return null
        val path = path(normalized) ?: return null
        return normalized.takeIf { isTaskPath(path) }
    }

    fun isTaskPath(path: String): Boolean =
        path.startsWith("/otvet/") && path.endsWith(".php") && !isForbidden(path)

    fun isOwnUrl(url: String?, pathPrefix: String = "/"): Boolean {
        val path = path(url) ?: return false
        return path.startsWith(pathPrefix) && !isForbidden(path)
    }

    fun isBookUrl(url: String?): Boolean {
        val path = path(url) ?: return false
        if (isForbidden(path)) return false
        return path.startsWith("/reshebniki/") || rootBookPath.matches(path)
    }

    fun requireBookUrl(url: String?) {
        if (!isBookUrl(url)) throw SourceException.ParseError("Недопустимый адрес учебника источника")
    }

    fun requireTaskUrl(url: String?) {
        val path = path(url) ?: throw SourceException.ParseError("Недопустимый адрес задания источника")
        if (!isTaskPath(path)) throw SourceException.ParseError("Недопустимый адрес задания источника")
    }

    private fun parse(raw: String?): HttpUrl? {
        val candidate = raw?.trim().orEmpty()
        if (candidate.isEmpty()) return null
        val absolute = when {
            candidate.startsWith("//") -> "https:$candidate"
            candidate.startsWith("/") -> BASE_URL + candidate
            candidate.startsWith("https://", ignoreCase = true) -> candidate
            else -> return null
        }
        val parsed = absolute.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https") return null
        if (parsed.host !in trustedHosts) return null
        return parsed.newBuilder().fragment(null).build()
    }

    private fun isForbidden(path: String): Boolean {
        val lower = path.lowercase()
        return forbiddenPrefixes.any { lower.startsWith(it) }
    }
}
