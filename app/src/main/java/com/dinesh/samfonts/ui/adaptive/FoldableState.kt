package com.dinesh.samfonts.ui.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo

@Immutable
data class FoldablePosture(
    val windowWidthDp: Dp = 412.dp,
    val windowHeightDp: Dp = 915.dp,
    val isExpanded: Boolean = false,
    val isFlexMode: Boolean = false,
    val isBookMode: Boolean = false,
    val hasSeparatingHinge: Boolean = false,
    val hingeTopDp: Dp = 0.dp,
    val hingeHeightDp: Dp = 0.dp,
    val hingeLeftDp: Dp = 0.dp,
    val hingeWidthDp: Dp = 0.dp
) {
    val useTwoPane: Boolean get() = isExpanded || isBookMode
    val useNavRail: Boolean get() = windowWidthDp >= 600.dp
    val isNarrowCover: Boolean get() = windowWidthDp < 370.dp
}

@Composable
fun rememberFoldablePosture(): FoldablePosture {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val activity = context.findActivity()

    val layoutInfoState: State<WindowLayoutInfo?> = produceState(initialValue = null, key1 = activity) {
        if (activity != null) {
            try {
                WindowInfoTracker.getOrCreate(activity)
                    .windowLayoutInfo(activity)
                    .collect { info -> value = info }
            } catch (_: Exception) {
                value = null
            }
        }
    }

    val widthDp = configuration.screenWidthDp.dp
    val heightDp = configuration.screenHeightDp.dp
    val isExpanded = widthDp >= 600.dp

    val foldingFeature = layoutInfoState.value
        ?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull()

    if (foldingFeature == null) {
        return FoldablePosture(
            windowWidthDp = widthDp,
            windowHeightDp = heightDp,
            isExpanded = isExpanded
        )
    }

    val isHalfOpened = foldingFeature.state == FoldingFeature.State.HALF_OPENED
    val isHorizontal = foldingFeature.orientation == FoldingFeature.Orientation.HORIZONTAL
    val isVertical = foldingFeature.orientation == FoldingFeature.Orientation.VERTICAL
    val bounds = foldingFeature.bounds

    return with(density) {
        FoldablePosture(
            windowWidthDp = widthDp,
            windowHeightDp = heightDp,
            isExpanded = isExpanded,
            isFlexMode = isHalfOpened && isHorizontal,
            isBookMode = isHalfOpened && isVertical,
            hasSeparatingHinge = foldingFeature.isSeparating,
            hingeTopDp = bounds.top.toDp(),
            hingeHeightDp = bounds.height().toDp().coerceAtLeast(if (foldingFeature.isSeparating && isHorizontal) 12.dp else 0.dp),
            hingeLeftDp = bounds.left.toDp(),
            hingeWidthDp = bounds.width().toDp().coerceAtLeast(if (foldingFeature.isSeparating && isVertical) 12.dp else 0.dp)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
