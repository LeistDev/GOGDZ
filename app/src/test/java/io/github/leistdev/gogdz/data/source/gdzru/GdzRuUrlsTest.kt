package io.github.leistdev.gogdz.data.source.gdzru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GdzRuUrlsTest {
    @Test
    fun `normalize accepts protocol-relative and absolute https on trusted hosts`() {
        assertEquals("https://gdz.ru/class-5/", GdzRuUrls.normalize("//gdz.ru/class-5/"))
        assertEquals("https://gdz.ru/class-5/", GdzRuUrls.normalize("/class-5/"))
        assertEquals("https://www.gdz.ru/class-5/", GdzRuUrls.normalize("https://www.gdz.ru/class-5/#top"))
    }

    @Test
    fun `normalize rejects http and foreign hosts`() {
        assertNull(GdzRuUrls.normalize("http://gdz.ru/class-5/"))
        assertNull(GdzRuUrls.normalize("https://evil.example/class-5/"))
        assertNull(GdzRuUrls.normalize("//evil.example/attachments/images/tasks/x.jpg"))
        assertNull(GdzRuUrls.normalize("javascript:alert(1)"))
        assertNull(GdzRuUrls.normalize(""))
    }

    @Test
    fun `taskImageUrl allows only gdz-ru task images over https`() {
        assertEquals(
            "https://gdz.ru/attachments/images/tasks/000/1.jpg",
            GdzRuUrls.taskImageUrl("//gdz.ru/attachments/images/tasks/000/1.jpg"),
        )
        assertEquals(
            "https://gdz.ru/attachments/images/tasks/000/1.jpg",
            GdzRuUrls.taskImageUrl("/attachments/images/tasks/000/1.jpg"),
        )
        assertNull(GdzRuUrls.taskImageUrl("https://gdz.ru/img/logo.png"))
        assertNull(GdzRuUrls.taskImageUrl("http://gdz.ru/attachments/images/tasks/000/1.jpg"))
        assertNull(GdzRuUrls.taskImageUrl("https://cdn.example/attachments/images/tasks/000/1.jpg"))
    }

    @Test
    fun `coverUrl allows only gdz-ru covers`() {
        assertEquals(
            "https://gdz.ru/attachments/images/covers/000/1.jpg",
            GdzRuUrls.coverUrl("//gdz.ru/attachments/images/covers/000/1.jpg"),
        )
        assertNull(GdzRuUrls.coverUrl("//gdz.ru/attachments/images/tasks/000/1.jpg"))
    }

    @Test
    fun `path returns encoded path only for own pages`() {
        assertEquals("/class-5/matematika/", GdzRuUrls.path("https://gdz.ru/class-5/matematika/?x=1"))
        assertEquals("/class-5/matematika/", GdzRuUrls.path("//gdz.ru/class-5/matematika/"))
        assertNull(GdzRuUrls.path("https://other.ru/class-5/"))
        assertNull(GdzRuUrls.path("relative/path"))
    }
}
