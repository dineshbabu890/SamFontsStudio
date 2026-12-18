package com.dinesh.samfonts.model

enum class AppTab(val label: String) {
    INSTALLED("Installed"),
    AVAILABLE("Available"),
    STUDIO("Studio")
}

data class FontAxis(
    val tag: String,
    val name: String,
    val min: Float,
    val defaultValue: Float,
    val max: Float
)

data class FontMetadata(
    val familyName: String,
    val subfamily: String,
    val glyphCount: Int,
    val isVariable: Boolean,
    val wasSynthesized: Boolean,
    val axes: List<FontAxis>
)

data class InstalledFontEntry(
    val id: String,
    val slug: String,
    val displayName: String,
    val sourceTag: String, // "SamFonts" or "System"
    val regularPath: String,
    val boldPath: String,
    val sourceVfPath: String? = null,
    val axisValues: Map<String, Float> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis()
)

data class AvailableFontEntry(
    val id: String,
    val displayName: String,
    val fileName: String,
    val filePath: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class StylePreset(
    val label: String,
    val values: Map<String, Float>
)

enum class ExportMode(val apiValue: String, val title: String, val subtitle: String) {
    RECALIBRATED_VARIABLE(
        apiValue = "variable",
        title = "Recalibrated Variable Font",
        subtitle = "Keeps One UI dynamic Light/Regular/Bold weights on top of your custom width, roundness, grade & slant"
    ),
    BAKED_STATIC(
        apiValue = "static",
        title = "Baked Static Font",
        subtitle = "Locks every system weight to your exact slider configuration"
    )
}

object DefaultStylePresets {
    val presets: List<StylePreset> = listOf(
        StylePreset(
            label = "Thin 9",
            values = mapOf(
                "wght" to 200f,
                "wdth" to 100f,
                "GRAD" to 0f,
                "ital" to 0f,
                "ROND" to 0f,
                "opsz" to 18f
            )
        ),
        StylePreset(
            label = "Wide rounded italic",
            values = mapOf(
                "wght" to 505f,
                "wdth" to 114f,
                "GRAD" to 25f,
                "ital" to 0.85f,
                "ROND" to 85f,
                "opsz" to 36f
            )
        ),
        StylePreset(
            label = "Narrow rounded italic",
            values = mapOf(
                "wght" to 480f,
                "wdth" to 84f,
                "GRAD" to 10f,
                "ital" to 0.75f,
                "ROND" to 75f,
                "opsz" to 24f
            )
        ),
        StylePreset(
            label = "Page title",
            values = mapOf(
                "wght" to 620f,
                "wdth" to 102f,
                "GRAD" to 15f,
                "ital" to 0f,
                "ROND" to 25f,
                "opsz" to 120f
            )
        ),
        StylePreset(
            label = "List press",
            values = mapOf(
                "wght" to 540f,
                "wdth" to 104f,
                "GRAD" to 40f,
                "ital" to 0f,
                "ROND" to 45f,
                "opsz" to 18f
            )
        ),
        StylePreset(
            label = "Mobile tab",
            values = mapOf(
                "wght" to 500f,
                "wdth" to 96f,
                "GRAD" to 20f,
                "ital" to 0f,
                "ROND" to 30f,
                "opsz" to 14f
            )
        )
    )
}
