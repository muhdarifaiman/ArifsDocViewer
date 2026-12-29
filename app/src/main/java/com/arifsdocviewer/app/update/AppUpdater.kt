package com.arifsdocviewer.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.coroutineContext

object AppUpdater {

    private const val UPDATES_SUBDIR = "updates"
    private const val UPDATE_APK_FILENAME = "app-update.apk"

    fun getInstalledVersionCode(context: Context): Int {
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.longVersionCode.toInt()
        }.getOrDefault(0)
    }

    fun isUpdateAvailable(installedVersionCode: Int, remote: RemoteVersionInfo): Boolean =
        AppUpdaterCore.isUpdateAvailable(installedVersionCode, remote)

    fun parseVersionJson(jsonText: String): RemoteVersionInfo =
        AppUpdaterCore.parseVersionJson(jsonText)

    suspend fun checkForUpdate(
        versionJsonUrl: String,
        installedVersionCode: Int,
    ): UpdateCheckResult = AppUpdaterCore.checkForUpdate(versionJsonUrl, installedVersionCode)

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (DownloadProgress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        val targetFile = File(updatesDir, UPDATE_APK_FILENAME)
        val tempFile = File(updatesDir, "$UPDATE_APK_FILENAME.part")
        if (tempFile.exists()) tempFile.delete()

        val conn = AppUpdaterCore.openConnectionFollowingRedirects(apkUrl)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("APK download failed with HTTP $code.")
            }
            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            onProgress(DownloadProgress(0L, totalBytes))

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var lastEmit = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmit = now
                            onProgress(DownloadProgress(downloaded, totalBytes))
                        }
                    }
                    output.flush()
                }
            }
            if (downloaded <= 0L) {
                throw IOException("Downloaded APK file was empty.")
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(DownloadProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded))
            targetFile
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )
    }

    fun createInstallApkIntent(context: Context, apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
