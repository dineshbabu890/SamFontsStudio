package com.dinesh.samfonts.ui.components

import android.graphics.Typeface
import android.util.LruCache
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File

/**
 * Shared LRU caches for static and variable Typefaces so scrolling large font libraries
 * and dragging variable-font sliders stays smooth at 120 Hz on One UI devices.
 */
object FontTypefaceCache {
    private val staticCache = LruCache<String, Typeface>(64)
    private val variableCache = LruCache<String, Typeface>(48)

    fun getStatic(fontPath: String?): Typeface {
        if (fontPath.isNullOrBlank()) return Typeface.DEFAULT
        val file = File(fontPath)
        if (!file.exists()) return Typeface.DEFAULT
        val key = "${file.absolutePath}|${file.lastModified()}"
        staticCache.get(key)?.let { return it }
        return try {
            Typeface.createFromFile(file).also { staticCache.put(key, it) }
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
    }

    fun getVariable(fontFile: File, variationSettings: String): Typeface? {
        if (!fontFile.exists()) return null
        val key = "${fontFile.absolutePath}|${fontFile.lastModified()}|$variationSettings"
        variableCache.get(key)?.let { return it }
        return try {
            Typeface.Builder(fontFile)
                .setFontVariationSettings(variationSettings)
                .build()
                ?.also { variableCache.put(key, it) }
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
fun StaticFontPreviewText(
    text: String,
    fontPath: String?,
    textSizeSp: Float,
    textColor: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    gravity: Int = Gravity.START or Gravity.CENTER_VERTICAL
) {
    val colorInt = textColor.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextView(context).apply {
                this.gravity = gravity
                setTextColor(colorInt)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                includeFontPadding = false
                this.maxLines = maxLines
            }
        },
        update = { tv ->
            tv.gravity = gravity
            tv.text = text
            tv.maxLines = maxLines
            tv.setTextColor(colorInt)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            val key = fontPath ?: "default"
            if (tv.tag != key) {
                tv.typeface = FontTypefaceCache.getStatic(fontPath)
                tv.tag = key
            }
        }
    )
}

@Composable
fun LiveVariableFontText(
    text: String,
    fontFile: File,
    variationSettings: String,
    textSizeSp: Float,
    textColor: Color,
    modifier: Modifier = Modifier,
    gravity: Int = Gravity.CENTER,
    letterSpacingEm: Float = 0f,
    lineHeightMultiplier: Float = 1f,
    maxLines: Int = Int.MAX_VALUE
) {
    val colorInt = textColor.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextView(context).apply {
                this.gravity = gravity
                setTextColor(colorInt)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                letterSpacing = letterSpacingEm
                setLineSpacing(0f, lineHeightMultiplier)
                includeFontPadding = false
                this.maxLines = maxLines
            }
        },
        update = { tv ->
            tv.gravity = gravity
            tv.text = text
            tv.maxLines = maxLines
            tv.setTextColor(colorInt)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            tv.letterSpacing = letterSpacingEm
            tv.setLineSpacing(0f, lineHeightMultiplier)
            val cacheKey = "${fontFile.absolutePath}|${fontFile.lastModified()}|$variationSettings"
            if (tv.tag != cacheKey) {
                FontTypefaceCache.getVariable(fontFile, variationSettings)?.let { tf ->
                    tv.typeface = tf
                    tv.tag = cacheKey
                }
            }
        }
    )
}
