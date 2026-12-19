package com.dinesh.samfonts.engine

import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class ActiveSystemFont(
    val displayName: String,
    val isDefault: Boolean,
    val fontFilePath: String?
)

/**
 * Applies a customized font system-wide on Samsung One UI 8.5 / 9 using Root (su),
 * matching the exact /data/app_fonts/0/ + sans.loc + flip_font_style live-refresh
 * mechanism used by SamFonts 4.3.4 on One UI 9 with temp root.
 */
object RootOneUiFontApplier {

    private const val APP_FONTS_DIR = "/data/app_fonts/0"
    private const val SANS_LOC_FILE = "$APP_FONTS_DIR/sans.loc"

    suspend fun hasRoot(): Boolean = withContext(Dispatchers.IO) {
        try {
            val proc = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            proc.waitFor() == 0 && out.contains("uid=0")
        } catch (_: Exception) {
            false
        }
    }

    suspend fun readActiveSystemFont(): ActiveSystemFont = withContext(Dispatchers.IO) {
        try {
            val (code, out) = execRoot("cat \"$SANS_LOC_FILE\" 2>/dev/null || echo 'default#default'")
            if (code != 0 || out.isBlank() || out.startsWith("default#")) {
                return@withContext ActiveSystemFont("Default", isDefault = true, fontFilePath = null)
            }
            val parts = out.lineSequence().firstOrNull()?.split("#", limit = 2)
            val dir = parts?.getOrNull(0)?.trim().orEmpty()
            val name = parts?.getOrNull(1)?.trim().orEmpty().ifEmpty { "Custom Font" }
            if (name.equals("default", ignoreCase = true) || dir.equals("default", ignoreCase = true)) {
                ActiveSystemFont("Default", isDefault = true, fontFilePath = null)
            } else {
                val ttfPath = if (dir.isNotEmpty()) "$dir/DroidSans.ttf" else null
                ActiveSystemFont(displayName = name, isDefault = false, fontFilePath = ttfPath)
            }
        } catch (_: Exception) {
            ActiveSystemFont("Default", isDefault = true, fontFilePath = null)
        }
    }

    suspend fun applySystemWideRoot(
        context: Context,
        regularTtf: File,
        boldTtf: File,
        displayName: String,
        restartUserApps: Boolean = false,
        restartOneUiHome: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasRoot()) {
                error("Root (su) not available. Grant temp root to SamFonts Studio first.")
            }

            val cleanName = displayName.trim().ifEmpty { "SamFonts Custom" }
            val baseSlug = cleanName.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]"), "")
                .take(14)
                .ifEmpty { "samfont" }
            // Unique timestamped folder forces One UI / Skia to bust any cached Typeface for the same font name
            val uniqueSlug = "${baseSlug}_${System.currentTimeMillis() % 100000}"

            // 1. Build & silently install FlipFont APK so One UI FontManager indexes it
            val apkBuild = FlipFontApkBuilder.buildSignedFlipFontApk(
                context = context,
                regularFontFile = regularTtf,
                boldFontFile = boldTtf,
                displayName = cleanName
            )
            val apkResult = apkBuild.getOrThrow()
            val installedPkg = apkResult.packageName
            execRoot("pm install -r \"${apkResult.apkFile.absolutePath}\"")

            // 2. Clean old versions of this font dir and write DroidSans.ttf + DroidSans-Bold.ttf
            val targetDir = "$APP_FONTS_DIR/$uniqueSlug"
            val locContent = "$targetDir#$cleanName"
            val escapedLoc = locContent.replace("'", "'\\''")

            val writeCmd = buildString {
                append("rm -rf \"$APP_FONTS_DIR/${baseSlug}_\"* \"$APP_FONTS_DIR/$baseSlug\" && ")
                append("mkdir -p \"$targetDir\" && ")
                append("cp \"${regularTtf.absolutePath}\" \"$targetDir/DroidSans.ttf\" && ")
                append("cp \"${boldTtf.absolutePath}\" \"$targetDir/DroidSans-Bold.ttf\" && ")
                append("chmod 0755 \"$APP_FONTS_DIR\" \"$targetDir\" && ")
                append("chmod 0644 \"$targetDir/DroidSans.ttf\" \"$targetDir/DroidSans-Bold.ttf\" && ")
                append("printf '%s' '$escapedLoc' > \"$SANS_LOC_FILE\" && ")
                append("chmod 0644 \"$SANS_LOC_FILE\"")
            }
            val (writeCode, writeOut) = execRoot(writeCmd)
            if (writeCode != 0) {
                error("Failed writing /data/app_fonts/0: $writeOut")
            }

            // 3. Resolve FlipFont index and force SettingsObserver notification even if index didn't change
            val fontIndex = resolveFlipFontIndex(context, installedPkg)
            execRoot("pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS")

            val (_, currentStyleStr) = execRoot("settings get global flip_font_style")
            val currentStyle = currentStyleStr.toIntOrNull() ?: -1
            if (currentStyle == fontIndex) {
                // Toggle away briefly so One UI 9 fires a live font reload for the updated .ttf files
                val bounce = if (fontIndex == 0) 1 else 0
                execRoot("settings put global flip_font_style $bounce")
                try {
                    Settings.Global.putInt(context.contentResolver, "flip_font_style", bounce)
                } catch (_: Exception) {
                }
                delay(150)
            }

            execRoot("settings put global flip_font_style $fontIndex")
            execRoot("settings put global font_style_index $fontIndex")
            try {
                Settings.Global.putInt(context.contentResolver, "flip_font_style", fontIndex)
                Settings.Global.putInt(context.contentResolver, "font_style_index", fontIndex)
            } catch (_: Exception) {
            }

            val extras = mutableListOf<String>()
            if (restartUserApps) {
                restartUserAppsInternal(context.packageName)
                extras.add("restarted user apps")
            }
            if (restartOneUiHome) {
                restartOneUiHomeInternal()
                extras.add("restarted One UI Home")
            }

            if (extras.isEmpty()) {
                "Applied \"$cleanName\" system-wide via Root!"
            } else {
                "Applied \"$cleanName\" (${extras.joinToString(" & ")})!"
            }
        }
    }

    suspend fun restartUserApps(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasRoot()) error("Root (su) not available.")
            restartUserAppsInternal(context.packageName)
            "Restarted 3rd-party user apps to refresh fonts."
        }
    }

    suspend fun restartOneUiHome(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasRoot()) error("Root (su) not available.")
            restartOneUiHomeInternal()
            "Restarted One UI Home launcher."
        }
    }

    private fun restartUserAppsInternal(selfPkg: String) {
        val cmd = "for pkg in \$(pm list packages -3 | cut -d: -f2); do " +
            "case \"\$pkg\" in $selfPkg|com.termux*) ;; *) am force-stop \"\$pkg\" ;; esac; done"
        execRoot(cmd)
    }

    private fun restartOneUiHomeInternal() {
        execRoot("am force-stop com.sec.android.app.launcher")
    }

    suspend fun resetToDefaultRoot(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasRoot()) {
                error("Root (su) not available.")
            }
            val cmd = "printf 'default#default' > \"$SANS_LOC_FILE\" && chmod 0644 \"$SANS_LOC_FILE\" && " +
                "settings put global flip_font_style 0 && settings put global font_style_index 0"
            val (code, out) = execRoot(cmd)
            if (code != 0) {
                error("Reset failed: $out")
            }
            try {
                Settings.Global.putInt(context.contentResolver, "flip_font_style", 0)
                Settings.Global.putInt(context.contentResolver, "font_style_index", 0)
            } catch (_: Exception) {
            }
            "Reset to Default One UI system font."
        }
    }

    private fun resolveFlipFontIndex(context: Context, targetPackage: String): Int {
        val builtIn = listOf("default", "foundation", "roboto", "samsungone")
        val installed = context.packageManager.getInstalledPackages(0)
            .map { it.packageName }
            .filter { it.startsWith("com.monotype.android.font.") }
            .sorted()
        val idx = installed.indexOf(targetPackage)
        return if (idx >= 0) builtIn.size + idx else builtIn.size
    }

    private fun execRoot(command: String): Pair<Int, String> {
        val proc = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()
        val out = proc.inputStream.bufferedReader().readText().trim()
        val exit = proc.waitFor()
        return exit to out
    }
}
