package com.ttttima.tmusic.ui.components

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors

/**
 * Thin-line icon set (1.5 stroke on a 24 grid), drawn by hand so the whole app shares one weight.
 * Colours come from the `tint` of [TmusicIcon]; the vectors themselves are white.
 */
object TmusicIcons {
    val Play = line("play") { moveTo(7f, 5f); lineTo(19f, 12f); lineTo(7f, 19f); close() }
    val Pause = line("pause") { moveTo(8f, 5f); lineTo(8f, 19f); moveTo(16f, 5f); lineTo(16f, 19f) }
    val Next = line("next") {
        moveTo(6f, 6f); lineTo(15f, 12f); lineTo(6f, 18f); close()
        moveTo(18f, 6f); lineTo(18f, 18f)
    }
    val Previous = line("previous") {
        moveTo(18f, 6f); lineTo(9f, 12f); lineTo(18f, 18f); close()
        moveTo(6f, 6f); lineTo(6f, 18f)
    }
    val Shuffle = line("shuffle") {
        moveTo(4f, 7f); lineTo(8f, 7f); lineTo(16f, 17f); lineTo(20f, 17f)
        moveTo(4f, 17f); lineTo(8f, 17f); lineTo(16f, 7f); lineTo(20f, 7f)
        moveTo(17f, 4f); lineTo(20f, 7f); lineTo(17f, 10f)
        moveTo(17f, 14f); lineTo(20f, 17f); lineTo(17f, 20f)
    }
    val Repeat = line("repeat") {
        moveTo(17f, 3f); lineTo(20f, 6f); lineTo(17f, 9f)
        moveTo(20f, 6f); lineTo(8f, 6f); quadTo(4f, 6f, 4f, 10f); lineTo(4f, 11f)
        moveTo(7f, 21f); lineTo(4f, 18f); lineTo(7f, 15f)
        moveTo(4f, 18f); lineTo(16f, 18f); quadTo(20f, 18f, 20f, 14f); lineTo(20f, 13f)
    }
    val More = line("more") {
        circle(6f, 12f, 0.9f); circle(12f, 12f, 0.9f); circle(18f, 12f, 0.9f)
    }
    val Add = line("add") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }
    val Search = line("search") {
        circle(11f, 11f, 6f)
        moveTo(15.5f, 15.5f); lineTo(20f, 20f)
    }
    val Library = line("library") {
        moveTo(4f, 6f); lineTo(20f, 6f)
        moveTo(4f, 11f); lineTo(14f, 11f)
        moveTo(4f, 16f); lineTo(10f, 16f)
        circle(16f, 18f, 2f)
        moveTo(18f, 18f); lineTo(18f, 10f); lineTo(21f, 11f)
    }
    val Playlists = line("playlists") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(20f, 12f)
        moveTo(4f, 17f); lineTo(12f, 17f)
        moveTo(15f, 15f); lineTo(20f, 17.5f); lineTo(15f, 20f); close()
    }
    val Settings = line("settings") {
        moveTo(4f, 7f); lineTo(7f, 7f); moveTo(11f, 7f); lineTo(20f, 7f)
        circle(9f, 7f, 2f)
        moveTo(4f, 17f); lineTo(13f, 17f); moveTo(17f, 17f); lineTo(20f, 17f)
        circle(15f, 17f, 2f)
    }
    val DragHandle = line("drag") { moveTo(5f, 9f); lineTo(19f, 9f); moveTo(5f, 15f); lineTo(19f, 15f) }
    val Close = line("close") { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
    val Check = line("check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) }
    val ChevronDown = line("chevron_down") { moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f) }
    val Back = line("back") { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) }
    val Speed = line("speed") {
        moveTo(4.5f, 17f); arcTo(8f, 8f, 0f, true, true, 19.5f, 17f)
        moveTo(12f, 14f); lineTo(16f, 9f)
    }
    val Equalizer = line("equalizer") {
        moveTo(6f, 4f); lineTo(6f, 20f); moveTo(4f, 14f); lineTo(8f, 14f)
        moveTo(12f, 4f); lineTo(12f, 20f); moveTo(10f, 8f); lineTo(14f, 8f)
        moveTo(18f, 4f); lineTo(18f, 20f); moveTo(16f, 16f); lineTo(20f, 16f)
    }
    val Sort = line("sort") {
        moveTo(4f, 7f); lineTo(16f, 7f)
        moveTo(4f, 12f); lineTo(12f, 12f)
        moveTo(4f, 17f); lineTo(8f, 17f)
        moveTo(18f, 10f); lineTo(18f, 19f); moveTo(15.5f, 16.5f); lineTo(18f, 19f); lineTo(20.5f, 16.5f)
    }
    val Link = line("link") {
        moveTo(10f, 14f); lineTo(14f, 10f)
        moveTo(11f, 7f); lineTo(13f, 5f); quadTo(16f, 2f, 19f, 5f); quadTo(22f, 8f, 19f, 11f); lineTo(17f, 13f)
        moveTo(13f, 17f); lineTo(11f, 19f); quadTo(8f, 22f, 5f, 19f); quadTo(2f, 16f, 5f, 13f); lineTo(7f, 11f)
    }
    val Trash = line("trash") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
        moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
    }
    val Edit = line("edit") {
        moveTo(4f, 20f); lineTo(8f, 19f); lineTo(19f, 8f); lineTo(16f, 5f); lineTo(5f, 16f); close()
    }
    val Note = line("note") {
        circle(8f, 17f, 3f)
        moveTo(11f, 17f); lineTo(11f, 5f); lineTo(19f, 3f); lineTo(19f, 14f)
        circle(16f, 14f, 3f)
    }
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private fun line(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(Color.White),
        strokeLineWidth = 1.5f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block,
    ).build()

@Composable
fun TmusicIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = TmusicColors.TextSecondary,
    size: Dp = 20.dp,
) {
    Icon(icon, contentDescription, modifier.size(size), tint = tint)
}
