package com.dinesh.samfonts.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object FontInstaller {

    /**
     * Saves the exported .ttf into Downloads/SamFonts/ using MediaStore (no storage permission needed on Android 10+).
     */
    suspend fun saveTtfToDownloads(context: Context, sourceTtf: File, displayName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = displayName.trim()
                    .replace(Regex("[^A-Za-z0-9._\\- ]"), "")
                    .ifEmpty { "SamFonts_Custom" }
                val fileName = "$safeName.ttf"

                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "font/ttf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SamFonts")
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create file in Downloads/SamFonts")
                resolver.openOutputStream(uri)?.use { out ->
                    sourceTtf.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Could not write to Downloads/SamFonts/$fileName")
                "Downloads/SamFonts/$fileName"
            }
        }

    /**
     * Attempts silent install via Root (su) first if available; otherwise launches Android PackageInstaller.
     */
    suspend fun installFlipFontApk(context: Context, apkFile: File): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rootInstalled = tryRootInstall(apkFile)
                if (rootInstalled) {
                    "Installed silently via Root! Open Samsung Font Settings to apply."
                } else {
                    withContext(Dispatchers.Main) {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            apkFile
                        )
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                    "Opened Package Installer. After installing, open Samsung Font Settings to apply."
                }
            }
        }

    private fun tryRootInstall(apkFile: File): Boolean {
        return try {
            val proc = ProcessBuilder("su", "-c", "pm install -r \"${apkFile.absolutePath}\"")
                .redirectErrorStream(true)
                .start()
            val exit = proc.waitFor()
            exit == 0
        } catch (_: Exception) {
            false
        }
    }

    fun openSamsungFontSettings(context: Context) {
        val candidates = listOf(
            Intent().setClassName(
                "com.android.settings",
                "com.samsung.android.settings.display.FontPreviewTablet"
            ),
            Intent().setClassName(
                "com.android.settings",
                "com.samsung.android.settings.display.FontPreview"
            ),
            Intent(Settings.ACTION_DISPLAY_SETTINGS)
        )
        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // try next
            }
        }
    }
}
