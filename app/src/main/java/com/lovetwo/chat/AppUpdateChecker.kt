package com.lovetwo.chat

import android.content.Context
import android.content.pm.ApplicationInfo
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val version: String,
    val apkUrl: String,
    val releaseUrl: String
)

object AppUpdateChecker {
    private const val API_URL =
        "https://api.github.com/repos/alwhydalmalk6-dotcom/love-two-android/releases/latest"

    fun check(context: Context): AppUpdateInfo? {
        return try {
            val debug = context.applicationInfo.flags and
                ApplicationInfo.FLAG_DEBUGGABLE != 0
            if (debug) return null

            val current = context.packageManager
                .getPackageInfo(context.packageName, 0).versionName ?: return null

            val connection =
                URL(API_URL).openConnection() as HttpURLConnection

            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 12000
                connection.readTimeout = 12000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "LOVE-TWO-Android")

                if (connection.responseCode != 200) return null

                val response = connection.inputStream.bufferedReader().use {
                    it.readText()
                }

                val release = JSONObject(response)
                if (release.optBoolean("draft") ||
                    release.optBoolean("prerelease")) return null

                val tag = release.optString("tag_name").removePrefix("v")
                val releaseUrl = release.optString("html_url")
                val assets = release.optJSONArray("assets") ?: return null
                var apkUrl = ""

                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", true)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }

                if (tag.isBlank() || apkUrl.isBlank() ||
                    releaseUrl.isBlank()) return null

                if (!isNewer(tag, current)) return null

                AppUpdateInfo(tag, apkUrl, releaseUrl)
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isNewer(remote: String, current: String): Boolean {
        val a = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val b = current.removePrefix("v").split(".")
            .map { it.toIntOrNull() ?: 0 }

        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x > y) return true
            if (x < y) return false
        }
        return false
    }
}
