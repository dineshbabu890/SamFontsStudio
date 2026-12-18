package com.dinesh.samfonts.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dinesh.samfonts.engine.FlipFontApkBuilder
import com.dinesh.samfonts.engine.FontInstaller
import com.dinesh.samfonts.engine.PythonFontBridge
import com.dinesh.samfonts.engine.RootOneUiFontApplier
import com.dinesh.samfonts.model.DefaultStylePresets
import com.dinesh.samfonts.model.ExportMode
import com.dinesh.samfonts.model.FontMetadata
import com.dinesh.samfonts.model.StylePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class StudioUiState(
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val hasRoot: Boolean = false,
    val activeFontFile: File? = null,
    val metadata: FontMetadata? = null,
    val axisValues: Map<String, Float> = emptyMap(),
    val selectedPreset: String? = null,
    val previewSampleText: String = "Dinesh Babu Nirvana",
    val exportMode: ExportMode = ExportMode.RECALIBRATED_VARIABLE,
    val customExportName: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    fun buildVariationSettings(): String {
        val meta = metadata ?: return ""
        return meta.axes.joinToString(", ") { axis ->
            val v = axisValues[axis.tag] ?: axis.defaultValue
            val formatted = if (axis.max - axis.min <= 2f) {
                String.format(Locale.US, "%.2f", v)
            } else {
                String.format(Locale.US, "%.0f", v)
            }
            "'${axis.tag}' $formatted"
        }
    }

    fun buildCssSnippet(): String {
        val settings = buildVariationSettings()
        val family = metadata?.familyName ?: "CustomFont"
        return "font-family: '$family', sans-serif;\nfont-variation-settings: $settings;"
    }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val presets: List<StylePreset> = DefaultStylePresets.presets

    init {
        viewModelScope.launch {
            val rootAvailable = RootOneUiFontApplier.hasRoot()
            _uiState.update { it.copy(hasRoot = rootAvailable) }
        }
    }

    fun importFontFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Reading font file...",
                    errorMessage = null,
                    statusMessage = null
                )
            }

            val context = getApplication<Application>()
            val copyResult = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = resolveFileName(context, uri) ?: "imported_font.ttf"
                    val ext = fileName.substringAfterLast('.', "ttf").lowercase(Locale.US)
                    val workDir = File(context.filesDir, "fonts").apply { mkdirs() }
                    val rawFile = File(workDir, "source_input.$ext")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        rawFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Unable to open selected font file")
                    rawFile
                }
            }

            val rawFile = copyResult.getOrElse { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Import failed")
                }
                return@launch
            }

            val inspectResult = PythonFontBridge.inspectFont(rawFile)
            val inspected = inspectResult.getOrElse { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Invalid font file")
                }
                return@launch
            }

            if (inspected.isVariable && inspected.axes.isNotEmpty()) {
                val defaults = inspected.axes.associate { it.tag to it.defaultValue }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        activeFontFile = rawFile,
                        metadata = inspected,
                        axisValues = defaults,
                        selectedPreset = null,
                        customExportName = "${inspected.familyName} Custom",
                        statusMessage = "Loaded native variable font (${inspected.axes.size} axes)"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        loadingMessage = "Static font detected (${inspected.glyphCount} glyphs). Synthesizing 6-axis Dynamic Variable Font..."
                    )
                }
                val vfFile = File(rawFile.parentFile, "synthesized_vf.ttf")
                val synthResult = PythonFontBridge.convertStaticToVariable(rawFile, vfFile)
                synthResult.fold(
                    onSuccess = { vfMeta ->
                        val defaults = vfMeta.axes.associate { it.tag to it.defaultValue }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                activeFontFile = vfFile,
                                metadata = vfMeta,
                                axisValues = defaults,
                                selectedPreset = null,
                                customExportName = "${vfMeta.familyName} Flex",
                                statusMessage = "Synthesized 6-axis Dynamic Variable Font from static source!"
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Variable font synthesis failed"
                            )
                        }
                    }
                )
            }
        }
    }

    fun updateAxis(tag: String, value: Float) {
        _uiState.update { state ->
            state.copy(
                axisValues = state.axisValues + (tag to value),
                selectedPreset = null
            )
        }
    }

    fun applyPreset(preset: StylePreset) {
        _uiState.update { state ->
            val meta = state.metadata ?: return@update state
            val next = state.axisValues.toMutableMap()
            for (axis in meta.axes) {
                val presetVal = preset.values[axis.tag]
                if (presetVal != null) {
                    next[axis.tag] = presetVal.coerceIn(axis.min, axis.max)
                }
            }
            state.copy(axisValues = next, selectedPreset = preset.label)
        }
    }

    fun resetAxes() {
        _uiState.update { state ->
            val meta = state.metadata ?: return@update state
            state.copy(
                axisValues = meta.axes.associate { it.tag to it.defaultValue },
                selectedPreset = null
            )
        }
    }

    fun updatePreviewText(text: String) {
        _uiState.update { it.copy(previewSampleText = text) }
    }

    fun updateExportMode(mode: ExportMode) {
        _uiState.update { it.copy(exportMode = mode) }
    }

    fun updateCustomExportName(name: String) {
        _uiState.update { it.copy(customExportName = name) }
    }

    fun copyCssToClipboard() {
        val context = getApplication<Application>()
        val css = _uiState.value.buildCssSnippet()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("SamFonts CSS", css))
        _uiState.update { it.copy(statusMessage = "Copied CSS font-variation-settings to clipboard") }
    }

    /**
     * Primary One UI 9 Root apply flow (matches SamFonts 4.3.4):
     * 1. Bakes Regular (DroidSans.ttf) & Bold (DroidSans-Bold.ttf)
     * 2. Installs FlipFont APK via root, writes /data/app_fonts/0/<slug>/ + sans.loc
     * 3. Updates Settings.Global flip_font_style / font_style_index for instant live refresh
     */
    fun applySystemWideRoot() {
        val state = _uiState.value
        val vfFile = state.activeFontFile ?: return
        val exportName = state.customExportName.ifBlank { state.metadata?.familyName ?: "SamFonts Custom" }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Baking Regular & Bold fonts and applying system-wide via Root...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val context = getApplication<Application>()
            val regFile = File(context.cacheDir, "DroidSans.ttf")
            val boldFile = File(context.cacheDir, "DroidSans-Bold.ttf")

            val pairResult = PythonFontBridge.exportOneUiPair(
                variableFontFile = vfFile,
                regularOut = regFile,
                boldOut = boldFile,
                axisValues = state.axisValues,
                mode = state.exportMode,
                fontName = exportName
            )
            val (reg, bold) = pairResult.getOrElse { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                return@launch
            }

            val applyResult = RootOneUiFontApplier.applySystemWideRoot(
                context = context,
                regularTtf = reg,
                boldTtf = bold,
                displayName = exportName
            )
            applyResult.fold(
                onSuccess = { msg ->
                    _uiState.update { it.copy(isLoading = false, hasRoot = true, statusMessage = msg) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun resetSystemFontRoot() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Resetting One UI to default system font...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val res = RootOneUiFontApplier.resetToDefaultRoot(getApplication())
            res.fold(
                onSuccess = { msg ->
                    _uiState.update { it.copy(isLoading = false, statusMessage = msg) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun exportTtfToDownloads() {
        val state = _uiState.value
        val vfFile = state.activeFontFile ?: return
        val exportName = state.customExportName.ifBlank { state.metadata?.familyName ?: "SamFonts Custom" }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Baking customized font...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val context = getApplication<Application>()
            val tempOut = File(context.cacheDir, "exported_custom.ttf")
            val baked = PythonFontBridge.exportCustomizedFont(
                variableFontFile = vfFile,
                outputFile = tempOut,
                axisValues = state.axisValues,
                mode = state.exportMode,
                fontName = exportName
            )
            baked.fold(
                onSuccess = { ttf ->
                    val saved = FontInstaller.saveTtfToDownloads(context, ttf, exportName)
                    saved.fold(
                        onSuccess = { path ->
                            _uiState.update { it.copy(isLoading = false, statusMessage = "Saved to $path") }
                        },
                        onFailure = { err ->
                            _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                        }
                    )
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun buildAndInstallFlipFontApkOnly() {
        val state = _uiState.value
        val vfFile = state.activeFontFile ?: return
        val exportName = state.customExportName.ifBlank { state.metadata?.familyName ?: "SamFonts Custom" }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Compiling & signing Samsung FlipFont APK...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val context = getApplication<Application>()
            val regFile = File(context.cacheDir, "DroidSans.ttf")
            val boldFile = File(context.cacheDir, "DroidSans-Bold.ttf")

            val pairResult = PythonFontBridge.exportOneUiPair(
                variableFontFile = vfFile,
                regularOut = regFile,
                boldOut = boldFile,
                axisValues = state.axisValues,
                mode = state.exportMode,
                fontName = exportName
            )
            val (reg, bold) = pairResult.getOrElse { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                return@launch
            }

            val apkResult = FlipFontApkBuilder.buildSignedFlipFontApk(context, reg, bold, exportName)
            val built = apkResult.getOrElse { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                return@launch
            }

            val installResult = FontInstaller.installFlipFontApk(context, built.apkFile)
            installResult.fold(
                onSuccess = { msg ->
                    _uiState.update { it.copy(isLoading = false, statusMessage = msg) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun openSamsungFontSettings() {
        FontInstaller.openSamsungFontSettings(getApplication())
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun resolveFileName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment
    }
}
