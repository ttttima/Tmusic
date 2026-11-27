package com.ttttima.tmusic.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.ttttima.tmusic.ui.theme.TmusicColors
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/*
 * Frosted glass. Three cases:
 * 1. Chrome floating over scrolling content (bottom bar, mini player): real backdrop blur via Haze,
 *    reading the app's content which is marked `hazeSource(LocalHazeState)`.
 * 2. Sheets and dialogs live in their own window, which Haze can't sample: they use Android's
 *    window blur-behind (Android 12+, when the device allows it) and a translucent fill.
 * 3. Cards sit on the flat page, so there is nothing to blur: they get the glass look (faint fill,
 *    brighter top edge) without the cost.
 * Below Android 12 there is no blur; the tint is strong enough to read on its own.
 */

/** The app content that floating glass blurs. Provided by TmusicNavHost. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** Height of the floating bottom chrome (mini player + nav bar) so lists can scroll under it. */
val LocalBottomChromeHeight = compositionLocalOf { 0.dp }

private val GlassStyle = HazeBlurStyle {
    blurRadius(28.dp)
    noiseFactor(0.06f)
    backgroundColor(TmusicColors.Background)
    colorEffects(listOf(HazeColorEffect.tint(TmusicColors.GlassTint)))
    fallbackColorEffect(HazeColorEffect.tint(TmusicColors.Surface.copy(alpha = 0.94f)))
}

/** Hairline glass edge, brighter at the top. */
fun Modifier.glassEdge(shape: Shape) = border(
    width = 1.dp,
    brush = Brush.verticalGradient(listOf(TmusicColors.GlassEdgeTop, TmusicColors.GlassEdgeBottom)),
    shape = shape,
)

/** Case 1: real backdrop blur of the app content behind this element. */
@Composable
fun Modifier.frostedGlass(shape: Shape): Modifier {
    val state = LocalHazeState.current
    val base = this.clip(shape)
    val blurred = if (state != null) {
        base.hazeBlur(input = HazeInput.Backdrop(state), style = GlassStyle)
    } else {
        base.background(TmusicColors.Surface.copy(alpha = 0.94f))
    }
    return blurred.glassEdge(shape)
}

private val TileShape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)

/** A frosted tile for a menu row or option, so each row reads as its own pane of glass. */
fun Modifier.glassTile(selected: Boolean = false) = this
    .clip(TileShape)
    .background(if (selected) TmusicColors.GlassButtonActive else TmusicColors.GlassTile)
    .glassEdge(TileShape)

/** Case 3: glass look on the flat page (no blur needed). */
fun Modifier.glassCard(shape: Shape) = this
    .clip(shape)
    .background(TmusicColors.GlassFill)
    .glassEdge(shape)

/** Whether this device will blur what's behind a dialog/sheet window. */
@Composable
fun rememberWindowBlurSupported(): Boolean {
    val context = LocalContext.current
    return remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true
    }
}

/**
 * Case 2: call inside a Dialog or ModalBottomSheet's content to blur the screen behind its
 * window. Does nothing where unsupported; pair with [TmusicColors.GlassSheetOpaque] there.
 */
@Composable
fun BlurBehindWindow(radius: Dp = 24.dp) {
    val view = LocalView.current
    val density = LocalDensity.current
    DisposableEffect(view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = with(density) { radius.roundToPx() }
                }
            }
        }
        onDispose { }
    }
}
