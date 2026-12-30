package com.dinesh.samfonts.model

enum class AppTab(val label: String) {
    INSTALLED("My Fonts"),
    AVAILABLE("Library"),
    STUDIO("Studio")
}

enum class PreviewMode(val label: String) {
    PLAYGROUND("Playground"),
    ONE_UI_MOCKUP("One UI 9.5"),
    COMPARE("Compare")
}

enum class StudioControlTab(val label: String) {
    PRESETS("Presets"),
    AXES("Axes"),
    SPACING("Spacing"),
    BOLD("Bold")
}

enum class MockupWidthMode(val label: String) {
    COVER("Cover"),
    MAIN("Main")
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    RECENT("Recent")
}

data class SpecimenPreset(
    val label: String,
    val text: String
)

object DefaultSpecimenPresets {
    val presets: List<SpecimenPreset> = listOf(
        SpecimenPreset("Name", "Dinesh Babu Nirvana"),
        SpecimenPreset("Clock", "09:41 · Tue, 29 Dec"),
        SpecimenPreset("Alpha", "Aa Bb Gg Rr Ss Zz"),
        SpecimenPreset("Nums", "0123456789 ₹1,299.00"),
        SpecimenPreset("Symbols", "@ # $ ₹ % & * ( ) ! ?"),
        SpecimenPreset("Sentence", "The quick brown fox jumps over the lazy dog."),
        SpecimenPreset("Indic", "नमस्ते · வணக்கம் · నమస్తే")
    )
}

data class FontCoverage(
    val hasBasicLatin: Boolean = true,
    val hasExtendedLatin: Boolean = false,
    val hasDigits: Boolean = true,
    val hasRupee: Boolean = false,
    val hasCurrency: Boolean = false,
    val hasDevanagari: Boolean = false,
    val hasTamil: Boolean = false,
    val hasTelugu: Boolean = false,
    val hasTabularNums: Boolean = false,
    val missingAsciiCount: Int = 0
)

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
    val cmapFixed: Boolean = false,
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
    val fontScalePct: Float = 100f,
    val lineHeightPct: Float = 100f,
    val extraTracking: Float = 0f,
    val boldWeight: Float = -1f,
    val isFavorite: Boolean = false,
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

data class CustomPreset(
    val id: String,
    val label: String,
    val values: Map<String, Float>,
    val fontScalePct: Float = 100f,
    val lineHeightPct: Float = 100f,
    val extraTracking: Float = 0f,
    val createdAt: Long = System.currentTimeMillis()
)

enum class ExportMode(val apiValue: String, val title: String, val subtitle: String) {
    BAKED_STATIC(
        apiValue = "static",
        title = "Baked Static Font (Recommended)",
        subtitle = "Matches SamFonts 4.3.4: locks Regular & Bold to your exact slider weights across One UI & all apps"
    ),
    RECALIBRATED_VARIABLE(
        apiValue = "variable",
        title = "Recalibrated Variable Font",
        subtitle = "Keeps dynamic Light/Medium/SemiBold weights on top of your custom width, roundness, contrast, tracking, grade & slant"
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
                "opsz" to 18f,
                "TRCK" to 0f,
                "CNTR" to 0f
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
                "opsz" to 36f,
                "TRCK" to 15f,
                "CNTR" to 10f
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
                "opsz" to 24f,
                "TRCK" to -10f,
                "CNTR" to 0f
            )
        ),
        StylePreset(
            label = "Editorial contrast",
            values = mapOf(
                "wght" to 520f,
                "wdth" to 98f,
                "GRAD" to 10f,
                "ital" to 0f,
                "ROND" to 15f,
                "opsz" to 48f,
                "TRCK" to 20f,
                "CNTR" to 65f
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
                "opsz" to 120f,
                "TRCK" to 10f,
                "CNTR" to 20f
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
                "opsz" to 18f,
                "TRCK" to 0f,
                "CNTR" to 0f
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
                "opsz" to 14f,
                "TRCK" to 0f,
                "CNTR" to 0f
            )
        )
    )
}
