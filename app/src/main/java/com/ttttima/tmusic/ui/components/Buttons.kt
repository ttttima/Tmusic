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
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

/*
 * Buttons are small and understated: 36dp visual height inside a 48dp touch target, 13sp label,
 * no gradients, no glow. Primary is the off-white pill; use at most one per screen.
 */

private val ButtonHeight = 36.dp
private const val DisabledAlpha = 0.4f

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
        background = Color.Transparent,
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
            .height(ButtonHeight)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else DisabledAlpha)
            .padding(horizontal = 8.dp),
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
            .height(ButtonHeight)
            .clip(CircleShape)
            .background(background)
            .then(if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = indication,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else DisabledAlpha)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) TmusicIcon(icon, null, tint = content, size = 16.dp)
        Text(text, style = TmusicType.LabelMedium, color = content, maxLines = 1)
    }
}

/** 48dp touch target, 36dp circular press highlight. Always pass a content description. */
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
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = BrightnessIndication.Light,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else DisabledAlpha),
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
