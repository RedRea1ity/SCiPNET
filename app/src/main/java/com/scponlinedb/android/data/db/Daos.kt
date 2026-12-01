package com.scponlinedb.android.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ArticleCacheDao {
    @Query("SELECT * FROM cached_articles WHERE articleKey = :key LIMIT 1")
    suspend fun getByKey(key: String): CachedArticleEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM cached_articles WHERE articleKey = :key)")
    suspend fun exists(key: String): Boolean

    @Query(
        """
        SELECT articleKey, site, slug, title, rating, tagsJson, hasComplexCss, excerpt, imageCount, sizeBytes, cachedAt
        FROM cached_articles
        ORDER BY cachedAt DESC
        """
    )
    fun observeSummaries(): Flow<List<CachedArticleSummary>>

    @Query(
        """
        SELECT articleKey, site, slug, title, rating, tagsJson, hasComplexCss, excerpt, imageCount, sizeBytes, cachedAt
        FROM cached_articles
        WHERE title LIKE '%' || :query || '%'
           OR slug LIKE '%' || :query || '%'
           OR excerpt LIKE '%' || :query || '%'
           OR tagsJson LIKE '%' || :query || '%'
        ORDER BY cachedAt DESC
        """
    )
    fun searchSummaries(query: String): Flow<List<CachedArticleSummary>>

    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(sizeBytes), 0) AS totalBytes FROM cached_articles")
    fun observeStats(): Flow<CacheStats>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedArticleEntity)

    @Query("DELETE FROM cached_articles WHERE articleKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM cached_articles")
    suspend fun clearAll()
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE articleKey = :key)")
    fun observeIsFavorite(key: String): Flow<Boolean>

    @Query("SELECT * FROM favorites WHERE articleKey = :key LIMIT 1")
    suspend fun getByKey(key: String): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE articleKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM reading_history ORDER BY lastReadAt DESC LIMIT 300")
    fun observeRecent(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM reading_history WHERE articleKey = :key LIMIT 1")
    suspend fun getByKey(key: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HistoryEntity)

    @Query("UPDATE reading_history SET scrollRatio = :ratio, lastReadAt = :timestamp WHERE articleKey = :key")
    suspend fun updateScroll(key: String, ratio: Float, timestamp: Long)

    @Query("DELETE FROM reading_history WHERE articleKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM reading_history")
    suspend fun clearAll()
}

@Dao
interface SeriesCacheDao {
    @Query("SELECT * FROM series_catalog_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): SeriesCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SeriesCacheEntity)

    @Query("DELETE FROM series_catalog_cache")
    suspend fun clearAll()
}
