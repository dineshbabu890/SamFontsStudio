package com.dinesh.samfonts.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dinesh.samfonts.engine.ActiveSystemFont
import com.dinesh.samfonts.engine.FlipFontApkBuilder
import com.dinesh.samfonts.engine.FontInstaller
import com.dinesh.samfonts.engine.FontLibraryStore
import com.dinesh.samfonts.engine.PythonFontBridge
import com.dinesh.samfonts.engine.RootOneUiFontApplier
import com.dinesh.samfonts.model.AppTab
import com.dinesh.samfonts.model.AvailableFontEntry
import com.dinesh.samfonts.model.CustomPreset
import com.dinesh.samfonts.model.DefaultStylePresets
import com.dinesh.samfonts.model.ExportMode
import com.dinesh.samfonts.model.FontMetadata
import com.dinesh.samfonts.model.InstalledFontEntry
import com.dinesh.samfonts.model.PreviewMode
import com.dinesh.samfonts.model.StylePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class StudioUiState(
    val selectedTab: AppTab = AppTab.INSTALLED,
    val isSearchVisible: Boolean = false,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val hasRoot: Boolean = false,
    val activeSystemFont: ActiveSystemFont = ActiveSystemFont("Default", true, null),
    val installedFonts: List<InstalledFontEntry> = emptyList(),
    val availableFonts: List<AvailableFontEntry> = emptyList(),
    val customPresets: List<CustomPreset> = emptyList(),
    // Active Studio state
    val activeFontFile: File? = null,
    val metadata: FontMetadata? = null,
    val axisValues: Map<String, Float> = emptyMap(),
    val selectedPreset: String? = null,
    val previewMode: PreviewMode = PreviewMode.PLAYGROUND,
    val previewSampleText: String = "Dinesh Babu Nirvana",
    // Universal typography tuning (applies to both static-synthesized and native variable fonts)
    val fontScalePct: Float = 100f,
    val lineHeightPct: Float = 100f,
    val extraTracking: Float = 0f,
    // Apply sheet options
    val exportMode: ExportMode = ExportMode.BAKED_STATIC,
    val customBoldWeight: Float = 660f,
    val boldWeightManuallySet: Boolean = false,
    val restartUserAppsAfterApply: Boolean = false,
    val restartOneUiHomeAfterApply: Boolean = false,
    val customExportName: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    fun buildVariationSettings(overrides: Map<String, Float> = emptyMap()): String {
        val meta = metadata ?: return ""
        return meta.axes.joinToString(", ") { axis ->
            val v = (overrides[axis.tag] ?: axisValues[axis.tag] ?: axis.defaultValue)
                .coerceIn(axis.min, axis.max)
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
        return buildString {
            append("font-family: '$family', sans-serif;\n")
            append("font-variation-settings: $settings;")
            if (kotlin.math.abs(fontScalePct - 100f) >= 0.5f) {
                append("\nfont-size: ${String.format(Locale.US, "%.0f", fontScalePct)}%;")
            }
            if (kotlin.math.abs(lineHeightPct - 100f) >= 0.5f) {
                append("\nline-height: ${String.format(Locale.US, "%.2f", lineHeightPct / 100f)};")
            }
            if (kotlin.math.abs(extraTracking) >= 0.5f) {
                append("\nletter-spacing: ${String.format(Locale.US, "%.3fem", extraTracking / 1000f)};")
            }
        }
    }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val presets: List<StylePreset> = DefaultStylePresets.presets

    init {
        refreshAllLibraries()
    }

    fun refreshAllLibraries() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val rootAvailable = RootOneUiFontApplier.hasRoot()
            val activeFont = if (rootAvailable) {
                RootOneUiFontApplier.readActiveSystemFont()
            } else {
                ActiveSystemFont("Default", true, null)
            }
            val installed = FontLibraryStore.loadInstalledFonts(ctx)
            val available = FontLibraryStore.loadAvailableFonts(ctx)
            val savedPresets = FontLibraryStore.loadCustomPresets(ctx)
            _uiState.update {
                it.copy(
                    hasRoot = rootAvailable,
                    activeSystemFont = activeFont,
                    installedFonts = installed,
                    availableFonts = available,
                    customPresets = savedPresets
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab, isSearchVisible = false, searchQuery = "") }
        if (tab == AppTab.INSTALLED) {
            refreshAllLibraries()
        }
    }

    fun toggleSearch() {
        _uiState.update {
            val next = !it.isSearchVisible
            it.copy(isSearchVisible = next, searchQuery = if (next) it.searchQuery else "")
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setPreviewMode(mode: PreviewMode) {
        _uiState.update { it.copy(previewMode = mode) }
    }

    fun updateFontScalePct(pct: Float) {
        _uiState.update {
            it.copy(
                fontScalePct = pct.coerceIn(85f, 115f),
                selectedPreset = null
            )
        }
    }

    fun updateLineHeightPct(pct: Float) {
        _uiState.update {
            it.copy(
                lineHeightPct = pct.coerceIn(80f, 140f),
                selectedPreset = null
            )
        }
    }

    fun updateExtraTracking(tracking: Float) {
        _uiState.update {
            it.copy(
                extraTracking = tracking.coerceIn(-60f, 120f),
                selectedPreset = null
            )
        }
    }

    fun updateCustomBoldWeight(weight: Float) {
        _uiState.update { state ->
            val wghtAxis = state.metadata?.axes?.firstOrNull { it.tag == "wght" }
            val minW = wghtAxis?.min ?: 100f
            val maxW = wghtAxis?.max ?: 900f
            state.copy(
                customBoldWeight = weight.coerceIn(minW, maxW),
                boldWeightManuallySet = true
            )
        }
    }

    fun matchBoldToRegular() {
        _uiState.update { state ->
            val wghtAxis = state.metadata?.axes?.firstOrNull { it.tag == "wght" }
            val regW = state.axisValues["wght"] ?: wghtAxis?.defaultValue ?: 400f
            state.copy(
                customBoldWeight = regW,
                boldWeightManuallySet = true
            )
        }
    }

    fun setRestartUserAppsAfterApply(enabled: Boolean) {
        _uiState.update { it.copy(restartUserAppsAfterApply = enabled) }
    }

    fun setRestartOneUiHomeAfterApply(enabled: Boolean) {
        _uiState.update { it.copy(restartOneUiHomeAfterApply = enabled) }
    }

    fun saveCurrentAsCustomPreset(label: String) {
        val state = _uiState.value
        if (state.metadata == null) return
        viewModelScope.launch {
            val updated = FontLibraryStore.saveCustomPreset(
                context = getApplication(),
                label = label,
                axisValues = state.axisValues,
                fontScalePct = state.fontScalePct,
                lineHeightPct = state.lineHeightPct,
                extraTracking = state.extraTracking
            )
            _uiState.update {
                it.copy(
                    customPresets = updated,
                    selectedPreset = label.trim().ifEmpty { "My Preset" },
                    statusMessage = "Saved preset \"${label.trim().ifEmpty { "My Preset" }}\""
                )
            }
        }
    }

    fun applyCustomPreset(preset: CustomPreset) {
        _uiState.update { state ->
            val meta = state.metadata ?: return@update state
            val next = state.axisValues.toMutableMap()
            for (axis in meta.axes) {
                val presetVal = preset.values[axis.tag]
                if (presetVal != null) {
                    next[axis.tag] = presetVal.coerceIn(axis.min, axis.max)
                }
            }
            val wghtAxis = meta.axes.firstOrNull { it.tag == "wght" }
            val nextBold = if (!state.boldWeightManuallySet && wghtAxis != null) {
                val regW = next["wght"] ?: wghtAxis.defaultValue
                (regW + 260f).coerceIn(wghtAxis.min, wghtAxis.max)
            } else {
                state.customBoldWeight
            }
            state.copy(
                axisValues = next,
                fontScalePct = preset.fontScalePct.coerceIn(85f, 115f),
                lineHeightPct = preset.lineHeightPct.coerceIn(80f, 140f),
                extraTracking = preset.extraTracking.coerceIn(-60f, 120f),
                customBoldWeight = nextBold,
                selectedPreset = preset.label
            )
        }
    }

    fun deleteCustomPreset(preset: CustomPreset) {
        viewModelScope.launch {
            val remaining = FontLibraryStore.deleteCustomPreset(getApplication(), preset.id)
            _uiState.update {
                it.copy(
                    customPresets = remaining,
                    selectedPreset = if (it.selectedPreset == preset.label) null else it.selectedPreset,
                    statusMessage = "Deleted preset \"${preset.label}\""
                )
            }
        }
    }

    /**
     * Adds a single .ttf/.otf from storage into Available and immediately opens it in Studio.
     */
    fun addSingleFontFromStorage(uri: Uri, openInStudio: Boolean = true) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Importing font...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val ctx = getApplication<Application>()
            val result = FontLibraryStore.importSingleFontUri(ctx, uri)
            result.fold(
                onSuccess = { entry ->
                    val updatedList = FontLibraryStore.loadAvailableFonts(ctx)
                    _uiState.update { it.copy(availableFonts = updatedList) }
                    if (openInStudio) {
                        loadFontFileIntoStudio(File(entry.filePath), entry.displayName, null)
                    } else {
                        _uiState.update {
                            it.copy(isLoading = false, statusMessage = "Added ${entry.displayName}")
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Import failed")
                    }
                }
            )
        }
    }

    /**
     * Batch-imports all .ttf/.otf files from a user-selected folder into Available.
     */
    fun addFontsFromFolder(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Scanning folder for .ttf / .otf fonts...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val ctx = getApplication<Application>()
            val result = FontLibraryStore.importFolderTreeUri(ctx, treeUri)
            result.fold(
                onSuccess = { added ->
                    val updatedList = FontLibraryStore.loadAvailableFonts(ctx)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            availableFonts = updatedList,
                            statusMessage = "Loaded ${added.size} font(s) into Available"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Folder scan failed")
                    }
                }
            )
        }
    }

    fun openAvailableFontInStudio(entry: AvailableFontEntry) {
        viewModelScope.launch {
            loadFontFileIntoStudio(File(entry.filePath), entry.displayName, null)
        }
    }

    fun deleteAvailableFont(entry: AvailableFontEntry) {
        viewModelScope.launch {
            val remaining = FontLibraryStore.deleteAvailableFont(getApplication(), entry)
            _uiState.update {
                it.copy(availableFonts = remaining, statusMessage = "Removed ${entry.displayName}")
            }
        }
    }

    /**
     * Re-applies a previously customized font from the Installed tab immediately via Root.
     */
    fun applyInstalledFontNow(
        entry: InstalledFontEntry,
        restartUserApps: Boolean = false,
        restartOneUiHome: Boolean = false
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Applying ${entry.displayName} system-wide...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val ctx = getApplication<Application>()
            val reg = File(entry.regularPath)
            val bold = File(entry.boldPath).takeIf { it.exists() } ?: reg
            val res = RootOneUiFontApplier.applySystemWideRoot(
                context = ctx,
                regularTtf = reg,
                boldTtf = bold,
                displayName = entry.displayName,
                restartUserApps = restartUserApps,
                restartOneUiHome = restartOneUiHome
            )
            res.fold(
                onSuccess = { msg ->
                    val active = RootOneUiFontApplier.readActiveSystemFont()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            hasRoot = true,
                            activeSystemFont = active,
                            statusMessage = msg
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                }
            )
        }
    }

    /**
     * Re-opens a previously customized font in Studio with its saved variable source, axis sliders & tuning.
     */
    fun editInstalledFontInStudio(entry: InstalledFontEntry) {
        viewModelScope.launch {
            val vfFile = entry.sourceVfPath?.let { File(it) }?.takeIf { it.exists() }
                ?: File(entry.regularPath)
            loadFontFileIntoStudio(
                rawFile = vfFile,
                suggestedExportName = entry.displayName,
                savedAxisValues = entry.axisValues.ifEmpty { null },
                savedFontScalePct = entry.fontScalePct,
                savedLineHeightPct = entry.lineHeightPct,
                savedExtraTracking = entry.extraTracking,
                savedBoldWeight = entry.boldWeight
            )
        }
    }

    fun deleteInstalledFont(entry: InstalledFontEntry) {
        viewModelScope.launch {
            val remaining = FontLibraryStore.deleteInstalledFont(getApplication(), entry)
            _uiState.update {
                it.copy(installedFonts = remaining, statusMessage = "Deleted ${entry.displayName}")
            }
        }
    }

    private suspend fun loadFontFileIntoStudio(
        rawFile: File,
        suggestedExportName: String?,
        savedAxisValues: Map<String, Float>?,
        savedFontScalePct: Float = 100f,
        savedLineHeightPct: Float = 100f,
        savedExtraTracking: Float = 0f,
        savedBoldWeight: Float = -1f
    ) {
        _uiState.update {
            it.copy(
                isLoading = true,
                loadingMessage = "Inspecting font...",
                errorMessage = null,
                statusMessage = null
            )
        }

        val inspectResult = PythonFontBridge.inspectFont(rawFile)
        val inspected = inspectResult.getOrElse { err ->
            _uiState.update {
                it.copy(isLoading = false, errorMessage = err.message ?: "Invalid font file")
            }
            return
        }

        if (inspected.isVariable && inspected.axes.isNotEmpty()) {
            val initialValues = inspected.axes.associate { axis ->
                val saved = savedAxisValues?.get(axis.tag)?.coerceIn(axis.min, axis.max)
                axis.tag to (saved ?: axis.defaultValue)
            }
            val wghtAxis = inspected.axes.firstOrNull { it.tag == "wght" }
            val regW = initialValues["wght"] ?: wghtAxis?.defaultValue ?: 400f
            val initBold = if (savedBoldWeight > 0f && wghtAxis != null) {
                savedBoldWeight.coerceIn(wghtAxis.min, wghtAxis.max)
            } else if (wghtAxis != null) {
                (regW + 260f).coerceIn(wghtAxis.min, wghtAxis.max)
            } else {
                700f
            }
            _uiState.update {
                it.copy(
                    selectedTab = AppTab.STUDIO,
                    isLoading = false,
                    activeFontFile = rawFile,
                    metadata = inspected,
                    axisValues = initialValues,
                    fontScalePct = savedFontScalePct.coerceIn(85f, 115f),
                    lineHeightPct = savedLineHeightPct.coerceIn(80f, 140f),
                    extraTracking = savedExtraTracking.coerceIn(-60f, 120f),
                    customBoldWeight = initBold,
                    boldWeightManuallySet = savedBoldWeight > 0f,
                    selectedPreset = null,
                    customExportName = suggestedExportName ?: "${inspected.familyName} Custom",
                    statusMessage = "Loaded variable font (${inspected.axes.size} axes)"
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    loadingMessage = "Static font (${inspected.glyphCount} glyphs). Synthesizing 8-axis Dynamic Variable Font..."
                )
            }
            val ctx = getApplication<Application>()
            val workDir = File(ctx.filesDir, "fonts").apply { mkdirs() }
            val vfFile = File(workDir, "synthesized_vf.ttf")
            val synthResult = PythonFontBridge.convertStaticToVariable(rawFile, vfFile)
            synthResult.fold(
                onSuccess = { vfMeta ->
                    val initialValues = vfMeta.axes.associate { axis ->
                        val saved = savedAxisValues?.get(axis.tag)?.coerceIn(axis.min, axis.max)
                        axis.tag to (saved ?: axis.defaultValue)
                    }
                    val wghtAxis = vfMeta.axes.firstOrNull { it.tag == "wght" }
                    val regW = initialValues["wght"] ?: wghtAxis?.defaultValue ?: 400f
                    val initBold = if (savedBoldWeight > 0f && wghtAxis != null) {
                        savedBoldWeight.coerceIn(wghtAxis.min, wghtAxis.max)
                    } else if (wghtAxis != null) {
                        (regW + 260f).coerceIn(wghtAxis.min, wghtAxis.max)
                    } else {
                        700f
                    }
                    val finalMeta = vfMeta.copy(cmapFixed = inspected.cmapFixed || vfMeta.cmapFixed)
                    val cmapNote = if (finalMeta.cmapFixed) " (Unicode cmap auto-repaired)" else ""
                    _uiState.update {
                        it.copy(
                            selectedTab = AppTab.STUDIO,
                            isLoading = false,
                            activeFontFile = vfFile,
                            metadata = finalMeta,
                            axisValues = initialValues,
                            fontScalePct = savedFontScalePct.coerceIn(85f, 115f),
                            lineHeightPct = savedLineHeightPct.coerceIn(80f, 140f),
                            extraTracking = savedExtraTracking.coerceIn(-60f, 120f),
                            customBoldWeight = initBold,
                            boldWeightManuallySet = savedBoldWeight > 0f,
                            selectedPreset = null,
                            customExportName = suggestedExportName ?: "${vfMeta.familyName} Flex",
                            statusMessage = "Synthesized 8-axis Dynamic Variable Font$cmapNote!"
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

    fun updateAxis(tag: String, value: Float) {
        _uiState.update { state ->
            val nextAxes = state.axisValues + (tag to value)
            val nextBold = if (tag == "wght" && !state.boldWeightManuallySet) {
                val wghtAxis = state.metadata?.axes?.firstOrNull { it.tag == "wght" }
                val minW = wghtAxis?.min ?: 100f
                val maxW = wghtAxis?.max ?: 900f
                (value + 260f).coerceIn(minW, maxW)
            } else {
                state.customBoldWeight
            }
            state.copy(
                axisValues = nextAxes,
                customBoldWeight = nextBold,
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
            val wghtAxis = meta.axes.firstOrNull { it.tag == "wght" }
            val nextBold = if (!state.boldWeightManuallySet && wghtAxis != null) {
                val regW = next["wght"] ?: wghtAxis.defaultValue
                (regW + 260f).coerceIn(wghtAxis.min, wghtAxis.max)
            } else {
                state.customBoldWeight
            }
            state.copy(
                axisValues = next,
                customBoldWeight = nextBold,
                selectedPreset = preset.label
            )
        }
    }

    fun resetAxes() {
        _uiState.update { state ->
            val meta = state.metadata ?: return@update state
            val defaults = meta.axes.associate { it.tag to it.defaultValue }
            val wghtAxis = meta.axes.firstOrNull { it.tag == "wght" }
            val defaultBold = if (wghtAxis != null) {
                (wghtAxis.defaultValue + 260f).coerceIn(wghtAxis.min, wghtAxis.max)
            } else {
                700f
            }
            state.copy(
                axisValues = defaults,
                fontScalePct = 100f,
                lineHeightPct = 100f,
                extraTracking = 0f,
                customBoldWeight = defaultBold,
                boldWeightManuallySet = false,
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
        _uiState.update { it.copy(statusMessage = "Copied CSS font settings to clipboard") }
    }

    /**
     * Bakes Regular & Bold, saves to Installed library, and applies system-wide on One UI 9 via Root.
     */
    fun applySystemWideRoot() {
        val state = _uiState.value
        val vfFile = state.activeFontFile ?: return
        val exportName = state.customExportName.ifBlank { state.metadata?.familyName ?: "SamFonts Custom" }
        val effectiveBold = state.customBoldWeight

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Baking Regular & Bold fonts and applying system-wide via Root...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val ctx = getApplication<Application>()
            val regFile = File(ctx.cacheDir, "DroidSans.ttf")
            val boldFile = File(ctx.cacheDir, "DroidSans-Bold.ttf")

            val pairResult = PythonFontBridge.exportOneUiPair(
                variableFontFile = vfFile,
                regularOut = regFile,
                boldOut = boldFile,
                axisValues = state.axisValues,
                mode = state.exportMode,
                fontName = exportName,
                boldWeight = effectiveBold,
                fontScalePct = state.fontScalePct,
                lineHeightPct = state.lineHeightPct,
                extraTracking = state.extraTracking
            )
            val (reg, bold) = pairResult.getOrElse { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                return@launch
            }

            // Save to persistent Installed library so it always shows on the Installed tab
            FontLibraryStore.saveCustomizedFontToInstalled(
                context = ctx,
                displayName = exportName,
                regularSrc = reg,
                boldSrc = bold,
                sourceVfSrc = vfFile,
                axisValues = state.axisValues,
                fontScalePct = state.fontScalePct,
                lineHeightPct = state.lineHeightPct,
                extraTracking = state.extraTracking,
                boldWeight = effectiveBold
            )

            val applyResult = RootOneUiFontApplier.applySystemWideRoot(
                context = ctx,
                regularTtf = reg,
                boldTtf = bold,
                displayName = exportName,
                restartUserApps = state.restartUserAppsAfterApply,
                restartOneUiHome = state.restartOneUiHomeAfterApply
            )
            val updatedInstalled = FontLibraryStore.loadInstalledFonts(ctx)
            val active = RootOneUiFontApplier.readActiveSystemFont()

            applyResult.fold(
                onSuccess = { msg ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            hasRoot = true,
                            activeSystemFont = active,
                            installedFonts = updatedInstalled,
                            selectedTab = AppTab.INSTALLED,
                            statusMessage = msg
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            installedFonts = updatedInstalled,
                            errorMessage = err.message
                        )
                    }
                }
            )
        }
    }

    fun resetSystemFontRoot() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Resetting One UI to Default system font...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val ctx = getApplication<Application>()
            val res = RootOneUiFontApplier.resetToDefaultRoot(ctx)
            val active = RootOneUiFontApplier.readActiveSystemFont()
            res.fold(
                onSuccess = { msg ->
                    _uiState.update {
                        it.copy(isLoading = false, activeSystemFont = active, statusMessage = msg)
                    }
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
                fontName = exportName,
                fontScalePct = state.fontScalePct,
                lineHeightPct = state.lineHeightPct,
                extraTracking = state.extraTracking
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
        val effectiveBold = state.customBoldWeight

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
                fontName = exportName,
                boldWeight = effectiveBold,
                fontScalePct = state.fontScalePct,
                lineHeightPct = state.lineHeightPct,
                extraTracking = state.extraTracking
            )
            val (reg, bold) = pairResult.getOrElse { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                return@launch
            }

            FontLibraryStore.saveCustomizedFontToInstalled(
                context = context,
                displayName = exportName,
                regularSrc = reg,
                boldSrc = bold,
                sourceVfSrc = vfFile,
                axisValues = state.axisValues,
                fontScalePct = state.fontScalePct,
                lineHeightPct = state.lineHeightPct,
                extraTracking = state.extraTracking,
                boldWeight = effectiveBold
            )

            val apkResult = FlipFontApkBuilder.buildSignedFlipFontApk(context, reg, bold, exportName)
            val built = apkResult.getOrElse { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                return@launch
            }

            val updatedInstalled = FontLibraryStore.loadInstalledFonts(context)
            val installResult = FontInstaller.installFlipFontApk(context, built.apkFile)
            installResult.fold(
                onSuccess = { msg ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            installedFonts = updatedInstalled,
                            statusMessage = msg
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            installedFonts = updatedInstalled,
                            errorMessage = err.message
                        )
                    }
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
}
