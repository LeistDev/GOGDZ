package io.github.leistdev.gogdz.data.source

import java.nio.charset.Charset
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class HtmlFetcherTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun fetcher(
        delays: MutableList<Long> = mutableListOf(),
        maxAttempts: Int = 3,
        allowInsecure: Boolean = true,
        maxHtmlBytes: Long = 1024 * 1024,
        clock: () -> Long = { 0L },
        minHostIntervalMs: Long = 0L,
    ) = HtmlFetcher(
        userAgent = "GOGDZ/test (+https://github.com/LeistDev/GOGDZ)",
        allowInsecureHttpForTests = allowInsecure,
        clock = clock,
        sleeper = { delays += it },
        random = Random(0),
        maxAttempts = maxAttempts,
        maxHtmlBytes = maxHtmlBytes,
        minHostIntervalMs = minHostIntervalMs,
    )

    @Test
    fun `sends honest user agent, keeps cookies and follows redirects`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", "/next")
                .addHeader("Set-Cookie", "sid=abc; Path=/"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html; charset=utf-8")
                .setBody("<html><body>Привет</body></html>"),
        )

        val html = fetcher().fetchText(server.url("/start").toString())

        assertTrue(html.contains("Привет"))
        val first = server.takeRequest()
        val second = server.takeRequest()
        assertEquals("GOGDZ/test (+https://github.com/LeistDev/GOGDZ)", first.getHeader("User-Agent"))
        assertEquals("ru-RU,ru;q=0.9", first.getHeader("Accept-Language"))
        assertEquals("/next", second.path)
        assertTrue(second.getHeader("Cookie").orEmpty().contains("sid=abc"))
    }

    @Test
    fun `rejects plain http when insecure test mode is off`() = runTest {
        try {
            fetcher(allowInsecure = false).fetchText(server.url("/start").toString())
            fail("Ожидалась ошибка HTTPS-политики")
        } catch (e: SourceException.HttpError) {
            assertEquals(0, e.code)
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `maps 403 to Blocked without retries`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))
        val delays = mutableListOf<Long>()

        try {
            fetcher(delays = delays).fetchText(server.url("/blocked").toString())
            fail("Ожидалась ошибка Blocked")
        } catch (_: SourceException.Blocked) {
        }

        assertEquals(1, server.requestCount)
        assertTrue(delays.isEmpty())
    }

    @Test
    fun `maps 404 to NotFound`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        try {
            fetcher().fetchText(server.url("/missing").toString())
            fail("Ожидалась ошибка NotFound")
        } catch (_: SourceException.NotFound) {
        }
    }

    @Test
    fun `retries 5xx with backoff and succeeds`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(200).setBody("<html>ok</html>"))
        val delays = mutableListOf<Long>()

        val html = fetcher(delays = delays).fetchText(server.url("/flaky").toString())

        assertTrue(html.contains("ok"))
        assertEquals(3, server.requestCount)
        assertEquals(2, delays.size)
        assertTrue(delays.all { it > 0L })
    }

    @Test
    fun `throws HttpError after exhausted retries`() = runTest {
        server.enqueue(MockResponse().setResponseCode(502))
        server.enqueue(MockResponse().setResponseCode(502))
        val delays = mutableListOf<Long>()

        try {
            fetcher(delays = delays, maxAttempts = 2).fetchText(server.url("/down").toString())
            fail("Ожидалась HttpError")
        } catch (e: SourceException.HttpError) {
            assertEquals(502, e.code)
        }
        assertEquals(2, server.requestCount)
        assertEquals(1, delays.size)
    }

    @Test
    fun `honors Retry-After on 429 and maps exhausted retries to Blocked`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "2"))
        server.enqueue(MockResponse().setResponseCode(429))
        val delays = mutableListOf<Long>()

        try {
            fetcher(delays = delays, maxAttempts = 2).fetchText(server.url("/rate").toString())
            fail("Ожидалась ошибка Blocked")
        } catch (_: SourceException.Blocked) {
        }
        assertTrue(delays.first() >= 2000L)
    }

    @Test
    fun `detects anti-bot challenge page as Blocked`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html; charset=utf-8")
                .setBody("<html><head><title>DDoS-Guard</title></head></html>"),
        )
        try {
            fetcher().fetchText(server.url("/challenge").toString())
            fail("Ожидалась ошибка Blocked")
        } catch (_: SourceException.Blocked) {
        }
    }

    @Test
    fun `decodes windows-1251 declared in meta tag`() = runTest {
        val charset = Charset.forName("windows-1251")
        val body = "<html><head><meta charset=\"windows-1251\"></head><body>Привет, мир</body></html>"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody(Buffer().write(body.toByteArray(charset))),
        )

        val html = fetcher().fetchText(server.url("/cp1251").toString())

        assertTrue(html.contains("Привет, мир"))
    }

    @Test
    fun `decodes charset from content type header`() = runTest {
        val charset = Charset.forName("windows-1251")
        val body = "<html><body>Ответ</body></html>"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html; charset=windows-1251")
                .setBody(Buffer().write(body.toByteArray(charset))),
        )

        val html = fetcher().fetchText(server.url("/header-cp1251").toString())

        assertTrue(html.contains("Ответ"))
    }

    @Test
    fun `rejects html larger than limit`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html; charset=utf-8")
                .setBody("<html>" + "a".repeat(200) + "</html>"),
        )
        try {
            fetcher(maxHtmlBytes = 50).fetchText(server.url("/big").toString())
            fail("Ожидалась ошибка 413")
        } catch (e: SourceException.HttpError) {
            assertEquals(413, e.code)
        }
    }

    @Test
    fun `fetchBytes returns raw image bytes`() = runTest {
        val bytes = byteArrayOf(1, 2, 3, 4, 5)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/jpeg")
                .setBody(Buffer().write(bytes)),
        )

        val loaded = fetcher().fetchBytes(server.url("/img.jpg").toString())

        assertArrayEquals(bytes, loaded)
    }

    @Test
    fun `space requests to the same host`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("one"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("two"))
        val delays = mutableListOf<Long>()
        var now = 0L
        val fetcher = fetcher(delays = delays, clock = { now += 100; now }, minHostIntervalMs = 1000)

        fetcher.fetchText(server.url("/one").toString())
        fetcher.fetchText(server.url("/two").toString())

        assertTrue(delays.any { it >= 800L })
    }
}
