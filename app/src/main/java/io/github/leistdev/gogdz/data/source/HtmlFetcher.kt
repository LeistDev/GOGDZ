package io.github.leistdev.gogdz.data.source

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.Charset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * HTTP-клиент GOGDZ: OkHttp, собственная память кук, вежливый лимит по хосту,
 * ретраи с экспоненциальной задержкой и джиттером, только HTTPS и ограничение размера.
 */
class HtmlFetcher(
    userAgent: String,
    private val allowInsecureHttpForTests: Boolean = false,
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val random: Random = Random.Default,
    private val maxAttempts: Int = 3,
    private val maxHtmlBytes: Long = 5L * 1024 * 1024,
    private val minHostIntervalMs: Long = 200L,
    private val maxDelayMs: Long = 30_000L,
) : SourceHttpClient {

    private val cookieJar = MemoryCookieJar()
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", userAgent)
                    .header("Accept-Language", "ru-RU,ru;q=0.9")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private val gates = ConcurrentHashMap<String, HostGate>()

    override suspend fun fetchText(url: String): String {
        val payload = fetch(url, maxHtmlBytes, accept = "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5")
        val text = decodeText(payload.bytes, payload.contentType)
        if (looksBlocked(text)) {
            throw SourceException.Blocked("Источник вернул страницу проверки")
        }
        return text
    }

    override suspend fun fetchBytes(url: String, maxBytes: Long): ByteArray {
        return fetch(url, maxBytes, accept = "image/*,*/*;q=0.5").bytes
    }

    private suspend fun fetch(url: String, maxBytes: Long, accept: String): Payload {
        val validated = validateUrl(url)
        val gate = gates.computeIfAbsent(validated.host) { HostGate() }
        return gate.semaphore.withPermit {
            var lastFailure: SourceException? = null
            for (attempt in 0 until maxAttempts) {
                try {
                    return@withPermit gate.withRateLimit(clock, sleeper, minHostIntervalMs) {
                        executeWithRedirects(validated, maxBytes, accept)
                    }
                } catch (e: RetryableException) {
                    lastFailure = e.sourceError
                    if (attempt < maxAttempts - 1) {
                        val backoff = min(500L shl attempt, 4_000L) + random.nextLong(0, 250)
                        val delayMs = min(maxOf(backoff, e.retryAfterMs ?: 0L), maxDelayMs)
                        sleeper(delayMs)
                    }
                }
            }
            throw lastFailure ?: SourceException.NetworkUnavailable("Не удалось выполнить запрос")
        }
    }

    private suspend fun executeWithRedirects(
        start: HttpUrl,
        maxBytes: Long,
        accept: String,
    ): Payload {
        var current = start
        var redirects = 0
        while (true) {
            val request = Request.Builder()
                .url(current)
                .header("Accept", accept)
                .build()
            val response = try {
                client.newCall(request).await()
            } catch (e: IOException) {
                throw RetryableException(
                    sourceError = SourceException.NetworkUnavailable("Нет подключения к интернету", e),
                )
            }
            val payload: Payload? = response.use { resp ->
                val code = resp.code
                if (resp.isRedirect) {
                    val location = resp.header("Location")
                        ?: throw SourceException.HttpError(code, "Редирект без адреса")
                    if (redirects >= MAX_REDIRECTS) {
                        throw SourceException.HttpError(code, "Слишком много редиректов")
                    }
                    val resolved = current.resolve(location)
                        ?: throw SourceException.HttpError(code, "Некорректный редирект")
                    if (!isSchemeAllowed(resolved)) {
                        throw SourceException.HttpError(code, "Разрешены только HTTPS-редиректы")
                    }
                    redirects++
                    current = resolved
                    return@use null
                }
                when (code) {
                    401, 403, 407 -> throw SourceException.Blocked("Доступ к источнику ограничен (HTTP $code)")
                    404, 410 -> throw SourceException.NotFound("Страница не найдена")
                    429 -> throw RetryableException(
                        sourceError = SourceException.Blocked("Слишком много запросов к источнику"),
                        retryAfterMs = parseRetryAfter(resp.header("Retry-After")),
                    )
                    in 500..599 -> throw RetryableException(sourceError = SourceException.HttpError(code))
                    !in 200..299 -> throw SourceException.HttpError(code)
                }
                val body = resp.body
                val contentLength = body.contentLength()
                if (contentLength > maxBytes) {
                    throw SourceException.HttpError(413, "Ответ слишком большой")
                }
                val bytes = readLimited(body.byteStream(), maxBytes)
                Payload(bytes, body.contentType())
            }
            if (payload != null) return payload
        }
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Long): ByteArray {
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw SourceException.HttpError(413, "Ответ слишком большой")
                }
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    private fun validateUrl(url: String): HttpUrl {
        val parsed = url.trim().toHttpUrlOrNull()
            ?: throw SourceException.HttpError(0, "Некорректный адрес")
        if (!isSchemeAllowed(parsed)) {
            throw SourceException.HttpError(0, "Разрешён только HTTPS")
        }
        return parsed
    }

    private fun isSchemeAllowed(url: HttpUrl): Boolean =
        url.scheme == "https" || (allowInsecureHttpForTests && url.scheme == "http")

    private fun decodeText(bytes: ByteArray, contentType: MediaType?): String {
        val headerCharset = contentType?.charset()
        val charset = headerCharset
            ?: detectMetaCharset(bytes)?.let { name ->
                try {
                    Charset.forName(name)
                } catch (_: Exception) {
                    null
                }
            }
            ?: Charsets.UTF_8
        return String(bytes, charset).removePrefix("\uFEFF")
    }

    private fun detectMetaCharset(bytes: ByteArray): String? {
        val prefixLength = min(bytes.size, 4096)
        val preview = String(bytes, 0, prefixLength, Charsets.ISO_8859_1)
        return META_CHARSET_REGEX.find(preview)?.groupValues?.getOrNull(1)
    }

    private fun looksBlocked(text: String): Boolean {
        if (text.length > 200_000) return false
        val lower = text.lowercase()
        return BLOCK_MARKERS.any { lower.contains(it) }
    }

    private fun parseRetryAfter(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val seconds = value.trim().toLongOrNull()
        if (seconds != null) {
            return (seconds.coerceAtLeast(0L) * 1000L).coerceAtMost(maxDelayMs)
        }
        return try {
            val target = ZonedDateTime.parse(value.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
            (target - clock()).coerceIn(0L, maxDelayMs)
        } catch (_: Exception) {
            null
        }
    }

    private data class Payload(val bytes: ByteArray, val contentType: MediaType?)

    private class RetryableException(
        val sourceError: SourceException,
        val retryAfterMs: Long? = null,
    ) : Exception(sourceError.message, sourceError)

    private class HostGate {
        val semaphore = Semaphore(2)
        private val startMutex = Mutex()
        private var lastStartAt = 0L

        suspend fun <T> withRateLimit(
            clock: () -> Long,
            sleeper: suspend (Long) -> Unit,
            minIntervalMs: Long,
            block: suspend () -> T,
        ): T {
            startMutex.withLock {
                if (minIntervalMs > 0) {
                    val wait = minIntervalMs - (clock() - lastStartAt)
                    if (lastStartAt > 0 && wait > 0) sleeper(wait)
                }
                lastStartAt = clock()
            }
            return block()
        }
    }

    private class MemoryCookieJar : CookieJar {
        private val cookies = mutableListOf<Cookie>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(this.cookies) {
                this.cookies.removeAll { old -> cookies.any { it.name == old.name && it.domain == old.domain && it.path == old.path } }
                this.cookies += cookies
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            synchronized(cookies) {
                cookies.removeAll { it.expiresAt < now }
                return cookies.filter { it.matches(url) }
            }
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    continuation.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }

    companion object {
        private const val MAX_REDIRECTS = 5
        private val META_CHARSET_REGEX = Regex(
            """<meta[^>]+charset\s*=\s*["']?\s*([a-zA-Z0-9_\-]+)""",
            RegexOption.IGNORE_CASE,
        )
        private val BLOCK_MARKERS = listOf(
            "ddos-guard",
            "ddg-captcha",
            "showcaptcha",
            "checkcaptcha",
            "captcha-page",
        )
    }
}
