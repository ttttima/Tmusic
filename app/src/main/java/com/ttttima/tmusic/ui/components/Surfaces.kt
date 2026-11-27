package com.ttttima.tmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

val CardShape = RoundedCornerShape(12.dp)
val CoverShape = RoundedCornerShape(6.dp)

/** Screen side gutter (spec: 20dp). */
val Gutter = 20.dp

/** Bordered card: Surface background, 1dp border, 12dp radius, 24dp padding, no shadow. */
@Composable
fun TmusicCard(
    modifier: Modifier = Modifier,
    padding: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(TmusicColors.Surface)
            .border(1.dp, TmusicColors.Border, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** 1dp hairline. `startIndent` lines it up with row text rather than the cover. */
@Composable
fun Hairline(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp,
    color: Color = TmusicColors.BorderSubtle,
) {
    Box(
        modifier
            .padding(start = startIndent)
            .fillMaxWidth()
            .height(1.dp)
            .background(color),
    )
}

enum class Status { Done, Running, Failed }

/** The only colour in the layout: a 6dp status dot. */
@Composable
fun StatusDot(status: Status, modifier: Modifier = Modifier) {
    val (color, label) = when (status) {
        Status.Done -> TmusicColors.StatusDone to "Done"
        Status.Running -> TmusicColors.StatusRunning to "In progress"
        Status.Failed -> TmusicColors.StatusFailed to "Failed"
    }
    Box(
        modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = label },
    )
}

/** Tiny uppercase mono label, e.g. PLAYLIST or 12 TRACKS. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = TmusicColors.TextTertiary) {
    Text(text.uppercase(), modifier, style = TmusicType.Eyebrow, color = color, maxLines = 1)
}

/**
 * One sentence that starts in white and continues in grey: "**Library** 128 tracks, 6h 12m".
 * The heading carries both the claim and the explanation.
 */
@Composable
fun SplitHeading(
    lead: String,
    rest: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = TmusicType.SectionHeading,
    maxLines: Int = 2,
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = TmusicColors.TextPrimary)) { append(lead) }
            if (!rest.isNullOrBlank()) {
                withStyle(SpanStyle(color = TmusicColors.TextSecondary)) { append(" "); append(rest) }
            }
        },
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Grey square stand-in for missing cover art, with a faint note glyph. */
@Composable
fun CoverPlaceholder(size: Dp, modifier: Modifier = Modifier, shape: androidx.compose.ui.graphics.Shape = CoverShape) {
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(TmusicColors.SurfaceRaised)
            .border(1.dp, TmusicColors.BorderSubtle, shape),
        contentAlignment = Alignment.Center,
    ) {
        TmusicIcon(TmusicIcons.Note, null, tint = TmusicColors.TextTertiary, size = size * 0.45f)
    }
}
