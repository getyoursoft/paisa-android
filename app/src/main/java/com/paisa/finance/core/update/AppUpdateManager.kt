package com.paisa.finance.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.paisa.finance.BuildConfig
import com.paisa.finance.core.common.AppResult
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String? = null
)

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256Url: String? = null
)

/**
 * Pure Kotlin GitHub Releases Auto-Updater for PAISA.
 * Checks `https://api.github.com/repos/<owner>/<repo>/releases/latest`, compares against
 * `BuildConfig.VERSION_CODE`, downloads the APK securely over HTTPS, verifies optional SHA-256,
 * and launches Android's native package installer via FileProvider.
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseVersionCodeFromTag(tagName: String): Int {
        // Supports tags like "v1.0.42", "1.0.42", or "v42"
        val nums = Regex("\\d+").findAll(tagName).mapNotNull { it.value.toIntOrNull() }.toList()
        return nums.lastOrNull() ?: 0
    }

    suspend fun checkForUpdate(repoSlug: String = BuildConfig.GITHUB_UPDATE_REPO): AppResult<AppUpdateInfo?> =
        withContext(Dispatchers.IO) {
            val cleanRepo = repoSlug.trim().trim('/')
            if (cleanRepo.isBlank() || !cleanRepo.contains('/')) {
                return@withContext AppResult.Error("Configure your GitHub repo (owner/repo) in Settings → App Updates.")
            }
            try {
                val url = "https://api.github.com/repos/$cleanRepo/releases/latest"
                val response = httpClient.get(url) {
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                    header(HttpHeaders.UserAgent, "PAISA-Android/${BuildConfig.VERSION_NAME}")
                }
                if (response.status.value == 404) {
                    return@withContext AppResult.Success(null)
                }
                if (response.status.value >= 400) {
                    return@withContext AppResult.Error("GitHub update check returned HTTP ${response.status.value}.")
                }
                val release = json.decodeFromString(GitHubReleaseDto.serializer(), response.bodyAsText())
                if (release.draft || release.prerelease) {
                    return@withContext AppResult.Success(null)
                }
                val apkAsset = release.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                } ?: return@withContext AppResult.Success(null)
                val shaAsset = release.assets.firstOrNull {
                    it.name.equals("${apkAsset.name}.sha256", ignoreCase = true)
                }

                val remoteCode = parseVersionCodeFromTag(release.tagName)
                val remoteVersionName = release.tagName.removePrefix("v").removePrefix("V")
                if (remoteCode > BuildConfig.VERSION_CODE) {
                    AppResult.Success(
                        AppUpdateInfo(
                            tagName = release.tagName,
                            versionName = remoteVersionName,
                            versionCode = remoteCode,
                            releaseNotes = release.body?.trim().orEmpty()
                                .ifBlank { "New PAISA update available from GitHub Releases." },
                            apkDownloadUrl = apkAsset.downloadUrl,
                            apkFileName = apkAsset.name,
                            apkSizeBytes = apkAsset.size,
                            sha256Url = shaAsset?.downloadUrl
                        )
                    )
                } else {
                    AppResult.Success(null)
                }
            } catch (e: Exception) {
                AppResult.Error(e.localizedMessage ?: "Unable to check for updates right now.", e)
            }
        }

    suspend fun downloadAndVerifyApk(
        info: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            val expectedSha = info.sha256Url?.let { url ->
                runCatching {
                    httpClient.get(url) {
                        header(HttpHeaders.UserAgent, "PAISA-Android/${BuildConfig.VERSION_NAME}")
                    }.bodyAsText().trim().split(Regex("\\s+")).firstOrNull()?.lowercase()
                }.getOrNull()
            }

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, info.apkFileName.ifBlank { "paisa-update.apk" })
            val digest = MessageDigest.getInstance("SHA-256")

            httpClient.prepareGet(info.apkDownloadUrl) {
                header(HttpHeaders.UserAgent, "PAISA-Android/${BuildConfig.VERSION_NAME}")
            }.execute { response ->
                if (response.status.value >= 400) {
                    error("Download failed (HTTP ${response.status.value}).")
                }
                val total = (response.contentLength() ?: info.apkSizeBytes).coerceAtLeast(1L)
                var downloaded = 0L
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(16 * 1024)
                outFile.outputStream().use { out ->
                    while (!channel.isClosedForRead) {
                        val read = channel.readAvailable(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }

            if (outFile.length() < 10_000L) {
                outFile.delete()
                return@withContext AppResult.Error("Downloaded APK appears incomplete or corrupted.")
            }

            if (!expectedSha.isNullOrBlank()) {
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    outFile.delete()
                    return@withContext AppResult.Error("APK SHA-256 checksum mismatch. Update aborted for your safety.")
                }
            }

            AppResult.Success(outFile)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Failed to download update APK.", e)
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(apkFile: File): AppResult<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to launch package installer.", it) }
    )
}
