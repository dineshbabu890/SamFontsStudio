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
import com.dinesh.samfonts.model.FontCoverage
import com.dinesh.samfonts.model.FontMetadata
import com.dinesh.samfonts.model.InstalledFontEntry
import com.dinesh.samfonts.model.LibraryFilter
import com.dinesh.samfonts.model.MockupWidthMode
import com.dinesh.samfonts.model.PreviewMode
import com.dinesh.samfonts.model.StudioControlTab
import com.dinesh.samfonts.model.StylePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest
import java.util.Locale

data class AxisSnapshot(
    val axisValues: Map<String, Float>,
    val fontScalePct: Float,
    val lineHeightPct: Float,
    val extraTracking: Float,
    val customBoldWeight: Float,
    val boldWeightManuallySet: Boolean
)

data class StudioUiState(
    val selectedTab: AppTab = AppTab.INSTALLED,
    val isSearchVisible: Boolean = false,
    val searchQuery: String = "",
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val hasRoot: Boolean = false,
    val activeSystemFont: ActiveSystemFont = ActiveSystemFont("Default", true, null),
    val installedFonts: List<InstalledFontEntry> = emptyList(),
    val availableFonts: List<AvailableFontEntry> = emptyList(),
    val customPresets: List<CustomPreset> = emptyList(),
    // Fold-safe modal/selection state
    val selectedInstalledId: String? = null,
    val showExportSheet: Boolean = false,
    // Active Studio state
    val activeFontFile: File? = null,
    val metadata: FontMetadata? = null,
    val coverage: FontCoverage? = null,
    val axisValues: Map<String, Float> = emptyMap(),
    val selectedPreset: String? = null,
    val previewMode: PreviewMode = PreviewMode.PLAYGROUND,
    val studioControlTab: StudioControlTab = StudioControlTab.PRESETS,
    val mockupWidthMode: MockupWidthMode = MockupWidthMode.COVER,
    val isComparingOriginal: Boolean = false,
    val previewSampleText: String = "Dinesh Babu Nirvana",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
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

    fun buildDefaultVariationSettings(): String {
        val meta = metadata ?: return ""
        return meta.axes.joinToString(", ") { axis ->
            val formatted = if (axis.max - axis.min <= 2f) {
                String.format(Locale.US, "%.2f", axis.defaultValue)
            } else {
                String.format(Locale.US, "%.0f", axis.defaultValue)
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

    private val undoStack = ArrayDeque<AxisSnapshot>()
    private val redoStack = ArrayDeque<AxisSnapshot>()
    private var lastUndoPushMs = 0L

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

    fun setStudioControlTab(tab: StudioControlTab) {
        _uiState.update { it.copy(studioControlTab = tab) }
    }

    fun setMockupWidthMode(mode: MockupWidthMode) {
        _uiState.update { it.copy(mockupWidthMode = mode) }
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun setComparingOriginal(comparing: Boolean) {
        _uiState.update { it.copy(isComparingOriginal = comparing) }
    }

    fun setShowExportSheet(visible: Boolean) {
        _uiState.update { it.copy(showExportSheet = visible) }
    }

    fun selectInstalledFont(entry: InstalledFontEntry?) {
        _uiState.update { it.copy(selectedInstalledId = entry?.id) }
    }

    fun toggleInstalledFavorite(entry: InstalledFontEntry) {
        viewModelScope.launch {
            val updated = FontLibraryStore.toggleInstalledFavorite(getApplication(), entry.id)
            _uiState.update {
                it.copy(
                    installedFonts = updated,
                    statusMessage = if (!entry.isFavorite) "Pinned ${entry.displayName}" else "Unpinned ${entry.displayName}"
                )
            }
        }
    }

    private fun currentSnapshot(state: StudioUiState): AxisSnapshot = AxisSnapshot(
        axisValues = state.axisValues,
        fontScalePct = state.fontScalePct,
        lineHeightPct = state.lineHeightPct,
        extraTracking = state.extraTracking,
        customBoldWeight = state.customBoldWeight,
        boldWeightManuallySet = state.boldWeightManuallySet
    )

    private fun pushUndoSnapshot(state: StudioUiState, force: Boolean = false) {
        if (state.metadata == null) return
        val now = System.currentTimeMillis()
        if (!force && now - lastUndoPushMs < 350L) return
        lastUndoPushMs = now
        val snap = currentSnapshot(state)
        if (undoStack.lastOrNull() == snap) return
        undoStack.addLast(snap)
        if (undoStack.size > 30) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo() {
        val state = _uiState.value
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(currentSnapshot(state))
        _uiState.update {
            it.copy(
                axisValues = prev.axisValues,
                fontScalePct = prev.fontScalePct,
                lineHeightPct = prev.lineHeightPct,
                extraTracking = prev.extraTracking,
                customBoldWeight = prev.customBoldWeight,
                boldWeightManuallySet = prev.boldWeightManuallySet,
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        val state = _uiState.value
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(currentSnapshot(state))
        _uiState.update {
            it.copy(
                axisValues = next.axisValues,
                fontScalePct = next.fontScalePct,
                lineHeightPct = next.lineHeightPct,
                extraTracking = next.extraTracking,
                customBoldWeight = next.customBoldWeight,
                boldWeightManuallySet = next.boldWeightManuallySet,
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    private fun clearUndoHistory() {
        undoStack.clear()
        redoStack.clear()
        lastUndoPushMs = 0L
    }

    fun updateFontScalePct(pct: Float) {
        _uiState.update {
            pushUndoSnapshot(it)
            it.copy(
                fontScalePct = pct.coerceIn(85f, 115f),
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun updateLineHeightPct(pct: Float) {
        _uiState.update {
            pushUndoSnapshot(it)
            it.copy(
                lineHeightPct = pct.coerceIn(80f, 140f),
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun updateExtraTracking(tracking: Float) {
        _uiState.update {
            pushUndoSnapshot(it)
            it.copy(
                extraTracking = tracking.coerceIn(-60f, 120f),
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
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
            clearUndoHistory()
            _uiState.update {
                it.copy(
                    selectedTab = AppTab.STUDIO,
                    isLoading = false,
                    activeFontFile = rawFile,
                    metadata = inspected,
                    coverage = null,
                    axisValues = initialValues,
                    fontScalePct = savedFontScalePct.coerceIn(85f, 115f),
                    lineHeightPct = savedLineHeightPct.coerceIn(80f, 140f),
                    extraTracking = savedExtraTracking.coerceIn(-60f, 120f),
                    customBoldWeight = initBold,
                    boldWeightManuallySet = savedBoldWeight > 0f,
                    selectedPreset = null,
                    isComparingOriginal = false,
                    canUndo = false,
                    canRedo = false,
                    customExportName = suggestedExportName ?: "${inspected.familyName} Custom",
                    statusMessage = "Loaded variable font (${inspected.axes.size} axes)"
                )
            }
            refreshCoverageInBackground(rawFile)
        } else {
            val ctx = getApplication<Application>()
            val workDir = File(ctx.filesDir, "fonts").apply { mkdirs() }
            val cacheHash = fileCacheKey(rawFile)
            val vfFile = File(workDir, "synth_${cacheHash}.ttf")

            val synthResult = if (vfFile.exists() && vfFile.length() > 1024L) {
                _uiState.update { it.copy(loadingMessage = "Opening cached 8-axis Variable Font...") }
                PythonFontBridge.inspectFont(vfFile).map {
                    it.copy(wasSynthesized = true, cmapFixed = inspected.cmapFixed || it.cmapFixed)
                }
            } else {
                _uiState.update {
                    it.copy(
                        loadingMessage = "Static font (${inspected.glyphCount} glyphs). Synthesizing 8-axis Dynamic Variable Font..."
                    )
                }
                PythonFontBridge.convertStaticToVariable(rawFile, vfFile)
            }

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
                    clearUndoHistory()
                    _uiState.update {
                        it.copy(
                            selectedTab = AppTab.STUDIO,
                            isLoading = false,
                            activeFontFile = vfFile,
                            metadata = finalMeta,
                            coverage = null,
                            axisValues = initialValues,
                            fontScalePct = savedFontScalePct.coerceIn(85f, 115f),
                            lineHeightPct = savedLineHeightPct.coerceIn(80f, 140f),
                            extraTracking = savedExtraTracking.coerceIn(-60f, 120f),
                            customBoldWeight = initBold,
                            boldWeightManuallySet = savedBoldWeight > 0f,
                            selectedPreset = null,
                            isComparingOriginal = false,
                            canUndo = false,
                            canRedo = false,
                            customExportName = suggestedExportName ?: "${vfMeta.familyName} Flex",
                            statusMessage = "Synthesized 8-axis Dynamic Variable Font$cmapNote!"
                        )
                    }
                    refreshCoverageInBackground(vfFile)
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

    private fun fileCacheKey(file: File): String {
        val raw = "${file.absolutePath}|${file.length()}|${file.lastModified()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(12)
    }

    private fun refreshCoverageInBackground(fontFile: File) {
        viewModelScope.launch {
            PythonFontBridge.analyzeCoverage(fontFile).onSuccess { cov ->
                _uiState.update { state ->
                    if (state.activeFontFile?.absolutePath == fontFile.absolutePath) {
                        state.copy(coverage = cov)
                    } else state
                }
            }
        }
    }

    fun updateAxis(tag: String, value: Float) {
        _uiState.update { state ->
            pushUndoSnapshot(state)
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
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun resetSingleAxis(tag: String) {
        _uiState.update { state ->
            val axis = state.metadata?.axes?.firstOrNull { it.tag == tag } ?: return@update state
            pushUndoSnapshot(state, force = true)
            val nextAxes = state.axisValues + (tag to axis.defaultValue)
            state.copy(
                axisValues = nextAxes,
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun applyPreset(preset: StylePreset) {
        _uiState.update { state ->
            val meta = state.metadata ?: return@update state
            pushUndoSnapshot(state, force = true)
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
                selectedPreset = preset.label,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun resetAxes() {
        _uiState.update { state ->
            val meta = state.metadata ?: return@update state
            pushUndoSnapshot(state, force = true)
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
                selectedPreset = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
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
