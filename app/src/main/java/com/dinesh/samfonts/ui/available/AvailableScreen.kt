package com.dinesh.samfonts.ui.available

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dinesh.samfonts.model.AvailableFontEntry
import com.dinesh.samfonts.model.LibraryFilter
import com.dinesh.samfonts.ui.StudioUiState
import com.dinesh.samfonts.ui.adaptive.FoldablePosture
import com.dinesh.samfonts.ui.components.OneUiActionTile
import com.dinesh.samfonts.ui.components.OneUiBadgePill
import com.dinesh.samfonts.ui.components.OneUiCollapsibleHeader
import com.dinesh.samfonts.ui.components.OneUiSectionHeader
import com.dinesh.samfonts.ui.components.StaticFontPreviewText
import com.dinesh.samfonts.ui.theme.OneUiColors
import com.dinesh.samfonts.ui.theme.OneUiShapes
import java.util.Locale

@Composable
fun AvailableScreen(
    state: StudioUiState,
    posture: FoldablePosture,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onAddSingleFont: () -> Unit,
    onAddFolder: () -> Unit,
    onOpenFontInStudio: (AvailableFontEntry) -> Unit,
    onDeleteAvailable: (AvailableFontEntry) -> Unit
) {
    val query = state.searchQuery.trim().lowercase(Locale.US)
    val filtered = remember(state.availableFonts, query, state.libraryFilter) {
        val base = if (query.isEmpty()) state.availableFonts
        else state.availableFonts.filter {
            it.displayName.lowercase(Locale.US).contains(query) ||
                it.fileName.lowercase(Locale.US).contains(query)
        }
        when (state.libraryFilter) {
            LibraryFilter.ALL -> base
            LibraryFilter.RECENT -> base.sortedByDescending { it.addedAt }.take(12)
        }
    }

    val scrollState = rememberScrollState()
    val collapse = (scrollState.value / 180f).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp)
            .padding(bottom = if (posture.useNavRail) 32.dp else 112.dp)
    ) {
        OneUiCollapsibleHeader(
            title = "Library",
            subtitle = "${state.availableFonts.size} local font(s) ready to synthesize",
            collapseFraction = collapse,
            isSearchVisible = state.isSearchVisible,
            searchQuery = state.searchQuery,
            onToggleSearch = onToggleSearch,
            onSearchChange = onSearchChange
        )

        // Compact 2-column action strip keeps font previews above the fold
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OneUiActionTile(
                icon = Icons.Rounded.NoteAdd,
                title = "Add Font",
                subtitle = "Pick a .ttf or .otf file",
                accent = OneUiColors.Blue,
                onClick = onAddSingleFont,
                modifier = Modifier.weight(1f)
            )
            OneUiActionTile(
                icon = Icons.Rounded.Folder,
                title = "Add Folder",
                subtitle = "Batch load all fonts",
                accent = OneUiColors.GreenText,
                onClick = onAddFolder,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(18.dp))

        // Filter pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryFilter.entries.forEach { filter ->
                val selected = state.libraryFilter == filter
                Surface(
                    shape = OneUiShapes.Pill,
                    color = if (selected) OneUiColors.BlueTint else OneUiColors.Card,
                    border = BorderStroke(
                        0.75.dp,
                        if (selected) OneUiColors.BlueBorder else OneUiColors.Divider
                    ),
                    modifier = Modifier
                        .clip(OneUiShapes.Pill)
                        .clickable { onSelectFilter(filter) }
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) OneUiColors.Blue else OneUiColors.TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        if (filtered.isEmpty()) {
            Surface(
                shape = OneUiShapes.Card,
                color = OneUiColors.Card,
                border = BorderStroke(0.7.dp, OneUiColors.Divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (query.isEmpty()) {
                            "No fonts yet.\nTap Add Font or Add Folder above to import .ttf / .otf files."
                        } else {
                            "No fonts match \"$query\""
                        },
                        color = OneUiColors.TextSecondary,
                        fontSize = 14.5.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                }
            }
        } else {
            OneUiSectionHeader(title = "Local Fonts", count = filtered.size)

            if (posture.useTwoPane) {
                // 2-column grid on unfolded Foldables / Tablets / DeX
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    filtered.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { entry ->
                                LibraryGridCard(
                                    entry = entry,
                                    onOpen = { onOpenFontInStudio(entry) },
                                    onDelete = { onDeleteAvailable(entry) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = OneUiShapes.Card,
                    color = OneUiColors.Card,
                    border = BorderStroke(0.7.dp, OneUiColors.Divider)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        filtered.forEachIndexed { index, entry ->
                            val ext = entry.fileName.substringAfterLast('.', "ttf").uppercase(Locale.US)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFontInStudio(entry) }
                                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StaticFontPreviewText(
                                        text = entry.displayName,
                                        fontPath = entry.filePath,
                                        textSizeSp = 18f,
                                        textColor = OneUiColors.TextPrimary,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OneUiBadgePill(
                                            label = ext,
                                            textColor = OneUiColors.TextSecondary,
                                            containerColor = OneUiColors.SubCard
                                        )
                                        Text(
                                            text = "Tap to customize",
                                            color = OneUiColors.TextTertiary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteAvailable(entry) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove",
                                        tint = OneUiColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = OneUiColors.TextTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (index < filtered.lastIndex) {
                                HorizontalDivider(
                                    color = OneUiColors.Divider,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryGridCard(
    entry: AvailableFontEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = entry.fileName.substringAfterLast('.', "ttf").uppercase(Locale.US)
    Surface(
        shape = OneUiShapes.Card,
        color = OneUiColors.Card,
        border = BorderStroke(0.7.dp, OneUiColors.Divider),
        modifier = modifier
            .clip(OneUiShapes.Card)
            .clickable(onClick = onOpen)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OneUiBadgePill(
                    label = ext,
                    textColor = OneUiColors.Blue,
                    containerColor = OneUiColors.BlueTint
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove",
                        tint = OneUiColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            StaticFontPreviewText(
                text = entry.displayName,
                fontPath = entry.filePath,
                textSizeSp = 20f,
                textColor = OneUiColors.TextPrimary,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            StaticFontPreviewText(
                text = "Aa Bb 0123 ₹",
                fontPath = entry.filePath,
                textSizeSp = 13f,
                textColor = OneUiColors.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
