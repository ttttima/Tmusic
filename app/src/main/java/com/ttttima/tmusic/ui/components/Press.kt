package com.ttttima.tmusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Press feedback duration from the spec: brightness shifts only, 150ms, nothing bounces. */
const val PressMillis = 150

/**
 * Replaces the Material ripple. Pressing lays a faint tint over the element (on a dark surface,
 * roughly Surface -> SurfaceRaised); keyboard focus draws a visible 1dp outline.
 */
class BrightnessIndication private constructor(
    private val tint: Color,
    private val pressedAlpha: Float,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        BrightnessNode(interactionSource, tint, pressedAlpha)

    override fun equals(other: Any?) =
        other is BrightnessIndication && other.tint == tint && other.pressedAlpha == pressedAlpha

    override fun hashCode() = 31 * tint.hashCode() + pressedAlpha.hashCode()

    companion object {
        /** For dark surfaces: brightens. */
        val Light = BrightnessIndication(Color.White, 0.035f)

        /** For the off-white primary pill: dims slightly. */
        val Dark = BrightnessIndication(Color.Black, 0.10f)
    }
}

private class BrightnessNode(
    private val interactionSource: InteractionSource,
    private val tint: Color,
    private val pressedAlpha: Float,
) : Modifier.Node(), DrawModifierNode {

    // Reading pressed.value inside draw() is snapshot-observed, so the animation redraws itself.
    private val pressed = Animatable(0f)
    private var animation: Job? = null
    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            var pressCount = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressCount++
                    is PressInteraction.Release, is PressInteraction.Cancel ->
                        pressCount = (pressCount - 1).coerceAtLeast(0)
                    is FocusInteraction.Focus -> { focused = true; invalidateDraw() }
                    is FocusInteraction.Unfocus -> { focused = false; invalidateDraw() }
                }
                // Always restart toward the latest target. Comparing against targetValue here was
                // racy: a quick tap delivers Release before the Press animation has started, and
                // the highlight then stuck at full strength.
                val target = if (pressCount > 0) 1f else 0f
                animation?.cancel()
                animation = launch { pressed.animateTo(target, tween(PressMillis, easing = LinearEasing)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val a = pressed.value
        if (a > 0f) drawRect(tint.copy(alpha = pressedAlpha * a))
        if (focused) {
            // 1dp == density px.
            drawRect(Color.White.copy(alpha = 0.6f), style = Stroke(width = density))
        }
    }
}
