package com.scponlinedb.android.data.model

data class QuickTag(
    val tag: String,
    val label: String
)

data class SeriesDefinition(
    val group: String,
    val slug: String,
    val label: String
)

data class BranchConfig(
    val id: String,
    val code: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val cromBaseUrl: String,
    val hostMatchers: List<String>,
    val hasOriginalSeries: Boolean,
    val tagMap: Map<String, List<String>>,
    val quickTags: List<QuickTag>,
    val series: List<SeriesDefinition>
)

/**
 * Extensible SCP Foundation branch registry inspired by toydream525/scp-archive-desktop.
 */
object BranchRegistry {
    val CN = BranchConfig(
        id = "cn",
        code = "CN",
        displayName = "中文分部",
        defaultBaseUrl = "https://scp-wiki-cn.wikidot.com",
        cromBaseUrl = "http://scp-wiki-cn.wikidot.com",
        hostMatchers = listOf("scp-wiki-cn.wikidot.com", "scp-wiki-cn.org"),
        hasOriginalSeries = true,
        tagMap = mapOf(
            "scp" to listOf("scp"),
            "original" to listOf("scp", "原创"),
            "tale" to listOf("故事"),
            "safe" to listOf("scp", "safe"),
            "euclid" to listOf("scp", "euclid"),
            "keter" to listOf("scp", "keter"),
            "thaumiel" to listOf("scp", "thaumiel"),
            "joke" to listOf("搞笑")
        ),
        quickTags = listOf(
            QuickTag("safe", "Safe"),
            QuickTag("euclid", "Euclid"),
            QuickTag("keter", "Keter"),
            QuickTag("thaumiel", "Thaumiel"),
            QuickTag("原创", "中分原创"),
            QuickTag("故事", "外围故事"),
            QuickTag("模因", "模因"),
            QuickTag("搞笑", "搞笑"),
            QuickTag("精品", "精品")
        ),
        series = listOf(
            SeriesDefinition("主系列（翻译）", "scp-series", "系列 I (001–999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-2", "系列 II (1000–1999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-3", "系列 III (2000–2999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-4", "系列 IV (3000–3999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-5", "系列 V (4000–4999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-6", "系列 VI (5000–5999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-7", "系列 VII (6000–6999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-8", "系列 VIII (7000–7999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-9", "系列 IX (8000–8999)"),
            SeriesDefinition("主系列（翻译）", "scp-series-10", "系列 X (9000–9999)"),
            SeriesDefinition("中文分部原创", "scp-series-cn", "CN 系列 I (CN-001–999)"),
            SeriesDefinition("中文分部原创", "scp-series-cn-2", "CN 系列 II (CN-1000–1999)"),
            SeriesDefinition("中文分部原创", "scp-series-cn-3", "CN 系列 III (CN-2000–2999)"),
            SeriesDefinition("中文分部原创", "scp-series-cn-4", "CN 系列 IV (CN-3000–3999)"),
            SeriesDefinition("特殊与专题", "scp-001", "SCP-001 提案合集"),
            SeriesDefinition("特殊与专题", "scp-cn-001", "SCP-CN-001 提案合集"),
            SeriesDefinition("特殊与专题", "joke-scps", "搞笑 SCP (-J)"),
            SeriesDefinition("特殊与专题", "joke-scps-cn", "CN 搞笑 SCP (-CN-J)"),
            SeriesDefinition("特殊与专题", "scp-ex", "已解明 SCP (-EX)"),
            SeriesDefinition("特殊与专题", "scp-ex-cn", "CN 已解明 SCP (-CN-EX)")
        )
    )

    val EN = BranchConfig(
        id = "en",
        code = "EN",
        displayName = "英文主站",
        defaultBaseUrl = "https://scp-wiki.wikidot.com",
        cromBaseUrl = "http://scp-wiki.wikidot.com",
        hostMatchers = listOf("scp-wiki.wikidot.com", "scpwiki.com", "www.scpwiki.com"),
        hasOriginalSeries = false,
        tagMap = mapOf(
            "scp" to listOf("scp"),
            "original" to listOf("scp"),
            "tale" to listOf("tale"),
            "safe" to listOf("scp", "safe"),
            "euclid" to listOf("scp", "euclid"),
            "keter" to listOf("scp", "keter"),
            "thaumiel" to listOf("scp", "thaumiel"),
            "joke" to listOf("joke")
        ),
        quickTags = listOf(
            QuickTag("safe", "Safe"),
            QuickTag("euclid", "Euclid"),
            QuickTag("keter", "Keter"),
            QuickTag("thaumiel", "Thaumiel"),
            QuickTag("tale", "Tales"),
            QuickTag("memetic", "Memetic"),
            QuickTag("cognitohazard", "Cognitohazard"),
            QuickTag("joke", "Joke")
        ),
        series = listOf(
            SeriesDefinition("Main Series", "scp-series", "Series I (001–999)"),
            SeriesDefinition("Main Series", "scp-series-2", "Series II (1000–1999)"),
            SeriesDefinition("Main Series", "scp-series-3", "Series III (2000–2999)"),
            SeriesDefinition("Main Series", "scp-series-4", "Series IV (3000–3999)"),
            SeriesDefinition("Main Series", "scp-series-5", "Series V (4000–4999)"),
            SeriesDefinition("Main Series", "scp-series-6", "Series VI (5000–5999)"),
            SeriesDefinition("Main Series", "scp-series-7", "Series VII (6000–6999)"),
            SeriesDefinition("Main Series", "scp-series-8", "Series VIII (7000–7999)"),
            SeriesDefinition("Main Series", "scp-series-9", "Series IX (8000–8999)"),
            SeriesDefinition("Main Series", "scp-series-10", "Series X (9000–9999)"),
            SeriesDefinition("Special", "scp-001", "SCP-001 Proposals"),
            SeriesDefinition("Special", "joke-scps", "Joke SCPs (-J)"),
            SeriesDefinition("Special", "scp-ex", "Explained SCPs (-EX)"),
            SeriesDefinition("Special", "archived-scps", "Archived SCPs (-ARC)")
        )
    )

    private val registry = linkedMapOf(
        CN.id to CN,
        EN.id to EN
    )

    fun get(id: String?): BranchConfig = registry[id?.lowercase()] ?: CN

    fun list(): List<BranchConfig> = registry.values.toList()

    fun otherBranch(id: String): BranchConfig = if (id.equals("cn", ignoreCase = true)) EN else CN
}
