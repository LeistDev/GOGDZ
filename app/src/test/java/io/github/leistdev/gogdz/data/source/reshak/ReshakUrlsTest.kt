package io.github.leistdev.gogdz.data.source.reshak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReshakUrlsTest {
    @Test
    fun `normalize accepts trusted hosts and strips fragments`() {
        assertEquals(
            "https://reshak.ru/reshebniki/algebra/7/mordkovich/index.html",
            ReshakUrls.normalize("/reshebniki/algebra/7/mordkovich/index.html#zad=1"),
        )
        assertEquals(
            "https://reshak.ru/otvet/mord7.php?otvet1=1-1",
            ReshakUrls.normalize("//reshak.ru/otvet/mord7.php?otvet1=1-1"),
        )
        assertEquals(
            "https://reshak.ru/tag/5klass_math.html",
            ReshakUrls.normalize("https://www.reshak.ru/tag/5klass_math.html"),
        )
    }

    @Test
    fun `normalize rejects http foreign hosts and forbidden paths`() {
        assertNull(ReshakUrls.normalize("http://reshak.ru/tag/5klass.html"))
        assertNull(ReshakUrls.normalize("https://evil.example.org/reshebniki/x/index.html"))
        assertNull(ReshakUrls.normalize("/otvet/otvet1.php?x=1"))
        assertNull(ReshakUrls.normalize("/engine/go.php?id=1"))
        assertNull(ReshakUrls.normalize("/user/profile"))
        assertNull(ReshakUrls.normalize("/catalog/5"))
        assertNull(ReshakUrls.normalize("javascript:alert(1)"))
    }

    @Test
    fun `taskUrl and taskId keep allowed query and stable id`() {
        val url = ReshakUrls.taskUrl("/otvet/reshebniki.php?otvet=1&predmet=ladizhenskaya5")
        assertEquals("https://reshak.ru/otvet/reshebniki.php?otvet=1&predmet=ladizhenskaya5", url)
        assertEquals(
            "reshak:/otvet/reshebniki.php?otvet=1&predmet=ladizhenskaya5",
            ReshakUrls.taskId(url),
        )
        assertEquals(
            "reshak:/otvet/otvet_txt.php?otvet1=/spotlight5/images/module1/a/1",
            ReshakUrls.taskId("/otvet/otvet_txt.php?otvet1=/spotlight5/images/module1/a/1"),
        )
        assertNull(ReshakUrls.taskUrl("/otvet/otvet1.php?otvet1=1"))
        assertNull(ReshakUrls.taskUrl("/reshebniki/algebra/7/mordkovich/index.html"))
    }

    @Test
    fun `assetUrl allows only reshak images and covers`() {
        assertEquals(
            "https://reshak.ru/reshebniki/algebra/7/mordkovich/images1/1-1.png",
            ReshakUrls.assetUrl("/reshebniki/algebra/7/mordkovich/images1/1-1.png"),
        )
        assertEquals(
            "https://reshak.ru/pic/tag_original/mord7.jpg",
            ReshakUrls.assetUrl("//reshak.ru/pic/tag_original/mord7.jpg"),
        )
        assertNull(ReshakUrls.assetUrl("https://ads.example.com/banner.png"))
        assertNull(ReshakUrls.assetUrl("/otvet/template/img/logo.png"))
        assertNull(ReshakUrls.assetUrl("http://reshak.ru/reshebniki/x.png"))
    }

    @Test
    fun `book urls accept catalog pages and root level books`() {
        assertTrue(ReshakUrls.isBookUrl("https://reshak.ru/reshebniki/algebra/7/mordkovich/index.html"))
        assertTrue(ReshakUrls.isBookUrl("https://reshak.ru/spotlight5/index.html"))
        assertFalse(ReshakUrls.isBookUrl("https://reshak.ru/search/?q=1"))
        assertFalse(ReshakUrls.isBookUrl("https://evil.example.org/reshebniki/x/index.html"))
    }
}
