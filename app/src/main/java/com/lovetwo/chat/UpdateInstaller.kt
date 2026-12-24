package com.lovetwo.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object UpdateInstaller {

    private fun apkFile(context: Context): File {
        val folder = context.getExternalFilesDir(
            Environment.DIRECTORY_DOWNLOADS
        ) ?: throw IllegalStateException("مساحة التنزيل غير متاحة")

        return File(folder, "love-two-update.apk")
    }

    suspend fun download(
        context: Context,
        apkUrl: String
    ): File = withContext(Dispatchers.IO) {

        require(apkUrl.startsWith("https://")) {
            "رابط التحديث غير آمن"
        }

        val file = apkFile(context)

        val connection = URL(apkUrl).openConnection()
            as HttpURLConnection

        try {
            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty(
                "User-Agent",
                "LOVE-TWO-Android"
            )

            if (connection.responseCode != 200) {
                throw IllegalStateException("تعذر تنزيل التحديث")
            }

            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            if (!file.exists() || file.length() < 1024) {
                file.delete()
                throw IllegalStateException("ملف التحديث غير صالح")
            }

            file
        } finally {
            connection.disconnect()
        }
    }

    fun install(context: Context, file: File) {
        if (!file.exists()) {
            throw IllegalStateException("ملف التحديث غير موجود")
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            context.startActivity(settingsIntent)
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(
                uri,
                "application/vnd.android.package-archive"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(installIntent)
    }

    fun existingApk(context: Context): File? {
        return try {
            apkFile(context).takeIf {
                it.exists() && it.length() >= 1024
            }
        } catch (_: Exception) {
            null
        }
    }
}
