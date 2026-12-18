package com.dinesh.samfonts.ui

import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dinesh.samfonts.model.AppTab
import com.dinesh.samfonts.model.AvailableFontEntry
import com.dinesh.samfonts.model.ExportMode
import com.dinesh.samfonts.model.FontAxis
import com.dinesh.samfonts.model.InstalledFontEntry
import java.io.File
import java.util.Locale

private val AmoledBlack = Color(0xFF000000)
private val OneUiCard = Color(0xFF141416)
private val OneUiChipBg = Color(0xFF232326)
private val OneUiChipBorder = Color(0xFF34343A)
private val OneUiDivider = Color(0xFF242428)
private val OneUiBlue = Color(0xFF4285F4)
private val SamFontsGreenBg = Color(0xFF1B5E3A)
private val SamFontsGreenText = Color(0xFF8EF5B8)
private val SystemPillBg = Color(0xFF2B2B30)
private val ActivePillBg = Color(0xFF1E1E22)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextSecondary = Color(0xFFA0A0A8)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(viewModel: StudioViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showExportSheet by remember { mutableStateOf(false) }
    var selectedInstalledAction by remember { mutableStateOf<InstalledFontEntry?>(null) }

    val singleFontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addSingleFontFromStorage(uri, openInStudio = true)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.addFontsFromFolder(treeUri)
        }
    }

    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        containerColor = AmoledBlack,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 86.dp)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AmoledBlack)
                .padding(innerPadding)
        ) {
            when (state.selectedTab) {
                AppTab.INSTALLED -> InstalledTabContent(
                    state = state,
                    onToggleSearch = viewModel::toggleSearch,
                    onSearchChange = viewModel::updateSearchQuery,
                    onResetDefault = viewModel::resetSystemFontRoot,
                    onSelectInstalledFont = { selectedInstalledAction = it },
                    onOpenSettings = viewModel::openSamsungFontSettings
                )
                AppTab.AVAILABLE -> AvailableTabContent(
                    state = state,
                    onToggleSearch = viewModel::toggleSearch,
                    onSearchChange = viewModel::updateSearchQuery,
                    onAddSingleFont = { singleFontPicker.launch(arrayOf("*/*")) },
                    onAddFolder = { folderPicker.launch(null) },
                    onOpenFontInStudio = viewModel::openAvailableFontInStudio,
                    onDeleteAvailable = viewModel::deleteAvailableFont
                )
                AppTab.STUDIO -> StudioTabContent(
                    state = state,
                    presets = viewModel.presets,
                    onPickFont = { singleFontPicker.launch(arrayOf("*/*")) },
                    onUpdatePreviewText = viewModel::updatePreviewText,
                    onApplyPreset = viewModel::applyPreset,
                    onUpdateAxis = viewModel::updateAxis,
                    onResetAxes = viewModel::resetAxes,
                    onCopyCss = viewModel::copyCssToClipboard,
                    onOpenExportSheet = { showExportSheet = true }
                )
            }

            // Floating One UI 8.5/9 Pill Bottom Navigation Bar
            FloatingOneUiBottomBar(
                selectedTab = state.selectedTab,
                onSelectTab = viewModel::selectTab,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            )

            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = OneUiCard,
                        border = BorderStroke(1.dp, OneUiDivider)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = OneUiBlue, strokeWidth = 3.dp)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = state.loadingMessage.ifEmpty { "Processing font..." },
                                color = TextPrimary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    // Bottom sheet when tapping a previously customized font in Installed tab
    selectedInstalledAction?.let { entry ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedInstalledAction = null },
            sheetState = sheetState,
            containerColor = OneUiCard,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                StaticFontPreviewText(
                    text = entry.displayName,
                    fontPath = entry.regularPath,
                    textSizeSp = 22f,
                    textColor = TextPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Previously customized in SamFonts Studio",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        selectedInstalledAction = null
                        viewModel.applyInstalledFontNow(entry)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OneUiBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply System-Wide Now (Root)", fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        selectedInstalledAction = null
                        viewModel.editInstalledFontInStudio(entry)
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OneUiChipBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Customize Again in Studio", color = TextPrimary)
                }

                Spacer(Modifier.height(10.dp))

                TextButton(
                    onClick = {
                        selectedInstalledAction = null
                        viewModel.deleteInstalledFont(entry)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF6B6B),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Delete from Installed", color = Color(0xFFFF6B6B))
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Export / Apply Sheet from Studio tab
    if (showExportSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            sheetState = sheetState,
            containerColor = OneUiCard,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Apply Custom Font to One UI 9",
                    color = TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = state.customExportName,
                    onValueChange = viewModel::updateCustomExportName,
                    label = { Text("Font Display Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OneUiBlue,
                        unfocusedBorderColor = OneUiChipBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = OneUiBlue,
                        unfocusedLabelColor = TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Output Mode",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))

                ExportMode.entries.forEach { mode ->
                    val selected = state.exportMode == mode
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) OneUiBlue.copy(alpha = 0.14f) else OneUiChipBg,
                        border = BorderStroke(1.dp, if (selected) OneUiBlue else OneUiChipBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { viewModel.updateExportMode(mode) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { viewModel.updateExportMode(mode) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = OneUiBlue,
                                    unselectedColor = TextSecondary
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = mode.title,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = mode.subtitle,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        showExportSheet = false
                        viewModel.applySystemWideRoot()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OneUiBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply System-Wide (Root)", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        showExportSheet = false
                        viewModel.buildAndInstallFlipFontApkOnly()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OneUiChipBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Install FlipFont APK Only", color = TextPrimary)
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        showExportSheet = false
                        viewModel.exportTtfToDownloads()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OneUiChipBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save .ttf to Downloads/SamFonts", color = TextPrimary)
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ============================================================================
// SCREEN 1: INSTALLED (Applied card + All Fonts list matching Image 1)
// ============================================================================
@Composable
private fun InstalledTabContent(
    state: StudioUiState,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onResetDefault: () -> Unit,
    onSelectInstalledFont: (InstalledFontEntry) -> Unit,
    onOpenSettings: () -> Unit
) {
    val query = state.searchQuery.trim().lowercase(Locale.US)
    val filtered = remember(state.installedFonts, query) {
        if (query.isEmpty()) state.installedFonts
        else state.installedFonts.filter { it.displayName.lowercase(Locale.US).contains(query) }
    }
    val showDefaultRow = query.isEmpty() || "default".contains(query)
    val totalCount = (if (showDefaultRow) 1 else 0) + filtered.size

    // Match currently active font to a saved local .ttf for true typeface preview in the Applied card
    val activeMatchedEntry = remember(state.activeSystemFont, state.installedFonts) {
        state.installedFonts.firstOrNull {
            it.displayName.equals(state.activeSystemFont.displayName, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 110.dp)
    ) {
        OneUiHeroHeader(
            title = "Samsung Fonts",
            isSearchVisible = state.isSearchVisible,
            searchQuery = state.searchQuery,
            onToggleSearch = onToggleSearch,
            onSearchChange = onSearchChange,
            extraActionIcon = Icons.Rounded.Settings,
            onExtraAction = onOpenSettings
        )

        // Applied section
        Text(
            text = "Applied",
            color = TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, bottom = 10.dp)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = OneUiCard,
            border = BorderStroke(0.5.dp, OneUiDivider)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (activeMatchedEntry != null) {
                            onSelectInstalledFont(activeMatchedEntry)
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StaticFontPreviewText(
                    text = state.activeSystemFont.displayName,
                    fontPath = activeMatchedEntry?.regularPath,
                    textSizeSp = 19f,
                    textColor = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SourceBadgePill(
                        label = if (state.activeSystemFont.isDefault) "System" else "SamFonts",
                        isGreen = !state.activeSystemFont.isDefault
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ActivePillBg,
                        border = BorderStroke(0.5.dp, OneUiDivider)
                    ) {
                        Text(
                            text = "Active",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // All Fonts section header
        Row(
            modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "All Fonts",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = totalCount.toString(),
                color = TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Grouped One UI 22dp card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = OneUiCard,
            border = BorderStroke(0.5.dp, OneUiDivider)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (showDefaultRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onResetDefault() }
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Default",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Normal
                        )
                        SourceBadgePill(label = "System", isGreen = false)
                    }
                    if (filtered.isNotEmpty()) {
                        HorizontalDivider(
                            color = OneUiDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }

                filtered.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectInstalledFont(entry) }
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StaticFontPreviewText(
                            text = entry.displayName,
                            fontPath = entry.regularPath,
                            textSizeSp = 18f,
                            textColor = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        SourceBadgePill(label = entry.sourceTag, isGreen = true)
                    }
                    if (index < filtered.lastIndex) {
                        HorizontalDivider(
                            color = OneUiDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 2: AVAILABLE (Storage + Folder pickers + loaded fonts matching Image 2)
// ============================================================================
@Composable
private fun AvailableTabContent(
    state: StudioUiState,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onAddSingleFont: () -> Unit,
    onAddFolder: () -> Unit,
    onOpenFontInStudio: (AvailableFontEntry) -> Unit,
    onDeleteAvailable: (AvailableFontEntry) -> Unit
) {
    val query = state.searchQuery.trim().lowercase(Locale.US)
    val filtered = remember(state.availableFonts, query) {
        if (query.isEmpty()) state.availableFonts
        else state.availableFonts.filter {
            it.displayName.lowercase(Locale.US).contains(query) ||
                it.fileName.lowercase(Locale.US).contains(query)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 110.dp)
    ) {
        OneUiHeroHeader(
            title = "Samsung Fonts",
            isSearchVisible = state.isSearchVisible,
            searchQuery = state.searchQuery,
            onToggleSearch = onToggleSearch,
            onSearchChange = onSearchChange
        )

        // Card 1: Add font from storage
        OneUiActionCard(
            icon = Icons.Rounded.NoteAdd,
            title = "Add font from storage",
            subtitle = "Browse for .ttf or .otf file",
            onClick = onAddSingleFont
        )

        Spacer(Modifier.height(12.dp))

        // Card 2: Add fonts from folder
        OneUiActionCard(
            icon = Icons.Rounded.Folder,
            title = "Add fonts from folder",
            subtitle = "Pick a folder — all .ttf/.otf files load at once",
            onClick = onAddFolder
        )

        Spacer(Modifier.height(26.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isEmpty()) {
                        "No fonts yet.\nTap above to add a .ttf file."
                    } else {
                        "No fonts match \"$query\""
                    },
                    color = TextSecondary,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )
            }
        } else {
            Row(
                modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Local Fonts",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = filtered.size.toString(),
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = OneUiCard,
                border = BorderStroke(0.5.dp, OneUiDivider)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    filtered.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenFontInStudio(entry) }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                StaticFontPreviewText(
                                    text = entry.displayName,
                                    fontPath = entry.filePath,
                                    textSizeSp = 18f,
                                    textColor = TextPrimary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Tap to customize in Studio",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { onDeleteAvailable(entry) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (index < filtered.lastIndex) {
                            HorizontalDivider(
                                color = OneUiDivider,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 3: STUDIO (One UI Sans Flex Live Dynamic Variable Font Playground)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioTabContent(
    state: StudioUiState,
    presets: List<com.dinesh.samfonts.model.StylePreset>,
    onPickFont: () -> Unit,
    onUpdatePreviewText: (String) -> Unit,
    onApplyPreset: (com.dinesh.samfonts.model.StylePreset) -> Unit,
    onUpdateAxis: (String, Float) -> Unit,
    onResetAxes: () -> Unit,
    onCopyCss: () -> Unit,
    onOpenExportSheet: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 100.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = state.metadata?.familyName ?: "Dynamic Font Studio",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (state.metadata != null) {
                    val badge = if (state.metadata.wasSynthesized) {
                        "Synthesized 6-Axis Dynamic VF"
                    } else {
                        "Native Variable Font (${state.metadata.axes.size} axes)"
                    }
                    Text(text = badge, color = OneUiBlue, fontSize = 11.sp)
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = OneUiChipBg,
                border = BorderStroke(1.dp, OneUiChipBorder),
                modifier = Modifier.clickable { onPickFont() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = "Pick Font",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.metadata == null) "Pick Font" else "Change",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (state.metadata == null || state.activeFontFile == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = OneUiCard,
                border = BorderStroke(0.5.dp, OneUiDivider)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 42.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = OneUiBlue,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Dynamic Font Studio",
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Pick a font from Available or select any .ttf / .otf file. Static fonts are automatically upgraded into a 6-axis dynamic variable font.",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onPickFont,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OneUiBlue),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Select .ttf or .otf Font", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            val variationSettings = state.buildVariationSettings()
            val activeFile = state.activeFontFile
            val meta = state.metadata

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = OneUiCard,
                border = BorderStroke(0.5.dp, OneUiDivider)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LiveVariableFontText(
                        text = meta.familyName,
                        fontFile = activeFile,
                        variationSettings = variationSettings,
                        textSizeSp = 36f,
                        textColor = TextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )

                    HorizontalDivider(
                        color = OneUiDivider,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )

                    LiveVariableFontText(
                        text = state.previewSampleText.ifBlank { "Dinesh Babu Nirvana" },
                        fontFile = activeFile,
                        variationSettings = variationSettings,
                        textSizeSp = 22f,
                        textColor = TextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1D1D20))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = state.previewSampleText,
                            onValueChange = onUpdatePreviewText,
                            singleLine = true,
                            cursorBrush = SolidColor(OneUiBlue),
                            textStyle = TextStyle(
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val isSelected = state.selectedPreset == preset.label
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) OneUiBlue.copy(alpha = 0.22f) else OneUiChipBg,
                                border = BorderStroke(1.dp, if (isSelected) OneUiBlue else OneUiChipBorder),
                                modifier = Modifier.clickable { onApplyPreset(preset) }
                            ) {
                                Text(
                                    text = preset.label,
                                    color = if (isSelected) OneUiBlue else TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    val rows = meta.axes.chunked(2)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                pair.forEach { axis ->
                                    val currentVal = state.axisValues[axis.tag] ?: axis.defaultValue
                                    AxisSliderCell(
                                        axis = axis,
                                        value = currentVal,
                                        onValueChange = { onUpdateAxis(axis.tag, it) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = onResetAxes) {
                            Text(
                                text = "Reset axes",
                                color = OneUiBlue,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = OneUiChipBg,
                                border = BorderStroke(1.dp, OneUiChipBorder),
                                modifier = Modifier.clickable { onCopyCss() }
                            ) {
                                Text(
                                    text = "Copy CSS",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }

                            Button(
                                onClick = onOpenExportSheet,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OneUiBlue,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = "Apply",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SHARED ONE UI COMPONENTS
// ============================================================================
@Composable
private fun OneUiHeroHeader(
    title: String,
    isSearchVisible: Boolean,
    searchQuery: String,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    extraActionIcon: ImageVector? = null,
    onExtraAction: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(34.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            if (isSearchVisible) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OneUiCard,
                    border = BorderStroke(0.5.dp, OneUiChipBorder),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            cursorBrush = SolidColor(OneUiBlue),
                            textStyle = TextStyle(color = TextPrimary, fontSize = 15.sp),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text("Search fonts...", color = TextSecondary, fontSize = 15.sp)
                                }
                                inner()
                            }
                        )
                    }
                }
            }

            IconButton(onClick = onToggleSearch) {
                Icon(
                    imageVector = if (isSearchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (extraActionIcon != null && onExtraAction != null) {
                IconButton(onClick = onExtraAction) {
                    Icon(
                        imageVector = extraActionIcon,
                        contentDescription = "Font Settings",
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OneUiActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = OneUiCard,
        border = BorderStroke(0.5.dp, OneUiDivider)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SourceBadgePill(label: String, isGreen: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isGreen) SamFontsGreenBg else SystemPillBg
    ) {
        Text(
            text = label,
            color = if (isGreen) SamFontsGreenText else TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun FloatingOneUiBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(34.dp),
        color = Color(0xEE161619),
        border = BorderStroke(0.7.dp, Color(0xFF2B2B32)),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple(AppTab.INSTALLED, Icons.Rounded.Description, "Installed"),
                Triple(AppTab.AVAILABLE, Icons.Rounded.Download, "Available"),
                Triple(AppTab.STUDIO, Icons.Rounded.Tune, "Studio")
            )
            items.forEach { (tab, icon, label) ->
                val selected = selectedTab == tab
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = if (selected) Color(0xFF2B2B31) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { onSelectTab(tab) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) TextPrimary else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = label,
                            color = if (selected) TextPrimary else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AxisSliderCell(
    axis: FontAxis,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val valueText = if (axis.max - axis.min <= 2f) {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    } else {
        String.format(Locale.US, "%.0f", value)
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = axis.name,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = valueText,
                color = OneUiBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Slider(
            value = value.coerceIn(axis.min, axis.max),
            onValueChange = onValueChange,
            valueRange = axis.min..axis.max,
            colors = SliderDefaults.colors(
                thumbColor = OneUiBlue,
                activeTrackColor = OneUiBlue,
                inactiveTrackColor = Color(0xFF2D2D32)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StaticFontPreviewText(
    text: String,
    fontPath: String?,
    textSizeSp: Float,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val colorInt = textColor.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextView(context).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setTextColor(colorInt)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                includeFontPadding = false
                maxLines = 1
            }
        },
        update = { tv ->
            tv.text = text
            tv.setTextColor(colorInt)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            tv.typeface = try {
                if (fontPath != null && File(fontPath).exists()) {
                    Typeface.createFromFile(fontPath)
                } else {
                    Typeface.DEFAULT
                }
            } catch (_: Exception) {
                Typeface.DEFAULT
            }
        }
    )
}

@Composable
private fun LiveVariableFontText(
    text: String,
    fontFile: File,
    variationSettings: String,
    textSizeSp: Float,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val colorInt = textColor.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextView(context).apply {
                gravity = Gravity.CENTER
                setTextColor(colorInt)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                includeFontPadding = false
            }
        },
        update = { tv ->
            tv.text = text
            tv.setTextColor(colorInt)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            try {
                val tf = Typeface.Builder(fontFile)
                    .setFontVariationSettings(variationSettings)
                    .build()
                if (tf != null) {
                    tv.typeface = tf
                }
            } catch (_: Exception) {
            }
        }
    )
}
