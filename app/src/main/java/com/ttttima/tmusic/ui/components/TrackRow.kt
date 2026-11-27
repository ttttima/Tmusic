package com.ttttima.tmusic.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

private val CoverSize = 40.dp
private val CoverGap = 12.dp

/** Divider indent so the hairline starts under the text, not the cover. */
val TrackRowTextIndent = Gutter + CoverSize + CoverGap

/**
 * Track list row: 40dp cover, title in white, artist in grey, mono duration at the right, and an
 * inset hairline below. No card around the row.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    title: String,
    artist: String,
    duration: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    showDivider: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    cover: @Composable () -> Unit = { CoverPlaceholder(CoverSize) },
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    // Each row is its own frosted tile over the app backdrop (brighter while it's playing).
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .glassTile(selected = active),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .heightIn(min = 64.dp)
                .padding(start = 10.dp, end = if (trailing != null) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) leading()
            Box(Modifier.width(CoverSize)) { cover() }
            Spacer(Modifier.width(CoverGap))
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.Center) {
                Text(
                    title,
                    style = TmusicType.RowTitle,
                    color = if (active) TmusicColors.TextPrimary else TmusicColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    artist,
                    style = TmusicType.Label,
                    color = if (active) TmusicColors.TextPrimary else TmusicColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(duration, style = TmusicType.Mono, color = TmusicColors.TextSecondary, maxLines = 1)
            if (trailing != null) trailing()
        }
    }
}
