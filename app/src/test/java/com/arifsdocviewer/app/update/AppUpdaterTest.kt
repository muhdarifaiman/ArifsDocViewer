package com.arifsdocviewer.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AppUpdaterTest {

    @Test
    fun parseVersionJson_parsesValidPayloadWithEscapedNewlines() {
        val json = """
            {
              "versionCode": 35,
              "versionName": "3.3",
              "releaseNotes": "• Faster PDF rendering\n• Fixed \"quote\" handling",
              "apkUrl": "https://github.com/muhdarifaiman/ArifsDocViewer/releases/latest/download/app-release.apk"
            }
        """.trimIndent()

        val info = AppUpdater.parseVersionJson(json)
        assertEquals(35, info.versionCode)
        assertEquals("3.3", info.versionName)
        assertEquals("• Faster PDF rendering\n• Fixed \"quote\" handling", info.releaseNotes)
        assertEquals(
            "https://github.com/muhdarifaiman/ArifsDocViewer/releases/latest/download/app-release.apk",
            info.apkUrl,
        )
    }

    @Test
    fun isUpdateAvailable_comparesVersionCodeCorrectly() {
        val remote = RemoteVersionInfo(
            versionCode = 35,
            versionName = "3.3",
            releaseNotes = "Update",
            apkUrl = "https://example.com/app-release.apk",
        )
        assertTrue(AppUpdater.isUpdateAvailable(34, remote))
        assertFalse(AppUpdater.isUpdateAvailable(35, remote))
        assertFalse(AppUpdater.isUpdateAvailable(36, remote))
    }

    @Test(expected = IOException::class)
    fun parseVersionJson_rejectsMissingApkUrl() {
        AppUpdater.parseVersionJson("""{"versionCode": 35, "versionName": "3.3", "releaseNotes": "hi"}""")
    }

    @Test
    fun downloadProgress_computesFractionSafely() {
        assertEquals(0.5f, DownloadProgress(500L, 1000L).fraction!!, 0.001f)
        assertEquals(null, DownloadProgress(500L, -1L).fraction)
    }
}
