package com.scponlinedb.android.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_articles",
    indices = [Index(value = ["site", "slug"], unique = true), Index(value = ["cachedAt"])]
)
data class CachedArticleEntity(
    @PrimaryKey val articleKey: String,
    val site: String,
    val slug: String,
    val url: String,
    val title: String,
    val rating: Int?,
    val tagsJson: String,
    val breadcrumbsJson: String,
    val tocJson: String,
    val imagesJson: String,
    val assetMapJson: String,
    val hasComplexCss: Boolean,
    val excerpt: String,
    val cleanHtml: String,
    val rawHtml: String,
    val imageCount: Int,
    val sizeBytes: Long,
    val cachedAt: Long
)

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["site", "slug"], unique = true), Index(value = ["addedAt"])]
)
data class FavoriteEntity(
    @PrimaryKey val articleKey: String,
    val site: String,
    val slug: String,
    val title: String,
    val rating: Int?,
    val groupName: String,
    val note: String,
    val addedAt: Long
)

@Entity(
    tableName = "reading_history",
    indices = [Index(value = ["lastReadAt"])]
)
data class HistoryEntity(
    @PrimaryKey val articleKey: String,
    val site: String,
    val slug: String,
    val title: String,
    val subtitle: String,
    val rating: Int?,
    val scrollRatio: Float,
    val lastReadAt: Long
)

@Entity(tableName = "series_catalog_cache")
data class SeriesCacheEntity(
    @PrimaryKey val cacheKey: String,
    val site: String,
    val seriesSlug: String,
    val title: String,
    val itemsJson: String,
    val updatedAt: Long
)

data class CachedArticleSummary(
    val articleKey: String,
    val site: String,
    val slug: String,
    val title: String,
    val rating: Int?,
    val tagsJson: String,
    val hasComplexCss: Boolean,
    val excerpt: String,
    val imageCount: Int,
    val sizeBytes: Long,
    val cachedAt: Long
)

data class CacheStats(
    val count: Int,
    val totalBytes: Long
)
