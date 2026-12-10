package com.example.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun normalizeVersionName_stripsPrefixAndWhitespace() {
        assertEquals("1.0.9", AppUpdateManager.normalizeVersionName("v1.0.9"))
        assertEquals("1.0.9", AppUpdateManager.normalizeVersionName("V1.0.9"))
        assertEquals("1.0.9", AppUpdateManager.normalizeVersionName("FloraCiclo v1.0.9"))
        assertEquals("1.0.8", AppUpdateManager.normalizeVersionName(" 1.0.8 "))
    }

    @Test
    fun isNewerVersionName_comparesSemanticSegmentsAccurately() {
        assertTrue(AppUpdateManager.isNewerVersionName("1.0.9", "1.0.8"))
        assertTrue(AppUpdateManager.isNewerVersionName("v1.0.10", "1.0.9"))
        assertTrue(AppUpdateManager.isNewerVersionName("1.0.9", "1.0"))
        assertTrue(AppUpdateManager.isNewerVersionName("1.1.0", "1.0.9"))
        assertFalse(AppUpdateManager.isNewerVersionName("1.0.9", "1.0.9"))
        assertFalse(AppUpdateManager.isNewerVersionName("1.0.8", "1.0.9"))
    }

    @Test
    fun isUpdateAvailable_detectsNewerVersionByCodeOrSemVer() {
        val release109WithCode = AppReleaseInfo(
            versionCode = 19,
            versionName = "1.0.9",
            downloadUrl = "https://github.com/paulop1975/FloraCiclo/releases/latest/download/FloraCiclo.apk",
            releasePageUrl = "https://github.com/paulop1975/FloraCiclo/releases/latest"
        )
        val release109FromApi = release109WithCode.copy(versionCode = 0)
        val release1010FromApi = release109FromApi.copy(versionName = "1.0.10")

        assertTrue(AppUpdateManager.isUpdateAvailable(release109WithCode, 18, "1.0.8"))
        assertTrue(AppUpdateManager.isUpdateAvailable(release109FromApi, 18, "1.0.8"))
        assertTrue(AppUpdateManager.isUpdateAvailable(release1010FromApi, 19, "1.0.9"))
        assertTrue(AppUpdateManager.isUpdateAvailable(release109FromApi, 1, "1.0"))
        assertFalse(AppUpdateManager.isUpdateAvailable(release109WithCode, 19, "1.0.9"))
        assertFalse(AppUpdateManager.isUpdateAvailable(release109FromApi, 19, "1.0.9"))
        assertFalse(AppUpdateManager.isUpdateAvailable(release109FromApi, 20, "1.0.10"))
    }
}
