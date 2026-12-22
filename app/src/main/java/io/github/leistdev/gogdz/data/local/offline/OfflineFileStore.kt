package io.github.leistdev.gogdz.data.local.offline

import java.io.File
import java.security.MessageDigest
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Файловое хранилище офлайн-данных вне Coil-кэша: filesDir/offline/<...>.
 * Имена каталогов — хэши стабильных id, чтобы не зависеть от спецсимволов в id источника.
 */
class OfflineFileStore(private val filesDir: File) {
    private val offlineRoot = File(filesDir, "offline")
    private val textbooksRoot = File(offlineRoot, "textbooks")
    private val favoritesRoot = File(offlineRoot, "favorites")

    fun textbookDir(textbookId: String): File = File(textbooksRoot, hashName(textbookId))

    fun textbookImagesDir(textbookId: String): File = File(textbookDir(textbookId), "images")

    fun favoriteImagesDir(taskId: String): File = File(favoritesRoot, hashName(taskId))

    fun imageFile(directory: File, url: String): File {
        val extension = url.toHttpUrlOrNull()?.encodedPath
            ?.substringAfterLast('/', "")
            ?.substringAfterLast('.', "")
            ?.takeIf { it.matches(Regex("[a-zA-Z0-9]{2,5}")) }
            ?: "img"
        val name = sha256(url).take(40) + "." + extension.lowercase()
        return File(directory, name)
    }

    fun writeImage(directory: File, url: String, bytes: ByteArray): File {
        directory.mkdirs()
        val file = imageFile(directory, url)
        val tmp = File(directory, file.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        return file
    }

    fun deleteTextbook(textbookId: String) {
        textbookDir(textbookId).deleteRecursively()
    }

    fun deleteFavoriteTask(taskId: String) {
        favoriteImagesDir(taskId).deleteRecursively()
    }

    fun clearAll() {
        offlineRoot.deleteRecursively()
    }

    fun existingBytes(directory: File): Long =
        if (!directory.exists()) 0L else directory.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    fun localUri(file: File): String = LOCAL_PREFIX + file.absolutePath

    companion object {
        const val LOCAL_PREFIX = "file://"

        fun isLocalUri(uri: String): Boolean = uri.startsWith(LOCAL_PREFIX)

        fun fileFromLocalUri(uri: String): File? =
            if (isLocalUri(uri)) File(uri.removePrefix(LOCAL_PREFIX)) else null

        fun hashName(value: String): String = sha256(value).take(24)

        private fun sha256(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
