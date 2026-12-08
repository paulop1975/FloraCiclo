package com.example.updater

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val releasePageUrl: String
)

sealed interface UpdateCheckResult {
    data class Available(val release: AppReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object Error : UpdateCheckResult
}

object AppUpdateManager {

    private const val ALLOWED_REPO_PREFIX = "https://github.com/paulop1975/FloraCiclo/"
    private const val VERSION_JSON_URL =
        "${ALLOWED_REPO_PREFIX}releases/latest/download/version.json"
    private const val DEFAULT_APK_URL =
        "${ALLOWED_REPO_PREFIX}releases/latest/download/FloraCiclo.apk"
    private const val DEFAULT_RELEASES_PAGE =
        "${ALLOWED_REPO_PREFIX}releases/latest"

    internal fun parseReleaseJson(rawJson: String): AppReleaseInfo? {
        return try {
            val json = JSONObject(rawJson)
            val versionCode = json.optInt("versionCode", -1)
            val versionName = json.optString("versionName", "").trim()
            if (versionCode <= 0 || versionName.isEmpty()) return null

            val rawDownloadUrl = json.optString("downloadUrl", DEFAULT_APK_URL).trim()
            val rawReleasePage = json.optString("releasePageUrl", DEFAULT_RELEASES_PAGE).trim()

            val safeDownloadUrl = rawDownloadUrl.takeIf { it.startsWith(ALLOWED_REPO_PREFIX) }
                ?: DEFAULT_APK_URL
            val safeReleasePage = rawReleasePage.takeIf { it.startsWith(ALLOWED_REPO_PREFIX) }
                ?: DEFAULT_RELEASES_PAGE

            AppReleaseInfo(
                versionCode = versionCode,
                versionName = versionName,
                downloadUrl = safeDownloadUrl,
                releasePageUrl = safeReleasePage
            )
        } catch (_: Exception) {
            null
        }
    }

    internal fun isNewerVersion(remoteVersionCode: Int, currentVersionCode: Int): Boolean {
        return remoteVersionCode > currentVersionCode
    }

    suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(VERSION_JSON_URL).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                }
                if (connection.responseCode !in 200..299) {
                    return@withContext UpdateCheckResult.Error
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val release = parseReleaseJson(body) ?: return@withContext UpdateCheckResult.Error

                if (isNewerVersion(release.versionCode, currentVersionCode)) {
                    UpdateCheckResult.Available(release)
                } else {
                    UpdateCheckResult.UpToDate
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                UpdateCheckResult.Error
            } finally {
                connection?.disconnect()
            }
        }

    fun openUpdateInBrowser(context: Context, release: AppReleaseInfo): Boolean {
        val targetUrl = release.downloadUrl.takeIf { it.startsWith(ALLOWED_REPO_PREFIX) }
            ?: release.releasePageUrl.takeIf { it.startsWith(ALLOWED_REPO_PREFIX) }
            ?: DEFAULT_RELEASES_PAGE

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
