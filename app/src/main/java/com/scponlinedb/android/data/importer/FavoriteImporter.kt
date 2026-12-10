package com.scponlinedb.android.data.importer

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.scponlinedb.android.data.db.FavoriteEntity
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.network.ScpHtmlParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

data class ImportedFavorite(
    val site: String,
    val slug: String,
    val title: String,
    val rating: Int? = null,
    val groupName: String = "叶lf导入",
    val note: String = "",
    val addedAt: Long? = null
)

data class FavoriteImportResult(
    val sourceFormat: String,
    val totalParsed: Int,
    val addedCount: Int,
    val updatedCount: Int
)

/**
 * Multi-format favorite importer with first-class support for 2019 YeLuo SCP Reader
 * (叶落纷飞 / zhufree/SCP-Android / info.free.scp) backups:
 * - SQLite databases (.db / .sqlite / .sqlite3) via dynamic table & column introspection
 * - ZIP backup archives (.zip) wrapping .db / .json / .xml / .txt
 * - JSON backups (.json) from SCiPNET, SCP-Flutter, zhufree, or custom exports
 * - SharedPreferences XML (.xml) and plain text / CSV / Markdown link & SCP code lists
 */
object FavoriteImporter {

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val URL_REGEX = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val SLASH_SLUG_REGEX = Regex("""(?<![a-zA-Z0-9:])/(scp-[a-z0-9-]+(?:/[a-z0-9-]+)?|[a-z0-9-]+-hub)""", RegexOption.IGNORE_CASE)
    private val SCP_CODE_REGEX = Regex(
        """\bSCP-(?:(CN|JP|RU|DE|FR|KO|ZH|PL|IT|ES|PT|INT)-)?(\d{3,5}(?:-(?:CN|JP|RU|DE|FR|KO|ZH|PL|IT|ES|PT|INT))?(?:-(?:J|EX|ARC|D))?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val XML_STRING_TAG_REGEX = Regex("""<string[^>]*>(.*?)</string>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    fun importFromUri(
        context: Context,
        uri: Uri,
        settings: AppSettings = AppSettings()
    ): Pair<String, List<ImportedFavorite>> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("无法读取所选文件")
        if (bytes.isEmpty()) error("所选文件为空")
        val fileName = uri.lastPathSegment.orEmpty()
        return parseBytes(context.cacheDir, bytes, fileName, settings)
    }

    fun parseBytes(
        cacheDir: File,
        bytes: ByteArray,
        fileName: String = "",
        settings: AppSettings = AppSettings()
    ): Pair<String, List<ImportedFavorite>> {
        if (isSqliteHeader(bytes)) {
            val items = parseSqliteBytes(cacheDir, bytes, settings)
            return "SQLite 数据库（叶lf）" to deduplicate(items)
        }
        if (isZipHeader(bytes)) {
            val items = parseZipBytes(cacheDir, bytes, settings)
            return "ZIP 备份压缩包" to deduplicate(items)
        }
        val text = decodeUtf8Text(bytes)
        val trimmed = text.trimStart()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val jsonItems = runCatching { parseJsonText(trimmed, settings) }.getOrNull()
            if (!jsonItems.isNullOrEmpty()) {
                return "JSON 收藏备份" to deduplicate(jsonItems)
            }
        }
        if (trimmed.startsWith("<") || fileName.endsWith(".xml", ignoreCase = true)) {
            val xmlItems = parseXmlText(trimmed, settings)
            if (xmlItems.isNotEmpty()) {
                return "XML 配置备份" to deduplicate(xmlItems)
            }
        }
        val textItems = parsePlainText(text, settings)
        return "文本 / 编号清单" to deduplicate(textItems)
    }

    fun parsePlainText(rawText: String, settings: AppSettings = AppSettings()): List<ImportedFavorite> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val asJson = runCatching { parseJsonText(trimmed, settings) }.getOrNull()
            if (!asJson.isNullOrEmpty()) return deduplicate(asJson)
        }

        val results = mutableListOf<ImportedFavorite>()
        for (rawLine in trimmed.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue

            val urlMatch = URL_REGEX.find(line)
            if (urlMatch != null) {
                val url = urlMatch.value.trimEnd(',', ';', ')', ']', '"', '\'')
                val detected = ScpHtmlParser.detectSiteFromUrl(url, settings)
                if (detected != null && !isIgnoredSlug(detected.second)) {
                    val remainder = line.replace(urlMatch.value, "")
                        .trim(' ', '\t', ',', '|', '-', '–', '—', ':', '：', '"', '\'')
                    results.add(
                        ImportedFavorite(
                            site = detected.first,
                            slug = detected.second,
                            title = remainder.ifBlank { detected.second.uppercase() },
                            groupName = "文本导入"
                        )
                    )
                    continue
                }
            }

            val slashMatch = SLASH_SLUG_REGEX.find(line)
            if (slashMatch != null) {
                val slug = ScpHtmlParser.normalizeSlug(slashMatch.groupValues[1])
                if (!isIgnoredSlug(slug)) {
                    val remainder = line.replace(slashMatch.value, "")
                        .trim(' ', '\t', ',', '|', '-', '–', '—', ':', '：', '"', '\'')
                    results.add(
                        ImportedFavorite(
                            site = SiteRegistry.ZH_CN.id,
                            slug = slug,
                            title = remainder.ifBlank { slug.uppercase() },
                            groupName = "文本导入"
                        )
                    )
                    continue
                }
            }

            val codeMatches = SCP_CODE_REGEX.findAll(line).toList()
            if (codeMatches.isNotEmpty()) {
                for (m in codeMatches) {
                    val code = m.value.uppercase()
                    val slug = code.lowercase()
                    val title = if (codeMatches.size == 1 && line.length > code.length + 1) line else code
                    results.add(
                        ImportedFavorite(
                            site = SiteRegistry.ZH_CN.id,
                            slug = slug,
                            title = title,
                            groupName = "文本导入"
                        )
                    )
                }
            }
        }
        return deduplicate(results)
    }

    fun exportFavoritesJson(favorites: List<FavoriteEntity>): String {
        val root = buildJsonObject {
            put("format", "scipnet-favorites-v1")
            put("exportedAt", System.currentTimeMillis())
            put("count", favorites.size)
            put("favorites", buildJsonArray {
                favorites.forEach { fav ->
                    add(buildJsonObject {
                        put("site", fav.site)
                        put("slug", fav.slug)
                        put("link", "/${fav.slug}")
                        put("title", fav.title)
                        fav.rating?.let { put("rating", it) }
                        put("groupName", fav.groupName)
                        if (fav.note.isNotBlank()) put("note", fav.note)
                        put("addedAt", fav.addedAt)
                    })
                }
            })
        }
        return prettyJson.encodeToString(JsonObject.serializer(), root)
    }

    private fun parseSqliteBytes(
        cacheDir: File,
        bytes: ByteArray,
        settings: AppSettings
    ): List<ImportedFavorite> {
        val tmpFile = File.createTempFile("scp_import_", ".db", cacheDir)
        return try {
            tmpFile.writeBytes(bytes)
            SQLiteDatabase.openDatabase(tmpFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                extractFavoritesFromSqlite(db, settings)
            }
        } finally {
            runCatching { tmpFile.delete() }
        }
    }

    private fun extractFavoritesFromSqlite(
        db: SQLiteDatabase,
        settings: AppSettings
    ): List<ImportedFavorite> {
        val tables = mutableListOf<String>()
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name NOT LIKE 'room_%'",
            null
        ).use { c ->
            while (c.moveToNext()) {
                tables.add(c.getString(0))
            }
        }
        if (tables.isEmpty()) return emptyList()

        // 1. Discover optional box/folder/group lookup tables (e.g. scp_like_box, like_box, MB_LIKE)
        val boxMap = hashMapOf<String, String>()
        for (table in tables) {
            val lower = table.lowercase()
            if (lower == "mb_like" || lower.contains("box") || lower.contains("group") ||
                lower.contains("folder") || lower.contains("collection_dir") ||
                lower.contains("type") || lower.contains("category")
            ) {
                val cols = readTableColumns(db, table)
                if (findLinkColumn(cols) != null) continue
                val idCol = findColumn(cols, listOf("id", "_id", "box_id", "boxid", "group_id", "type_id", "typeid"))
                val nameCol = findColumn(cols, listOf("name", "box_name", "boxname", "title", "group_name", "type_name", "typename", "label"))
                if (idCol != null && nameCol != null) {
                    runCatching {
                        db.rawQuery("SELECT \"$idCol\", \"$nameCol\" FROM \"$table\"", null).use { c ->
                            while (c.moveToNext()) {
                                val k = c.getString(0)?.trim().orEmpty()
                                val v = c.getString(1)?.trim().orEmpty()
                                if (k.isNotEmpty() && v.isNotEmpty()) {
                                    boxMap[k] = v
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Score and choose candidate favorite tables
        val dedicatedLikeTables = mutableListOf<String>()
        val flaggedRecordTables = mutableListOf<String>()
        val fallbackLinkTables = mutableListOf<String>()

        for (table in tables) {
            val lower = table.lowercase()
            if (lower == "mb_like" || lower == "loadimg" ||
                lower.contains("box") || lower.contains("detail") ||
                lower.contains("content") || lower.contains("history")
            ) {
                continue
            }
            val cols = readTableColumns(db, table)
            val linkCol = findLinkColumn(cols) ?: continue
            val likeFlagCol = findLikeFlagColumn(cols)
            when {
                lower.contains("like") || lower.contains("fav") || lower.contains("collect") || lower.contains("bookmark") ->
                    dedicatedLikeTables.add(table)
                likeFlagCol != null ->
                    flaggedRecordTables.add(table)
                linkCol.isNotEmpty() ->
                    fallbackLinkTables.add(table)
            }
        }

        val targetTables = when {
            dedicatedLikeTables.isNotEmpty() -> dedicatedLikeTables
            flaggedRecordTables.isNotEmpty() -> flaggedRecordTables
            fallbackLinkTables.size == 1 -> fallbackLinkTables
            else -> emptyList()
        }

        val results = mutableListOf<ImportedFavorite>()
        for (table in targetTables) {
            val cols = readTableColumns(db, table)
            val linkCol = findLinkColumn(cols) ?: continue
            val titleCol = findColumn(cols, listOf("title", "name", "scp_title", "caption", "cn_title"))
            val siteCol = findColumn(cols, listOf("site", "branch", "lang"))
            val groupCol = findColumn(cols, listOf("group_name", "groupname", "box_name", "boxname", "folder", "category"))
            val boxIdCol = findColumn(cols, listOf("box_id", "boxid", "group_id", "groupid", "folder_id", "type_id", "typeid"))
            val noteCol = findColumn(cols, listOf("note", "remark", "memo", "comment"))
            val ratingCol = findColumn(cols, listOf("rating", "score", "vote"))
            val timeCol = findColumn(cols, listOf("added_at", "addedat", "like_time", "create_time", "update_time", "timestamp", "time"))
            val likeFlagCol = findLikeFlagColumn(cols)

            val isDedicated = dedicatedLikeTables.contains(table)
            val whereClause = if (!isDedicated && likeFlagCol != null) {
                " WHERE \"$likeFlagCol\" = 1 OR lower(CAST(\"$likeFlagCol\" AS TEXT)) = 'true'"
            } else if (isDedicated && likeFlagCol != null) {
                " WHERE \"$likeFlagCol\" IS NULL OR \"$likeFlagCol\" != 0"
            } else {
                ""
            }

            runCatching {
                db.rawQuery("SELECT * FROM \"$table\"$whereClause", null).use { c ->
                    val linkIdx = c.getColumnIndex(linkCol)
                    val titleIdx = titleCol?.let { c.getColumnIndex(it) } ?: -1
                    val siteIdx = siteCol?.let { c.getColumnIndex(it) } ?: -1
                    val groupIdx = groupCol?.let { c.getColumnIndex(it) } ?: -1
                    val boxIdIdx = boxIdCol?.let { c.getColumnIndex(it) } ?: -1
                    val noteIdx = noteCol?.let { c.getColumnIndex(it) } ?: -1
                    val ratingIdx = ratingCol?.let { c.getColumnIndex(it) } ?: -1
                    val timeIdx = timeCol?.let { c.getColumnIndex(it) } ?: -1

                    while (c.moveToNext()) {
                        val rawLink = if (linkIdx >= 0 && !c.isNull(linkIdx)) c.getString(linkIdx) else null
                        val rawSite = if (siteIdx >= 0 && !c.isNull(siteIdx)) c.getString(siteIdx) else null
                        val resolved = resolveSiteAndSlug(rawLink, rawSite, settings) ?: continue

                        val title = if (titleIdx >= 0 && !c.isNull(titleIdx)) {
                            c.getString(titleIdx)?.trim().orEmpty()
                        } else ""

                        val explicitGroup = if (groupIdx >= 0 && !c.isNull(groupIdx)) {
                            c.getString(groupIdx)?.trim().orEmpty()
                        } else ""
                        val boxIdVal = if (boxIdIdx >= 0 && !c.isNull(boxIdIdx)) {
                            c.getString(boxIdIdx)?.trim().orEmpty()
                        } else ""
                        val resolvedGroup = explicitGroup
                            .ifBlank { boxMap[boxIdVal].orEmpty() }
                            .ifBlank { defaultSqliteGroupName(table, boxIdVal) }

                        val note = if (noteIdx >= 0 && !c.isNull(noteIdx)) c.getString(noteIdx)?.trim().orEmpty() else ""
                        val rating = if (ratingIdx >= 0 && !c.isNull(ratingIdx)) c.getString(ratingIdx)?.toIntOrNull() else null
                        val addedAt = if (timeIdx >= 0 && !c.isNull(timeIdx)) normalizeTimestamp(c.getString(timeIdx)?.toLongOrNull()) else null

                        results.add(
                            ImportedFavorite(
                                site = resolved.first,
                                slug = resolved.second,
                                title = title.ifBlank { resolved.second.uppercase() },
                                rating = rating,
                                groupName = resolvedGroup,
                                note = note,
                                addedAt = addedAt
                            )
                        )
                    }
                }
            }
        }
        return results
    }

    private fun parseZipBytes(
        cacheDir: File,
        bytes: ByteArray,
        settings: AppSettings
    ): List<ImportedFavorite> {
        val collected = mutableListOf<ImportedFavorite>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.lowercase()
                    val entryBytes = readBoundedEntry(zis, maxBytes = 64L * 1024L * 1024L)
                    if (entryBytes != null && entryBytes.isNotEmpty()) {
                        when {
                            isSqliteHeader(entryBytes) || name.endsWith(".db") || name.endsWith(".sqlite") || name.endsWith(".sqlite3") -> {
                                if (isSqliteHeader(entryBytes)) {
                                    collected.addAll(parseSqliteBytes(cacheDir, entryBytes, settings))
                                }
                            }
                            name.endsWith(".json") -> {
                                runCatching {
                                    collected.addAll(parseJsonText(decodeUtf8Text(entryBytes), settings))
                                }
                            }
                            name.endsWith(".xml") -> {
                                collected.addAll(parseXmlText(decodeUtf8Text(entryBytes), settings))
                            }
                            name.endsWith(".txt") || name.endsWith(".csv") || name.endsWith(".md") -> {
                                collected.addAll(parsePlainText(decodeUtf8Text(entryBytes), settings))
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return collected
    }

    private fun parseJsonText(rawJson: String, settings: AppSettings): List<ImportedFavorite> {
        val root = prettyJson.parseToJsonElement(rawJson)
        val boxMap = hashMapOf<String, String>()
        val results = mutableListOf<ImportedFavorite>()

        if (root is JsonObject) {
            for (boxKey in listOf("likeBoxes", "like_boxes", "boxes", "groups", "folders", "categories")) {
                val arr = root[boxKey] as? JsonArray ?: continue
                arr.forEach { el ->
                    val obj = el as? JsonObject ?: return@forEach
                    val id = obj.firstString("id", "boxId", "box_id", "groupId", "group_id") ?: return@forEach
                    val name = obj.firstString("name", "boxName", "box_name", "title", "groupName", "group_name") ?: return@forEach
                    boxMap[id] = name
                }
            }

            val arrayKeys = listOf(
                "favorites", "likes", "scpLikes", "scp_likes", "likeList", "like_list",
                "collections", "bookmarks", "readLater", "read_later", "items", "records", "data"
            )
            var foundAnyArray = false
            for (key in arrayKeys) {
                val arr = root[key] as? JsonArray ?: continue
                foundAnyArray = true
                parseJsonArrayItems(arr, boxMap, settings, results)
            }
            if (!foundAnyArray) {
                // Also inspect nested objects (e.g. { "userData": { "likes": [...] } })
                for ((_, value) in root) {
                    if (value is JsonArray) {
                        parseJsonArrayItems(value, boxMap, settings, results)
                    } else if (value is JsonObject) {
                        for (subKey in arrayKeys) {
                            val subArr = value[subKey] as? JsonArray ?: continue
                            parseJsonArrayItems(subArr, boxMap, settings, results)
                        }
                    }
                }
            }
        } else if (root is JsonArray) {
            parseJsonArrayItems(root, boxMap, settings, results)
        }
        return results
    }

    private fun parseJsonArrayItems(
        arr: JsonArray,
        boxMap: Map<String, String>,
        settings: AppSettings,
        out: MutableList<ImportedFavorite>
    ) {
        for (el in arr) {
            when (el) {
                is JsonPrimitive -> {
                    val str = el.contentOrNull?.trim().orEmpty()
                    val resolved = resolveSiteAndSlug(str, null, settings) ?: continue
                    out.add(
                        ImportedFavorite(
                            site = resolved.first,
                            slug = resolved.second,
                            title = resolved.second.uppercase(),
                            groupName = "JSON导入"
                        )
                    )
                }

                is JsonObject -> {
                    // Skip records explicitly marked as not liked in mixed history/like backups
                    val likeFlag = el["like"] ?: el["isLike"] ?: el["is_like"] ?: el["liked"]
                    if (likeFlag is JsonPrimitive) {
                        val v = likeFlag.contentOrNull?.lowercase()
                        if (v == "0" || v == "false") continue
                    }
                    val rawLink = el.firstString(
                        "link", "url", "slug", "scpLink", "scp_link", "pageUrl", "page_url", "path", "articleKey", "article_key"
                    )
                    val rawSite = el.firstString("site", "branch", "lang")
                    val resolved = resolveSiteAndSlug(rawLink, rawSite, settings) ?: continue
                    val title = el.firstString("title", "name", "scpTitle", "scp_title", "caption")
                        ?.ifBlank { null } ?: resolved.second.uppercase()
                    val explicitGroup = el.firstString("groupName", "group_name", "boxName", "box_name", "folder", "category")
                    val boxId = el.firstString("boxId", "box_id", "groupId", "group_id")
                    val groupName = explicitGroup
                        ?: boxId?.let { boxMap[it] }
                        ?: "叶lf导入"
                    val note = el.firstString("note", "remark", "memo").orEmpty()
                    val rating = (el["rating"] as? JsonPrimitive)?.intOrNull
                        ?: (el["score"] as? JsonPrimitive)?.intOrNull
                    val addedAt = normalizeTimestamp(
                        (el["addedAt"] as? JsonPrimitive)?.longOrNull
                            ?: (el["added_at"] as? JsonPrimitive)?.longOrNull
                            ?: (el["likeTime"] as? JsonPrimitive)?.longOrNull
                            ?: (el["createTime"] as? JsonPrimitive)?.longOrNull
                            ?: (el["timestamp"] as? JsonPrimitive)?.longOrNull
                    )
                    out.add(
                        ImportedFavorite(
                            site = resolved.first,
                            slug = resolved.second,
                            title = title,
                            rating = rating,
                            groupName = groupName,
                            note = note,
                            addedAt = addedAt
                        )
                    )
                }

                else -> Unit
            }
        }
    }

    private fun parseXmlText(rawXml: String, settings: AppSettings): List<ImportedFavorite> {
        val results = mutableListOf<ImportedFavorite>()
        for (m in XML_STRING_TAG_REGEX.findAll(rawXml)) {
            val decoded = decodeXmlEntities(m.groupValues[1]).trim()
            if (decoded.startsWith("{") || decoded.startsWith("[")) {
                runCatching { results.addAll(parseJsonText(decoded, settings)) }
            }
        }
        if (results.isEmpty()) {
            val cleaned = decodeXmlEntities(rawXml.replace(Regex("<[^>]+>"), "\n"))
            results.addAll(parsePlainText(cleaned, settings))
        }
        return results
    }

    private fun defaultSqliteGroupName(table: String, boxIdVal: String): String {
        if (boxIdVal.isNotBlank() && boxIdVal != "0") return "收藏夹 #$boxIdVal"
        val lower = table.lowercase()
        return when {
            lower == "series_main" -> "主系列 (叶lf)"
            lower == "series_cn" -> "CN原创 (叶lf)"
            lower == "series_jp" -> "日分 (叶lf)"
            lower == "series_fr" -> "法分 (叶lf)"
            lower == "series_de" -> "德分 (叶lf)"
            lower.startsWith("tales_") -> "故事 (叶lf)"
            lower.startsWith("joke_") -> "搞笑 (叶lf)"
            else -> "叶lf导入"
        }
    }

    private fun normalizeImportedSlug(raw: String?): String =
        ScpHtmlParser.normalizeSlug(raw)
            .removeSuffix(".html")
            .removeSuffix(".htm")
            .trim('/')
            .ifEmpty { "main" }

    private fun resolveSiteAndSlug(
        rawLink: String?,
        rawSite: String?,
        settings: AppSettings
    ): Pair<String, String>? {
        val input = rawLink?.trim().orEmpty()
        if (input.isEmpty()) return null

        // Handle "zh-cn:scp-173" articleKey format
        if (input.contains(":") && !input.startsWith("http", ignoreCase = true) && !input.startsWith("/")) {
            val prefix = input.substringBefore(':').lowercase()
            val rest = input.substringAfter(':')
            if (SiteRegistry.list().any { it.id == prefix }) {
                val slug = normalizeImportedSlug(rest)
                return if (!isIgnoredSlug(slug)) prefix to slug else null
            }
        }

        if (input.startsWith("http://", ignoreCase = true) || input.startsWith("https://", ignoreCase = true)) {
            val detected = ScpHtmlParser.detectSiteFromUrl(input, settings)
            if (detected != null) {
                val cleanedSlug = normalizeImportedSlug(detected.second)
                if (!isIgnoredSlug(cleanedSlug)) {
                    return detected.first to cleanedSlug
                }
            }
            // Fallback for arbitrary mirror URLs: take last path segment
            val pathPart = input.substringAfter("://").substringAfter('/', "")
            val slug = normalizeImportedSlug(pathPart)
            if (!isIgnoredSlug(slug)) {
                val site = rawSite?.takeIf { it.isNotBlank() }?.let { SiteRegistry.normalizeSiteId(it) } ?: SiteRegistry.ZH_CN.id
                return site to slug
            }
            return null
        }

        val slug = normalizeImportedSlug(input)
        if (isIgnoredSlug(slug)) return null
        val site = rawSite?.takeIf { it.isNotBlank() }?.let { SiteRegistry.normalizeSiteId(it) } ?: SiteRegistry.ZH_CN.id
        return site to slug
    }

    private fun isIgnoredSlug(slug: String): Boolean {
        return slug.isBlank() ||
            slug == "main" ||
            slug.startsWith("local--") ||
            slug.startsWith("system:") ||
            slug.startsWith("forum:")
    }

    private fun readTableColumns(db: SQLiteDatabase, table: String): List<String> {
        val cols = mutableListOf<String>()
        runCatching {
            db.rawQuery("PRAGMA table_info(\"$table\")", null).use { c ->
                val nameIdx = c.getColumnIndex("name")
                while (c.moveToNext()) {
                    if (nameIdx >= 0) cols.add(c.getString(nameIdx))
                }
            }
        }
        return cols
    }

    private fun findColumn(cols: List<String>, candidates: List<String>): String? {
        for (cand in candidates) {
            val matched = cols.firstOrNull { it.equals(cand, ignoreCase = true) }
            if (matched != null) return matched
        }
        return null
    }

    private fun findLinkColumn(cols: List<String>): String? =
        findColumn(cols, listOf("link", "url", "slug", "scp_link", "scplink", "page_url", "path", "article_key", "file"))

    private fun findLikeFlagColumn(cols: List<String>): String? =
        findColumn(cols, listOf("like", "is_like", "islike", "liked", "is_favorite", "favorite", "collected", "fav", "is_fav", "isfav"))

    private fun JsonObject.firstString(vararg keys: String): String? {
        for (k in keys) {
            val prim = this[k] as? JsonPrimitive ?: continue
            val value = prim.contentOrNull?.trim()
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun normalizeTimestamp(raw: Long?): Long? {
        if (raw == null || raw <= 0L) return null
        return if (raw < 10_000_000_000L) raw * 1000L else raw
    }

    private fun isSqliteHeader(bytes: ByteArray): Boolean {
        val magic = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        if (bytes.size < magic.size) return false
        for (i in magic.indices) {
            if (bytes[i] != magic[i]) return false
        }
        return true
    }

    private fun isZipHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()

    private fun decodeUtf8Text(bytes: ByteArray): String {
        val offset = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) 3 else 0
        return String(bytes, offset, bytes.size - offset, Charsets.UTF_8)
    }

    private fun decodeXmlEntities(raw: String): String = raw
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

    private fun readBoundedEntry(zis: ZipInputStream, maxBytes: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = zis.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun deduplicate(items: List<ImportedFavorite>): List<ImportedFavorite> {
        val map = linkedMapOf<String, ImportedFavorite>()
        for (item in items) {
            val key = ScpHtmlParser.articleKey(item.site, item.slug)
            val prev = map[key]
            if (prev == null) {
                map[key] = item
            } else {
                // Keep richer title/group when duplicates appear
                val betterTitle = if (prev.title.equals(prev.slug, ignoreCase = true) && !item.title.equals(item.slug, ignoreCase = true)) {
                    item.title
                } else prev.title
                val betterGroup = if (prev.groupName == "文本导入" && item.groupName != "文本导入") item.groupName else prev.groupName
                map[key] = prev.copy(title = betterTitle, groupName = betterGroup)
            }
        }
        return map.values.toList()
    }
}
