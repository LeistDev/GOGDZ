package io.github.leistdev.gogdz.data.source.euroki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EurokiUrlsTest {
    @Test
    fun `normalize accepts only https euroki pages in gdz section`() {
        assertEquals(
            "https://www.euroki.org/gdz/ru/algebra/7_klass/reshebnik-merzlyak-polonskii-yakir-89/zadanie-1",
            EurokiUrls.normalize("/gdz/ru/algebra/7_klass/reshebnik-merzlyak-polonskii-yakir-89/zadanie-1#top"),
        )
        assertEquals(
            "https://www.euroki.org/gdz/ru/matematika/5_klass",
            EurokiUrls.normalize("https://euroki.org/gdz/ru/matematika/5_klass?utm_source=x"),
        )
        assertNull(EurokiUrls.normalize("http://www.euroki.org/gdz/ru/matematika/5_klass"))
        assertNull(EurokiUrls.normalize("https://evil.example.org/gdz/ru/matematika/5_klass"))
        assertNull(EurokiUrls.normalize("/search?q=1"))
        assertNull(EurokiUrls.normalize("/download/book"))
        assertNull(EurokiUrls.normalize("/gdz-po-foto"))
    }

    @Test
    fun `book and task urls are validated`() {
        assertTrue(EurokiUrls.isBookUrl("https://www.euroki.org/gdz/ru/algebra/7_klass/reshebnik-89"))
        assertFalse(EurokiUrls.isBookUrl("https://www.euroki.org/gdz/ru/algebra/7_klass/reshebnik-89/zadanie-1"))
        assertTrue(EurokiUrls.isTaskUrl("https://www.euroki.org/gdz/ru/algebra/7_klass/reshebnik-89/zadanie-1"))
        assertFalse(EurokiUrls.isTaskUrl("https://www.euroki.org/gdz/ru/algebra/7_klass/reshebnik-89"))
        assertFalse(EurokiUrls.isTaskUrl("https://www.euroki.org/search?q=1"))
        assertEquals(
            "euroki:/gdz/ru/algebra/7_klass/reshebnik-89/zadanie-1",
            EurokiUrls.taskId("/gdz/ru/algebra/7_klass/reshebnik-89/zadanie-1"),
        )
    }

    @Test
    fun `solution images allow only trusted hosts and paths`() {
        assertEquals(
            "https://imgs.euroki.org/books/gdzs/10774/3062623.png?v=1",
            EurokiUrls.solutionImageUrl("https://imgs.euroki.org/books/gdzs/10774/3062623.png?v=1"),
        )
        assertEquals(
            "https://imgs.euroki.org/books/gdzs/3852/2608109.png",
            EurokiUrls.solutionImageUrl("//imgs.euroki.org/books/gdzs/3852/2608109.png"),
        )
        assertEquals(
            "https://www.euroki.org/system/books/txt_images/book_1/image2.png",
            EurokiUrls.solutionImageUrl("/system/books/txt_images/book_1/image2.png"),
        )
        assertNull(EurokiUrls.solutionImageUrl("https://imgs.euroki.org/system/books/covers/000/005/195/mid/cover.jpg"))
        assertNull(EurokiUrls.solutionImageUrl("https://evil.example.org/books/gdzs/hack.png"))
        assertNull(EurokiUrls.solutionImageUrl("http://imgs.euroki.org/books/gdzs/1.png"))
    }

    @Test
    fun `cover url allows only euroki covers`() {
        assertEquals(
            "https://imgs.euroki.org/system/books/covers/000/005/195/mid/cover.jpg?1542306338",
            EurokiUrls.coverUrl("https://imgs.euroki.org/system/books/covers/000/005/195/mid/cover.jpg?1542306338"),
        )
        assertNull(EurokiUrls.coverUrl("https://evil.example.org/system/books/covers/x.jpg"))
        assertNull(EurokiUrls.coverUrl("https://imgs.euroki.org/books/gdzs/x.png"))
    }
}
