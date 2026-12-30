package com.dinesh.samfonts.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dinesh.samfonts.model.AppTab
import com.dinesh.samfonts.model.FontAxis
import com.dinesh.samfonts.ui.theme.OneUiColors
import com.dinesh.samfonts.ui.theme.OneUiMotion
import com.dinesh.samfonts.ui.theme.OneUiShapes
import java.util.Locale

@Composable
fun OneUiCollapsibleHeader(
    title: String,
    subtitle: String?,
    collapseFraction: Float,
    isSearchVisible: Boolean,
    searchQuery: String,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    extraActionIcon: ImageVector? = null,
    extraActionContentDescription: String = "Action",
    onExtraAction: (() -> Unit)? = null
) {
    val clamped = collapseFraction.coerceIn(0f, 1f)
    val heroAlpha by animateFloatAsState(
        targetValue = (1f - clamped * 1.4f).coerceIn(0f, 1f),
        animationSpec = OneUiMotion.gentleSpring(),
        label = "heroAlpha"
    )
    val compactAlpha by animateFloatAsState(
        targetValue = if (clamped > 0.55f) 1f else 0f,
        animationSpec = OneUiMotion.gentleSpring(),
        label = "compactAlpha"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        // Expanded viewing-area hero header
        if (heroAlpha > 0.02f && !isSearchVisible) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 26.dp, bottom = 14.dp)
                    .alpha(heroAlpha),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = OneUiColors.TextPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    textAlign = TextAlign.Center
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = OneUiColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Spacer(Modifier.height(6.dp))
        }

        // Action row (search + extra action + compact title when scrolled)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSearchVisible) {
                Surface(
                    shape = OneUiShapes.Pill,
                    color = OneUiColors.Card,
                    border = BorderStroke(0.75.dp, OneUiColors.GlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = OneUiColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            cursorBrush = SolidColor(OneUiColors.Blue),
                            textStyle = TextStyle(color = OneUiColors.TextPrimary, fontSize = 15.sp),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text("Search fonts...", color = OneUiColors.TextSecondary, fontSize = 15.sp)
                                }
                                inner()
                            }
                        )
                    }
                }
            } else {
                Text(
                    text = title,
                    color = OneUiColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp)
                        .alpha(compactAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isSearchVisible) OneUiColors.BlueTint else OneUiColors.Card,
                border = BorderStroke(0.7.dp, OneUiColors.GlassBorder)
            ) {
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isSearchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = if (isSearchVisible) OneUiColors.Blue else OneUiColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (extraActionIcon != null && onExtraAction != null) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = OneUiColors.Card,
                    border = BorderStroke(0.7.dp, OneUiColors.GlassBorder)
                ) {
                    IconButton(
                        onClick = onExtraAction,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = extraActionIcon,
                            contentDescription = extraActionContentDescription,
                            tint = OneUiColors.TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OneUiSectionHeader(
    title: String,
    count: Int? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 6.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                color = OneUiColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    color = OneUiColors.TextTertiary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun OneUiBadgePill(
    label: String,
    textColor: Color = OneUiColors.TextPrimary,
    containerColor: Color = OneUiColors.SystemPillBg,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = OneUiShapes.Pill,
        color = containerColor,
        border = borderColor?.let { BorderStroke(0.7.dp, it) },
        modifier = modifier
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun OneUiActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color = OneUiColors.Blue,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = OneUiShapes.Card,
        color = OneUiColors.Card,
        border = BorderStroke(0.7.dp, OneUiColors.GlassBorder),
        modifier = modifier.clip(OneUiShapes.Card).clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = OneUiColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = OneUiColors.TextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    lineHeight = 15.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OneUiToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = OneUiShapes.SubCard,
        color = OneUiColors.SubCard,
        border = BorderStroke(0.7.dp, OneUiColors.Divider),
        modifier = Modifier
            .fillMaxWidth()
            .clip(OneUiShapes.SubCard)
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = OneUiColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = OneUiColors.TextSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = OneUiColors.Blue,
                    uncheckedThumbColor = OneUiColors.TextSecondary,
                    uncheckedTrackColor = Color(0xFF2B2B33)
                )
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OneUiAxisSliderCell(
    axis: FontAxis,
    value: Float,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val valueText = if (axis.max - axis.min <= 2f) {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    } else {
        String.format(Locale.US, "%.0f", value)
    }
    val isModified = kotlin.math.abs(value - axis.defaultValue) > (axis.max - axis.min) * 0.005f

    Surface(
        shape = OneUiShapes.SubCard,
        color = OneUiColors.SubCard,
        border = BorderStroke(
            0.7.dp,
            if (isModified) OneUiColors.BlueBorder.copy(alpha = 0.4f) else OneUiColors.Divider
        ),
        modifier = modifier.combinedClickable(
            onClick = {},
            onDoubleClick = onReset
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = axis.name,
                    color = OneUiColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = valueText,
                    color = if (isModified) OneUiColors.Blue else OneUiColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            Slider(
                value = value.coerceIn(axis.min, axis.max),
                onValueChange = onValueChange,
                valueRange = axis.min..axis.max,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = OneUiColors.Blue,
                    inactiveTrackColor = Color(0xFF2E2E36)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OneUiTuningSliderCell(
    label: String,
    valueText: String,
    value: Float,
    defaultValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isModified = kotlin.math.abs(value - defaultValue) >= 0.5f
    Surface(
        shape = OneUiShapes.SubCard,
        color = OneUiColors.SubCard,
        border = BorderStroke(
            0.7.dp,
            if (isModified) OneUiColors.BlueBorder.copy(alpha = 0.4f) else OneUiColors.Divider
        ),
        modifier = modifier.combinedClickable(
            onClick = {},
            onDoubleClick = { onValueChange(defaultValue) }
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = OneUiColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = valueText,
                    color = if (isModified) OneUiColors.Blue else OneUiColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = OneUiColors.Blue,
                    inactiveTrackColor = Color(0xFF2E2E36)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
            )
        }
    }
}

private val NavItems = listOf(
    Triple(AppTab.INSTALLED, Icons.Rounded.Description, "My Fonts"),
    Triple(AppTab.AVAILABLE, Icons.Rounded.FolderOpen, "Library"),
    Triple(AppTab.STUDIO, Icons.Rounded.Tune, "Studio")
)

/**
 * One UI 9.5 translucent frosted floating pill bottom navigation bar with spring indicator.
 */
@Composable
fun FloatingOneUiBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val selectedIndex = NavItems.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp),
        shape = OneUiShapes.FloatingBar,
        color = OneUiColors.GlassSurface,
        border = BorderStroke(0.8.dp, OneUiColors.GlassBorder),
        shadowElevation = 14.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp)
        ) {
            val itemWidth = maxWidth / NavItems.size
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = OneUiMotion.crispSpring(),
                label = "pillIndicator"
            )

            // Sliding frosted indicator pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(27.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF33333D),
                                Color(0xFF25252D)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavItems.forEach { (tab, icon, label) ->
                    val selected = selectedTab == tab
                    val tint by animateColorAsState(
                        targetValue = if (selected) OneUiColors.TextPrimary else OneUiColors.TextSecondary,
                        animationSpec = OneUiMotion.gentleSpring(),
                        label = "tabTint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(27.dp))
                            .clickable {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) OneUiColors.Blue else tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = tint,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * One UI 9.5 left Navigation Rail for unfolded Foldables, Tablets, and Samsung DeX.
 */
@Composable
fun OneUiNavigationRail(
    selectedTab: AppTab,
    hasActiveFont: Boolean,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .width(82.dp)
            .fillMaxHeight(),
        color = Color(0xFF0A0A0D),
        border = BorderStroke(0.5.dp, OneUiColors.Divider)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .padding(vertical = 18.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // App glyph mark
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OneUiColors.BlueTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "SamFonts Studio",
                    tint = OneUiColors.Blue,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NavItems.forEach { (tab, icon, label) ->
                    val selected = selectedTab == tab
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) OneUiColors.BlueTint else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) OneUiColors.Blue else OneUiColors.TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (tab == AppTab.STUDIO && hasActiveFont && !selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .clip(CircleShape)
                                            .background(OneUiColors.GreenText)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = label,
                                color = if (selected) OneUiColors.TextPrimary else OneUiColors.TextSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
