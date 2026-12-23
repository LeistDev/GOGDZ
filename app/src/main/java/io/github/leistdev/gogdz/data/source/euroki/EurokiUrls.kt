package io.github.leistdev.gogdz.data.source.euroki

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.SourceId
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * URL-политика euroki.org: страницы только на www.euroki.org в разделе /gdz/ru/,
 * картинки решений — только с imgs.euroki.org/books/ и www.euroki.org/system/books/txt_images/.
 * Запрещённые robots.txt пути (/search, /api/, /download, /similar и т.п.) не запрашиваются.
 */
object EurokiUrls {
    const val SOURCE_ID = "euroki"
    const val DOMAIN = "euroki.org"
    const val BASE_URL = "https://www.euroki.org"
    const val IMAGE_HOST = "imgs.euroki.org"

    val SOURCE = Source(
        id = SourceId(SOURCE_ID),
        displayName = "ОК ГДЗ",
        domain = DOMAIN,
        baseUrl = BASE_URL,
    )

    private val trustedHosts = setOf("www.euroki.org", "euroki.org")
    private val bookPathRegex = Regex("^/gdz/ru/[a-z0-9_\\-]+/\\d{1,2}_klass/[^/]+$")
    private val taskPathRegex = Regex("^/gdz/ru/[a-z0-9_\\-]+/\\d{1,2}_klass/[^/]+/[^/]+$")

    private val forbiddenPrefixes = listOf(
        "/admin",
        "/search",
        "/api/",
        "/v1/",
        "/book_suggest",
        "/get_banner",
        "/similar",
        "/levelup",
        "/remove_book",
        "/koza_like",
        "/page_like",
        "/koza_quiz",
        "/gdz_paragraph_quiz",
        "/koza_errors",
        "/gdz_errors",
        "/gdz_book_errors",
        "/play",
        "/download",
        "/laim",
        "/popunder.html",
    )

    fun normalize(url: String?): String? {
        val parsed = parsePage(url) ?: return null
        val path = parsed.encodedPath
        if (!path.startsWith("/gdz/ru/") || isForbidden(path)) return null
        return BASE_URL + path
    }

    fun path(url: String?): String? = parsePage(url)?.encodedPath?.ifEmpty { "/" }

    fun pageUrl(path: String): String = BASE_URL + path

    fun subjectUrl(subjectSlug: String, gradeNumber: Int): String =
        "$BASE_URL/gdz/ru/$subjectSlug/${gradeNumber}_klass"

    fun textbookId(path: String): String = "$SOURCE_ID:$path"

    fun taskId(url: String?): String? {
        val normalized = normalize(url) ?: return null
        val path = path(normalized) ?: return null
        return if (isTaskPath(path)) "$SOURCE_ID:$path" else null
    }

    fun taskUrl(raw: String?): String? {
        val normalized = normalize(raw) ?: return null
        val path = path(normalized) ?: return null
        return normalized.takeIf { isTaskPath(path) }
    }

    fun isBookUrl(url: String?): Boolean {
        val path = path(url) ?: return false
        return !isForbidden(path) && bookPathRegex.matches(path)
    }

    fun isTaskUrl(url: String?): Boolean {
        val path = path(url) ?: return false
        return !isForbidden(path) && taskPathRegex.matches(path)
    }

    fun requireBookUrl(url: String?) {
        if (!isBookUrl(url)) throw SourceException.ParseError("Недопустимый адрес учебника источника")
    }

    fun requireTaskUrl(url: String?) {
        if (!isTaskUrl(url)) throw SourceException.ParseError("Недопустимый адрес задания источника")
    }

    /** Картинка решения: фото-ответ с imgs.euroki.org или inline-картинка из txt_images. */
    fun solutionImageUrl(raw: String?): String? {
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
        val host = parsed.host.lowercase()
        val path = parsed.encodedPath
        val allowed = when (host) {
            IMAGE_HOST -> path.startsWith("/books/")
            "www.euroki.org", "euroki.org" -> path.startsWith("/system/books/txt_images/")
            else -> false
        }
        if (!allowed) return null
        return parsed.newBuilder().fragment(null).build().toString()
    }

    fun coverUrl(raw: String?): String? {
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
        if (parsed.host.lowercase() != IMAGE_HOST && parsed.host.lowercase() !in trustedHosts) return null
        if (!parsed.encodedPath.startsWith("/system/books/covers/")) return null
        return parsed.newBuilder().fragment(null).build().toString()
    }

    fun subjectSlugValid(slug: String): Boolean = Regex("^[a-z0-9_\\-]+$").matches(slug)

    private fun isTaskPath(path: String): Boolean =
        taskPathRegex.matches(path) && !isForbidden(path)

    private fun parsePage(raw: String?): HttpUrl? {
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
        if (parsed.host.lowercase() !in trustedHosts) return null
        return parsed
    }

    private fun isForbidden(path: String): Boolean {
        val lower = path.lowercase()
        return forbiddenPrefixes.any { lower.startsWith(it) }
    }
}
