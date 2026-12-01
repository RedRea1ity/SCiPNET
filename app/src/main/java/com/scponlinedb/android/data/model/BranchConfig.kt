package com.scponlinedb.android.data.model

/**
 * Concept B: Origin Branch (档案归属分部 / 创作来源).
 * Strictly separated from WikiSite (阅读语言站) so Chinese translations of EN/JP/RU/DE
 * articles on scp-wiki-cn are never confused with CN-Branch originals (SCP-CN-XXX).
 */
enum class OriginBranch(
    val code: String,
    val label: String,
    val shortLabel: String,
    val nativeSiteId: String,
    val suffixCode: String?, // e.g. "jp" for scp-040-jp; null for MAIN and infix CN
    val cnTag: String?
) {
    MAIN("EN", "主站原版 (EN)", "主站", "en", null, null),
    CN("CN", "中国分部原创 (CN)", "中分原创", "zh-cn", null, "原创"),
    JP("JP", "日本分部 (JP)", "日分", "jp", "jp", "jp"),
    RU("RU", "俄语分部 (RU)", "俄分", "ru", "ru", "ru"),
    DE("DE", "德语分部 (DE)", "德分", "de", "de", "de"),
    FR("FR", "法语分部 (FR)", "法分", "fr", "fr", "fr"),
    KO("KO", "韩语分部 (KO)", "韩分", "ko", "ko", "ko"),
    ZH_TR("ZH", "繁中分部 (ZH-TR)", "繁中", "zh-tr", "zh", "zh"),
    PL("PL", "波兰分部 (PL)", "波兰", "pl", "pl", "pl"),
    IT("IT", "意大利分部 (IT)", "意分", "it", "it", "it"),
    ES("ES", "西班牙分部 (ES)", "西分", "es", "es", "es"),
    PT("PT", "葡语分部 (PT)", "葡分", "pt", "pt", "pt"),
    TH("TH", "泰国分部 (TH)", "泰分", "int", "th", "th"),
    CS("CS", "捷克分部 (CS)", "捷分", "int", "cs", "cs"),
    VN("VN", "越南分部 (VN)", "越分", "int", "vn", "vn"),
    UA("UA", "乌克兰分部 (UA)", "乌分", "int", "ua", "ua"),
    INT("INT", "国际分部 (INT)", "国际", "int", "int", "int");

    companion object {
        private val SUFFIX_BRANCH_REGEX = Regex(
            """^scp-\d{1,5}-(jp|ru|de|fr|ko|zh|pl|it|es|pt|th|cs|vn|ua|int)(?:-[a-z0-9]+)?$""",
            RegexOption.IGNORE_CASE
        )
        private val INFIX_BRANCH_REGEX = Regex(
            """^scp-(cn|pl|zh)-\d{1,5}(?:-[a-z0-9]+)?$""",
            RegexOption.IGNORE_CASE
        )

        fun detectFromSlug(slug: String, fallbackSiteId: String = "zh-cn"): OriginBranch {
            val s = slug.trim().trim('/').lowercase()
            INFIX_BRANCH_REGEX.find(s)?.groupValues?.getOrNull(1)?.lowercase()?.let { infix ->
                return when (infix) {
                    "cn" -> CN
                    "pl" -> PL
                    "zh" -> ZH_TR
                    else -> MAIN
                }
            }
            if (s.endsWith("-cn") || s.contains("-cn-")) {
                return CN
            }
            val suffix = SUFFIX_BRANCH_REGEX.find(s)?.groupValues?.getOrNull(1)?.lowercase()
            if (suffix != null) {
                return entries.firstOrNull { it.suffixCode == suffix } ?: MAIN
            }
            // Check generic trailing -xx suffix on tales/hubs (e.g. canon-hub-jp, scp-001-ru, scp-pl-000-j)
            for (b in entries) {
                val code = b.suffixCode ?: continue
                if (s.endsWith("-$code") || s.contains("-$code-")) {
                    return b
                }
            }
            return when (fallbackSiteId.lowercase()) {
                "jp" -> JP
                "ru" -> RU
                "de" -> DE
                "fr" -> FR
                "ko" -> KO
                "zh-tr" -> ZH_TR
                "pl" -> PL
                "it" -> IT
                "es" -> ES
                "pt" -> PT
                else -> MAIN
            }
        }

        fun bySuffix(code: String): OriginBranch? =
            entries.firstOrNull { it.suffixCode.equals(code, ignoreCase = true) }
    }
}

data class QuickTag(
    val tag: String,
    val label: String
)

data class SeriesDefinition(
    val originBranch: OriginBranch,
    val group: String,
    val slug: String,
    val label: String,
    /**
     * When non-null (e.g. parsing /scp-international on zh-cn), only entries matching
     * this OriginBranch are kept from the combined hub page.
     */
    val filterOrigin: OriginBranch? = null
)

/**
 * Concept A: WikiSite (阅读站点 / 语言维基站).
 * Represents the actual Wikidot/mirror host being read, cleanly decoupled from OriginBranch.
 */
data class WikiSiteConfig(
    val id: String,
    val shortBadge: String,
    val displayName: String,
    val subtitle: String,
    val defaultBaseUrl: String,
    val cromBaseUrl: String?,
    val hostMatchers: List<String>,
    val primaryOrigin: OriginBranch,
    val tagMap: Map<String, List<String>>,
    val quickTags: List<QuickTag>,
    val series: List<SeriesDefinition>
)

object SiteRegistry {

    val ZH_CN = WikiSiteConfig(
        id = "zh-cn",
        shortBadge = "中文站",
        displayName = "中文维基站",
        subtitle = "全部分部中文译文 + 中国分部原创",
        defaultBaseUrl = "https://scp-wiki-cn.wikidot.com",
        cromBaseUrl = "http://scp-wiki-cn.wikidot.com",
        hostMatchers = listOf("scp-wiki-cn.wikidot.com", "scp-wiki-cn.org"),
        primaryOrigin = OriginBranch.CN,
        tagMap = mapOf(
            "scp" to listOf("scp"),
            "cn-original" to listOf("scp", "原创"),
            "jp" to listOf("scp", "jp"),
            "ru" to listOf("scp", "ru"),
            "de" to listOf("scp", "de"),
            "fr" to listOf("scp", "fr"),
            "ko" to listOf("scp", "ko"),
            "tale" to listOf("故事"),
            "joke" to listOf("搞笑")
        ),
        quickTags = listOf(
            QuickTag("原创", "中分原创"),
            QuickTag("精品", "精品"),
            QuickTag("safe", "Safe"),
            QuickTag("euclid", "Euclid"),
            QuickTag("keter", "Keter"),
            QuickTag("thaumiel", "Thaumiel"),
            QuickTag("apollyon", "Apollyon"),
            QuickTag("无效化", "无效化"),
            QuickTag("机密分级", "机密分级"),
            QuickTag("001提案", "001提案"),
            QuickTag("设定中心", "设定中心"),
            QuickTag("中心", "中心页"),
            QuickTag("故事", "外围故事"),
            QuickTag("goi格式", "GoI格式"),
            QuickTag("模因", "模因"),
            QuickTag("逆模因", "逆模因"),
            QuickTag("认知危害", "认知危害"),
            QuickTag("信息危害", "信息危害"),
            QuickTag("meta", "Meta"),
            QuickTag("k级情景", "K级情景"),
            QuickTag("人形生物", "人形生物"),
            QuickTag("超维度", "超维度"),
            QuickTag("时间影响", "时间影响"),
            QuickTag("反熵", "反熵"),
            QuickTag("恐怖", "恐怖"),
            QuickTag("科幻小说", "科幻"),
            QuickTag("搞笑", "搞笑"),
            QuickTag("jp", "日分中译"),
            QuickTag("ru", "俄分中译"),
            QuickTag("de", "德分中译"),
            QuickTag("fr", "法分中译"),
            QuickTag("ko", "韩分中译")
        ),
        series = listOf(
            // Origin: EN Main Series (Chinese translations)
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series", "主系列 I (001–999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-2", "主系列 II (1000–1999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-3", "主系列 III (2000–2999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-4", "主系列 IV (3000–3999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-5", "主系列 V (4000–4999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-6", "主系列 VI (5000–5999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-7", "主系列 VII (6000–6999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-8", "主系列 VIII (7000–7999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-9", "主系列 IX (8000–8999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-series-10", "主系列 X (9000–9999)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-001", "SCP-001 提案合集"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "joke-scps", "主站搞笑 (-J)"),
            SeriesDefinition(OriginBranch.MAIN, "主站中译", "scp-ex", "主站已解明 (-EX)"),

            // Origin: CN Branch Originals
            SeriesDefinition(OriginBranch.CN, "中分原创", "scp-series-cn", "CN 系列 I (CN-001–999)"),
            SeriesDefinition(OriginBranch.CN, "中分原创", "scp-series-cn-2", "CN 系列 II (CN-1000–1999)"),
            SeriesDefinition(OriginBranch.CN, "中分原创", "scp-series-cn-3", "CN 系列 III (CN-2000–2999)"),
            SeriesDefinition(OriginBranch.CN, "中分原创", "scp-series-cn-4", "CN 系列 IV (CN-3000–3999)"),
            SeriesDefinition(OriginBranch.CN, "中分原创", "scp-series-cn-5", "CN 系列 V (CN-4000–4999)"),
            SeriesDefinition(OriginBranch.CN, "中分原创", "scp-cn-001", "SCP-CN-001 提案合集"),
            SeriesDefinition(OriginBranch.CN, "中分原创", "joke-scps-cn", "中分搞笑 (-CN-J)"),
            SeriesDefinition(OriginBranch.CN, "中分原创", "scp-ex-cn", "中分已解明 (-CN-EX)"),

            // Origin: Japanese Branch (dedicated multi-series pages on scp-wiki-cn!)
            SeriesDefinition(OriginBranch.JP, "日本分部中译", "scp-series-jp", "JP 系列 I (001–999-JP)"),
            SeriesDefinition(OriginBranch.JP, "日本分部中译", "scp-series-jp-2", "JP 系列 II (1000–1999-JP)"),
            SeriesDefinition(OriginBranch.JP, "日本分部中译", "scp-series-jp-3", "JP 系列 III (2000–2999-JP)"),
            SeriesDefinition(OriginBranch.JP, "日本分部中译", "scp-series-jp-4", "JP 系列 IV (3000–3999-JP)"),
            SeriesDefinition(OriginBranch.JP, "日本分部中译", "scp-series-jp-5", "JP 系列 V (4000–4999-JP)"),
            SeriesDefinition(OriginBranch.JP, "日本分部中译", "scp-001-jp", "SCP-001-JP 提案合集"),

            // Origin: Other International branches (Chinese translations hosted under /scp-international)
            SeriesDefinition(OriginBranch.RU, "俄语分部中译", "scp-international", "俄分译文总览 (-RU)", filterOrigin = OriginBranch.RU),
            SeriesDefinition(OriginBranch.DE, "德语分部中译", "scp-international", "德分译文总览 (-DE)", filterOrigin = OriginBranch.DE),
            SeriesDefinition(OriginBranch.FR, "法语分部中译", "scp-international", "法分译文总览 (-FR)", filterOrigin = OriginBranch.FR),
            SeriesDefinition(OriginBranch.KO, "韩语分部中译", "scp-international", "韩分译文总览 (-KO)", filterOrigin = OriginBranch.KO),
            SeriesDefinition(OriginBranch.PL, "波兰分部中译", "scp-international", "波兰分部译文 (SCP-PL)", filterOrigin = OriginBranch.PL),
            SeriesDefinition(OriginBranch.IT, "意大利分部中译", "scp-international", "意分译文总览 (-IT)", filterOrigin = OriginBranch.IT),
            SeriesDefinition(OriginBranch.ES, "西班牙分部中译", "scp-international", "西分译文总览 (-ES)", filterOrigin = OriginBranch.ES),
            SeriesDefinition(OriginBranch.PT, "葡语分部中译", "scp-international", "葡分译文总览 (-PT)", filterOrigin = OriginBranch.PT),
            SeriesDefinition(OriginBranch.TH, "泰国分部中译", "scp-international", "泰分译文总览 (-TH)", filterOrigin = OriginBranch.TH),
            SeriesDefinition(OriginBranch.CS, "捷克分部中译", "scp-international", "捷分译文总览 (-CS)", filterOrigin = OriginBranch.CS),
            SeriesDefinition(OriginBranch.VN, "越南分部中译", "scp-international", "越分译文总览 (-VN)", filterOrigin = OriginBranch.VN),
            SeriesDefinition(OriginBranch.UA, "乌克兰分部中译", "scp-international", "乌分译文总览 (-UA)", filterOrigin = OriginBranch.UA),
            SeriesDefinition(OriginBranch.INT, "国际站中译", "scp-international", "国际联合条目 (-INT)", filterOrigin = OriginBranch.INT)
        )
    )

    val EN = WikiSiteConfig(
        id = "en",
        shortBadge = "EN主站",
        displayName = "英文主站",
        subtitle = "SCP Foundation English Main Wiki",
        defaultBaseUrl = "https://scp-wiki.wikidot.com",
        cromBaseUrl = "http://scp-wiki.wikidot.com",
        hostMatchers = listOf("scp-wiki.wikidot.com", "scpwiki.com", "www.scpwiki.com"),
        primaryOrigin = OriginBranch.MAIN,
        tagMap = mapOf(
            "scp" to listOf("scp"),
            "tale" to listOf("tale"),
            "joke" to listOf("joke")
        ),
        quickTags = listOf(
            QuickTag("safe", "Safe"),
            QuickTag("euclid", "Euclid"),
            QuickTag("keter", "Keter"),
            QuickTag("thaumiel", "Thaumiel"),
            QuickTag("apollyon", "Apollyon"),
            QuickTag("neutralized", "Neutralized"),
            QuickTag("esoteric-class", "Esoteric"),
            QuickTag("001-proposal", "001 Proposal"),
            QuickTag("canon", "Canon"),
            QuickTag("hub", "Hub"),
            QuickTag("tale", "Tales"),
            QuickTag("goi-format", "GoI Format"),
            QuickTag("memetic", "Memetic"),
            QuickTag("antimemetic", "Antimemetic"),
            QuickTag("cognitohazard", "Cognitohazard"),
            QuickTag("infohazard", "Infohazard"),
            QuickTag("meta", "Meta"),
            QuickTag("k-class-scenario", "K-Class"),
            QuickTag("humanoid", "Humanoid"),
            QuickTag("extradimensional", "Extradimensional"),
            QuickTag("temporal", "Temporal"),
            QuickTag("horror", "Horror"),
            QuickTag("sci-fi", "Sci-Fi"),
            QuickTag("joke", "Joke")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series", "Series I (001–999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-2", "Series II (1000–1999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-3", "Series III (2000–2999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-4", "Series IV (3000–3999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-5", "Series V (4000–4999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-6", "Series VI (5000–5999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-7", "Series VII (6000–6999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-8", "Series VIII (7000–7999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-9", "Series IX (8000–8999)"),
            SeriesDefinition(OriginBranch.MAIN, "Main Series", "scp-series-10", "Series X (9000–9999)"),
            SeriesDefinition(OriginBranch.MAIN, "Special", "scp-001", "SCP-001 Proposals"),
            SeriesDefinition(OriginBranch.MAIN, "Special", "joke-scps", "Joke SCPs (-J)"),
            SeriesDefinition(OriginBranch.MAIN, "Special", "scp-ex", "Explained SCPs (-EX)"),
            SeriesDefinition(OriginBranch.MAIN, "Special", "archived-scps", "Archived SCPs (-ARC)")
        )
    )

    val JP = WikiSiteConfig(
        id = "jp",
        shortBadge = "JP原站",
        displayName = "日本分部原站",
        subtitle = "SCP財団 (scp-jp.wikidot.com)",
        defaultBaseUrl = "https://scp-jp.wikidot.com",
        cromBaseUrl = "http://scp-jp.wikidot.com",
        hostMatchers = listOf("scp-jp.wikidot.com"),
        primaryOrigin = OriginBranch.JP,
        tagMap = mapOf("scp" to listOf("scp", "jp"), "tale" to listOf("tale", "jp"), "joke" to listOf("joke")),
        quickTags = listOf(
            QuickTag("jp", "JP原创"),
            QuickTag("safe", "Safe"),
            QuickTag("euclid", "Euclid"),
            QuickTag("keter", "Keter"),
            QuickTag("tale", "Tale"),
            QuickTag("joke", "Joke")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.JP, "JP 原创系列", "scp-series-jp", "JP 系列 I (001–999-JP)"),
            SeriesDefinition(OriginBranch.JP, "JP 原创系列", "scp-series-jp-2", "JP 系列 II (1000–1999-JP)"),
            SeriesDefinition(OriginBranch.JP, "JP 原创系列", "scp-series-jp-3", "JP 系列 III (2000–2999-JP)"),
            SeriesDefinition(OriginBranch.JP, "JP 原创系列", "scp-series-jp-4", "JP 系列 IV (3000–3999-JP)"),
            SeriesDefinition(OriginBranch.JP, "JP 专题", "scp-001-jp", "SCP-001-JP 提案"),
            SeriesDefinition(OriginBranch.MAIN, "主站日译", "scp-series", "主系列 I (日译)")
        )
    )

    val RU = WikiSiteConfig(
        id = "ru",
        shortBadge = "RU原站",
        displayName = "俄语分部原站",
        subtitle = "Фонд SCP (scpfoundation.net / Crom RU)",
        defaultBaseUrl = "https://scpfoundation.net",
        cromBaseUrl = "http://scp-ru.wikidot.com",
        hostMatchers = listOf("scpfoundation.net", "scp-ru.wikidot.com"),
        primaryOrigin = OriginBranch.RU,
        tagMap = mapOf("scp" to listOf("scp", "ru"), "tale" to listOf("рассказ"), "joke" to listOf("шуточный")),
        quickTags = listOf(
            QuickTag("ru", "RU原创"),
            QuickTag("безопасный", "Safe"),
            QuickTag("евклид", "Euclid"),
            QuickTag("кетер", "Keter")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.RU, "RU 原创系列", "scp-list-ru", "RU 原创列表 (SCP-RU)"),
            SeriesDefinition(OriginBranch.RU, "RU 专题", "scp-001-ru", "SCP-001-RU")
        )
    )

    val DE = WikiSiteConfig(
        id = "de",
        shortBadge = "DE原站",
        displayName = "德语分部原站",
        subtitle = "SCP auf Deutsch (scp-wiki-de.wikidot.com)",
        defaultBaseUrl = "https://scp-wiki-de.wikidot.com",
        cromBaseUrl = "http://scp-wiki-de.wikidot.com",
        hostMatchers = listOf("scp-wiki-de.wikidot.com"),
        primaryOrigin = OriginBranch.DE,
        tagMap = mapOf("scp" to listOf("scp", "de"), "tale" to listOf("geschichte"), "joke" to listOf("witz")),
        quickTags = listOf(
            QuickTag("de", "DE原创"),
            QuickTag("sicher", "Safe"),
            QuickTag("euklid", "Euclid"),
            QuickTag("keter", "Keter")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.DE, "DE 原创系列", "scp-serie-de", "DE 系列 I (SCP-DE)"),
            SeriesDefinition(OriginBranch.DE, "DE 专题", "scp-de", "DE 分部枢纽")
        )
    )

    val FR = WikiSiteConfig(
        id = "fr",
        shortBadge = "FR原站",
        displayName = "法语分部原站",
        subtitle = "Fondation SCP (fondationscp.wikidot.com)",
        defaultBaseUrl = "https://fondationscp.wikidot.com",
        cromBaseUrl = "http://fondationscp.wikidot.com",
        hostMatchers = listOf("fondationscp.wikidot.com"),
        primaryOrigin = OriginBranch.FR,
        tagMap = mapOf("scp" to listOf("scp", "fr"), "tale" to listOf("conte"), "joke" to listOf("humour")),
        quickTags = listOf(
            QuickTag("fr", "FR原创"),
            QuickTag("sûr", "Safe"),
            QuickTag("euclide", "Euclid"),
            QuickTag("keter", "Keter")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.FR, "FR 原创系列", "liste-francaise", "FR 原创列表 (SCP-FR)")
        )
    )

    val KO = WikiSiteConfig(
        id = "ko",
        shortBadge = "KO原站",
        displayName = "韩语分部原站",
        subtitle = "SCP 재단 (scpko.wikidot.com)",
        defaultBaseUrl = "https://scpko.wikidot.com",
        cromBaseUrl = "http://scpko.wikidot.com",
        hostMatchers = listOf("scpko.wikidot.com"),
        primaryOrigin = OriginBranch.KO,
        tagMap = mapOf("scp" to listOf("scp", "ko"), "tale" to listOf("이야기"), "joke" to listOf("농담")),
        quickTags = listOf(
            QuickTag("ko", "KO原创"),
            QuickTag("안전", "Safe"),
            QuickTag("유클리드", "Euclid"),
            QuickTag("케테르", "Keter")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.KO, "KO 原创系列", "scp-series-ko", "KO 系列 I (001–999-KO)"),
            SeriesDefinition(OriginBranch.KO, "KO 原创系列", "scp-series-ko-2", "KO 系列 II (1000–1999-KO)")
        )
    )

    val ZH_TR = WikiSiteConfig(
        id = "zh-tr",
        shortBadge = "繁中原站",
        displayName = "繁中分部原站",
        subtitle = "繁體中文分部 (scp-zh-tr.wikidot.com)",
        defaultBaseUrl = "https://scp-zh-tr.wikidot.com",
        cromBaseUrl = "http://scp-zh-tr.wikidot.com",
        hostMatchers = listOf("scp-zh-tr.wikidot.com"),
        primaryOrigin = OriginBranch.ZH_TR,
        tagMap = mapOf("scp" to listOf("scp", "zh"), "tale" to listOf("故事"), "joke" to listOf("搞笑")),
        quickTags = listOf(
            QuickTag("zh", "ZH原创"),
            QuickTag("safe", "Safe"),
            QuickTag("euclid", "Euclid"),
            QuickTag("keter", "Keter")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.ZH_TR, "ZH 原创系列", "scp-series-zh", "ZH 系列 I (001–999-ZH)")
        )
    )

    val PL = WikiSiteConfig(
        id = "pl",
        shortBadge = "PL原站",
        displayName = "波兰分部原站",
        subtitle = "Fundacja SCP (scp-pl.wikidot.com)",
        defaultBaseUrl = "https://scp-pl.wikidot.com",
        cromBaseUrl = "http://scp-pl.wikidot.com",
        hostMatchers = listOf("scp-pl.wikidot.com"),
        primaryOrigin = OriginBranch.PL,
        tagMap = mapOf("scp" to listOf("scp", "pl")),
        quickTags = listOf(QuickTag("pl", "PL原创"), QuickTag("bezpieczne", "Safe"), QuickTag("euclid", "Euclid"), QuickTag("keter", "Keter")),
        series = listOf(SeriesDefinition(OriginBranch.PL, "PL 原创", "lista-pl", "PL 原创列表 (SCP-PL)"))
    )

    val IT = WikiSiteConfig(
        id = "it",
        shortBadge = "IT原站",
        displayName = "意大利分部原站",
        subtitle = "Fondazione SCP (fondazionescp.wikidot.com)",
        defaultBaseUrl = "https://fondazionescp.wikidot.com",
        cromBaseUrl = "http://fondazionescp.wikidot.com",
        hostMatchers = listOf("fondazionescp.wikidot.com"),
        primaryOrigin = OriginBranch.IT,
        tagMap = mapOf("scp" to listOf("scp", "it")),
        quickTags = listOf(QuickTag("it", "IT原创"), QuickTag("safe", "Safe"), QuickTag("euclid", "Euclid"), QuickTag("keter", "Keter")),
        series = listOf(SeriesDefinition(OriginBranch.IT, "IT 原创", "scp-it-serie-i", "IT 系列 I (SCP-IT)"))
    )

    val ES = WikiSiteConfig(
        id = "es",
        shortBadge = "ES原站",
        displayName = "西班牙分部原站",
        subtitle = "La Fundación SCP (lafundacionscp.wikidot.com)",
        defaultBaseUrl = "https://lafundacionscp.wikidot.com",
        cromBaseUrl = "http://lafundacionscp.wikidot.com",
        hostMatchers = listOf("lafundacionscp.wikidot.com"),
        primaryOrigin = OriginBranch.ES,
        tagMap = mapOf("scp" to listOf("scp", "es")),
        quickTags = listOf(QuickTag("es", "ES原创"), QuickTag("seguro", "Safe"), QuickTag("euclid", "Euclid"), QuickTag("keter", "Keter")),
        series = listOf(SeriesDefinition(OriginBranch.ES, "ES 原创", "serie-scp-es", "ES 系列 (SCP-ES)"))
    )

    val PT = WikiSiteConfig(
        id = "pt",
        shortBadge = "PT原站",
        displayName = "葡语分部原站",
        subtitle = "Fundação SCP (scp-pt-br.wikidot.com)",
        defaultBaseUrl = "https://scp-pt-br.wikidot.com",
        cromBaseUrl = "http://scp-pt-br.wikidot.com",
        hostMatchers = listOf("scp-pt-br.wikidot.com"),
        primaryOrigin = OriginBranch.PT,
        tagMap = mapOf("scp" to listOf("scp", "pt")),
        quickTags = listOf(QuickTag("pt", "PT原创"), QuickTag("seguro", "Safe"), QuickTag("euclid", "Euclid"), QuickTag("keter", "Keter")),
        series = listOf(SeriesDefinition(OriginBranch.PT, "PT 原创", "series-1-pt", "PT 系列 I (SCP-PT)"))
    )

    val INT = WikiSiteConfig(
        id = "int",
        shortBadge = "INT国际",
        displayName = "国际翻译档案馆",
        subtitle = "SCP International (scp-int.wikidot.com)",
        defaultBaseUrl = "https://scp-int.wikidot.com",
        cromBaseUrl = "http://scp-int.wikidot.com",
        hostMatchers = listOf("scp-int.wikidot.com"),
        primaryOrigin = OriginBranch.INT,
        tagMap = mapOf("scp" to listOf("scp"), "jp" to listOf("jp"), "ru" to listOf("ru"), "de" to listOf("de"), "cn" to listOf("cn")),
        quickTags = listOf(
            QuickTag("ru", "RU"),
            QuickTag("jp", "JP"),
            QuickTag("de", "DE"),
            QuickTag("fr", "FR"),
            QuickTag("ko", "KO"),
            QuickTag("cn", "CN"),
            QuickTag("pl", "PL"),
            QuickTag("zh", "ZH")
        ),
        series = listOf(
            SeriesDefinition(OriginBranch.RU, "俄分英译", "ru-hub", "RU Hub (俄分)"),
            SeriesDefinition(OriginBranch.JP, "日分英译", "jp-hub", "JP Hub (日分)"),
            SeriesDefinition(OriginBranch.DE, "德分英译", "de-hub", "DE Hub (德分)"),
            SeriesDefinition(OriginBranch.FR, "法分英译", "fr-hub", "FR Hub (法分)"),
            SeriesDefinition(OriginBranch.KO, "韩分英译", "ko-hub", "KO Hub (韩分)"),
            SeriesDefinition(OriginBranch.CN, "中分英译", "cn-hub", "CN Hub (中分)"),
            SeriesDefinition(OriginBranch.PL, "波兰英译", "pl-hub", "PL Hub (波兰)"),
            SeriesDefinition(OriginBranch.IT, "意分英译", "it-hub", "IT Hub (意分)"),
            SeriesDefinition(OriginBranch.ES, "西分英译", "es-hub", "ES Hub (西分)"),
            SeriesDefinition(OriginBranch.ZH_TR, "繁中英译", "zh-hub", "ZH Hub (繁中)")
        )
    )

    private val registry = linkedMapOf(
        ZH_CN.id to ZH_CN,
        EN.id to EN,
        JP.id to JP,
        RU.id to RU,
        DE.id to DE,
        FR.id to FR,
        KO.id to KO,
        ZH_TR.id to ZH_TR,
        INT.id to INT,
        PL.id to PL,
        IT.id to IT,
        ES.id to ES,
        PT.id to PT
    )

    fun normalizeSiteId(id: String?): String = when (val lower = id?.lowercase()) {
        null, "", "cn" -> ZH_CN.id
        else -> if (registry.containsKey(lower)) lower else ZH_CN.id
    }

    fun get(id: String?): WikiSiteConfig = registry[normalizeSiteId(id)] ?: ZH_CN

    fun list(): List<WikiSiteConfig> = registry.values.toList()

    /**
     * Resolves the best parallel/source site to switch to when reading a given article.
     * Example:
     * - Reading `scp-040-jp` on `zh-cn` -> suggests switching to `jp` (JP 原站)
     * - Reading `scp-1001-ru` on `zh-cn` -> suggests switching to `ru` (RU 原站)
     * - Reading `scp-173` on `zh-cn` -> suggests switching to `en` (EN 主站)
     * - Reading `scp-cn-001` on `zh-cn` -> suggests switching to `int` (INT 英译)
     * - Reading any article on any non-zh-cn site -> suggests switching to `zh-cn` (中文站译文)
     */
    fun parallelTargetSite(currentSiteId: String, slug: String): WikiSiteConfig {
        val current = normalizeSiteId(currentSiteId)
        val origin = OriginBranch.detectFromSlug(slug, current)
        return if (current == ZH_CN.id) {
            when (origin) {
                OriginBranch.CN -> INT
                else -> get(origin.nativeSiteId)
            }
        } else {
            ZH_CN
        }
    }
}
