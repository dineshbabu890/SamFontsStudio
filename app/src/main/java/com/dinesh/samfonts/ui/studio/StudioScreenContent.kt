package com.dinesh.samfonts.ui.studio

import android.view.Gravity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dinesh.samfonts.model.CustomPreset
import com.dinesh.samfonts.model.DefaultSpecimenPresets
import com.dinesh.samfonts.model.FontCoverage
import com.dinesh.samfonts.model.MockupWidthMode
import com.dinesh.samfonts.model.PreviewMode
import com.dinesh.samfonts.model.StudioControlTab
import com.dinesh.samfonts.model.StylePreset
import com.dinesh.samfonts.ui.StudioUiState
import com.dinesh.samfonts.ui.adaptive.FoldablePosture
import com.dinesh.samfonts.ui.components.LiveVariableFontText
import com.dinesh.samfonts.ui.components.OneUiAxisSliderCell
import com.dinesh.samfonts.ui.components.OneUiBadgePill
import com.dinesh.samfonts.ui.components.OneUiTuningSliderCell
import com.dinesh.samfonts.ui.theme.OneUiColors
import com.dinesh.samfonts.ui.theme.OneUiShapes
import java.io.File
import java.util.Locale

@Composable
fun StudioScreenContent(
    state: StudioUiState,
    posture: FoldablePosture,
    presets: List<StylePreset>,
    onPickFont: () -> Unit,
    onSelectPreviewMode: (PreviewMode) -> Unit,
    onSelectControlTab: (StudioControlTab) -> Unit,
    onSelectMockupWidth: (MockupWidthMode) -> Unit,
    onToggleCompare: (Boolean) -> Unit,
    onUpdatePreviewText: (String) -> Unit,
    onApplyPreset: (StylePreset) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onDeleteCustomPreset: (CustomPreset) -> Unit,
    onOpenSavePreset: () -> Unit,
    onUpdateAxis: (String, Float) -> Unit,
    onResetSingleAxis: (String) -> Unit,
    onUpdateFontScale: (Float) -> Unit,
    onUpdateLineHeight: (Float) -> Unit,
    onUpdateExtraTracking: (Float) -> Unit,
    onUpdateBoldWeight: (Float) -> Unit,
    onMatchBoldToRegular: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetAxes: () -> Unit,
    onCopyCss: () -> Unit,
    onOpenExportSheet: () -> Unit
) {
    if (state.metadata == null || state.activeFontFile == null) {
        StudioEmptyState(onPickFont = onPickFont, bottomPaddingDp = if (posture.useNavRail) 24 else 108)
        return
    }

    when {
        // 1. Half-opened horizontal hinge (Galaxy Z Fold / Flip Flex Mode)
        posture.isFlexMode -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp)
            ) {
                // Upper angled pane: Header + Live Preview / Mockup
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = 8.dp)
                ) {
                    StudioHeaderRow(state = state, onPickFont = onPickFont)
                    Spacer(Modifier.height(8.dp))
                    StudioPreviewCard(
                        state = state,
                        onSelectPreviewMode = onSelectPreviewMode,
                        onSelectMockupWidth = onSelectMockupWidth,
                        onUpdatePreviewText = onUpdatePreviewText
                    )
                }

                // Crease-safe spacer over the hinge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(posture.hingeHeightDp.coerceAtLeast(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(3.dp)
                            .clip(OneUiShapes.Pill)
                            .background(OneUiColors.Divider)
                    )
                }

                // Lower flat control deck: Action dock + tabbed sliders
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, bottom = if (posture.useNavRail) 18.dp else 94.dp)
                ) {
                    StudioActionDock(
                        state = state,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onToggleCompare = { onToggleCompare(!state.isComparingOriginal) },
                        onResetAxes = onResetAxes,
                        onCopyCss = onCopyCss,
                        onApply = onOpenExportSheet
                    )
                    Spacer(Modifier.height(10.dp))
                    StudioControlPanel(
                        state = state,
                        presets = presets,
                        onSelectControlTab = onSelectControlTab,
                        onApplyPreset = onApplyPreset,
                        onApplyCustomPreset = onApplyCustomPreset,
                        onDeleteCustomPreset = onDeleteCustomPreset,
                        onOpenSavePreset = onOpenSavePreset,
                        onUpdateAxis = onUpdateAxis,
                        onResetSingleAxis = onResetSingleAxis,
                        onUpdateFontScale = onUpdateFontScale,
                        onUpdateLineHeight = onUpdateLineHeight,
                        onUpdateExtraTracking = onUpdateExtraTracking,
                        onUpdateBoldWeight = onUpdateBoldWeight,
                        onMatchBoldToRegular = onMatchBoldToRegular
                    )
                }
            }
        }

        // 2. Unfolded Main Display / Book Mode / Tablet / DeX (2-Pane Split)
        posture.useTwoPane -> {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Left pane: Pinned live preview + One UI 9.5 Mockup + Action Dock
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    StudioHeaderRow(state = state, onPickFont = onPickFont)
                    Spacer(Modifier.height(10.dp))
                    StudioPreviewCard(
                        state = state,
                        onSelectPreviewMode = onSelectPreviewMode,
                        onSelectMockupWidth = onSelectMockupWidth,
                        onUpdatePreviewText = onUpdatePreviewText
                    )
                    Spacer(Modifier.height(12.dp))
                    StudioActionDock(
                        state = state,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onToggleCompare = { onToggleCompare(!state.isComparingOriginal) },
                        onResetAxes = onResetAxes,
                        onCopyCss = onCopyCss,
                        onApply = onOpenExportSheet
                    )
                }

                Spacer(Modifier.width(posture.hingeWidthDp.coerceAtLeast(16.dp)))

                // Right pane: Independent scrolling control panel
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, bottom = 24.dp)
                ) {
                    StudioControlPanel(
                        state = state,
                        presets = presets,
                        onSelectControlTab = onSelectControlTab,
                        onApplyPreset = onApplyPreset,
                        onApplyCustomPreset = onApplyCustomPreset,
                        onDeleteCustomPreset = onDeleteCustomPreset,
                        onOpenSavePreset = onOpenSavePreset,
                        onUpdateAxis = onUpdateAxis,
                        onResetSingleAxis = onResetSingleAxis,
                        onUpdateFontScale = onUpdateFontScale,
                        onUpdateLineHeight = onUpdateLineHeight,
                        onUpdateExtraTracking = onUpdateExtraTracking,
                        onUpdateBoldWeight = onUpdateBoldWeight,
                        onMatchBoldToRegular = onMatchBoldToRegular
                    )
                }
            }
        }

        // 3. Compact / Folded Cover Screen (Sticky preview top + scrollable controls below)
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                StudioHeaderRow(state = state, onPickFont = onPickFont)
                Spacer(Modifier.height(8.dp))

                // Sticky live preview stays visible while dialing sliders below
                StudioPreviewCard(
                    state = state,
                    onSelectPreviewMode = onSelectPreviewMode,
                    onSelectMockupWidth = onSelectMockupWidth,
                    onUpdatePreviewText = onUpdatePreviewText,
                    compact = true
                )

                Spacer(Modifier.height(10.dp))

                StudioActionDock(
                    state = state,
                    onUndo = onUndo,
                    onRedo = onRedo,
                    onToggleCompare = { onToggleCompare(!state.isComparingOriginal) },
                    onResetAxes = onResetAxes,
                    onCopyCss = onCopyCss,
                    onApply = onOpenExportSheet
                )

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 104.dp)
                ) {
                    StudioControlPanel(
                        state = state,
                        presets = presets,
                        onSelectControlTab = onSelectControlTab,
                        onApplyPreset = onApplyPreset,
                        onApplyCustomPreset = onApplyCustomPreset,
                        onDeleteCustomPreset = onDeleteCustomPreset,
                        onOpenSavePreset = onOpenSavePreset,
                        onUpdateAxis = onUpdateAxis,
                        onResetSingleAxis = onResetSingleAxis,
                        onUpdateFontScale = onUpdateFontScale,
                        onUpdateLineHeight = onUpdateLineHeight,
                        onUpdateExtraTracking = onUpdateExtraTracking,
                        onUpdateBoldWeight = onUpdateBoldWeight,
                        onMatchBoldToRegular = onMatchBoldToRegular
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioEmptyState(onPickFont: () -> Unit, bottomPaddingDp: Int) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .padding(bottom = bottomPaddingDp.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = OneUiShapes.Card,
            color = OneUiColors.Card,
            border = BorderStroke(0.75.dp, OneUiColors.GlassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 44.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(OneUiColors.BlueTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = OneUiColors.Blue,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Dynamic Font Studio",
                    color = OneUiColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Pick a font from Library or select any .ttf / .otf file. Static fonts are upgraded into an 8-axis variable font with live One UI 9.5 previews.",
                    color = OneUiColors.TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onPickFont,
                    shape = OneUiShapes.Button,
                    colors = ButtonDefaults.buttonColors(containerColor = OneUiColors.BlueDeep),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Select .ttf or .otf Font", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun StudioHeaderRow(state: StudioUiState, onPickFont: () -> Unit) {
    val meta = state.metadata ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = meta.familyName,
                color = OneUiColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (meta.wasSynthesized) "${meta.axes.size}-Axis Synth VF" else "Native VF (${meta.axes.size})",
                    color = OneUiColors.Blue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                if (meta.cmapFixed) {
                    Text("· cmap fixed", color = OneUiColors.GreenText, fontSize = 11.sp)
                }
                if (state.isComparingOriginal) {
                    Text("· ORIGINAL", color = OneUiColors.AmberText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = OneUiShapes.Pill,
            color = OneUiColors.Card,
            border = BorderStroke(0.75.dp, OneUiColors.GlassBorder),
            modifier = Modifier
                .clip(OneUiShapes.Pill)
                .clickable(onClick = onPickFont)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = OneUiColors.TextPrimary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Change", color = OneUiColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun StudioPreviewCard(
    state: StudioUiState,
    onSelectPreviewMode: (PreviewMode) -> Unit,
    onSelectMockupWidth: (MockupWidthMode) -> Unit,
    onUpdatePreviewText: (String) -> Unit,
    compact: Boolean = false
) {
    val activeFile = state.activeFontFile ?: return
    val meta = state.metadata ?: return
    val defaultVariation = state.buildDefaultVariationSettings()
    val currentVariation = if (state.isComparingOriginal) defaultVariation else state.buildVariationSettings()
    val boldVariation = if (state.isComparingOriginal) {
        defaultVariation
    } else {
        state.buildVariationSettings(mapOf("wght" to state.customBoldWeight))
    }
    val scaleFactor = if (state.isComparingOriginal) 1f else state.fontScalePct / 100f
    val lineHeightMult = if (state.isComparingOriginal) 1f else state.lineHeightPct / 100f
    val letterSpacingEm = if (state.isComparingOriginal) 0f else state.extraTracking / 1000f
    val sample = state.previewSampleText.ifBlank { "Dinesh Babu Nirvana" }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = OneUiShapes.Card,
        color = OneUiColors.Card,
        border = BorderStroke(
            0.8.dp,
            if (state.isComparingOriginal) OneUiColors.AmberText.copy(alpha = 0.55f) else OneUiColors.GlassBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (compact) 12.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Segmented Preview Mode switcher
            Surface(
                shape = OneUiShapes.Pill,
                color = OneUiColors.SubCard,
                border = BorderStroke(0.6.dp, OneUiColors.Divider)
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    PreviewMode.entries.forEach { mode ->
                        val selected = state.previewMode == mode
                        Surface(
                            shape = OneUiShapes.Pill,
                            color = if (selected) OneUiColors.Elevated else Color.Transparent,
                            modifier = Modifier
                                .clip(OneUiShapes.Pill)
                                .clickable { onSelectPreviewMode(mode) }
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) OneUiColors.TextPrimary else OneUiColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(if (compact) 10.dp else 14.dp))

            AnimatedContent(
                targetState = state.previewMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "previewMode"
            ) { mode ->
                when (mode) {
                    PreviewMode.PLAYGROUND -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LiveVariableFontText(
                                text = meta.familyName,
                                fontFile = activeFile,
                                variationSettings = currentVariation,
                                textSizeSp = (if (compact) 28f else 34f) * scaleFactor,
                                textColor = OneUiColors.TextPrimary,
                                letterSpacingEm = letterSpacingEm,
                                lineHeightMultiplier = lineHeightMult,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
                            LiveVariableFontText(
                                text = sample,
                                fontFile = activeFile,
                                variationSettings = currentVariation,
                                textSizeSp = (if (compact) 18f else 22f) * scaleFactor,
                                textColor = OneUiColors.TextPrimary,
                                letterSpacingEm = letterSpacingEm,
                                lineHeightMultiplier = lineHeightMult,
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            LiveVariableFontText(
                                text = "Bold · $sample",
                                fontFile = activeFile,
                                variationSettings = boldVariation,
                                textSizeSp = 13f * scaleFactor,
                                textColor = OneUiColors.GreenText,
                                letterSpacingEm = letterSpacingEm,
                                lineHeightMultiplier = lineHeightMult,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(Modifier.height(10.dp))

                            // Editable sample text box
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(OneUiColors.SubCard)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                BasicTextField(
                                    value = state.previewSampleText,
                                    onValueChange = onUpdatePreviewText,
                                    singleLine = true,
                                    cursorBrush = SolidColor(OneUiColors.Blue),
                                    textStyle = TextStyle(
                                        color = OneUiColors.TextSecondary,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            // Quick specimen preset chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DefaultSpecimenPresets.presets.forEach { sp ->
                                    val selected = state.previewSampleText == sp.text
                                    Surface(
                                        shape = OneUiShapes.Pill,
                                        color = if (selected) OneUiColors.BlueTint else OneUiColors.SubCard,
                                        modifier = Modifier
                                            .clip(OneUiShapes.Pill)
                                            .clickable { onUpdatePreviewText(sp.text) }
                                    ) {
                                        Text(
                                            text = sp.label,
                                            color = if (selected) OneUiColors.Blue else OneUiColors.TextSecondary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            // Unicode Coverage badges (when analyzed)
                            state.coverage?.let { cov ->
                                Spacer(Modifier.height(8.dp))
                                CoverageBadgeRow(coverage = cov)
                            }
                        }
                    }

                    PreviewMode.ONE_UI_MOCKUP -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Cover vs Main Display width simulator
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MockupWidthMode.entries.forEach { widthMode ->
                                    val selected = state.mockupWidthMode == widthMode
                                    Surface(
                                        shape = OneUiShapes.Pill,
                                        color = if (selected) OneUiColors.BlueTint else OneUiColors.SubCard,
                                        modifier = Modifier
                                            .clip(OneUiShapes.Pill)
                                            .clickable { onSelectMockupWidth(widthMode) }
                                    ) {
                                        Text(
                                            text = "${widthMode.label} Width",
                                            color = if (selected) OneUiColors.Blue else OneUiColors.TextSecondary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))

                            Box(
                                modifier = if (state.mockupWidthMode == MockupWidthMode.COVER) {
                                    Modifier.widthIn(max = 276.dp)
                                } else {
                                    Modifier.fillMaxWidth()
                                }
                            ) {
                                OneUi95MockupPreview(
                                    fontFile = activeFile,
                                    regularVariation = currentVariation,
                                    boldVariation = boldVariation,
                                    sampleName = sample,
                                    scaleFactor = scaleFactor,
                                    lineHeightMult = lineHeightMult,
                                    letterSpacingEm = letterSpacingEm
                                )
                            }
                        }
                    }

                    PreviewMode.COMPARE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompareColumn(
                                label = "Original",
                                accent = OneUiColors.TextSecondary,
                                fontFile = activeFile,
                                variation = defaultVariation,
                                sample = sample,
                                scaleFactor = 1f,
                                lineHeightMult = 1f,
                                letterSpacingEm = 0f,
                                modifier = Modifier.weight(1f)
                            )
                            CompareColumn(
                                label = "Tuned",
                                accent = OneUiColors.Blue,
                                fontFile = activeFile,
                                variation = state.buildVariationSettings(),
                                sample = sample,
                                scaleFactor = state.fontScalePct / 100f,
                                lineHeightMult = state.lineHeightPct / 100f,
                                letterSpacingEm = state.extraTracking / 1000f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverageBadgeRow(coverage: FontCoverage) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        OneUiBadgePill(
            label = if (coverage.missingAsciiCount == 0) "ASCII OK" else "${coverage.missingAsciiCount} missing",
            textColor = if (coverage.missingAsciiCount == 0) OneUiColors.GreenText else OneUiColors.AmberText,
            containerColor = if (coverage.missingAsciiCount == 0) OneUiColors.GreenTint else OneUiColors.AmberTint
        )
        if (coverage.hasRupee) {
            OneUiBadgePill("₹", OneUiColors.GreenText, OneUiColors.GreenTint)
        }
        if (coverage.hasTabularNums) {
            OneUiBadgePill("tnum", OneUiColors.Blue, OneUiColors.BlueTint)
        }
        if (coverage.hasExtendedLatin) {
            OneUiBadgePill("Ext Latin", OneUiColors.TextSecondary, OneUiColors.SubCard)
        }
        if (coverage.hasDevanagari) {
            OneUiBadgePill("Devanagari", OneUiColors.GreenText, OneUiColors.GreenTint)
        }
        if (coverage.hasTamil) {
            OneUiBadgePill("Tamil", OneUiColors.GreenText, OneUiColors.GreenTint)
        }
        if (coverage.hasTelugu) {
            OneUiBadgePill("Telugu", OneUiColors.GreenText, OneUiColors.GreenTint)
        }
    }
}

@Composable
private fun CompareColumn(
    label: String,
    accent: Color,
    fontFile: File,
    variation: String,
    sample: String,
    scaleFactor: Float,
    lineHeightMult: Float,
    letterSpacingEm: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = OneUiShapes.SubCard,
        color = OneUiColors.SubCard,
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LiveVariableFontText(
                text = sample,
                fontFile = fontFile,
                variationSettings = variation,
                textSizeSp = 17f * scaleFactor,
                textColor = OneUiColors.TextPrimary,
                letterSpacingEm = letterSpacingEm,
                lineHeightMultiplier = lineHeightMult,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            LiveVariableFontText(
                text = "09:41 · ₹1,299",
                fontFile = fontFile,
                variationSettings = variation,
                textSizeSp = 12.5f * scaleFactor,
                textColor = OneUiColors.TextSecondary,
                letterSpacingEm = letterSpacingEm,
                lineHeightMultiplier = lineHeightMult,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun OneUi95MockupPreview(
    fontFile: File,
    regularVariation: String,
    boldVariation: String,
    sampleName: String,
    scaleFactor: Float,
    lineHeightMult: Float,
    letterSpacingEm: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OneUiShapes.SubCard)
            .background(Color(0xFF08080A))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Lockscreen Depth Clock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF131318))
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiveVariableFontText(
                text = "09:41",
                fontFile = fontFile,
                variationSettings = regularVariation,
                textSizeSp = 30f * scaleFactor,
                textColor = OneUiColors.TextPrimary,
                letterSpacingEm = letterSpacingEm,
                lineHeightMultiplier = lineHeightMult,
                modifier = Modifier.fillMaxWidth()
            )
            LiveVariableFontText(
                text = "Tue, 29 December",
                fontFile = fontFile,
                variationSettings = regularVariation,
                textSizeSp = 11.5f * scaleFactor,
                textColor = OneUiColors.TextSecondary,
                letterSpacingEm = letterSpacingEm,
                lineHeightMultiplier = lineHeightMult,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 2. One UI 9.5 Quick Panel Mini Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = OneUiShapes.Pill,
                color = OneUiColors.BlueDeep,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    LiveVariableFontText(
                        text = "Wi-Fi",
                        fontFile = fontFile,
                        variationSettings = boldVariation,
                        textSizeSp = 11.5f * scaleFactor,
                        textColor = Color.White,
                        gravity = Gravity.START,
                        letterSpacingEm = letterSpacingEm,
                        lineHeightMultiplier = lineHeightMult,
                        maxLines = 1
                    )
                }
            }
            Surface(
                shape = OneUiShapes.Pill,
                color = OneUiColors.SubCard,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = OneUiColors.TextSecondary, modifier = Modifier.size(13.dp))
                    LiveVariableFontText(
                        text = "Bluetooth",
                        fontFile = fontFile,
                        variationSettings = regularVariation,
                        textSizeSp = 11.5f * scaleFactor,
                        textColor = OneUiColors.TextPrimary,
                        gravity = Gravity.START,
                        letterSpacingEm = letterSpacingEm,
                        lineHeightMultiplier = lineHeightMult,
                        maxLines = 1
                    )
                }
            }
        }

        // 3. WhatsApp Chat (Regular vs Bold contrast)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0E1214))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 12.dp),
                color = OneUiColors.WhatsAppIncoming,
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                    LiveVariableFontText(
                        text = sampleName,
                        fontFile = fontFile,
                        variationSettings = boldVariation,
                        textSizeSp = 11.5f * scaleFactor,
                        textColor = OneUiColors.GreenText,
                        gravity = Gravity.START,
                        letterSpacingEm = letterSpacingEm,
                        lineHeightMultiplier = lineHeightMult,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LiveVariableFontText(
                        text = "Looks crisp on Z Fold!",
                        fontFile = fontFile,
                        variationSettings = regularVariation,
                        textSizeSp = 12.5f * scaleFactor,
                        textColor = OneUiColors.TextPrimary,
                        gravity = Gravity.START,
                        letterSpacingEm = letterSpacingEm,
                        lineHeightMultiplier = lineHeightMult,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 4.dp, bottomEnd = 12.dp, bottomStart = 12.dp),
                    color = OneUiColors.WhatsAppOutgoing,
                    modifier = Modifier.fillMaxWidth(0.76f)
                ) {
                    LiveVariableFontText(
                        text = "One UI 9.5 ready ✓",
                        fontFile = fontFile,
                        variationSettings = regularVariation,
                        textSizeSp = 12.5f * scaleFactor,
                        textColor = OneUiColors.TextPrimary,
                        gravity = Gravity.START,
                        letterSpacingEm = letterSpacingEm,
                        lineHeightMultiplier = lineHeightMult,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 4. Settings row
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = OneUiColors.SubCard,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    LiveVariableFontText(
                        text = "Display & Font style",
                        fontFile = fontFile,
                        variationSettings = boldVariation,
                        textSizeSp = 13f * scaleFactor,
                        textColor = OneUiColors.TextPrimary,
                        gravity = Gravity.START,
                        letterSpacingEm = letterSpacingEm,
                        lineHeightMultiplier = lineHeightMult,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LiveVariableFontText(
                        text = "One UI 9.5 · True-Black AMOLED",
                        fontFile = fontFile,
                        variationSettings = regularVariation,
                        textSizeSp = 11f * scaleFactor,
                        textColor = OneUiColors.TextSecondary,
                        gravity = Gravity.START,
                        letterSpacingEm = letterSpacingEm,
                        lineHeightMultiplier = lineHeightMult,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = OneUiColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun StudioActionDock(
    state: StudioUiState,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleCompare: () -> Unit,
    onResetAxes: () -> Unit,
    onCopyCss: () -> Unit,
    onApply: () -> Unit
) {
    Surface(
        shape = OneUiShapes.Pill,
        color = OneUiColors.Card,
        border = BorderStroke(0.7.dp, OneUiColors.Divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onUndo,
                    enabled = state.canUndo,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (state.canUndo) OneUiColors.TextPrimary else OneUiColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = state.canRedo,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (state.canRedo) OneUiColors.TextPrimary else OneUiColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleCompare,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (state.isComparingOriginal) OneUiColors.AmberTint else Color.Transparent)
                ) {
                    Icon(
                        Icons.Rounded.Compare,
                        contentDescription = "Compare Original",
                        tint = if (state.isComparingOriginal) OneUiColors.AmberText else OneUiColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onResetAxes,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Rounded.RestartAlt,
                        contentDescription = "Reset all",
                        tint = OneUiColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onCopyCss,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Copy CSS",
                        tint = OneUiColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Button(
                onClick = onApply,
                shape = OneUiShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OneUiColors.BlueDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = "Apply",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioControlPanel(
    state: StudioUiState,
    presets: List<StylePreset>,
    onSelectControlTab: (StudioControlTab) -> Unit,
    onApplyPreset: (StylePreset) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onDeleteCustomPreset: (CustomPreset) -> Unit,
    onOpenSavePreset: () -> Unit,
    onUpdateAxis: (String, Float) -> Unit,
    onResetSingleAxis: (String) -> Unit,
    onUpdateFontScale: (Float) -> Unit,
    onUpdateLineHeight: (Float) -> Unit,
    onUpdateExtraTracking: (Float) -> Unit,
    onUpdateBoldWeight: (Float) -> Unit,
    onMatchBoldToRegular: () -> Unit
) {
    val meta = state.metadata ?: return
    val activeFile = state.activeFontFile ?: return

    Surface(
        shape = OneUiShapes.Card,
        color = OneUiColors.Card,
        border = BorderStroke(0.7.dp, OneUiColors.Divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Contextual control tabs (Camera / Enhance-X style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(OneUiShapes.Pill)
                    .background(OneUiColors.SubCard)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                StudioControlTab.entries.forEach { tab ->
                    val selected = state.studioControlTab == tab
                    Surface(
                        shape = OneUiShapes.Pill,
                        color = if (selected) OneUiColors.Elevated else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clip(OneUiShapes.Pill)
                            .clickable { onSelectControlTab(tab) }
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) OneUiColors.TextPrimary else OneUiColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            when (state.studioControlTab) {
                StudioControlTab.PRESETS -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val isSelected = state.selectedPreset == preset.label
                            Surface(
                                shape = OneUiShapes.Pill,
                                color = if (isSelected) OneUiColors.BlueTint else OneUiColors.SubCard,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isSelected) OneUiColors.BlueBorder else OneUiColors.Divider
                                ),
                                modifier = Modifier
                                    .clip(OneUiShapes.Pill)
                                    .clickable { onApplyPreset(preset) }
                            ) {
                                Text(
                                    text = preset.label,
                                    color = if (isSelected) OneUiColors.Blue else OneUiColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                )
                            }
                        }

                        state.customPresets.forEach { custom ->
                            val isSelected = state.selectedPreset == custom.label
                            Surface(
                                shape = OneUiShapes.Pill,
                                color = if (isSelected) OneUiColors.GreenTint else OneUiColors.SubCard,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isSelected) OneUiColors.GreenText else OneUiColors.GreenBorder
                                ),
                                modifier = Modifier
                                    .clip(OneUiShapes.Pill)
                                    .clickable { onApplyCustomPreset(custom) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                ) {
                                    Text(
                                        text = custom.label,
                                        color = OneUiColors.GreenText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete preset",
                                        tint = OneUiColors.TextSecondary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onDeleteCustomPreset(custom) }
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = OneUiShapes.Pill,
                            color = OneUiColors.BlueTint,
                            border = BorderStroke(0.8.dp, OneUiColors.BlueBorder),
                            modifier = Modifier
                                .clip(OneUiShapes.Pill)
                                .clickable(onClick = onOpenSavePreset)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = OneUiColors.Blue, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Save", color = OneUiColors.Blue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                StudioControlTab.AXES -> {
                    Text(
                        text = "Double-tap any axis card to reset it to default",
                        color = OneUiColors.TextTertiary,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val useSingleColumn = maxWidth < 310.dp
                        if (useSingleColumn) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                meta.axes.forEach { axis ->
                                    val value = state.axisValues[axis.tag] ?: axis.defaultValue
                                    OneUiAxisSliderCell(
                                        axis = axis,
                                        value = value,
                                        onValueChange = { onUpdateAxis(axis.tag, it) },
                                        onReset = { onResetSingleAxis(axis.tag) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                meta.axes.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { axis ->
                                            val value = state.axisValues[axis.tag] ?: axis.defaultValue
                                            OneUiAxisSliderCell(
                                                axis = axis,
                                                value = value,
                                                onValueChange = { onUpdateAxis(axis.tag, it) },
                                                onReset = { onResetSingleAxis(axis.tag) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StudioControlTab.SPACING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Universal metrics baked into both static & variable exports",
                            color = OneUiColors.TextTertiary,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OneUiTuningSliderCell(
                                label = "Font Scale",
                                valueText = "${String.format(Locale.US, "%.0f", state.fontScalePct)}%",
                                value = state.fontScalePct,
                                defaultValue = 100f,
                                valueRange = 85f..115f,
                                onValueChange = onUpdateFontScale,
                                modifier = Modifier.weight(1f)
                            )
                            OneUiTuningSliderCell(
                                label = "Line Height",
                                valueText = "${String.format(Locale.US, "%.0f", state.lineHeightPct)}%",
                                value = state.lineHeightPct,
                                defaultValue = 100f,
                                valueRange = 80f..140f,
                                onValueChange = onUpdateLineHeight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OneUiTuningSliderCell(
                            label = "Extra Tracking",
                            valueText = if (state.extraTracking > 0f) {
                                "+${String.format(Locale.US, "%.0f", state.extraTracking)}"
                            } else {
                                String.format(Locale.US, "%.0f", state.extraTracking)
                            },
                            value = state.extraTracking,
                            defaultValue = 0f,
                            valueRange = -60f..120f,
                            onValueChange = onUpdateExtraTracking,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                StudioControlTab.BOLD -> {
                    val wghtAxis = meta.axes.firstOrNull { it.tag == "wght" }
                    if (wghtAxis != null) {
                        val regW = state.axisValues["wght"] ?: wghtAxis.defaultValue
                        Surface(
                            shape = OneUiShapes.SubCard,
                            color = OneUiColors.SubCard,
                            border = BorderStroke(0.7.dp, OneUiColors.Divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Independent Bold Weight", color = OneUiColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = OneUiShapes.Pill,
                                            color = OneUiColors.Elevated,
                                            modifier = Modifier
                                                .clip(OneUiShapes.Pill)
                                                .clickable(onClick = onMatchBoldToRegular)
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
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }
                                Text(
                                    text = "Regular stays at ${regW.toInt()} · Bold renders at ${state.customBoldWeight.toInt()}",
                                    color = OneUiColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                                Slider(
                                    value = state.customBoldWeight.coerceIn(wghtAxis.min, wghtAxis.max),
                                    onValueChange = onUpdateBoldWeight,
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

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = OneUiColors.Divider, thickness = 0.6.dp)
                        Spacer(Modifier.height(10.dp))

                        // Weight ladder preview
                        val ladderWeights = listOf(200f, 400f, 600f, state.customBoldWeight)
                        val ladderLabels = listOf("Light 200", "Regular 400", "SemiBold 600", "Bold ${state.customBoldWeight.toInt()}")
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ladderWeights.zip(ladderLabels).forEach { (w, lbl) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = lbl,
                                        color = OneUiColors.TextTertiary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.width(86.dp)
                                    )
                                    LiveVariableFontText(
                                        text = "One UI 9.5 Typography",
                                        fontFile = activeFile,
                                        variationSettings = state.buildVariationSettings(mapOf("wght" to w.coerceIn(wghtAxis.min, wghtAxis.max))),
                                        textSizeSp = 15f,
                                        textColor = OneUiColors.TextPrimary,
                                        gravity = Gravity.START,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "This font does not expose a weight (wght) axis.",
                            color = OneUiColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
