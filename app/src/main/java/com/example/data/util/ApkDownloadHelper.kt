package com.example.data.util

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

data class ExportApkResult(
    val isSuccess: Boolean,
    val filePath: String? = null,
    val contentUri: Uri? = null,
    val sizeBytes: Long = 0L,
    val formattedSize: String = "0 B",
    val errorMessage: String? = null
)

object ApkDownloadHelper {

    fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Environment.isExternalStorageManager()
            } catch (_: Throwable) {
                true
            }
        } else {
            true
        }
    }

    internal fun sanitizeApkFileName(fileName: String): String {
        val baseName = fileName.replace('\\', '/').substringAfterLast('/').trim()
        return if (baseName.isBlank() || baseName == "." || baseName == "..") {
            "app.apk"
        } else {
            baseName
        }
    }

    fun resolveApkFile(context: Context, fileName: String): File {
        val safeName = sanitizeApkFileName(fileName)
        val appDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val appTarget = appDownloads?.let { File(it, safeName) }
        if (appTarget != null && appTarget.exists() && appTarget.length() > 0L) {
            return appTarget
        }

        val internalTarget = File(File(context.filesDir, "downloads"), safeName)
        if (internalTarget.exists() && internalTarget.length() > 0L) {
            return internalTarget
        }

        val publicDownloads = try {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        } catch (_: Throwable) {
            null
        }
        val publicTarget = publicDownloads?.let { File(it, safeName) }
        if (publicTarget != null && publicTarget.exists() && publicTarget.length() > 0L) {
            return publicTarget
        }

        return internalTarget
    }

    fun getRealApkSizeFormatted(context: Context, fileName: String): String {
        val f = resolveApkFile(context, fileName)
        return if (f.exists() && f.length() > 0L) formatSize(f.length()) else "Not built yet"
    }

    fun exportRealApk(context: Context, fileName: String, compiledBytes: ByteArray): ExportApkResult {
        if (compiledBytes.isEmpty()) {
            return ExportApkResult(
                isSuccess = false,
                errorMessage = "Compiled APK byte stream is empty."
            )
        }

        val safeName = sanitizeApkFileName(fileName)
        val formatted = formatSize(compiledBytes.size.toLong())

        // Always persist a copy in app-scoped external/internal storage so FileProvider install/share always succeeds.
        val internalDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        if (!internalDir.exists()) internalDir.mkdirs()
        val internalFile = File(internalDir, safeName)
        internalFile.writeBytes(compiledBytes)

        // Also attempt public Downloads export (MediaStore on Q+, direct File fallback when permitted).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            var insertedUri: Uri? = null
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                insertedUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (insertedUri != null) {
                    val outStream = resolver.openOutputStream(insertedUri)
                        ?: throw IllegalStateException("MediaStore returned null output stream")
                    outStream.use { out ->
                        out.write(compiledBytes)
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(insertedUri, values, null, null)
                    return ExportApkResult(
                        isSuccess = true,
                        filePath = "/storage/emulated/0/Download/$safeName",
                        contentUri = insertedUri,
                        sizeBytes = compiledBytes.size.toLong(),
                        formattedSize = formatted
                    )
                }
            } catch (_: Throwable) {
                insertedUri?.let { uri ->
                    try {
                        resolver.delete(uri, null, null)
                    } catch (_: Throwable) {}
                }
                // Fall through to direct/app-scoped file result
            }
        }

        try {
            val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (publicDownloads != null) {
                if (!publicDownloads.exists()) publicDownloads.mkdirs()
                val publicFile = File(publicDownloads, safeName)
                publicFile.writeBytes(compiledBytes)
                return ExportApkResult(
                    isSuccess = true,
                    filePath = publicFile.absolutePath,
                    sizeBytes = compiledBytes.size.toLong(),
                    formattedSize = formatted
                )
            }
        } catch (_: Throwable) {
            // Fall back to app-scoped file
        }

        return ExportApkResult(
            isSuccess = true,
            filePath = internalFile.absolutePath,
            sizeBytes = compiledBytes.size.toLong(),
            formattedSize = formatted
        )
    }

    fun launchInstallApk(context: Context, fileName: String): Result<Unit> {
        return try {
            val apkFile = resolveApkFile(context, fileName)
            if (!apkFile.exists()) {
                return Result.failure(IllegalStateException("APK file not found: $fileName"))
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun createShareApkIntent(
        context: Context,
        fileName: String,
        subject: String,
        text: String
    ): Intent {
        val apkFile = resolveApkFile(context, fileName)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun openDownloadsFolder(context: Context) {
        try {
            val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            // Best-effort system Downloads launcher
        }
    }
}
