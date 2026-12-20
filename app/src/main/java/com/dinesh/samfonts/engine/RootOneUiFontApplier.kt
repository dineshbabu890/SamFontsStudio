package com.dinesh.samfonts.engine

import android.content.Context
import android.content.pm.PackageManager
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
 * replicating SamFonts 4.3.4's exact pipeline:
 *  1. Installs signed FlipFont APK (`com.monotype.android.font.<pkgShortName>`)
 *  2. Writes DroidSans.ttf + DroidSans-Bold.ttf to `/data/app_fonts/0/<pkgShortName>/`
 *     with world-accessible permissions (`0777` dir / `0666` files & `sans.loc`)
 *  3. Writes `/data/app_fonts/0/sans.loc` as `/data/app_fonts/0/<pkgShortName>#<DisplayName>`
 *  4. Grants `WRITE_SECURE_SETTINGS` and performs a 300ms dual-key bounce on BOTH
 *     `flip_font_style` and `font_style_index` via `Settings.Global.putInt` (with root
 *     `settings put global` fallback) so One UI 9 immediately reloads the font across apps.
 */
object RootOneUiFontApplier {

    private const val APP_FONTS_DIR = "/data/app_fonts/0"
    private const val SANS_LOC_FILE = "$APP_FONTS_DIR/sans.loc"
    private const val FLIPFONT_PREFIX = "com.monotype.android.font."
    private const val BOUNCE_DELAY_MS = 300L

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

            // 1. Build & silently install FlipFont APK so One UI FontManager indexes it
            val apkBuild = FlipFontApkBuilder.buildSignedFlipFontApk(
                context = context,
                regularFontFile = regularTtf,
                boldFontFile = boldTtf,
                displayName = cleanName
            )
            val apkResult = apkBuild.getOrThrow()
            val installedPkg = apkResult.packageName
            val pkgShortName = installedPkg.removePrefix(FLIPFONT_PREFIX)
            execRoot("pm install -r \"${apkResult.apkFile.absolutePath}\"")

            // 2. Write DroidSans.ttf + DroidSans-Bold.ttf into /data/app_fonts/0/<pkgShortName>/
            //    with world-RW permissions matching SamFonts 4.3.4's setWorldReadWrite()
            val targetDir = "$APP_FONTS_DIR/$pkgShortName"
            val locContent = "$targetDir#$cleanName"
            val escapedLoc = locContent.replace("'", "'\\''")

            val writeCmd = buildString {
                append("mkdir -p \"$targetDir\" && ")
                append("cp \"${regularTtf.absolutePath}\" \"$targetDir/DroidSans.ttf\" && ")
                append("cp \"${boldTtf.absolutePath}\" \"$targetDir/DroidSans-Bold.ttf\" && ")
                append("chmod 0777 \"$APP_FONTS_DIR\" \"$targetDir\" && ")
                append("chmod 0666 \"$targetDir/DroidSans.ttf\" \"$targetDir/DroidSans-Bold.ttf\" && ")
                append("printf '%s' '$escapedLoc' > \"$SANS_LOC_FILE\" && ")
                append("chmod 0666 \"$SANS_LOC_FILE\"")
            }
            val (writeCode, writeOut) = execRoot(writeCmd)
            if (writeCode != 0) {
                error("Failed writing /data/app_fonts/0: $writeOut")
            }

            // 3. Resolve FlipFont index and trigger SamFonts 4.3.4's exact 300ms dual-key bounce
            val fontIndex = resolveFlipFontIndex(context, installedPkg)
            applyFlipFontStyleLive(context, fontIndex)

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

    /**
     * Exact SamFonts 4.3.4 live-refresh trigger:
     * Grants WRITE_SECURE_SETTINGS, bounces BOTH `flip_font_style` and `font_style_index`
     * to a distinct index, sleeps 300ms, then writes the target index to BOTH keys via
     * in-app Settings.Global.putInt (so SettingsProvider immediately notifies One UI)
     * with root `settings put global` fallback if in-app write is unavailable.
     */
    private suspend fun applyFlipFontStyleLive(context: Context, targetIndex: Int) {
        if (context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
            != PackageManager.PERMISSION_GRANTED
        ) {
            execRoot("pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS")
        }

        val bounceIndex = if (targetIndex == 0) 1 else 0
        val inAppSuccess = try {
            val cr = context.contentResolver
            Settings.Global.putInt(cr, "flip_font_style", bounceIndex)
            Settings.Global.putInt(cr, "font_style_index", bounceIndex)
            delay(BOUNCE_DELAY_MS)
            val ok1 = Settings.Global.putInt(cr, "flip_font_style", targetIndex)
            val ok2 = Settings.Global.putInt(cr, "font_style_index", targetIndex)
            val readBack = Settings.Global.getInt(cr, "flip_font_style", -1)
            ok1 && ok2 && readBack == targetIndex
        } catch (_: Exception) {
            false
        }

        if (!inAppSuccess) {
            execRoot("settings put global flip_font_style $bounceIndex && settings put global font_style_index $bounceIndex")
            delay(BOUNCE_DELAY_MS)
            execRoot("settings put global flip_font_style $targetIndex && settings put global font_style_index $targetIndex")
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
            val cmd = "printf 'default#default' > \"$SANS_LOC_FILE\" && chmod 0666 \"$SANS_LOC_FILE\""
            val (code, out) = execRoot(cmd)
            if (code != 0) {
                error("Reset failed: $out")
            }
            applyFlipFontStyleLive(context, 0)
            "Reset to Default One UI system font."
        }
    }

    private fun resolveFlipFontIndex(context: Context, targetPackage: String): Int {
        val builtIn = listOf("default", "foundation", "roboto", "samsungone")
        val (code, out) = execRoot("pm list packages $FLIPFONT_PREFIX")
        val installed = if (code == 0 && out.isNotBlank()) {
            out.lineSequence()
                .map { it.removePrefix("package:").trim() }
                .filter { it.startsWith(FLIPFONT_PREFIX) }
                .filterNot { pkg ->
                    val short = pkg.removePrefix(FLIPFONT_PREFIX).lowercase(Locale.US)
                    short in builtIn
                }
                .sortedBy { it.lowercase(Locale.US) }
                .toList()
        } else {
            context.packageManager.getInstalledPackages(0)
                .map { it.packageName }
                .filter { it.startsWith(FLIPFONT_PREFIX) }
                .sortedBy { it.lowercase(Locale.US) }
        }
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
