package io.github.leistdev.gogdz.data.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.local.db.OfflineTextbookEntity
import io.github.leistdev.gogdz.data.repository.OfflineStrings
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.OfflineDownloadScheduler
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import io.github.leistdev.gogdz.domain.repository.SettingsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class OfflineDownloadManager(
    context: Context,
    private val offlineDao: OfflineDao,
    private val offlineRepository: OfflineRepository,
    private val settingsRepository: SettingsRepository,
    private val workManagerProvider: () -> WorkManager = { WorkManager.getInstance(context) },
    private val json: Json = JsonCodec.json,
    private val clock: () -> Long = System::currentTimeMillis,
) : OfflineDownloadScheduler {
    private val appContext = context.applicationContext

    // WorkManager инициализируется только при первой реальной операции с загрузками,
    // а не при открытии экрана/старте приложения.
    private val workManager: WorkManager by lazy { workManagerProvider() }

    override suspend fun requestDownload(textbook: Textbook, replace: Boolean) {
        withContext(Dispatchers.IO) {
            val existing = offlineDao.getBook(textbook.id)
            if (existing?.status == OfflineStatus.DOWNLOADED.name && !replace) return@withContext
            val now = clock()
            val textbookJson = json.encodeToString(textbook)
            val row = if (existing != null) {
                existing.copy(
                    textbookJson = textbookJson,
                    status = OfflineStatus.WAITING_NETWORK.name,
                    error = null,
                    updatedAt = now,
                )
            } else {
                OfflineTextbookEntity(
                    textbookId = textbook.id,
                    textbookJson = textbookJson,
                    status = OfflineStatus.WAITING_NETWORK.name,
                    totalTasks = 0,
                    doneTasks = 0,
                    bytes = 0,
                    startedAt = 0,
                    completedAt = null,
                    updatedAt = now,
                    error = null,
                    structureJson = null,
                )
            }
            offlineDao.upsertBook(row)

            val settings = settingsRepository.currentSettings()
            val networkType = if (settings.allowMobileDownloads) NetworkType.CONNECTED else NetworkType.UNMETERED
            val request = OneTimeWorkRequestBuilder<OfflineDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(networkType).build())
                .setInputData(
                    workDataOf(
                        OfflineDownloadWorker.KEY_TEXTBOOK_ID to textbook.id,
                        OfflineDownloadWorker.KEY_TITLE to textbook.title,
                    ),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .addTag(TAG_PREFIX + textbook.id)
                .build()

            val policy = if (replace || existing?.status == OfflineStatus.ERROR.name) {
                ExistingWorkPolicy.REPLACE
            } else {
                ExistingWorkPolicy.KEEP
            }
            workManager.enqueueUniqueWork(workName(textbook.id), policy, request)
            DownloadNotifications.ensureChannel(appContext)
        }
    }

    /** Отмена активной или ожидающей загрузки: работа отменяется, частичные файлы и запись удаляются. */
    override suspend fun cancelDownload(textbookId: String) {
        withContext(Dispatchers.IO) {
            workManager.cancelUniqueWork(workName(textbookId))
            offlineRepository.deleteOfflineTextbook(textbookId)
        }
    }

    /** Удаление скачанного учебника с часов; избранное и история не затрагиваются. */
    override suspend fun deleteTextbook(textbookId: String) {
        withContext(Dispatchers.IO) {
            workManager.cancelUniqueWork(workName(textbookId))
            offlineRepository.deleteOfflineTextbook(textbookId)
        }
    }

    override suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            offlineDao.getAllBooks().forEach { book ->
                workManager.cancelUniqueWork(workName(book.textbookId))
            }
            offlineRepository.clearAllOffline()
        }
    }

    /** Перепланирует ожидающие загрузки после смены настройки мобильной сети. */
    override suspend fun rescheduleWaiting() {
        withContext(Dispatchers.IO) {
            val waiting = offlineDao.getBooksByStatus(OfflineStatus.WAITING_NETWORK.name)
            for (row in waiting) {
                val textbook = try {
                    json.decodeFromString<Textbook>(row.textbookJson)
                } catch (_: Exception) {
                    null
                }
                if (textbook != null) requestDownload(textbook, replace = true)
            }
        }
    }

    companion object {
        const val TAG_PREFIX = "offline-download-"

        fun workName(textbookId: String): String = TAG_PREFIX + textbookId
    }
}
