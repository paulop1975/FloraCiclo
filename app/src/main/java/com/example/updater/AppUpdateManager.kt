package com.example.updater

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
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
    data class Error(
        val httpCode: Int? = null,
        val detail: String? = null
    ) : UpdateCheckResult
}

internal sealed interface HttpFetchResult {
    data class Success(val body: String) : HttpFetchResult
    data class Failure(val httpCode: Int? = null, val detail: String? = null) : HttpFetchResult
}

object AppUpdateManager {

    private const val ALLOWED_REPO_PREFIX = "https://github.com/paulop1975/FloraCiclo/"
    private const val VERSION_JSON_URL =
        "${ALLOWED_REPO_PREFIX}releases/latest/download/version.json"
    private const val GITHUB_API_LATEST_RELEASE_URL =
        "https://api.github.com/repos/paulop1975/FloraCiclo/releases/latest"
    private const val DEFAULT_APK_URL =
        "${ALLOWED_REPO_PREFIX}releases/latest/download/FloraCiclo.apk"
    private const val DEFAULT_RELEASES_PAGE =
        "${ALLOWED_REPO_PREFIX}releases/latest"

    private const val MAX_REDIRECTS = 8
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 15_000

    internal fun parseReleaseJson(rawJson: String): AppReleaseInfo? {
        return try {
            val json = JSONObject(rawJson)
            val versionCode = json.optInt("versionCode", -1)
            val versionName = normalizeVersionName(json.optString("versionName", ""))
            if (versionCode <= 0 || versionName.isEmpty()) return null

            val rawDownloadUrl = json.optString("downloadUrl", DEFAULT_APK_URL).trim()
            val rawReleasePage = json.optString("releasePageUrl", DEFAULT_RELEASES_PAGE).trim()

            val safeDownloadUrl = rawDownloadUrl.takeIf { isAllowedRepoUrl(it) } ?: DEFAULT_APK_URL
            val safeReleasePage = rawReleasePage.takeIf { isAllowedRepoUrl(it) } ?: DEFAULT_RELEASES_PAGE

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

    internal fun parseGitHubApiReleaseJson(rawJson: String): Pair<AppReleaseInfo, String?>? {
        return try {
            val json = JSONObject(rawJson)
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return null
            }

            val tagName = normalizeVersionName(json.optString("tag_name", ""))
            val releaseName = normalizeVersionName(json.optString("name", ""))
            val versionName = tagName.ifEmpty { releaseName }
            if (versionName.isEmpty()) return null

            val rawHtmlUrl = json.optString("html_url", DEFAULT_RELEASES_PAGE).trim()
            val safeReleasePage = rawHtmlUrl.takeIf { isAllowedRepoUrl(it) } ?: DEFAULT_RELEASES_PAGE

            var apkDownloadUrl: String? = null
            var versionJsonAssetUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "").trim()
                    val downloadUrl = asset.optString("browser_download_url", "").trim()
                    if (!isAllowedRepoUrl(downloadUrl)) continue

                    if (name.equals("version.json", ignoreCase = true)) {
                        versionJsonAssetUrl = downloadUrl
                    } else if (name.endsWith(".apk", ignoreCase = true) &&
                        (apkDownloadUrl == null || name.equals("FloraCiclo.apk", ignoreCase = true))
                    ) {
                        apkDownloadUrl = downloadUrl
                    }
                }
            }

            val release = AppReleaseInfo(
                versionCode = 0,
                versionName = versionName,
                downloadUrl = apkDownloadUrl ?: DEFAULT_APK_URL,
                releasePageUrl = safeReleasePage
            )
            release to versionJsonAssetUrl
        } catch (_: Exception) {
            null
        }
    }

    internal fun normalizeVersionName(raw: String): String {
        return raw.trim()
            .removePrefix("FloraCiclo ")
            .removePrefix("v")
            .removePrefix("V")
            .trim()
    }

    internal fun isNewerVersionName(remoteVersionName: String, currentVersionName: String): Boolean {
        val remoteParts = parseNumericVersionParts(remoteVersionName)
        val currentParts = parseNumericVersionParts(currentVersionName)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseNumericVersionParts(raw: String): List<Int> {
        val cleaned = normalizeVersionName(raw)
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { part ->
            part.trim().takeWhile { it.isDigit() }.toIntOrNull()
        }
    }

    internal fun isNewerVersion(remoteVersionCode: Int, currentVersionCode: Int): Boolean {
        return remoteVersionCode > currentVersionCode
    }

    internal fun isUpdateAvailable(
        remoteRelease: AppReleaseInfo,
        currentVersionCode: Int,
        currentVersionName: String
    ): Boolean {
        if (remoteRelease.versionCode > 0 && isNewerVersion(remoteRelease.versionCode, currentVersionCode)) {
            return true
        }
        return isNewerVersionName(remoteRelease.versionName, currentVersionName)
    }

    private fun isAllowedRepoUrl(url: String): Boolean {
        return url.startsWith(ALLOWED_REPO_PREFIX, ignoreCase = true)
    }

    private fun fetchUrlWithRedirects(
        initialUrl: String,
        initialAcceptHeader: String
    ): HttpFetchResult {
        var currentUrl = initialUrl
        var redirectsRemaining = MAX_REDIRECTS

        while (true) {
            var connection: HttpURLConnection? = null
            try {
                val parsedUrl = URL(currentUrl)
                if (!parsedUrl.protocol.equals("https", ignoreCase = true)) {
                    return HttpFetchResult.Failure(detail = "Unsupported protocol")
                }

                connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "FloraCiclo-Android/${BuildConfig.VERSION_NAME}")
                    setRequestProperty(
                        "Accept",
                        if (currentUrl == initialUrl) initialAcceptHeader else "*/*"
                    )
                }

                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location")?.trim()
                    if (location.isNullOrEmpty()) {
                        return HttpFetchResult.Failure(httpCode = code, detail = "Empty redirect")
                    }
                    if (redirectsRemaining <= 0) {
                        return HttpFetchResult.Failure(httpCode = code, detail = "Too many redirects")
                    }
                    currentUrl = URL(parsedUrl, location).toString()
                    redirectsRemaining--
                    continue
                }

                if (code !in 200..299) {
                    return HttpFetchResult.Failure(httpCode = code, detail = "HTTP $code")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                return HttpFetchResult.Success(body)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return HttpFetchResult.Failure(
                    detail = e::class.java.simpleName +
                        (e.message?.take(60)?.let { ": $it" } ?: "")
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val primaryFailure: HttpFetchResult.Failure?

        when (val versionJsonFetch = fetchUrlWithRedirects(VERSION_JSON_URL, "application/json, */*")) {
            is HttpFetchResult.Success -> {
                val release = parseReleaseJson(versionJsonFetch.body)
                if (release != null) {
                    return@withContext if (isUpdateAvailable(release, currentVersionCode, currentVersionName)) {
                        UpdateCheckResult.Available(release)
                    } else {
                        UpdateCheckResult.UpToDate
                    }
                }
                primaryFailure = HttpFetchResult.Failure(detail = "Invalid version.json")
            }
            is HttpFetchResult.Failure -> {
                primaryFailure = versionJsonFetch
            }
        }

        // Fallback to GitHub Releases REST API (single-hop JSON, handles missing version.json or CDN redirect issues)
        when (val apiFetch = fetchUrlWithRedirects(GITHUB_API_LATEST_RELEASE_URL, "application/vnd.github+json")) {
            is HttpFetchResult.Success -> {
                val parsed = parseGitHubApiReleaseJson(apiFetch.body)
                    ?: return@withContext UpdateCheckResult.Error(
                        httpCode = primaryFailure.httpCode,
                        detail = "Invalid GitHub release payload"
                    )
                val (apiRelease, versionJsonAssetUrl) = parsed

                val resolvedRelease = if (!versionJsonAssetUrl.isNullOrBlank()) {
                    when (val assetFetch = fetchUrlWithRedirects(versionJsonAssetUrl, "application/json, */*")) {
                        is HttpFetchResult.Success -> parseReleaseJson(assetFetch.body) ?: apiRelease
                        is HttpFetchResult.Failure -> apiRelease
                    }
                } else {
                    apiRelease
                }

                if (isUpdateAvailable(resolvedRelease, currentVersionCode, currentVersionName)) {
                    UpdateCheckResult.Available(resolvedRelease)
                } else {
                    UpdateCheckResult.UpToDate
                }
            }
            is HttpFetchResult.Failure -> {
                val code = apiFetch.httpCode ?: primaryFailure.httpCode
                val detail = apiFetch.detail ?: primaryFailure.detail
                UpdateCheckResult.Error(httpCode = code, detail = detail)
            }
        }
    }

    fun openUpdateInBrowser(context: Context, release: AppReleaseInfo): Boolean {
        val targetUrl = release.downloadUrl.takeIf { isAllowedRepoUrl(it) }
            ?: release.releasePageUrl.takeIf { isAllowedRepoUrl(it) }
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
