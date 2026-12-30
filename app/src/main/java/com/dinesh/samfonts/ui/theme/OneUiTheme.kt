package com.dinesh.samfonts.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * One UI 9.5 True-Black AMOLED design tokens.
 * Softer container curvature (26dp / 18dp), translucent frosted pop-ups & chrome,
 * Samsung One UI Blue accent, and crisp low-contrast structural dividers.
 */
object OneUiColors {
    val Black = Color(0xFF000000)
    val Card = Color(0xFF121215)
    val SubCard = Color(0xFF1B1B20)
    val Elevated = Color(0xFF232329)
    val GlassSurface = Color(0xD916161B)
    val GlassBorder = Color(0x1CFFFFFF)
    val Divider = Color(0xFF222228)
    val ChipBg = Color(0xFF1F1F25)
    val ChipBorder = Color(0xFF32323B)

    // Samsung One UI Blue
    val Blue = Color(0xFF3898FF)
    val BlueDeep = Color(0xFF0381FE)
    val BlueTint = Color(0x263898FF)
    val BlueBorder = Color(0x663898FF)

    // Soft semantic tints (One UI 9.5 style)
    val GreenTint = Color(0x2634D399)
    val GreenText = Color(0xFF6EE7B7)
    val GreenBorder = Color(0x4D34D399)

    val AmberTint = Color(0x26FBBF24)
    val AmberText = Color(0xFFFCD34D)

    val RedText = Color(0xFFFF6B6B)
    val RedTint = Color(0x24FF6B6B)

    val SystemPillBg = Color(0xFF26262C)
    val ActivePillBg = Color(0xFF1D1D23)

    val WhatsAppOutgoing = Color(0xFF134D37)
    val WhatsAppIncoming = Color(0xFF222227)

    val TextPrimary = Color(0xFFF7F7FA)
    val TextSecondary = Color(0xFF9F9FA9)
    val TextTertiary = Color(0xFF6F6F7A)
}

object OneUiShapes {
    val Card = RoundedCornerShape(26.dp)
    val SubCard = RoundedCornerShape(18.dp)
    val Sheet = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    val Pill = RoundedCornerShape(50)
    val FloatingBar = RoundedCornerShape(32.dp)
    val Button = RoundedCornerShape(16.dp)
}

object OneUiMotion {
    fun <T> crispSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = 420f
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

private val OneUiDarkScheme = darkColorScheme(
    primary = OneUiColors.Blue,
    onPrimary = Color.White,
    primaryContainer = OneUiColors.BlueTint,
    onPrimaryContainer = OneUiColors.Blue,
    secondary = OneUiColors.GreenText,
    background = OneUiColors.Black,
    onBackground = OneUiColors.TextPrimary,
    surface = OneUiColors.Card,
    onSurface = OneUiColors.TextPrimary,
    surfaceVariant = OneUiColors.SubCard,
    onSurfaceVariant = OneUiColors.TextSecondary,
    outline = OneUiColors.Divider
)

@Composable
fun SamFontsOneUiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OneUiDarkScheme,
        content = content
    )
}
