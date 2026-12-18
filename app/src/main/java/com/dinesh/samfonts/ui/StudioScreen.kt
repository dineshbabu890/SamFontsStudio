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
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dinesh.samfonts.model.ExportMode
import com.dinesh.samfonts.model.FontAxis
import java.io.File
import java.util.Locale

private val AmoledBlack = Color(0xFF000000)
private val OneUiCard = Color(0xFF141416)
private val OneUiChipBg = Color(0xFF232326)
private val OneUiChipBorder = Color(0xFF34343A)
private val OneUiDivider = Color(0xFF242428)
private val OneUiBlue = Color(0xFF4285F4)
private val RootGreen = Color(0xFF34C759)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextSecondary = Color(0xFFA0A0A8)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(viewModel: StudioViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showExportSheet by remember { mutableStateOf(false) }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFontFromUri(uri)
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
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AmoledBlack)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = state.metadata?.familyName ?: "SamFonts Studio",
                            color = TextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.metadata != null) {
                                val badge = if (state.metadata!!.wasSynthesized) {
                                    "Synthesized 6-Axis VF"
                                } else {
                                    "Native VF (${state.metadata!!.axes.size} axes)"
                                }
                                Text(text = badge, color = OneUiBlue, fontSize = 11.sp)
                            }
                            Text(
                                text = if (state.hasRoot) "Root Active" else "No Root",
                                color = if (state.hasRoot) RootGreen else TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = OneUiChipBg,
                            border = BorderStroke(1.dp, OneUiChipBorder),
                            modifier = Modifier.clickable {
                                fontPickerLauncher.launch(arrayOf("*/*"))
                            }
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

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = OneUiChipBg,
                            border = BorderStroke(1.dp, OneUiChipBorder),
                            modifier = Modifier.clickable { viewModel.resetSystemFontRoot() }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Reset System Font",
                                tint = TextPrimary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(18.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = OneUiChipBg,
                            border = BorderStroke(1.dp, OneUiChipBorder),
                            modifier = Modifier.clickable { viewModel.openSamsungFontSettings() }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Samsung Font Settings",
                                tint = TextPrimary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (state.metadata == null || state.activeFontFile == null) {
                    EmptyStudioCard(
                        onPickFont = { fontPickerLauncher.launch(arrayOf("*/*")) }
                    )
                } else {
                    val variationSettings = state.buildVariationSettings()
                    val activeFile = state.activeFontFile!!
                    val meta = state.metadata!!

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
                                textSizeSp = 38f,
                                textColor = TextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                            )

                            HorizontalDivider(
                                color = OneUiDivider,
                                thickness = 0.7.dp,
                                modifier = Modifier.padding(vertical = 14.dp)
                            )

                            LiveVariableFontText(
                                text = state.previewSampleText.ifBlank { "The quick brown fox jumps over the lazy dog" },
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
                                    onValueChange = viewModel::updatePreviewText,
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
                                viewModel.presets.forEach { preset ->
                                    val isSelected = state.selectedPreset == preset.label
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isSelected) OneUiBlue.copy(alpha = 0.22f) else OneUiChipBg,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) OneUiBlue else OneUiChipBorder
                                        ),
                                        modifier = Modifier.clickable { viewModel.applyPreset(preset) }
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
                                                onValueChange = { viewModel.updateAxis(axis.tag, it) },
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
                                TextButton(onClick = { viewModel.resetAxes() }) {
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
                                        modifier = Modifier.clickable { viewModel.copyCssToClipboard() }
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
                                        onClick = { showExportSheet = true },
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

                // Primary One UI 9 Root Apply (writes /data/app_fonts/0 + sans.loc + flip_font_style live refresh)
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
                    Text("Apply System-Wide Now (One UI 9 Root)", fontWeight = FontWeight.SemiBold)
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

@Composable
private fun EmptyStudioCard(onPickFont: () -> Unit) {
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
                text = "Select any static or variable .ttf / .otf font from your phone. Static fonts are upgraded on-device into a 6-axis dynamic variable font, then applied system-wide on One UI 9 via Root.",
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
