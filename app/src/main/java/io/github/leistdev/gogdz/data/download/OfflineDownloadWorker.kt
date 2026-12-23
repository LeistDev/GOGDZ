package io.github.leistdev.gogdz.data.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import io.github.leistdev.gogdz.GogdzApp
import io.github.leistdev.gogdz.data.offline.DownloadOutcome
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.Textbook
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

class OfflineDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    private val textbookId: String = inputData.getString(KEY_TEXTBOOK_ID).orEmpty()
    private val fallbackTitle: String = inputData.getString(KEY_TITLE).orEmpty()

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val title = resolveTitle()
        return DownloadNotifications.foregroundInfo(applicationContext, textbookId, title, 0, 0)
    }

    override suspend fun doWork(): Result {
        if (textbookId.isBlank()) return Result.failure()
        val container = (applicationContext as GogdzApp).container
        val row = container.offlineDao.getBook(textbookId) ?: return Result.failure()
        if (row.status == OfflineStatus.DOWNLOADED.name) return Result.success()
        val title = resolveTitle(row.textbookJson)

        try {
            setForeground(DownloadNotifications.foregroundInfo(applicationContext, textbookId, title, 0, 0))
        } catch (_: Exception) {
            // Система может запретить foreground-режим; загрузка всё равно продолжится.
        }

        val outcome = try {
            container.textbookOfflineDownloader.download(textbookId) { done, total ->
                DownloadNotifications.notifyProgress(applicationContext, textbookId, title, done, total)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            DownloadOutcome.Failure("Ошибка загрузки", retryable = true)
        }
        return when (outcome) {
            is DownloadOutcome.Success -> Result.success()
            is DownloadOutcome.Failure -> {
                if (outcome.retryable && runAttemptCount < MAX_RETRIES) {
                    container.textbookOfflineDownloader.markWaiting(textbookId)
                    Result.retry()
                } else {
                    container.textbookOfflineDownloader.markError(textbookId, outcome.message)
                    Result.failure()
                }
            }
        }
    }

    private suspend fun resolveTitle(): String = resolveTitle(
        (applicationContext as GogdzApp).container.offlineDao.getBook(textbookId)?.textbookJson,
    )

    private fun resolveTitle(textbookJson: String?): String {
        if (!textbookJson.isNullOrBlank()) {
            return try {
                val element = Json.parseToJsonElement(textbookJson) as? JsonObject
                val title = (element?.get("title") as? kotlinx.serialization.json.JsonPrimitive)?.content
                title?.takeIf { it.isNotBlank() } ?: fallbackTitle
            } catch (_: Exception) {
                fallbackTitle
            }
        }
        return fallbackTitle
    }

    companion object {
        const val KEY_TEXTBOOK_ID = "textbook_id"
        const val KEY_TITLE = "title"
        const val MAX_RETRIES = 3
    }
}
