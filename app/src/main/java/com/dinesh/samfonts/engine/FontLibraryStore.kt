package com.dinesh.samfonts.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.dinesh.samfonts.model.AvailableFontEntry
import com.dinesh.samfonts.model.CustomPreset
import com.dinesh.samfonts.model.InstalledFontEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Persistent on-device library for:
 * 1. Installed / previously customized fonts (Regular + Bold + source VF + saved axis & tuning values)
 * 2. Available local fonts added from storage or batch-imported from a folder
 * 3. Custom user-saved Studio presets
 */
object FontLibraryStore {

    private fun libraryRoot(context: Context): File =
        File(context.filesDir, "library").apply { mkdirs() }

    private fun installedDir(context: Context): File =
        File(libraryRoot(context), "installed").apply { mkdirs() }

    private fun availableDir(context: Context): File =
        File(libraryRoot(context), "available").apply { mkdirs() }

    private fun installedIndexFile(context: Context): File =
        File(libraryRoot(context), "installed_fonts.json")

    private fun availableIndexFile(context: Context): File =
        File(libraryRoot(context), "available_fonts.json")

    private fun customPresetsFile(context: Context): File =
        File(libraryRoot(context), "custom_presets.json")

    suspend fun loadInstalledFonts(context: Context): List<InstalledFontEntry> =
        withContext(Dispatchers.IO) {
            val file = installedIndexFile(context)
            if (!file.exists()) return@withContext emptyList()
            runCatching {
                val arr = JSONArray(file.readText())
                val out = mutableListOf<InstalledFontEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val regPath = o.getString("regularPath")
                    if (!File(regPath).exists()) continue
                    val axesMap = mutableMapOf<String, Float>()
                    val axesObj = o.optJSONObject("axisValues")
                    if (axesObj != null) {
                        val keys = axesObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            axesMap[k] = axesObj.optDouble(k, 0.0).toFloat()
                        }
                    }
                    out.add(
                        InstalledFontEntry(
                            id = o.getString("id"),
                            slug = o.getString("slug"),
                            displayName = o.getString("displayName"),
                            sourceTag = o.optString("sourceTag", "SamFonts"),
                            regularPath = regPath,
                            boldPath = o.optString("boldPath", regPath),
                            sourceVfPath = o.optString("sourceVfPath", "").ifBlank { null },
                            axisValues = axesMap,
                            fontScalePct = o.optDouble("fontScalePct", 100.0).toFloat(),
                            lineHeightPct = o.optDouble("lineHeightPct", 100.0).toFloat(),
                            extraTracking = o.optDouble("extraTracking", 0.0).toFloat(),
                            boldWeight = o.optDouble("boldWeight", -1.0).toFloat(),
                            isFavorite = o.optBoolean("isFavorite", false),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
                out.sortedWith(compareByDescending<InstalledFontEntry> { it.isFavorite }.thenByDescending { it.createdAt })
            }.getOrDefault(emptyList())
        }

    suspend fun saveCustomizedFontToInstalled(
        context: Context,
        displayName: String,
        regularSrc: File,
        boldSrc: File,
        sourceVfSrc: File?,
        axisValues: Map<String, Float>,
        fontScalePct: Float = 100f,
        lineHeightPct: Float = 100f,
        extraTracking: Float = 0f,
        boldWeight: Float = -1f
    ): InstalledFontEntry = withContext(Dispatchers.IO) {
        val cleanName = displayName.trim().ifEmpty { "SamFonts Custom" }
        val slug = cleanName.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]"), "")
            .take(18)
            .ifEmpty { "samfont" }
        val id = "${slug}_${System.currentTimeMillis()}"
        val entryDir = File(installedDir(context), id).apply { mkdirs() }

        val regDest = File(entryDir, "DroidSans.ttf")
        val boldDest = File(entryDir, "DroidSans-Bold.ttf")
        regularSrc.copyTo(regDest, overwrite = true)
        boldSrc.copyTo(boldDest, overwrite = true)

        val vfDest = if (sourceVfSrc != null && sourceVfSrc.exists()) {
            File(entryDir, "source_vf.ttf").also { sourceVfSrc.copyTo(it, overwrite = true) }
        } else null

        val newEntry = InstalledFontEntry(
            id = id,
            slug = slug,
            displayName = cleanName,
            sourceTag = "SamFonts",
            regularPath = regDest.absolutePath,
            boldPath = boldDest.absolutePath,
            sourceVfPath = vfDest?.absolutePath,
            axisValues = axisValues,
            fontScalePct = fontScalePct,
            lineHeightPct = lineHeightPct,
            extraTracking = extraTracking,
            boldWeight = boldWeight,
            createdAt = System.currentTimeMillis()
        )

        val existing = loadInstalledFonts(context).filterNot {
            it.displayName.equals(cleanName, ignoreCase = true)
        }
        writeInstalledIndex(context, listOf(newEntry) + existing)
        newEntry
    }

    suspend fun deleteInstalledFont(context: Context, entry: InstalledFontEntry): List<InstalledFontEntry> =
        withContext(Dispatchers.IO) {
            runCatching { File(entry.regularPath).parentFile?.deleteRecursively() }
            val remaining = loadInstalledFonts(context).filterNot { it.id == entry.id }
            writeInstalledIndex(context, remaining)
            remaining
        }

    suspend fun toggleInstalledFavorite(context: Context, entryId: String): List<InstalledFontEntry> =
        withContext(Dispatchers.IO) {
            val updated = loadInstalledFonts(context).map {
                if (it.id == entryId) it.copy(isFavorite = !it.isFavorite) else it
            }.sortedWith(compareByDescending<InstalledFontEntry> { it.isFavorite }.thenByDescending { it.createdAt })
            writeInstalledIndex(context, updated)
            updated
        }

    private fun writeInstalledIndex(context: Context, list: List<InstalledFontEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            val axesObj = JSONObject()
            e.axisValues.forEach { (k, v) -> axesObj.put(k, v.toDouble()) }
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("slug", e.slug)
                    put("displayName", e.displayName)
                    put("sourceTag", e.sourceTag)
                    put("regularPath", e.regularPath)
                    put("boldPath", e.boldPath)
                    put("sourceVfPath", e.sourceVfPath ?: "")
                    put("axisValues", axesObj)
                    put("fontScalePct", e.fontScalePct.toDouble())
                    put("lineHeightPct", e.lineHeightPct.toDouble())
                    put("extraTracking", e.extraTracking.toDouble())
                    put("boldWeight", e.boldWeight.toDouble())
                    put("isFavorite", e.isFavorite)
                    put("createdAt", e.createdAt)
                }
            )
        }
        installedIndexFile(context).writeText(arr.toString(2))
    }

    // ------------------------------------------------------------------------
    // Custom Saved Studio Presets
    // ------------------------------------------------------------------------
    suspend fun loadCustomPresets(context: Context): List<CustomPreset> =
        withContext(Dispatchers.IO) {
            val file = customPresetsFile(context)
            if (!file.exists()) return@withContext emptyList()
            runCatching {
                val arr = JSONArray(file.readText())
                val out = mutableListOf<CustomPreset>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val axesMap = mutableMapOf<String, Float>()
                    val axesObj = o.optJSONObject("values")
                    if (axesObj != null) {
                        val keys = axesObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            axesMap[k] = axesObj.optDouble(k, 0.0).toFloat()
                        }
                    }
                    out.add(
                        CustomPreset(
                            id = o.getString("id"),
                            label = o.getString("label"),
                            values = axesMap,
                            fontScalePct = o.optDouble("fontScalePct", 100.0).toFloat(),
                            lineHeightPct = o.optDouble("lineHeightPct", 100.0).toFloat(),
                            extraTracking = o.optDouble("extraTracking", 0.0).toFloat(),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
                out.sortedByDescending { it.createdAt }
            }.getOrDefault(emptyList())
        }

    suspend fun saveCustomPreset(
        context: Context,
        label: String,
        axisValues: Map<String, Float>,
        fontScalePct: Float,
        lineHeightPct: Float,
        extraTracking: Float
    ): List<CustomPreset> = withContext(Dispatchers.IO) {
        val clean = label.trim().ifEmpty { "My Preset" }
        val preset = CustomPreset(
            id = UUID.randomUUID().toString().take(10),
            label = clean,
            values = axisValues,
            fontScalePct = fontScalePct,
            lineHeightPct = lineHeightPct,
            extraTracking = extraTracking,
            createdAt = System.currentTimeMillis()
        )
        val existing = loadCustomPresets(context).filterNot {
            it.label.equals(clean, ignoreCase = true)
        }
        val updated = listOf(preset) + existing
        writeCustomPresetsIndex(context, updated)
        updated
    }

    suspend fun deleteCustomPreset(context: Context, presetId: String): List<CustomPreset> =
        withContext(Dispatchers.IO) {
            val remaining = loadCustomPresets(context).filterNot { it.id == presetId }
            writeCustomPresetsIndex(context, remaining)
            remaining
        }

    private fun writeCustomPresetsIndex(context: Context, list: List<CustomPreset>) {
        val arr = JSONArray()
        list.forEach { p ->
            val valsObj = JSONObject()
            p.values.forEach { (k, v) -> valsObj.put(k, v.toDouble()) }
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("label", p.label)
                    put("values", valsObj)
                    put("fontScalePct", p.fontScalePct.toDouble())
                    put("lineHeightPct", p.lineHeightPct.toDouble())
                    put("extraTracking", p.extraTracking.toDouble())
                    put("createdAt", p.createdAt)
                }
            )
        }
        customPresetsFile(context).writeText(arr.toString(2))
    }

    // ------------------------------------------------------------------------
    // Available Local Fonts
    // ------------------------------------------------------------------------
    suspend fun loadAvailableFonts(context: Context): List<AvailableFontEntry> =
        withContext(Dispatchers.IO) {
            val file = availableIndexFile(context)
            if (!file.exists()) return@withContext emptyList()
            runCatching {
                val arr = JSONArray(file.readText())
                val out = mutableListOf<AvailableFontEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val path = o.getString("filePath")
                    if (!File(path).exists()) continue
                    out.add(
                        AvailableFontEntry(
                            id = o.getString("id"),
                            displayName = o.getString("displayName"),
                            fileName = o.getString("fileName"),
                            filePath = path,
                            addedAt = o.optLong("addedAt", System.currentTimeMillis())
                        )
                    )
                }
                out.sortedByDescending { it.addedAt }
            }.getOrDefault(emptyList())
        }

    suspend fun importSingleFontUri(context: Context, uri: Uri): Result<AvailableFontEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = resolveFileName(context, uri) ?: "font_${System.currentTimeMillis()}.ttf"
                val lower = fileName.lowercase(Locale.US)
                if (!lower.endsWith(".ttf") && !lower.endsWith(".otf")) {
                    error("Please select a .ttf or .otf font file.")
                }
                val ext = lower.substringAfterLast('.')
                val stem = fileName.substringBeforeLast('.')
                val id = UUID.randomUUID().toString().take(12)
                val dest = File(availableDir(context), "${id}_${sanitizeFileName(stem)}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Could not read selected font file.")

                val entry = AvailableFontEntry(
                    id = id,
                    displayName = prettyFontName(stem),
                    fileName = fileName,
                    filePath = dest.absolutePath,
                    addedAt = System.currentTimeMillis()
                )
                val existing = loadAvailableFonts(context).filterNot {
                    it.fileName.equals(fileName, ignoreCase = true)
                }
                writeAvailableIndex(context, listOf(entry) + existing)
                entry
            }
        }

    suspend fun importFolderTreeUri(context: Context, treeUri: Uri): Result<List<AvailableFontEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
                    ?: error("Could not access selected folder.")
                val fontDocs = mutableListOf<DocumentFile>()
                collectFontDocuments(rootDoc, fontDocs)
                if (fontDocs.isEmpty()) {
                    error("No .ttf or .otf files found in that folder.")
                }

                val existing = loadAvailableFonts(context).toMutableList()
                val added = mutableListOf<AvailableFontEntry>()

                for (doc in fontDocs) {
                    val fileName = doc.name ?: continue
                    val lower = fileName.lowercase(Locale.US)
                    val ext = lower.substringAfterLast('.')
                    val stem = fileName.substringBeforeLast('.')
                    val id = UUID.randomUUID().toString().take(12)
                    val dest = File(availableDir(context), "${id}_${sanitizeFileName(stem)}.$ext")

                    runCatching {
                        context.contentResolver.openInputStream(doc.uri)?.use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        }
                    }.onSuccess {
                        if (dest.exists() && dest.length() > 0) {
                            val entry = AvailableFontEntry(
                                id = id,
                                displayName = prettyFontName(stem),
                                fileName = fileName,
                                filePath = dest.absolutePath,
                                addedAt = System.currentTimeMillis()
                            )
                            existing.removeAll { it.fileName.equals(fileName, ignoreCase = true) }
                            existing.add(0, entry)
                            added.add(entry)
                        }
                    }
                }

                writeAvailableIndex(context, existing)
                added
            }
        }

    suspend fun deleteAvailableFont(context: Context, entry: AvailableFontEntry): List<AvailableFontEntry> =
        withContext(Dispatchers.IO) {
            runCatching { File(entry.filePath).delete() }
            val remaining = loadAvailableFonts(context).filterNot { it.id == entry.id }
            writeAvailableIndex(context, remaining)
            remaining
        }

    private fun collectFontDocuments(dir: DocumentFile, out: MutableList<DocumentFile>) {
        for (child in dir.listFiles()) {
            if (child.isDirectory) {
                collectFontDocuments(child, out)
            } else {
                val name = child.name?.lowercase(Locale.US) ?: continue
                if (name.endsWith(".ttf") || name.endsWith(".otf")) {
                    out.add(child)
                }
            }
        }
    }

    private fun writeAvailableIndex(context: Context, list: List<AvailableFontEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("displayName", e.displayName)
                    put("fileName", e.fileName)
                    put("filePath", e.filePath)
                    put("addedAt", e.addedAt)
                }
            )
        }
        availableIndexFile(context).writeText(arr.toString(2))
    }

    private fun resolveFileName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun sanitizeFileName(stem: String): String =
        stem.replace(Regex("[^A-Za-z0-9._-]"), "_").take(36).ifEmpty { "font" }

    private fun prettyFontName(stem: String): String =
        stem.replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifEmpty { stem }
}
