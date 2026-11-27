package com.ttttima.tmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors
import kotlin.math.roundToInt

/*
 * Sliders and the switch are drawn by hand so they match the spec exactly: a 2dp track in white at
 * 12%, the active part in primary white, and a small plain white thumb. No colour, no ripple.
 */

private val TrackWidth = 2.dp
private val ThumbRadius = 6.dp

private fun snap(value: Float, range: ClosedFloatingPointRange<Float>, step: Float): Float {
    val v = value.coerceIn(range.start, range.endInclusive)
    if (step <= 0f) return v
    val snapped = range.start + ((v - range.start) / step).roundToInt() * step
    return snapped.coerceIn(range.start, range.endInclusive)
}

private fun steps(range: ClosedFloatingPointRange<Float>, step: Float): Int =
    if (step <= 0f) 0 else (((range.endInclusive - range.start) / step).roundToInt() - 1).coerceAtLeast(0)

/**
 * Horizontal slider. `activeFrom` sets where the white active part starts (defaults to the range
 * start); pass a mid value to draw outward from a centre.
 */
@Composable
fun TmusicSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    step: Float = 0f,
    activeFrom: Float = valueRange.start,
    onValueChangeFinished: () -> Unit = {},
) {
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    val span = valueRange.endInclusive - valueRange.start

    Canvas(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .semantics {
                this.contentDescription = contentDescription
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps(valueRange, step))
                setProgress { v -> change(snap(v, valueRange, step)); finished(); true }
            }
            .pointerInput(valueRange, step) {
                val inset = ThumbRadius.toPx()
                fun valueAt(x: Float): Float {
                    val f = ((x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                    return snap(valueRange.start + f * span, valueRange, step)
                }
                detectTapGestures { change(valueAt(it.x)); finished() }
            }
            .pointerInput(valueRange, step) {
                val inset = ThumbRadius.toPx()
                fun valueAt(x: Float): Float {
                    val f = ((x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                    return snap(valueRange.start + f * span, valueRange, step)
                }
                detectHorizontalDragGestures(
                    onDragStart = { change(valueAt(it.x)) },
                    onDragEnd = { finished() },
                    onDragCancel = { finished() },
                ) { input, _ -> input.consume(); change(valueAt(input.position.x)) }
            },
    ) {
        val inset = ThumbRadius.toPx()
        val usable = size.width - 2 * inset
        fun xOf(v: Float) = inset + ((v - valueRange.start) / span).coerceIn(0f, 1f) * usable
        val y = size.height / 2
        val stroke = TrackWidth.toPx()
        drawLine(TmusicColors.SliderTrack, Offset(inset, y), Offset(size.width - inset, y), stroke, StrokeCap.Round)
        drawLine(TmusicColors.TextPrimary, Offset(xOf(activeFrom), y), Offset(xOf(value), y), stroke, StrokeCap.Round)
        drawCircle(TmusicColors.TextPrimary, ThumbRadius.toPx(), Offset(xOf(value), y))
    }
}

/** Vertical slider for equalizer bands. Give it a height through `modifier`. */
@Composable
fun TmusicVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    step: Float = 0f,
    activeFrom: Float = valueRange.start,
    onValueChangeFinished: () -> Unit = {},
) {
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    val span = valueRange.endInclusive - valueRange.start

    Canvas(
        modifier
            .width(32.dp)
            .semantics {
                this.contentDescription = contentDescription
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps(valueRange, step))
                setProgress { v -> change(snap(v, valueRange, step)); finished(); true }
            }
            .pointerInput(valueRange, step) {
                val inset = ThumbRadius.toPx()
                fun valueAt(y: Float): Float {
                    val f = 1f - ((y - inset) / (size.height - 2 * inset)).coerceIn(0f, 1f)
                    return snap(valueRange.start + f * span, valueRange, step)
                }
                detectTapGestures { change(valueAt(it.y)); finished() }
            }
            .pointerInput(valueRange, step) {
                val inset = ThumbRadius.toPx()
                fun valueAt(y: Float): Float {
                    val f = 1f - ((y - inset) / (size.height - 2 * inset)).coerceIn(0f, 1f)
                    return snap(valueRange.start + f * span, valueRange, step)
                }
                detectVerticalDragGestures(
                    onDragStart = { change(valueAt(it.y)) },
                    onDragEnd = { finished() },
                    onDragCancel = { finished() },
                ) { input, _ -> input.consume(); change(valueAt(input.position.y)) }
            },
    ) {
        val inset = ThumbRadius.toPx()
        val usable = size.height - 2 * inset
        fun yOf(v: Float) = inset + (1f - ((v - valueRange.start) / span).coerceIn(0f, 1f)) * usable
        val x = size.width / 2
        val stroke = TrackWidth.toPx()
        drawLine(TmusicColors.SliderTrack, Offset(x, inset), Offset(x, size.height - inset), stroke, StrokeCap.Round)
        drawLine(TmusicColors.TextPrimary, Offset(x, yOf(activeFrom)), Offset(x, yOf(value)), stroke, StrokeCap.Round)
        drawCircle(TmusicColors.TextPrimary, ThumbRadius.toPx(), Offset(x, yOf(value)))
    }
}

/** Thin progress line (mini player top edge, import progress). Not interactive. */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawRect(TmusicColors.SliderTrack)
        drawRect(TmusicColors.TextPrimary, size = size.copy(width = size.width * fraction.coerceIn(0f, 1f)))
    }
}

/** Monochrome switch: outlined pill, thumb slides right and turns white when on. */
@Composable
fun TmusicSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val offset by animateDpAsState(if (checked) 16.dp else 0.dp, tween(PressMillis), label = "switchThumb")
    val track by animateColorAsState(
        if (checked) TmusicColors.TextPrimary.copy(alpha = 0.18f) else TmusicColors.Surface,
        tween(PressMillis), label = "switchTrack",
    )
    val thumb by animateColorAsState(
        if (checked) TmusicColors.TextPrimary else TmusicColors.TextTertiary,
        tween(PressMillis), label = "switchThumbColor",
    )
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .semantics { this.contentDescription = contentDescription }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 36.dp, height = 20.dp)
                .clip(CircleShape)
                .background(track)
                .border(1.dp, TmusicColors.Border, CircleShape)
                .padding(3.dp),
        ) {
            Box(
                Modifier
                    .offset(x = offset)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(thumb),
            )
        }
    }
}
