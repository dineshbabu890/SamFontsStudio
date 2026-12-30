package com.dinesh.samfonts.ui.installed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dinesh.samfonts.model.InstalledFontEntry
import com.dinesh.samfonts.ui.StudioUiState
import com.dinesh.samfonts.ui.adaptive.FoldablePosture
import com.dinesh.samfonts.ui.components.OneUiBadgePill
import com.dinesh.samfonts.ui.components.OneUiCollapsibleHeader
import com.dinesh.samfonts.ui.components.OneUiSectionHeader
import com.dinesh.samfonts.ui.components.OneUiToggleRow
import com.dinesh.samfonts.ui.components.StaticFontPreviewText
import com.dinesh.samfonts.ui.theme.OneUiColors
import com.dinesh.samfonts.ui.theme.OneUiShapes
import java.util.Locale

@Composable
fun InstalledScreen(
    state: StudioUiState,
    posture: FoldablePosture,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onResetDefault: () -> Unit,
    onSelectInstalledFont: (InstalledFontEntry) -> Unit,
    onToggleFavorite: (InstalledFontEntry) -> Unit,
    onApplyNow: (InstalledFontEntry) -> Unit,
    onEditInStudio: (InstalledFontEntry) -> Unit,
    onDelete: (InstalledFontEntry) -> Unit,
    onToggleRestartApps: (Boolean) -> Unit,
    onToggleRestartHome: (Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    val query = state.searchQuery.trim().lowercase(Locale.US)
    val filtered = remember(state.installedFonts, query) {
        if (query.isEmpty()) state.installedFonts
        else state.installedFonts.filter { it.displayName.lowercase(Locale.US).contains(query) }
    }
    val showDefaultRow = query.isEmpty() || "default".contains(query)
    val totalCount = (if (showDefaultRow) 1 else 0) + filtered.size

    val activeMatchedEntry = remember(state.activeSystemFont, state.installedFonts) {
        state.installedFonts.firstOrNull {
            it.displayName.equals(state.activeSystemFont.displayName, ignoreCase = true)
        }
    }

    val selectedDetailEntry = remember(state.selectedInstalledId, state.installedFonts, activeMatchedEntry) {
        state.installedFonts.firstOrNull { it.id == state.selectedInstalledId }
            ?: activeMatchedEntry
            ?: state.installedFonts.firstOrNull()
    }

    if (posture.useTwoPane) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            val leftScroll = rememberScrollState()
            val collapse = (leftScroll.value / 180f).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(leftScroll)
                    .padding(bottom = 28.dp)
            ) {
                OneUiCollapsibleHeader(
                    title = "My Fonts",
                    subtitle = if (state.hasRoot) "Root ready · ${state.activeSystemFont.displayName}" else "FlipFont / Export mode",
                    collapseFraction = collapse,
                    isSearchVisible = state.isSearchVisible,
                    searchQuery = state.searchQuery,
                    onToggleSearch = onToggleSearch,
                    onSearchChange = onSearchChange,
                    extraActionIcon = Icons.Rounded.Settings,
                    extraActionContentDescription = "Samsung Font Settings",
                    onExtraAction = onOpenSettings
                )
                AppliedHeroCard(
                    state = state,
                    activeMatchedEntry = activeMatchedEntry,
                    onSelect = { activeMatchedEntry?.let(onSelectInstalledFont) },
                    onEdit = { activeMatchedEntry?.let(onEditInStudio) },
                    onReset = onResetDefault
                )
                Spacer(Modifier.height(20.dp))
                OneUiSectionHeader(title = "All Installed", count = totalCount)
                InstalledListCard(
                    showDefaultRow = showDefaultRow,
                    filtered = filtered,
                    selectedId = selectedDetailEntry?.id,
                    onResetDefault = onResetDefault,
                    onSelect = onSelectInstalledFont,
                    onToggleFavorite = onToggleFavorite
                )
            }

            Spacer(Modifier.width(posture.hingeWidthDp.coerceAtLeast(16.dp)))

            // Detail inspector pane on unfolded screens / Book Mode
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 24.dp, bottom = 28.dp)
            ) {
                if (selectedDetailEntry != null) {
                    InstalledDetailPane(
                        entry = selectedDetailEntry,
                        restartUserApps = state.restartUserAppsAfterApply,
                        restartOneUiHome = state.restartOneUiHomeAfterApply,
                        onToggleRestartApps = onToggleRestartApps,
                        onToggleRestartHome = onToggleRestartHome,
                        onToggleFavorite = { onToggleFavorite(selectedDetailEntry) },
                        onApplyNow = { onApplyNow(selectedDetailEntry) },
                        onEditInStudio = { onEditInStudio(selectedDetailEntry) },
                        onDelete = { onDelete(selectedDetailEntry) }
                    )
                } else {
                    Surface(
                        shape = OneUiShapes.Card,
                        color = OneUiColors.Card,
                        border = BorderStroke(0.7.dp, OneUiColors.Divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "One UI 9.5 System Default",
                                color = OneUiColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Customize a font in Studio or pick one from Library to save and switch instantly here.",
                                color = OneUiColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    } else {
        val scrollState = rememberScrollState()
        val collapse = (scrollState.value / 180f).coerceIn(0f, 1f)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(bottom = 112.dp)
        ) {
            OneUiCollapsibleHeader(
                title = "My Fonts",
                subtitle = if (state.hasRoot) "Root ready · One UI 9.5" else "FlipFont & Export mode",
                collapseFraction = collapse,
                isSearchVisible = state.isSearchVisible,
                searchQuery = state.searchQuery,
                onToggleSearch = onToggleSearch,
                onSearchChange = onSearchChange,
                extraActionIcon = Icons.Rounded.Settings,
                extraActionContentDescription = "Samsung Font Settings",
                onExtraAction = onOpenSettings
            )

            AppliedHeroCard(
                state = state,
                activeMatchedEntry = activeMatchedEntry,
                onSelect = { activeMatchedEntry?.let(onSelectInstalledFont) },
                onEdit = { activeMatchedEntry?.let(onEditInStudio) },
                onReset = onResetDefault
            )

            Spacer(Modifier.height(22.dp))

            OneUiSectionHeader(title = "All Installed", count = totalCount)
            InstalledListCard(
                showDefaultRow = showDefaultRow,
                filtered = filtered,
                selectedId = null,
                onResetDefault = onResetDefault,
                onSelect = onSelectInstalledFont,
                onToggleFavorite = onToggleFavorite
            )
        }
    }
}

@Composable
private fun AppliedHeroCard(
    state: StudioUiState,
    activeMatchedEntry: InstalledFontEntry?,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onReset: () -> Unit
) {
    OneUiSectionHeader(
        title = "Currently Applied",
        trailing = {
            OneUiBadgePill(
                label = if (state.hasRoot) "Root" else "No Root",
                textColor = if (state.hasRoot) OneUiColors.GreenText else OneUiColors.AmberText,
                containerColor = if (state.hasRoot) OneUiColors.GreenTint else OneUiColors.AmberTint
            )
        }
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OneUiShapes.Card)
            .clickable(enabled = activeMatchedEntry != null, onClick = onSelect),
        shape = OneUiShapes.Card,
        color = OneUiColors.Card,
        border = BorderStroke(0.75.dp, OneUiColors.GlassBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StaticFontPreviewText(
                    text = state.activeSystemFont.displayName,
                    fontPath = activeMatchedEntry?.regularPath,
                    textSizeSp = 22f,
                    textColor = OneUiColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                OneUiBadgePill(
                    label = if (state.activeSystemFont.isDefault) "System" else "Active",
                    textColor = if (state.activeSystemFont.isDefault) OneUiColors.TextSecondary else OneUiColors.GreenText,
                    containerColor = if (state.activeSystemFont.isDefault) OneUiColors.SystemPillBg else OneUiColors.GreenTint
                )
            }

            if (activeMatchedEntry != null) {
                Spacer(Modifier.height(8.dp))
                val wght = activeMatchedEntry.axisValues["wght"]?.toInt()
                val summary = buildList {
                    if (wght != null) add("Reg $wght")
                    if (activeMatchedEntry.boldWeight > 0f) add("Bold ${activeMatchedEntry.boldWeight.toInt()}")
                    if (kotlin.math.abs(activeMatchedEntry.fontScalePct - 100f) >= 0.5f) {
                        add("${activeMatchedEntry.fontScalePct.toInt()}%")
                    }
                }
                if (summary.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        summary.forEach { chip ->
                            OneUiBadgePill(
                                label = chip,
                                textColor = OneUiColors.TextSecondary,
                                containerColor = OneUiColors.SubCard
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = OneUiShapes.Pill,
                        color = OneUiColors.BlueTint,
                        modifier = Modifier
                            .clip(OneUiShapes.Pill)
                            .clickable(onClick = onEdit)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = OneUiColors.Blue, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Tune in Studio", color = OneUiColors.Blue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        shape = OneUiShapes.Pill,
                        color = OneUiColors.SubCard,
                        modifier = Modifier
                            .clip(OneUiShapes.Pill)
                            .clickable(onClick = onReset)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = OneUiColors.TextSecondary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", color = OneUiColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledListCard(
    showDefaultRow: Boolean,
    filtered: List<InstalledFontEntry>,
    selectedId: String?,
    onResetDefault: () -> Unit,
    onSelect: (InstalledFontEntry) -> Unit,
    onToggleFavorite: (InstalledFontEntry) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = OneUiShapes.Card,
        color = OneUiColors.Card,
        border = BorderStroke(0.7.dp, OneUiColors.Divider)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showDefaultRow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onResetDefault() }
                        .padding(horizontal = 20.dp, vertical = 17.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Default",
                        color = OneUiColors.TextPrimary,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Normal
                    )
                    OneUiBadgePill(
                        label = "System",
                        textColor = OneUiColors.TextSecondary,
                        containerColor = OneUiColors.SystemPillBg
                    )
                }
                if (filtered.isNotEmpty()) {
                    HorizontalDivider(
                        color = OneUiColors.Divider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            filtered.forEachIndexed { index, entry ->
                val isSelected = selectedId == entry.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) OneUiColors.BlueTint.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onSelect(entry) }
                        .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StaticFontPreviewText(
                        text = entry.displayName,
                        fontPath = entry.regularPath,
                        textSizeSp = 18f,
                        textColor = OneUiColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OneUiBadgePill(
                        label = entry.sourceTag,
                        textColor = OneUiColors.GreenText,
                        containerColor = OneUiColors.GreenTint
                    )
                    IconButton(
                        onClick = { onToggleFavorite(entry) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (entry.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Pin font",
                            tint = if (entry.isFavorite) OneUiColors.AmberText else OneUiColors.TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (index < filtered.lastIndex) {
                    HorizontalDivider(
                        color = OneUiColors.Divider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledDetailPane(
    entry: InstalledFontEntry,
    restartUserApps: Boolean,
    restartOneUiHome: Boolean,
    onToggleRestartApps: (Boolean) -> Unit,
    onToggleRestartHome: (Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onApplyNow: () -> Unit,
    onEditInStudio: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = OneUiShapes.Card,
        color = OneUiColors.Card,
        border = BorderStroke(0.75.dp, OneUiColors.GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StaticFontPreviewText(
                    text = entry.displayName,
                    fontPath = entry.regularPath,
                    textSizeSp = 26f,
                    textColor = OneUiColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (entry.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Pin font",
                        tint = if (entry.isFavorite) OneUiColors.AmberText else OneUiColors.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(OneUiShapes.SubCard)
                    .background(OneUiColors.SubCard)
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StaticFontPreviewText(
                        text = "The quick brown fox jumps over the lazy dog.",
                        fontPath = entry.regularPath,
                        textSizeSp = 15f,
                        textColor = OneUiColors.TextPrimary,
                        maxLines = 2
                    )
                    StaticFontPreviewText(
                        text = "Bold heading · 0123456789 ₹1,299",
                        fontPath = entry.boldPath,
                        textSizeSp = 15f,
                        textColor = OneUiColors.GreenText,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            OneUiToggleRow(
                title = "Restart user apps after apply",
                subtitle = "Force-stops 3rd-party apps for instant refresh",
                checked = restartUserApps,
                onCheckedChange = onToggleRestartApps
            )
            Spacer(Modifier.height(8.dp))
            OneUiToggleRow(
                title = "Restart One UI Home after apply",
                subtitle = "Reloads launcher labels & folders",
                checked = restartOneUiHome,
                onCheckedChange = onToggleRestartHome
            )

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onApplyNow,
                shape = OneUiShapes.Button,
                colors = ButtonDefaults.buttonColors(containerColor = OneUiColors.BlueDeep),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Apply System-Wide (Root)", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onEditInStudio,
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
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = OneUiColors.RedText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete from My Fonts", color = OneUiColors.RedText)
            }
        }
    }
}
