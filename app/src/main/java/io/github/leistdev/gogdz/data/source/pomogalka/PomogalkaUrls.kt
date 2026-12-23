package io.github.leistdev.gogdz.data.source.pomogalka

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.SourceId
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * URL-политика pomogalka.me. Страницы — только каталог /{N}-klass/{subject}/{book}/{task}/
 * на https://pomogalka.me; картинки — только из разрешённых robots.txt путей (/img/, /gdz/upload/).
 * Запрещённые robots.txt пути (/img-res/, /users/, /favorites/, /search, /shop/ и т.п.)
 * отклоняются до запроса.
 */
object PomogalkaUrls {
    const val SOURCE_ID = "pomogalka"
    const val DOMAIN = "pomogalka.me"
    const val BASE_URL = "https://pomogalka.me"

    val SOURCE = Source(
        id = SourceId(SOURCE_ID),
        displayName = "Помогалка",
        domain = DOMAIN,
        baseUrl = BASE_URL,
    )

    private val trustedHosts = setOf("pomogalka.me", "www.pomogalka.me")
    private val gradePathRegex = Regex("^/\\d{1,2}-klass/?$")
    private val subjectPathRegex = Regex("^/\\d{1,2}-klass/[a-z0-9_\\-]+/?$")
    private val bookPathRegex = Regex("^/\\d{1,2}-klass/[a-z0-9_\\-]+/[a-z0-9_\\-]+/?$")
    private val taskPathRegex = Regex("^/\\d{1,2}-klass/[a-z0-9_\\-]+/[a-z0-9_\\-]+/[^/]+/?$")

    private val forbiddenPrefixes = listOf(
        "/admin",
        "/search",
        "/hostcmsfiles",
        "/modules/",
        "/captcha.php",
        "/users/",
        "/favorites/",
        "/img-res/",
        "/shop/",
        "/www/",
    )

    fun normalize(url: String?): String? {
        val parsed = parse(url) ?: return null
        val path = parsed.encodedPath
        if (isForbidden(path, parsed)) return null
        if (path != "/" && !gradePathRegex.matches(path) && !subjectPathRegex.matches(path) &&
            !bookPathRegex.matches(path) && !taskPathRegex.matches(path)
        ) {
            return null
        }
        return BASE_URL + path
    }

    fun path(url: String?): String? {
        val parsed = parse(url) ?: return null
        return parsed.encodedPath.ifEmpty { "/" }
    }

    fun pageUrl(path: String): String = BASE_URL + path

    fun gradeUrl(gradeNumber: Int): String = "$BASE_URL/$gradeNumber-klass/"

    fun subjectUrl(gradeNumber: Int, subjectSlug: String): String =
        "$BASE_URL/$gradeNumber-klass/$subjectSlug/"

    fun textbookId(path: String): String = "$SOURCE_ID:$path"

    fun taskId(url: String?): String? {
        val normalized = normalize(url) ?: return null
        val path = path(normalized) ?: return null
        return if (taskPathRegex.matches(path)) "$SOURCE_ID:$path" else null
    }

    fun taskUrl(raw: String?): String? {
        val normalized = normalize(raw) ?: return null
        val path = path(normalized) ?: return null
        return normalized.takeIf { taskPathRegex.matches(path) }
    }

    fun isGradeUrl(url: String?): Boolean {
        val path = path(url) ?: return false
        val parsed = parse(url) ?: return false
        return gradePathRegex.matches(path) && !isForbidden(path, parsed)
    }

    fun isSubjectUrl(url: String?): Boolean {
        val path = path(url) ?: return false
        val parsed = parse(url) ?: return false
        return subjectPathRegex.matches(path) && !isForbidden(path, parsed)
    }

    fun isBookUrl(url: String?): Boolean {
        val path = path(url) ?: return false
        val parsed = parse(url) ?: return false
        return bookPathRegex.matches(path) && !isForbidden(path, parsed)
    }

    fun isTaskUrl(url: String?): Boolean {
        val path = path(url) ?: return false
        val parsed = parse(url) ?: return false
        return taskPathRegex.matches(path) && !isForbidden(path, parsed)
    }

    fun requireBookUrl(url: String?) {
        if (!isBookUrl(url)) throw SourceException.ParseError("Недопустимый адрес учебника источника")
    }

    fun requireTaskUrl(url: String?) {
        if (!isTaskUrl(url)) throw SourceException.ParseError("Недопустимый адрес задания источника")
    }

    /** Картинка решения или обложки: только разрешённые robots.txt пути. */
    fun assetUrl(raw: String?): String? {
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
        val path = parsed.encodedPath
        if (isForbidden(path, parsed)) return null
        if (!path.startsWith("/img/") && !path.startsWith("/gdz/upload/")) return null
        return parsed.newBuilder().fragment(null).build().toString()
    }

    fun subjectSlugValid(slug: String): Boolean = Regex("^[a-z0-9_\\-]+$").matches(slug)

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
        if (parsed.host.lowercase() !in trustedHosts) return null
        return parsed
    }

    private fun isForbidden(path: String, url: HttpUrl): Boolean {
        val lower = path.lowercase()
        if (forbiddenPrefixes.any { lower.startsWith(it) }) return true
        val query = url.encodedQuery?.lowercase().orEmpty()
        return query.contains("hostcmsaction=")
    }
}
