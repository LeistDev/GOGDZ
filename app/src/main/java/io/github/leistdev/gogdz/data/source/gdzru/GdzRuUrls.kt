package io.github.leistdev.gogdz.data.source.gdzru

import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.SourceId
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * URL-политика адаптера gdz.ru: только https, только доверенные хосты,
 * картинки решений только из /attachments/images/tasks/, обложки только из /attachments/images/covers/.
 */
object GdzRuUrls {
    const val SOURCE_ID = "gdzru"
    const val BASE_URL = "https://gdz.ru"
    const val DOMAIN = "gdz.ru"

    val SOURCE = Source(
        id = SourceId(SOURCE_ID),
        displayName = "ГДЗ.ру",
        domain = DOMAIN,
        baseUrl = BASE_URL,
    )

    private val trustedHosts = setOf("gdz.ru", "www.gdz.ru")

    fun normalize(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val candidate = when {
            raw.startsWith("//") -> "https:$raw"
            raw.startsWith("/") -> BASE_URL + raw
            raw.startsWith("https://", ignoreCase = true) -> raw
            else -> return null
        }
        val parsed = candidate.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https") return null
        if (parsed.host !in trustedHosts) return null
        return parsed.newBuilder().fragment(null).build().toString()
    }

    /** Возвращает нормализованный путь на gdz.ru (например, /class-5/matematika/). */
    fun path(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val candidate = when {
            raw.startsWith("//") -> "https:$raw"
            raw.startsWith("/") -> BASE_URL + raw
            raw.startsWith("https://", ignoreCase = true) -> raw
            else -> return null
        }
        val parsed = candidate.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https") return null
        if (parsed.host !in trustedHosts) return null
        return parsed.encodedPath.ifEmpty { "/" }
    }

    fun pageUrl(path: String): String = BASE_URL + path

    fun taskImageUrl(raw: String?): String? = trustedAsset(raw, "/attachments/images/tasks/")

    fun coverUrl(raw: String?): String? = trustedAsset(raw, "/attachments/images/covers/")

    private fun trustedAsset(raw: String?, requiredPathPrefix: String): String? {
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
        if (!parsed.encodedPath.startsWith(requiredPathPrefix)) return null
        return parsed.newBuilder().fragment(null).build().toString()
    }

    fun textbookId(path: String): String = "$SOURCE_ID:$path"

    fun taskId(path: String): String = "$SOURCE_ID:$path"

    fun isOwnUrl(url: String, pathPrefix: String = "/"): Boolean {
        val path = path(url) ?: return false
        return path.startsWith(pathPrefix)
    }
}
