package io.github.leistdev.gogdz.app

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import io.github.leistdev.gogdz.BuildConfig
import io.github.leistdev.gogdz.data.download.OfflineDownloadManager
import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.CacheDao
import io.github.leistdev.gogdz.data.local.db.GogdzDatabase
import io.github.leistdev.gogdz.data.local.offline.OfflineFileStore
import io.github.leistdev.gogdz.data.local.prefs.SettingsDataStore
import io.github.leistdev.gogdz.data.offline.FavoriteTaskCache
import io.github.leistdev.gogdz.data.offline.OfflineTaskSaver
import io.github.leistdev.gogdz.data.offline.TextbookOfflineDownloader
import io.github.leistdev.gogdz.data.repository.DefaultCacheRepository
import io.github.leistdev.gogdz.data.repository.DefaultCatalogRepository
import io.github.leistdev.gogdz.data.repository.DefaultFavoritesRepository
import io.github.leistdev.gogdz.data.repository.DefaultHistoryRepository
import io.github.leistdev.gogdz.data.repository.DefaultOfflineRepository
import io.github.leistdev.gogdz.data.repository.DefaultTaskRepository
import io.github.leistdev.gogdz.data.source.HtmlFetcher
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.data.source.gdzru.GdzRuAdapter
import io.github.leistdev.gogdz.domain.repository.CacheRepository
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.FavoritesRepository
import io.github.leistdev.gogdz.domain.repository.HistoryRepository
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import io.github.leistdev.gogdz.domain.repository.SettingsRepository
import io.github.leistdev.gogdz.domain.repository.TaskRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(private val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val userAgent = "GOGDZ/${BuildConfig.VERSION_NAME} (+https://github.com/LeistDev/GOGDZ)"

    val json = JsonCodec.json

    val imageOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", userAgent)
                    .build(),
            )
        }
        .build()

    val htmlFetcher = HtmlFetcher(userAgent = userAgent)

    val sourceRegistry = SourceRegistry(listOf(GdzRuAdapter(htmlFetcher)))

    private val database = Room.databaseBuilder(context, GogdzDatabase::class.java, "gogdz.db")
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    val cacheDao: CacheDao = database.cacheDao()
    val offlineDao = database.offlineDao()
    private val favoritesDao = database.favoritesDao()
    private val historyDao = database.historyDao()

    val fileStore = OfflineFileStore(context.filesDir)

    val settingsRepository: SettingsRepository = SettingsDataStore(context)
    val catalogRepository: CatalogRepository = DefaultCatalogRepository(sourceRegistry, cacheDao, offlineDao)
    val taskRepository: TaskRepository = DefaultTaskRepository(sourceRegistry, cacheDao, offlineDao)
    val favoritesRepository: FavoritesRepository = DefaultFavoritesRepository(favoritesDao)
    val historyRepository: HistoryRepository = DefaultHistoryRepository(historyDao)
    val offlineRepository: OfflineRepository = DefaultOfflineRepository(offlineDao, fileStore)
    val cacheRepository: CacheRepository = DefaultCacheRepository(
        cacheDao = cacheDao,
        imageCacheDir = File(context.cacheDir, "image_cache"),
        onBeforeImageClear = {
            runCatching { SingletonImageLoader.get(context).memoryCache?.clear() }
        },
    )

    private val offlineTaskSaver = OfflineTaskSaver(fileStore, htmlFetcher, offlineDao)

    val favoriteTaskCache = FavoriteTaskCache(sourceRegistry, taskRepository, offlineDao, offlineTaskSaver)

    val textbookOfflineDownloader = TextbookOfflineDownloader(
        offlineDao = offlineDao,
        registry = sourceRegistry,
        catalogRepository = catalogRepository,
        taskRepository = taskRepository,
        taskSaver = offlineTaskSaver,
    )

    val offlineDownloadManager = OfflineDownloadManager(
        context = context,
        workManager = WorkManager.getInstance(context),
        offlineDao = offlineDao,
        offlineRepository = offlineRepository,
        settingsRepository = settingsRepository,
    )

    fun cacheFavoriteTaskInBackground(textbook: io.github.leistdev.gogdz.domain.model.Textbook, task: io.github.leistdev.gogdz.domain.model.TaskSummary) {
        appScope.launch {
            favoriteTaskCache.cacheFavoriteTask(textbook, task)
        }
    }

    fun newImageLoader(): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { imageOkHttpClient }))
        }
        .build()
}
