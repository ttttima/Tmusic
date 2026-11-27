package com.ttttima.tmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ttttima.tmusic.ui.theme.TmusicColors
import java.io.File

/** Cover art from app storage, or the grey note placeholder when there is none. */
@Composable
fun TrackCover(
    coverPath: String?,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
    shape: Shape = CoverShape,
) {
    if (coverPath == null) {
        CoverPlaceholder(size, modifier, shape)
        return
    }
    AsyncImage(
        model = File(coverPath),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(TmusicColors.SurfaceRaised)
            .border(1.dp, TmusicColors.BorderSubtle, shape),
    )
}
