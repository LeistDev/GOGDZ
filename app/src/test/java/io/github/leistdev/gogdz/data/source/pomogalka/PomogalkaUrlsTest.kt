package io.github.leistdev.gogdz.data.source.pomogalka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PomogalkaUrlsTest {
    @Test
    fun `normalize accepts only allowed catalog pages on trusted hosts`() {
        assertEquals(
            "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/",
            PomogalkaUrls.normalize("/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/#top"),
        )
        assertEquals(
            "https://pomogalka.me/5-klass/",
            PomogalkaUrls.normalize("https://www.pomogalka.me/5-klass/?utm_source=x"),
        )
        assertNull(PomogalkaUrls.normalize("http://pomogalka.me/5-klass/"))
        assertNull(PomogalkaUrls.normalize("https://evil.example.org/5-klass/matematika/"))
        assertNull(PomogalkaUrls.normalize("/users/?oauth=fast"))
        assertNull(PomogalkaUrls.normalize("/favorites/"))
        assertNull(PomogalkaUrls.normalize("/search/?q=1"))
        assertNull(PomogalkaUrls.normalize("/5-klass/matematika/?hostcmsaction=1"))
    }

    @Test
    fun `book and task urls are validated`() {
        val book = "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/"
        val task = "$book" + "nomer-1-1/"
        assertTrue(PomogalkaUrls.isBookUrl(book))
        assertFalse(PomogalkaUrls.isBookUrl(task))
        assertTrue(PomogalkaUrls.isTaskUrl(task))
        assertFalse(PomogalkaUrls.isTaskUrl(book))
        assertEquals(
            "pomogalka:/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/",
            PomogalkaUrls.taskId(task),
        )
        assertNull(PomogalkaUrls.taskUrl("https://pomogalka.me/img-res/5-klass/1.png"))
    }

    @Test
    fun `assetUrl allows only non-forbidden image paths`() {
        assertEquals(
            "https://pomogalka.me/img/5-klass-vilenkin-prosveshchenie-2023/1-1.png",
            PomogalkaUrls.assetUrl("/img/5-klass-vilenkin-prosveshchenie-2023/1-1.png"),
        )
        assertEquals(
            "https://pomogalka.me/gdz/upload/information_system_15/1/5/7/group_1579/small_group_1579.jpg",
            PomogalkaUrls.assetUrl("/gdz/upload/information_system_15/1/5/7/group_1579/small_group_1579.jpg"),
        )
        assertNull(PomogalkaUrls.assetUrl("/img-res/5-klass-vilenkin/old/1-1.png"))
        assertNull(PomogalkaUrls.assetUrl("https://evil.example.org/img/1.png"))
        assertNull(PomogalkaUrls.assetUrl("http://pomogalka.me/img/1.png"))
        assertNull(PomogalkaUrls.assetUrl("/users/avatar.png"))
    }
}
