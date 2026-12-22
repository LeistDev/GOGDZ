package io.github.leistdev.gogdz.data.offline

import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.TaskRepository

/**
 * Кэширует избранное задание для офлайна (условие + основное решение + картинки).
 * Вызывается в фоне после добавления звёздочки; ошибки сети не отменяют избранное.
 */
class FavoriteTaskCache(
    private val registry: SourceRegistry,
    private val taskRepository: TaskRepository,
    private val offlineDao: OfflineDao,
    private val saver: OfflineTaskSaver,
) {
    suspend fun cacheFavoriteTask(textbook: Textbook, task: TaskSummary) {
        if (offlineDao.getTaskByTaskId(task.id) != null) return
        val source = registry.sources().firstOrNull { it.id == textbook.sourceId } ?: return
        try {
            val full = taskRepository.fetchOnlineTask(source, textbook, task)
            saver.saveFavoriteTask(textbook, task, full)
        } catch (_: SourceException) {
            // Задание остаётся в избранном; офлайн-копию попробуем сохранить при следующем добавлении/просмотре.
        }
    }
}
