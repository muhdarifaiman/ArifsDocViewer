package com.arifsdocviewer.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class RemoteVersionInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val windowsMsiUrl: String? = null,
    val windowsExeUrl: String? = null,
    val macDmgUrl: String? = null,
)

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: RemoteVersionInfo) : UpdateCheckResult()
    data class UpToDate(val remote: RemoteVersionInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdaterCore {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 6

    fun isUpdateAvailable(installedVersionCode: Int, remote: RemoteVersionInfo): Boolean {
        return remote.versionCode > installedVersionCode && remote.apkUrl.isNotBlank()
    }

    fun parseVersionJson(jsonText: String): RemoteVersionInfo {
        val fields = parseFlatJsonObject(jsonText)
        val versionCode = fields["versionCode"]?.toIntOrNull()
            ?: throw IOException("Missing or invalid 'versionCode' in version.json")
        val versionName = fields["versionName"]?.takeIf { it.isNotBlank() }
            ?: throw IOException("Missing 'versionName' in version.json")
        val apkUrl = fields["apkUrl"]?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: throw IOException("Missing or invalid 'apkUrl' in version.json")
        val releaseNotes = fields["releaseNotes"].orEmpty()
        val windowsMsiUrl = fields["windowsMsiUrl"]?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val windowsExeUrl = fields["windowsExeUrl"]?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val macDmgUrl = fields["macDmgUrl"]?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        return RemoteVersionInfo(
            versionCode = versionCode,
            versionName = versionName,
            releaseNotes = releaseNotes,
            apkUrl = apkUrl,
            windowsMsiUrl = windowsMsiUrl,
            windowsExeUrl = windowsExeUrl,
            macDmgUrl = macDmgUrl,
        )
    }

    suspend fun checkForUpdate(
        versionJsonUrl: String,
        installedVersionCode: Int,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (versionJsonUrl.isBlank()) {
            return@withContext UpdateCheckResult.Error("Update URL is not configured.")
        }
        try {
            val conn = openConnectionFollowingRedirects(versionJsonUrl)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("Update server returned HTTP $code.")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val remote = parseVersionJson(body)
                if (isUpdateAvailable(installedVersionCode, remote)) {
                    UpdateCheckResult.UpdateAvailable(remote)
                } else {
                    UpdateCheckResult.UpToDate(remote)
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Could not reach update server.")
        }
    }

    fun openConnectionFollowingRedirects(urlString: String): HttpURLConnection {
        var currentUri = java.net.URI(urlString)
        val initialScheme = currentUri.scheme?.lowercase()
        if (initialScheme != "http" && initialScheme != "https") {
            throw IOException("Unsupported URL scheme: $initialScheme")
        }
        for (hop in 0..MAX_REDIRECTS) {
            val conn = (currentUri.toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "*/*")
                setRequestProperty("User-Agent", "ArifsDocViewer-Updater")
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect without Location header.")
                }
                val prevScheme = currentUri.scheme?.lowercase()
                val nextUri = currentUri.resolve(location)
                val nextScheme = nextUri.scheme?.lowercase()
                if (nextScheme != "http" && nextScheme != "https") {
                    throw IOException("Unsupported redirect URL scheme: $nextScheme")
                }
                if (prevScheme == "https" && nextScheme == "http") {
                    throw IOException("Refusing HTTPS-to-HTTP redirect downgrade.")
                }
                currentUri = nextUri
                continue
            }
            return conn
        }
        throw IOException("Too many redirects while contacting update server.")
    }

    internal fun parseFlatJsonObject(input: String): Map<String, String> {
        val s = input.trim()
        if (!s.startsWith("{") || !s.endsWith("}")) {
            throw IOException("Invalid JSON object in version.json")
        }
        val result = LinkedHashMap<String, String>()
        var i = 1
        val n = s.length - 1

        fun skipWs() {
            while (i < n && s[i].isWhitespace()) i++
        }

        fun readString(): String {
            if (i >= n || s[i] != '"') throw IOException("Expected '\"' at index $i")
            i++
            val sb = StringBuilder()
            while (i < n) {
                val ch = s[i++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= n) throw IOException("Unterminated escape sequence")
                        when (val esc = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > n) throw IOException("Invalid unicode escape")
                                val hex = s.substring(i, i + 4)
                                sb.append(hex.toInt(16).toChar())
                                i += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IOException("Unterminated JSON string")
        }

        fun readPrimitive(): String {
            val start = i
            while (i < n && s[i] != ',' && !s[i].isWhitespace()) i++
            return s.substring(start, i)
        }

        fun skipNestedValue() {
            var depth = 0
            var inStr = false
            while (i < n) {
                val ch = s[i++]
                if (inStr) {
                    if (ch == '\\') {
                        if (i < n) i++
                    } else if (ch == '"') {
                        inStr = false
                    }
                } else {
                    when (ch) {
                        '"' -> inStr = true
                        '{', '[' -> depth++
                        '}', ']' -> {
                            depth--
                            if (depth <= 0) return
                        }
                    }
                }
            }
            throw IOException("Unterminated nested JSON value")
        }

        skipWs()
        while (i < n) {
            val key = readString()
            skipWs()
            if (i >= n || s[i] != ':') throw IOException("Expected ':' after key '$key'")
            i++
            skipWs()
            if (i >= n) throw IOException("Unexpected end after ':'")
            when (s[i]) {
                '"' -> {
                    val value = readString()
                    if (value != "null") result[key] = value
                }
                '{', '[' -> skipNestedValue()
                else -> {
                    val value = readPrimitive()
                    if (value != "null") result[key] = value
                }
            }
            skipWs()
            if (i < n && s[i] == ',') {
                i++
                skipWs()
            }
        }
        return result
    }
}
