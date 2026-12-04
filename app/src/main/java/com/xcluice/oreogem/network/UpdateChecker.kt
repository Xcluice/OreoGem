package com.xcluice.oreogem.network

import com.xcluice.oreogem.BuildConfig
import com.xcluice.oreogem.data.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UpdateChecker {
    private const val RELEASES_API = "https://api.github.com/repos/Xcluice/OreoGem/releases/latest"

    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "OreoGem-Android")
            }
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            if (tag.isBlank()) return@withContext null

            val current = BuildConfig.VERSION_NAME
            if (!isNewerVersion(tag, current)) return@withContext null

            var downloadUrl = json.optString("html_url", "https://github.com/Xcluice/OreoGem/releases/latest")
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        val url = asset.optString("browser_download_url", "")
                        if (url.isNotBlank()) {
                            downloadUrl = url
                            break
                        }
                    }
                }
            }

            val notes = json.optString("body", "").trim().ifBlank {
                "- Performance and stability improvements for Android 8.0 Oreo"
            }

            UpdateInfo(
                latestVersion = tag.removePrefix("v"),
                currentVersion = current.removePrefix("v"),
                releaseNotes = notes,
                downloadUrl = downloadUrl
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.removePrefix("v").split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val lParts = local.removePrefix("v").split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
