package io.github.leistdev.gogdz.data.offline

import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.local.db.OfflineTaskEntity
import io.github.leistdev.gogdz.data.local.offline.OfflineFileStore
import io.github.leistdev.gogdz.data.repository.OfflineStrings
import io.github.leistdev.gogdz.data.source.SourceHttpClient
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.SolutionVariant
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Сохраняет задание для офлайна: условие и только основное классическое решение,
 * картинки основного решения скачиваются в filesDir/offline и подменяются локальными путями.
 */
class OfflineTaskSaver(
    private val fileStore: OfflineFileStore,
    private val http: SourceHttpClient,
    private val offlineDao: OfflineDao,
    private val json: Json = JsonCodec.json,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun saveTextbookTask(textbook: Textbook, task: TaskSummary, full: TaskDetail): Long =
        save(
            kind = OfflineStrings.KIND_TEXTBOOK,
            storageKey = "${OfflineStrings.KIND_TEXTBOOK}:${task.id}",
            textbookId = textbook.id,
            imagesDir = fileStore.textbookImagesDir(textbook.id),
            task = task,
            full = full,
        )

    suspend fun saveFavoriteTask(textbook: Textbook, task: TaskSummary, full: TaskDetail): Long =
        save(
            kind = OfflineStrings.KIND_FAVORITE,
            storageKey = "${OfflineStrings.KIND_FAVORITE}:${task.id}",
            textbookId = textbook.id,
            imagesDir = fileStore.favoriteImagesDir(task.id),
            task = task,
            full = full,
        )

    private suspend fun save(
        kind: String,
        storageKey: String,
        textbookId: String,
        imagesDir: File,
        task: TaskSummary,
        full: TaskDetail,
    ): Long {
        val primary = full.primarySolution
        var downloadedBytes = 0L
        val localBlocks = mutableListOf<SolutionBlock>()
        if (primary != null) {
            for (block in primary.blocks) {
                when (block) {
                    is SolutionBlock.Text -> localBlocks += block
                    is SolutionBlock.Image -> {
                        val existingFile = withContext(Dispatchers.IO) {
                            fileStore.imageFile(imagesDir, block.url).takeIf { it.exists() && it.length() > 0L }
                        }
                        if (existingFile != null) {
                            localBlocks += SolutionBlock.Image(fileStore.localUri(existingFile))
                        } else {
                            val bytes = withContext(Dispatchers.IO) { http.fetchBytes(block.url) }
                            val written = withContext(Dispatchers.IO) {
                                fileStore.writeImage(imagesDir, block.url, bytes)
                            }
                            downloadedBytes += bytes.size
                            localBlocks += SolutionBlock.Image(fileStore.localUri(written))
                        }
                    }
                }
            }
        }
        val offlineTask = TaskDetail(
            id = full.id,
            title = task.label,
            condition = full.condition,
            solutions = if (primary != null) {
                listOf(SolutionVariant(id = primary.id, title = primary.title, blocks = localBlocks))
            } else {
                emptyList()
            },
            sourceUrl = full.sourceUrl,
            onlineOnlyVariantTitles = full.solutions.drop(1).map { it.title },
        )
        val encoded = withContext(Dispatchers.Default) { json.encodeToString(offlineTask) }
        offlineDao.upsertTask(
            OfflineTaskEntity(
                storageKey = storageKey,
                taskId = task.id,
                textbookId = textbookId,
                kind = kind,
                taskJson = encoded,
                updatedAt = clock(),
            ),
        )
        return downloadedBytes
    }
}
