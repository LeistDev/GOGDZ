package io.github.leistdev.gogdz.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        OnlineCacheEntity::class,
        OfflineTextbookEntity::class,
        OfflineTaskEntity::class,
        FavoriteTextbookEntity::class,
        FavoriteTaskEntity::class,
        HistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class GogdzDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun offlineDao(): OfflineDao
    abstract fun favoritesDao(): FavoritesDao
    abstract fun historyDao(): HistoryDao
}
