package com.ttttima.tmusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

/** Plain ease-out with no overshoot. */
val EaseOut = CubicBezierEasing(0.25f, 1f, 0.5f, 1f)

/** Entry motion from the spec: fade in and rise 8dp over ~600ms. */
const val RevealMillis = 600
const val RevealStaggerMillis = 80

/**
 * Fades in and rises 8dp once, when it first enters composition (not on every recomposition).
 * Stagger siblings with [delayMillis].
 */
@Composable
fun Reveal(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(RevealMillis, delayMillis, EaseOut))
    }
    Box(
        modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 8.dp.toPx()
        },
    ) { content() }
}

/**
 * Standard screen: large left-aligned title (optionally with a grey continuation and an eyebrow),
 * trailing actions, then content. Title and content reveal with an 80ms stagger.
 */
@Composable
fun TmusicScreen(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    eyebrow: String? = null,
    onTitleClick: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        // Transparent: screens sit on the app-wide AmbientBackdrop so their glass has depth.
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        if (onBack != null) {
            TmusicIconButton(
                TmusicIcons.Back, "Back", onClick = onBack,
                modifier = Modifier.padding(start = Gutter - 14.dp, top = 4.dp),
            )
        }
        Reveal {
            Column(
                Modifier.fillMaxWidth().padding(
                    start = Gutter, end = Gutter - 8.dp,
                    top = if (onBack != null) 8.dp else 40.dp, bottom = 20.dp,
                ),
            ) {
                if (eyebrow != null) {
                    Eyebrow(eyebrow)
                    Spacer(Modifier.height(8.dp))
                }
                Row(verticalAlignment = Alignment.Top) {
                    SplitHeading(
                        lead = title,
                        rest = null,
                        style = TmusicType.ScreenTitle,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                            .semantics { heading() }
                            .then(
                                if (onTitleClick != null) {
                                    Modifier.clickableNoFeedback(onTitleClick)
                                } else Modifier,
                            ),
                    )
                    Row(horizontalArrangement = Arrangement.End, content = actions)
                }
                if (!supporting.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    androidx.compose.material3.Text(
                        supporting,
                        style = TmusicType.Body,
                        color = TmusicColors.TextSecondary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
        }
        Reveal(Modifier.weight(1f), delayMillis = RevealStaggerMillis) {
            Column(Modifier.fillMaxSize(), content = content)
        }
    }
}

@Composable
private fun Modifier.clickableNoFeedback(onClick: () -> Unit) = this.clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    role = Role.Button,
    onClick = onClick,
)
