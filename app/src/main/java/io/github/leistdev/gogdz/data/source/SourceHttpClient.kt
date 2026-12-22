package io.github.leistdev.gogdz.data.source

/**
 * Единый HTTP-слой источников. Все запросы идут через него: куки, User-Agent,
 * ограничение частоты, ретраи и HTTPS-политика живут здесь, а не в адаптерах.
 */
interface SourceHttpClient {
    suspend fun fetchText(url: String): String
    suspend fun fetchBytes(url: String, maxBytes: Long = DEFAULT_IMAGE_MAX_BYTES): ByteArray

    companion object {
        const val DEFAULT_IMAGE_MAX_BYTES: Long = 15L * 1024 * 1024
    }
}
