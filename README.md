# SCP Online Database

SCP 基金会档案的安卓客户端。原生 Kotlin + Jetpack Compose 重写，参考 [toydream525/scp-archive-desktop](https://github.com/toydream525/scp-archive-desktop) 的数据结构与档案组织方式，界面走基金会内部终端的严肃路线（RAISA 风格），而不是花哨的通用阅读器皮肤。

> 条目正文版权归 SCP 基金会 wiki 及各作者所有，遵循 CC BY-SA 3.0。本客户端只做呈现与离线缓存，不镜像、不分发正文。

## 功能

| 模块 | 说明 |
| --- | --- |
| 检索 | 编号直达（`173` / `scp-173` / `scp-cn-1000` 自动归一）、关键词搜索（Crom GraphQL 优先，失败回落 Wikidot 站内搜索）、按标签筛选 |
| 目录 | 主系列 I–X、CN 系列 I–IV、001 提案、-J / -EX 等专题，解析系列页表格为结构化列表，支持整系列批量离线 |
| 阅读引擎 | 三档：智能适配（自动判断复杂 CSS 条目）、原版渲染（完整 Wikidot 页面，保留自定义主题/ACS/评分组件）、纯净阅读（自绘排版 + 大纲 + 脚注 + 折叠块 + YUI 分页） |
| 复杂 CSS | 原版引擎直接跑页面自身 CSS/JS；注入层只做移动端最小干预（viewport、超宽元素收敛、亮度感知的深色适配，不粗暴反色已经深色的主题） |
| Wikidot 直登 | 内嵌官方登录页，账号密码只在 wikidot.com 输入；WebView CookieManager 与 OkHttp 共享会话，登录后原版模式可直接评分/评论 |
| 离线档案 | Room 缓存正文与系列目录，无网可读；显示缓存时间与来源 |
| 双站切换 | 中文分部 / 英文主站一键切换，镜像地址与 Crom API 端点可自定义 |
| 深浅色 | 深色「黑曜终端」与浅色「档案纸」两套配色，跟随系统或强制指定；WebView 内正文同步换肤 |

## 技术栈

- Kotlin 2.0.21 / AGP 8.6.1 / Gradle 8.9，minSdk 26（Android 8.0），targetSdk 35
- Jetpack Compose（Material 3）+ Navigation Compose，自绘 SCP 徽记（`ScpEmblem`）
- OkHttp + Jsoup 抓取解析，kotlinx.serialization，Coil 图片加载
- Room 离线缓存，DataStore 存设置
- WebView + `WebViewAssetLoader`（`https://appassets.androidplatform.net/`）承接本地 HTML，JS Bridge 回传滚动进度、页面元信息与站内跳转

## 构建

```bash
# 需要 JDK 17 与 Android SDK 36
./gradlew assembleDebug          # 调试包
./gradlew assembleRelease        # 发布包（自动签名，见下）
```

- 依赖走阿里云镜像（见 `settings.gradle.kts`），Gradle 发行包走腾讯云镜像（见 `gradle/wrapper/gradle-wrapper.properties`）。
- 工程路径含中文时 AGP 会直接拒绝构建，`gradle.properties` 里的 `android.overridePathCheck=true` 是为了放行这类路径。
- 发布签名：根目录放 `keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`）即启用正式签名；缺省时回退 debug 签名，保证 `assembleRelease` 一定出可装的包。仓库内附的 `scp-online-db.jks` 仅供本地测试，正式分发请自行生成并替换。

产物：`app/build/outputs/apk/{debug,release}/`

## 目录结构

```
app/src/main/java/com/scponlinedb/android/
├── data/
│   ├── model/          BranchConfig（分部注册表）、ScpModels（设置与领域模型）
│   ├── network/        ScpApiClient（Crom + 页面抓取）、ScpHtmlParser、WikidotAuthManager、WebViewCookieJar
│   ├── db/             Room 实体、DAO、Database
│   ├── cache/          OfflineCacheManager（正文/系列缓存与本地资源装载）
│   ├── prefs/          SettingsRepository（DataStore）
│   └── repository/     ScpRepository（缓存优先的取数策略）
└── ui/
    ├── home/ catalog/ vault/ terminal/    四个主标签页
    ├── reader/         ReaderScreen（双引擎宿主）、CleanHtmlTemplate、OriginalWebViewInjector
    ├── auth/           WikidotLoginScreen
    ├── components/     共用版式组件、SCP 徽记
    └── theme/          调色板（深/浅）、排版、主题装配
```

## 测试状态（v1.0.0）

已在 Android 14（API 34，x86_64 模拟器）上完成冒烟测试，覆盖：首页实时榜单、系列目录（998 条，含分页与过滤）、阅读页双引擎、自定义暗色主题条目（SCP-CN-2000 / SCiPNET 终端）、离线缓存的「断网仍可读」闭环、Wikidot 官方登录页、系统深浅色实时切换（切换后阅读位置保留）。

本轮修复的两个真实缺陷：

- **原版渲染顶部被深色装饰带压住正文**：SCP-CN 默认主题 sigma9_ch 的 `#container-wrap` 用一张顶部近黑、向下渐白的 `body_bg.png` 作背景，网页版靠 `#content-wrap` 的上外边距把正文推到白色区域；注入层把外边距归零后正文正好落在深色带上。现于注入层移除该背景图（仅对浅色页面，真暗色主题保留自己的底图）。
- **广告位遮挡**：Wikidot 的 NitroPay 广告容器会盖在正文上方，现已在注入层永久隐藏 `[id^="wad-"]`、`[id*="nitro"]`、`header-extra-div-*`、`.wd-adunit` 等。

## 已知限制

- 原版模式的深色适配是「亮度感知反色」，对极少数硬编码渐变/画布背景的条目会出现色偏；关掉「智能深色适配」即回到页面原色。
- 站内搜索依赖第三方 Crom GraphQL 服务，不可用时自动回落 Wikidot 原生搜索，结果质量会下降。
- 评分、评论、投票必须在原版模式且已登录时进行。
- 中文分部个别条目的标题里含特殊字符（如 SCP-CN-2801 一带），列表里会显示成方框；属数据侧字形缺失，未做兜底替换。
- 未在真机上验证；模拟器为软件渲染，动画帧率不代表实机表现。

## 致谢

- [toydream525/scp-archive-desktop](https://github.com/toydream525/scp-archive-desktop)：分部配置、系列目录与 Crom 查询思路的来源。
- [Crom](https://github.com/SCPwiki/crom)：SCP wiki 的 GraphQL 索引服务。
- SCP Foundation wiki 及其各语言分部的作者与译者。
