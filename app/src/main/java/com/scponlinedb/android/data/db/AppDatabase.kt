package com.scponlinedb.android.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedArticleEntity::class,
        FavoriteEntity::class,
        HistoryEntity::class,
        SeriesCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun articleCacheDao(): ArticleCacheDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun historyDao(): HistoryDao
    abstract fun seriesCacheDao(): SeriesCacheDao

    companion object {
        fun build(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "scp_online_database.db"
        ).fallbackToDestructiveMigration().build()
    }
}
