package com.scponlinedb.android.data.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.scponlinedb.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val changelog: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val hasUpdate: Boolean
)

class GitHubUpdater(
    private val context: Context,
    private val apiClient: ScpApiClient
) {
    companion object {
        const val GITHUB_OWNER = "RedRea1ity"
        const val GITHUB_REPO = "SCiPNET"
        const val REPO_HTML_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
        const val RELEASES_HTML_URL = "$REPO_HTML_URL/releases"
        const val LATEST_API_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

        fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
            val rParts = parseVersionParts(remoteVersion)
            val cParts = parseVersionParts(currentVersion)
            val len = maxOf(rParts.size, cParts.size)
            for (i in 0 until len) {
                val r = rParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }

        private fun parseVersionParts(raw: String): List<Int> {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
        }
    }

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(): Result<GitHubReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SCiPNET-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            apiClient.okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error(
                        if (response.code == 404) {
                            "GitHub 仓库暂无 Release 发布"
                        } else {
                            "GitHub 接口返回 HTTP ${response.code}"
                        }
                    )
                }

                val root = json.parseToJsonElement(body).jsonObject
                val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val version = tag.removePrefix("v").removePrefix("V")
                val title = root["name"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { tag }
                val notes = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { RELEASES_HTML_URL }

                val assets = root["assets"]?.jsonArray.orEmpty()
                val apkAsset = assets
                    .mapNotNull { runCatching { it.jsonObject }.getOrNull() }
                    .firstOrNull { asset ->
                        val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        name.endsWith(".apk", ignoreCase = true)
                    }

                val apkUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
                val apkName = apkAsset?.get("name")?.jsonPrimitive?.contentOrNull
                val apkSize = apkAsset?.get("size")?.jsonPrimitive?.longOrNull ?: 0L

                GitHubReleaseInfo(
                    tagName = tag,
                    versionName = version,
                    releaseTitle = title,
                    changelog = notes,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = apkUrl,
                    apkFileName = apkName,
                    apkSizeBytes = apkSize,
                    hasUpdate = isNewerVersion(version, BuildConfig.VERSION_NAME)
                )
            }
        }
    }

    suspend fun downloadApk(
        url: String,
        fileName: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old -> old.delete() }
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "SCiPNET-update.apk" }
            val targetFile = File(updatesDir, safeName)

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SCiPNET-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            apiClient.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("APK 下载失败: HTTP ${response.code}")
                }
                val body = response.body ?: error("响应体为空")
                val total = body.contentLength()
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
            }
            onProgress(1f)
            targetFile
        }
    }

    fun installApk(apkFile: File): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                return false
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }
}
