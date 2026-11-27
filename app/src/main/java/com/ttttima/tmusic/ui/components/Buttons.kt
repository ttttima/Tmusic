package com.ttttima.tmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

/*
 * Buttons are small and understated: 36dp visual height inside a 48dp touch target, 13sp label,
 * no gradients, no glow. Primary is the off-white pill; use at most one per screen.
 */

private val ButtonHeight = 36.dp
private const val DisabledAlpha = 0.4f

/**
 * Dims the whole button (fill, border and label) when disabled. A graphicsLayer lambda, so
 * toggling `enabled` only changes a layer property instead of rebuilding modifier nodes.
 */
private fun Modifier.dimWhenDisabled(enabled: Boolean) =
    graphicsLayer { alpha = if (enabled) 1f else DisabledAlpha }

/**
 * Click handling that keeps the same clickable/indication configuration whether or not the
 * button is enabled. Passing `enabled` straight to `clickable` re-created the indication node
 * when a button went from disabled to enabled, and the button's fill and border then stopped
 * drawing (seen on the playlist Play button and the paste sheet's Import button). Disabled state
 * is reported to accessibility through semantics instead, and taps are ignored.
 */
private fun Modifier.buttonClick(
    enabled: Boolean,
    interaction: MutableInteractionSource,
    indication: androidx.compose.foundation.Indication?,
    onClick: () -> Unit,
) = this
    .semantics { if (!enabled) disabled() }
    .clickable(
        interactionSource = interaction,
        indication = indication,
        role = Role.Button,
        onClick = { if (enabled) onClick() },
    )

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    ButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        background = TmusicColors.ButtonPrimary,
        border = null,
        content = TmusicColors.OnButtonPrimary,
        indication = BrightnessIndication.Dark,
    )
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    ButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        background = TmusicColors.GlassButton, // frosted pill, never a bare outline
        border = TmusicColors.Border,
        content = TmusicColors.TextPrimary,
        indication = BrightnessIndication.Light,
    )
}

/** Plain grey text that brightens to white while pressed. */
@Composable
fun TertiaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val color by animateColorAsState(
        if (pressed) TmusicColors.TextPrimary else TmusicColors.TextSecondary,
        tween(PressMillis),
        label = "tertiary",
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .dimWhenDisabled(enabled)
            .height(ButtonHeight)
            .clip(CircleShape)
            // A faint frosted pill so the button's area is visible, not bare text.
            .background(TmusicColors.GlassTile)
            .glassEdge(CircleShape)
            .buttonClick(enabled, interaction, indication = BrightnessIndication.Light, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) TmusicIcon(icon, null, tint = color, size = 16.dp)
        Text(text, style = TmusicType.LabelMedium, color = color, maxLines = 1)
    }
}

@Composable
private fun ButtonBase(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector?,
    background: Color,
    border: Color?,
    content: Color,
    indication: BrightnessIndication,
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .dimWhenDisabled(enabled)
            .height(ButtonHeight)
            .clip(CircleShape)
            .background(background)
            .then(if (border != null) Modifier.glassEdge(CircleShape) else Modifier)
            .buttonClick(enabled, remember { MutableInteractionSource() }, indication, onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) TmusicIcon(icon, null, tint = content, size = 16.dp)
        Text(text, style = TmusicType.LabelMedium, color = content, maxLines = 1)
    }
}

/**
 * 48dp touch target on a 36dp frosted-glass disc, so the button's area is always visible. Active
 * buttons (shuffle on, current state) get a brighter disc. Always pass a content description.
 */
@Composable
fun TmusicIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
) {
    val tint by animateColorAsState(
        if (active) TmusicColors.TextPrimary else TmusicColors.TextSecondary,
        tween(PressMillis),
        label = "iconTint",
    )
    val disc by animateColorAsState(
        if (active) TmusicColors.GlassButtonActive else TmusicColors.GlassButton,
        tween(PressMillis),
        label = "iconDisc",
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .dimWhenDisabled(enabled)
            .size(36.dp)
            .clip(CircleShape)
            .background(disc)
            .glassEdge(CircleShape)
            .buttonClick(enabled, remember { MutableInteractionSource() }, BrightnessIndication.Light, onClick),
        contentAlignment = Alignment.Center,
    ) {
        TmusicIcon(icon, contentDescription, tint = tint, size = iconSize)
    }
}

/** The large round play/pause control: off-white disc, dark glyph. */
@Composable
fun PlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 56.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(TmusicColors.ButtonPrimary)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = BrightnessIndication.Dark,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        TmusicIcon(
            if (playing) TmusicIcons.Pause else TmusicIcons.Play,
            if (playing) "Pause" else "Play",
            tint = TmusicColors.OnButtonPrimary,
            size = size * 0.42f,
        )
    }
}
