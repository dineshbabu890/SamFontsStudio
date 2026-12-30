package com.dinesh.samfonts.engine

import com.chaquo.python.Python
import com.dinesh.samfonts.model.ExportMode
import com.dinesh.samfonts.model.FontAxis
import com.dinesh.samfonts.model.FontMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

object PythonFontBridge {

    private fun engineModule() = Python.getInstance().getModule("font_engine")

    suspend fun inspectFont(fontFile: File): Result<FontMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = engineModule().callAttr("inspect_font", fontFile.absolutePath).toString()
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                error(obj.optString("error", "Failed to inspect font"))
            }
            parseMetadata(obj, wasSynthesized = false)
        }
    }

    suspend fun convertStaticToVariable(inputFile: File, outputFile: File): Result<FontMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = engineModule()
                    .callAttr("convert_static_to_variable", inputFile.absolutePath, outputFile.absolutePath)
                    .toString()
                val obj = JSONObject(raw)
                if (!obj.optBoolean("ok", false)) {
                    error(obj.optString("error", "Failed to synthesize variable font"))
                }
                val synthesized = obj.optBoolean("synthesized", true)
                val cmapFixed = obj.optBoolean("cmapFixed", false)
                val inspectedRaw = engineModule().callAttr("inspect_font", outputFile.absolutePath).toString()
                val inspected = JSONObject(inspectedRaw)
                if (!inspected.optBoolean("ok", false)) {
                    error(inspected.optString("error", "Synthesized font verification failed"))
                }
                parseMetadata(inspected, wasSynthesized = synthesized, cmapFixedOverride = cmapFixed)
            }
        }

    suspend fun exportCustomizedFont(
        variableFontFile: File,
        outputFile: File,
        axisValues: Map<String, Float>,
        mode: ExportMode,
        fontName: String,
        fontScalePct: Float = 100f,
        lineHeightPct: Float = 100f,
        extraTracking: Float = 0f
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonAxes = JSONObject()
            axisValues.forEach { (tag, value) -> jsonAxes.put(tag, value.toDouble()) }
            val raw = engineModule().callAttr(
                "export_customized_font",
                variableFontFile.absolutePath,
                outputFile.absolutePath,
                jsonAxes.toString(),
                mode.apiValue,
                fontName,
                fontScalePct.toDouble(),
                lineHeightPct.toDouble(),
                extraTracking.toDouble()
            ).toString()
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                error(obj.optString("error", "Failed to export customized font"))
            }
            outputFile
        }
    }

    suspend fun exportOneUiPair(
        variableFontFile: File,
        regularOut: File,
        boldOut: File,
        axisValues: Map<String, Float>,
        mode: ExportMode,
        fontName: String,
        boldWeight: Float = -1f,
        fontScalePct: Float = 100f,
        lineHeightPct: Float = 100f,
        extraTracking: Float = 0f
    ): Result<Pair<File, File>> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonAxes = JSONObject()
            axisValues.forEach { (tag, value) -> jsonAxes.put(tag, value.toDouble()) }
            val raw = engineModule().callAttr(
                "export_oneui_pair",
                variableFontFile.absolutePath,
                regularOut.absolutePath,
                boldOut.absolutePath,
                jsonAxes.toString(),
                mode.apiValue,
                fontName,
                boldWeight.toDouble(),
                fontScalePct.toDouble(),
                lineHeightPct.toDouble(),
                extraTracking.toDouble()
            ).toString()
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                error(obj.optString("error", "Failed to export One UI Regular/Bold pair"))
            }
            regularOut to boldOut
        }
    }

    suspend fun analyzeCoverage(fontFile: File): Result<com.dinesh.samfonts.model.FontCoverage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = engineModule().callAttr("analyze_coverage", fontFile.absolutePath).toString()
                val obj = JSONObject(raw)
                if (!obj.optBoolean("ok", false)) {
                    error(obj.optString("error", "Failed to analyze coverage"))
                }
                com.dinesh.samfonts.model.FontCoverage(
                    hasBasicLatin = obj.optBoolean("hasBasicLatin", true),
                    hasExtendedLatin = obj.optBoolean("hasExtendedLatin", false),
                    hasDigits = obj.optBoolean("hasDigits", true),
                    hasRupee = obj.optBoolean("hasRupee", false),
                    hasCurrency = obj.optBoolean("hasCurrency", false),
                    hasDevanagari = obj.optBoolean("hasDevanagari", false),
                    hasTamil = obj.optBoolean("hasTamil", false),
                    hasTelugu = obj.optBoolean("hasTelugu", false),
                    hasTabularNums = obj.optBoolean("hasTabularNums", false),
                    missingAsciiCount = obj.optInt("missingAsciiCount", 0)
                )
            }
        }

    private fun parseMetadata(
        obj: JSONObject,
        wasSynthesized: Boolean,
        cmapFixedOverride: Boolean = false
    ): FontMetadata {
        val axesArr = obj.optJSONArray("axes")
        val axes = mutableListOf<FontAxis>()
        if (axesArr != null) {
            for (i in 0 until axesArr.length()) {
                val a = axesArr.getJSONObject(i)
                axes.add(
                    FontAxis(
                        tag = a.getString("tag"),
                        name = a.optString("name", a.getString("tag")),
                        min = a.getDouble("min").toFloat(),
                        defaultValue = a.getDouble("default").toFloat(),
                        max = a.getDouble("max").toFloat()
                    )
                )
            }
        }
        return FontMetadata(
            familyName = obj.optString("familyName", "Custom Font"),
            subfamily = obj.optString("subfamily", "Regular"),
            glyphCount = obj.optInt("glyphCount", 0),
            isVariable = obj.optBoolean("isVariable", false),
            wasSynthesized = wasSynthesized,
            cmapFixed = cmapFixedOverride || obj.optBoolean("cmapFixed", false),
            axes = axes
        )
    }
}
