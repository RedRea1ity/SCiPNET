# 项目长期记忆：SCP Online Database

## 构建环境（在这台机器上必须这么干）
- **别用 `~/.gradle/wrapper/dists/gradle-8.8-*`**，那份发行包残缺（缺 `kotlin-compiler-embeddable-1.9.22.jar`），一启动就 `Cannot find JAR ... gradle-declarative-dsl-core`。
- 可用：`/d/gradle-dist/gradle-8.9`，工程内 `./gradlew` 的 `distributionUrl` 指向腾讯云镜像。
- 工程路径含中文 → `android.overridePathCheck=true`（已在 gradle.properties）。
- 依赖走 `settings.gradle.kts` 里的阿里云镜像；**dl.google.com 在本机 TLS 握手失败**，`~/.gradle/gradle.properties` 的系统代理别加。
- 无 cmdline-tools / sdkmanager / system-images → 本机跑不了模拟器；WHPX 本身可用。
- kts 脚本里 `java.util.Properties` 必须顶部 import，否则 Unresolved reference。

## 架构骨架
- 单 Activity + Compose，四个主标签：检索（home）/ 目录（catalog）/ 资料库（vault）/ 终端（terminal，含账号与全部设置）。
- 阅读器双引擎：`ActiveRenderMode.ORIGINAL`（真 WebView 跑原站 CSS/JS）与 `CLEAN`（`CleanHtmlTemplate` 自绘档案版式），`SMART_AUTO` 按 `hasComplexCss` 自动选。
- 深色适配：WebView 侧关掉系统算法压暗，由 `OriginalWebViewInjector` 做亮度感知反色；纯净模式用 Compose 调色板直出 CSS 变量。
- 数据：Crom GraphQL（api.crom.avn.sh/graphql）优先，失败回落 Wikidot 站内搜索 / 系列页解析；Room 缓存正文与目录。
- 认证：登录页跑官方 wikidot.com，`WebViewCookieJar` 把 CookieManager 桥给 OkHttp，客户端不接触密码。
- 发布签名读根目录 `keystore.properties`，缺失回退 debug 签名；本地测试密钥 `scp-online-db.jks`（密码 scponline）。

## 结论/坑
- `assembleRelease` 走 R8 后 dex 只剩 ~4000 类、APK 1.9MB，属正常（Compose 被大幅内联），不要误判成丢代码；判断是否丢类看 `app/build/outputs/mapping/release/mapping.txt`。
- 首编译要 20 分钟以上（下依赖），增量 2 分钟左右。
