package com.dinesh.samfonts.engine

import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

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

    /**
     * Full One UI 9 Root Apply pipeline:
     * 1. Installs the signed FlipFont APK via `su -c pm install -r` so One UI registers the font.
     * 2. Copies DroidSans.ttf + DroidSans-Bold.ttf directly into `/data/app_fonts/0/<slug>/`.
     * 3. Writes `/data/app_fonts/0/sans.loc` with `/data/app_fonts/0/<slug>#<DisplayName>`.
     * 4. Grants WRITE_SECURE_SETTINGS and updates `flip_font_style` & `font_style_index`
     *    in Settings.Global to trigger an instant live system-wide refresh (no reboot needed).
     */
    suspend fun applySystemWideRoot(
        context: Context,
        regularTtf: File,
        boldTtf: File,
        displayName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasRoot()) {
                error("Root (su) not available. Grant temp root to SamFonts Studio first.")
            }

            val cleanName = displayName.trim().ifEmpty { "SamFonts Custom" }
            val slug = cleanName.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]"), "")
                .take(18)
                .ifEmpty { "samfont" }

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

            // 2. Write DroidSans.ttf and DroidSans-Bold.ttf to /data/app_fonts/0/<slug>/
            val targetDir = "$APP_FONTS_DIR/$slug"
            val locContent = "$targetDir#$cleanName"
            val escapedLoc = locContent.replace("'", "'\\''")

            val writeCmd = buildString {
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

            // 3. Resolve FlipFont index and update flip_font_style / font_style_index for live refresh
            val fontIndex = resolveFlipFontIndex(context, installedPkg)
            execRoot("pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS")
            execRoot("settings put global flip_font_style $fontIndex")
            execRoot("settings put global font_style_index $fontIndex")

            // Also write via ContentResolver so SettingsObserver notifies SystemUI immediately
            try {
                Settings.Global.putInt(context.contentResolver, "flip_font_style", fontIndex)
                Settings.Global.putInt(context.contentResolver, "font_style_index", fontIndex)
            } catch (_: Exception) {
                // Shell write above already succeeded
            }

            "Applied \"$cleanName\" system-wide via Root! One UI should refresh immediately."
        }
    }

    /**
     * Resets One UI 9 back to the stock system font via Root (`default#default` + flip_font_style 0).
     */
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
            "Reset to default One UI system font."
        }
    }

    /**
     * Computes Samsung's FlipFont index order matching One UI's FontPreview list:
     * built-in entries (default, foundation, roboto, samsungone) followed by sorted
     * com.monotype.android.font.* packages.
     */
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
