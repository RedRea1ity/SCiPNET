# SCiPNET

SCP 基金会全球多语言档案终端（Android 原生 Kotlin + Jetpack Compose），参考 [toydream525/scp-archive-desktop](https://github.com/toydream525/scp-archive-desktop) 的数据结构与多站检索思路，采用基金会记录与信息安全管理部（RAISA）的严肃终端风格。

> 条目正文版权归 SCP 基金会 Wiki 及各原作者/译者所有，遵循 CC BY-SA 3.0。本客户端仅做抓取呈现与本地离线缓存，不镜像、不分发正文内容。

## 核心特性

| 模块 | 说明 |
| --- | --- |
| 站点与分部解耦 | 严格区分「阅读语言站」（中文站 / EN / JP / RU / DE / FR / KO / 繁中 / INT / PL / IT / ES / PT，共 13 个节点）与「档案归属分部」（主站 / 中分原创 / 日分 / 俄分 / 德分等 17 个分部标识），不再将中文译文与中分原创混杂 |
| 智能检索与直达 | 支持 `173`、`CN-001`、`040-JP`、`1001-RU`、`001-DE`、完整网址直达及关键词检索（Crom GraphQL 优先，失败自动回落 Wikidot 原生搜索） |
| 全球分部目录 | 按「站点 → 归属分部 → 系列」三级浏览，中文站支持日分独立系列 I–V、CN 系列 I–V 及国际翻译总览，支持整系列分批断点离线 |
| 双引擎复杂 CSS 适配 | 智能适配 / 原版渲染 / 纯净阅读三档；自动识别 BHL / Basalt / ACS / 自定义主题并切入原版 WebView，配合视口/网格溢出收敛与亮度感知深色适配 |
| Wikidot 官方直登 | 内嵌官方登录页，账号密码仅在 `wikidot.com` 输入；WebView `CookieManager` 与 OkHttp 共享会话，原版模式下可直接评分与讨论 |
| 本地档案库 | Room SQLite 离线库 + `WebViewAssetLoader` 图片本地化、收藏夹与阅读进度自动记忆 |
| 硬核终端视觉 | 支持深色终端 / 浅色档案 / 跟随系统切换，无淡入淡出硬切转场 |

## 构建

```bash
# 需要 JDK 17+ 与 Android SDK 36
./gradlew assembleDebug          # 调试包
./gradlew assembleRelease        # 发布包（开启 R8 代码与资源压缩）
```

产物输出在 `app/build/outputs/apk/{debug,release}/`，导出的发布包位于 `release/`。

## 致谢与作者

- **作者**：红现实（使用 Antigravity 构建）
- **设计参考**：[toydream525/scp-archive-desktop](https://github.com/toydream525/scp-archive-desktop)（MIT License）
- **索引接口**：[Crom API](https://crom.avn.sh/)
- **内容协议**：SCP Foundation Wiki（CC BY-SA 3.0）
