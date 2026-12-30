package com.dinesh.samfonts.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dinesh.samfonts.model.AppTab
import com.dinesh.samfonts.model.ExportMode
import com.dinesh.samfonts.model.InstalledFontEntry
import com.dinesh.samfonts.ui.adaptive.rememberFoldablePosture
import com.dinesh.samfonts.ui.available.AvailableScreen
import com.dinesh.samfonts.ui.components.FloatingOneUiBottomBar
import com.dinesh.samfonts.ui.components.OneUiNavigationRail
import com.dinesh.samfonts.ui.components.OneUiToggleRow
import com.dinesh.samfonts.ui.components.StaticFontPreviewText
import com.dinesh.samfonts.ui.installed.InstalledScreen
import com.dinesh.samfonts.ui.studio.StudioScreenContent
import com.dinesh.samfonts.ui.theme.OneUiColors
import com.dinesh.samfonts.ui.theme.OneUiShapes
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(viewModel: StudioViewModel) {
    val state by viewModel.uiState.collectAsState()
    val posture = rememberFoldablePosture()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSavePresetDialog by rememberSaveable { mutableStateOf(false) }
    var newPresetName by rememberSaveable { mutableStateOf("") }
    var showCompactInstalledSheet by rememberSaveable { mutableStateOf(false) }

    val selectedInstalledForSheet: InstalledFontEntry? = remember(
        state.selectedInstalledId,
        state.installedFonts
    ) {
        state.installedFonts.firstOrNull { it.id == state.selectedInstalledId }
    }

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
        containerColor = OneUiColors.Black,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (posture.useNavRail) 18.dp else 86.dp)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OneUiColors.Black)
                .padding(innerPadding)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (posture.useNavRail) {
                    OneUiNavigationRail(
                        selectedTab = state.selectedTab,
                        hasActiveFont = state.metadata != null,
                        onSelectTab = viewModel::selectTab
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(
                        targetState = state.selectedTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "mainTab"
                    ) { tab ->
                        when (tab) {
                            AppTab.INSTALLED -> InstalledScreen(
                                state = state,
                                posture = posture,
                                onToggleSearch = viewModel::toggleSearch,
                                onSearchChange = viewModel::updateSearchQuery,
                                onResetDefault = viewModel::resetSystemFontRoot,
                                onSelectInstalledFont = { entry ->
                                    viewModel.selectInstalledFont(entry)
                                    if (!posture.useTwoPane) {
                                        showCompactInstalledSheet = true
                                    }
                                },
                                onToggleFavorite = viewModel::toggleInstalledFavorite,
                                onApplyNow = { entry ->
                                    viewModel.applyInstalledFontNow(
                                        entry = entry,
                                        restartUserApps = state.restartUserAppsAfterApply,
                                        restartOneUiHome = state.restartOneUiHomeAfterApply
                                    )
                                },
                                onEditInStudio = viewModel::editInstalledFontInStudio,
                                onDelete = viewModel::deleteInstalledFont,
                                onToggleRestartApps = viewModel::setRestartUserAppsAfterApply,
                                onToggleRestartHome = viewModel::setRestartOneUiHomeAfterApply,
                                onOpenSettings = viewModel::openSamsungFontSettings
                            )

                            AppTab.AVAILABLE -> AvailableScreen(
                                state = state,
                                posture = posture,
                                onToggleSearch = viewModel::toggleSearch,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::setLibraryFilter,
                                onAddSingleFont = { singleFontPicker.launch(arrayOf("*/*")) },
                                onAddFolder = { folderPicker.launch(null) },
                                onOpenFontInStudio = viewModel::openAvailableFontInStudio,
                                onDeleteAvailable = viewModel::deleteAvailableFont
                            )

                            AppTab.STUDIO -> StudioScreenContent(
                                state = state,
                                posture = posture,
                                presets = viewModel.presets,
                                onPickFont = { singleFontPicker.launch(arrayOf("*/*")) },
                                onSelectPreviewMode = viewModel::setPreviewMode,
                                onSelectControlTab = viewModel::setStudioControlTab,
                                onSelectMockupWidth = viewModel::setMockupWidthMode,
                                onToggleCompare = viewModel::setComparingOriginal,
                                onUpdatePreviewText = viewModel::updatePreviewText,
                                onApplyPreset = viewModel::applyPreset,
                                onApplyCustomPreset = viewModel::applyCustomPreset,
                                onDeleteCustomPreset = viewModel::deleteCustomPreset,
                                onOpenSavePreset = {
                                    newPresetName = ""
                                    showSavePresetDialog = true
                                },
                                onUpdateAxis = viewModel::updateAxis,
                                onResetSingleAxis = viewModel::resetSingleAxis,
                                onUpdateFontScale = viewModel::updateFontScalePct,
                                onUpdateLineHeight = viewModel::updateLineHeightPct,
                                onUpdateExtraTracking = viewModel::updateExtraTracking,
                                onUpdateBoldWeight = viewModel::updateCustomBoldWeight,
                                onMatchBoldToRegular = viewModel::matchBoldToRegular,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onResetAxes = viewModel::resetAxes,
                                onCopyCss = viewModel::copyCssToClipboard,
                                onOpenExportSheet = { viewModel.setShowExportSheet(true) }
                            )
                        }
                    }

                    if (!posture.useNavRail) {
                        FloatingOneUiBottomBar(
                            selectedTab = state.selectedTab,
                            onSelectTab = viewModel::selectTab,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 22.dp, vertical = 14.dp)
                        )
                    }
                }
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = OneUiShapes.Card,
                        color = OneUiColors.GlassSurface,
                        border = BorderStroke(0.8.dp, OneUiColors.GlassBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = OneUiColors.Blue, strokeWidth = 3.dp)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = state.loadingMessage.ifEmpty { "Processing font..." },
                                color = OneUiColors.TextPrimary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    // Save Custom Preset Dialog
    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = OneUiColors.Card,
            titleContentColor = OneUiColors.TextPrimary,
            textContentColor = OneUiColors.TextSecondary,
            shape = OneUiShapes.Card,
            title = { Text("Save Custom Preset", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text(
                        text = "Saves your current axes, scale, line height, and tracking so you can reuse them on any font.",
                        fontSize = 13.sp,
                        color = OneUiColors.TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        label = { Text("Preset Name") },
                        placeholder = { Text("e.g. Fold Ultra Crisp") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OneUiColors.Blue,
                            unfocusedBorderColor = OneUiColors.ChipBorder,
                            focusedTextColor = OneUiColors.TextPrimary,
                            unfocusedTextColor = OneUiColors.TextPrimary,
                            focusedLabelColor = OneUiColors.Blue,
                            unfocusedLabelColor = OneUiColors.TextSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentAsCustomPreset(newPresetName)
                        showSavePresetDialog = false
                    },
                    shape = OneUiShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = OneUiColors.BlueDeep)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text("Cancel", color = OneUiColors.TextSecondary)
                }
            }
        )
    }

    // Compact-only bottom sheet when tapping an installed font (unfolded uses List-Detail split pane)
    if (showCompactInstalledSheet && !posture.useTwoPane && selectedInstalledForSheet != null) {
        val entry = selectedInstalledForSheet
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCompactInstalledSheet = false },
            sheetState = sheetState,
            shape = OneUiShapes.Sheet,
            containerColor = OneUiColors.Card,
            contentColor = OneUiColors.TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                StaticFontPreviewText(
                    text = entry.displayName,
                    fontPath = entry.regularPath,
                    textSizeSp = 22f,
                    textColor = OneUiColors.TextPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Previously customized in SamFonts Studio",
                    color = OneUiColors.TextSecondary,
                    fontSize = 12.5.sp
                )
                Spacer(Modifier.height(14.dp))
                OneUiToggleRow(
                    title = "Restart user apps after apply",
                    subtitle = "Force-stops 3rd-party apps (e.g. WhatsApp) for instant refresh",
                    checked = state.restartUserAppsAfterApply,
                    onCheckedChange = viewModel::setRestartUserAppsAfterApply
                )
                Spacer(Modifier.height(8.dp))
                OneUiToggleRow(
                    title = "Restart One UI Home after apply",
                    subtitle = "Reloads Samsung launcher icons & home screen text",
                    checked = state.restartOneUiHomeAfterApply,
                    onCheckedChange = viewModel::setRestartOneUiHomeAfterApply
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        showCompactInstalledSheet = false
                        viewModel.applyInstalledFontNow(
                            entry = entry,
                            restartUserApps = state.restartUserAppsAfterApply,
                            restartOneUiHome = state.restartOneUiHomeAfterApply
                        )
                    },
                    shape = OneUiShapes.Button,
                    colors = ButtonDefaults.buttonColors(containerColor = OneUiColors.BlueDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply System-Wide (Root)", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        showCompactInstalledSheet = false
                        viewModel.editInstalledFontInStudio(entry)
                    },
                    shape = OneUiShapes.Button,
                    border = BorderStroke(1.dp, OneUiColors.ChipBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = OneUiColors.TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Customize Again in Studio", color = OneUiColors.TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        showCompactInstalledSheet = false
                        viewModel.deleteInstalledFont(entry)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = OneUiColors.RedText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete from My Fonts", color = OneUiColors.RedText)
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // Export / Apply Sheet (state stored in ViewModel so fold/unfold never dismisses it)
    if (state.showExportSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setShowExportSheet(false) },
            sheetState = sheetState,
            shape = OneUiShapes.Sheet,
            containerColor = OneUiColors.Card,
            contentColor = OneUiColors.TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Apply Custom Font to One UI 9.5",
                    color = OneUiColors.TextPrimary,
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
                        focusedBorderColor = OneUiColors.Blue,
                        unfocusedBorderColor = OneUiColors.ChipBorder,
                        focusedTextColor = OneUiColors.TextPrimary,
                        unfocusedTextColor = OneUiColors.TextPrimary,
                        focusedLabelColor = OneUiColors.Blue,
                        unfocusedLabelColor = OneUiColors.TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Output Mode",
                    color = OneUiColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))

                ExportMode.entries.forEach { mode ->
                    val selected = state.exportMode == mode
                    Surface(
                        shape = OneUiShapes.SubCard,
                        color = if (selected) OneUiColors.BlueTint else OneUiColors.SubCard,
                        border = BorderStroke(0.8.dp, if (selected) OneUiColors.BlueBorder else OneUiColors.Divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(OneUiShapes.SubCard)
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
                                    selectedColor = OneUiColors.Blue,
                                    unselectedColor = OneUiColors.TextSecondary
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = mode.title,
                                    color = OneUiColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = mode.subtitle,
                                    color = OneUiColors.TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                val wghtAxis = state.metadata?.axes?.firstOrNull { it.tag == "wght" }
                if (wghtAxis != null) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = OneUiShapes.SubCard,
                        color = OneUiColors.SubCard,
                        border = BorderStroke(0.7.dp, OneUiColors.Divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Bold Weight (Independent)",
                                    color = OneUiColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = OneUiShapes.Pill,
                                        color = OneUiColors.Elevated,
                                        modifier = Modifier
                                            .clip(OneUiShapes.Pill)
                                            .clickable { viewModel.matchBoldToRegular() }
                                    ) {
                                        Text(
                                            text = "Match Reg",
                                            color = OneUiColors.TextSecondary,
                                            fontSize = 10.5.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = String.format(Locale.US, "%.0f", state.customBoldWeight),
                                        color = OneUiColors.Blue,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                            Text(
                                text = "Regular stays at ${String.format(Locale.US, "%.0f", state.axisValues["wght"] ?: wghtAxis.defaultValue)} · Bold renders at ${String.format(Locale.US, "%.0f", state.customBoldWeight)}",
                                color = OneUiColors.TextSecondary,
                                fontSize = 11.sp
                            )
                            Slider(
                                value = state.customBoldWeight.coerceIn(wghtAxis.min, wghtAxis.max),
                                onValueChange = viewModel::updateCustomBoldWeight,
                                valueRange = wghtAxis.min..wghtAxis.max,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = OneUiColors.Blue,
                                    inactiveTrackColor = Color(0xFF2E2E36)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                OneUiToggleRow(
                    title = "Restart user apps after apply",
                    subtitle = "Force-stops 3rd-party apps (e.g. WhatsApp) so the new font applies immediately",
                    checked = state.restartUserAppsAfterApply,
                    onCheckedChange = viewModel::setRestartUserAppsAfterApply
                )
                Spacer(Modifier.height(8.dp))
                OneUiToggleRow(
                    title = "Restart One UI Home after apply",
                    subtitle = "Refreshes launcher, folders & home screen labels",
                    checked = state.restartOneUiHomeAfterApply,
                    onCheckedChange = viewModel::setRestartOneUiHomeAfterApply
                )

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        viewModel.setShowExportSheet(false)
                        viewModel.applySystemWideRoot()
                    },
                    shape = OneUiShapes.Button,
                    colors = ButtonDefaults.buttonColors(containerColor = OneUiColors.BlueDeep),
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
                        viewModel.setShowExportSheet(false)
                        viewModel.buildAndInstallFlipFontApkOnly()
                    },
                    shape = OneUiShapes.Button,
                    border = BorderStroke(1.dp, OneUiColors.ChipBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, tint = OneUiColors.TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Install FlipFont APK Only", color = OneUiColors.TextPrimary)
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.setShowExportSheet(false)
                        viewModel.exportTtfToDownloads()
                    },
                    shape = OneUiShapes.Button,
                    border = BorderStroke(1.dp, OneUiColors.ChipBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = OneUiColors.TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save .ttf to Downloads/SamFonts", color = OneUiColors.TextPrimary)
                }

                Spacer(Modifier.height(22.dp))
            }
        }
    }
}
