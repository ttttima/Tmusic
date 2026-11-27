package com.ttttima.tmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

data class NavItem(val label: String, val icon: ImageVector)

private val BarHeight = 64.dp
private val IndicatorInset = 6.dp

/**
 * Floating bottom bar: a fully rounded frosted-glass capsule inset from the screen edges and lifted
 * above the system nav bar. The current section sits on a brighter glass pill that slides between
 * tabs; selected is white, unselected is tertiary grey.
 */
@Composable
fun TmusicBottomBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .frostedGlass(CircleShape),
        ) {
            val tabWidth = maxWidth / items.size
            val indicatorX by animateDpAsState(
                tabWidth * selectedIndex,
                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "navIndicator",
            )
            // Highlight for the current section: a brighter glass capsule that slides under the tab.
            Box(
                Modifier
                    .offset(x = indicatorX)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .padding(IndicatorInset)
                    .clip(CircleShape)
                    .background(TmusicColors.GlassButtonActive)
                    .glassEdge(CircleShape),
            )
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val color by animateColorAsState(
                        if (selected) TmusicColors.TextPrimary else TmusicColors.TextTertiary,
                        tween(PressMillis), label = "navColor",
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(IndicatorInset)
                            .clip(CircleShape)
                            .semantics { this.selected = selected }
                            .clickable(role = Role.Tab) { onSelect(index) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        TmusicIcon(item.icon, null, tint = color, size = 20.dp)
                        Spacer(Modifier.height(3.dp))
                        Text(item.label, style = TmusicType.MonoSmall, color = color, maxLines = 1)
                    }
                }
            }
        }
    }
}

private val SheetShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

/**
 * Bottom sheet: Surface background, 1dp border, 12dp top radius, plain black scrim, no tonal
 * elevation, plain slide.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TmusicSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Frosted glass: the screen behind the sheet's window is blurred where the device allows it;
    // otherwise the sheet stays almost opaque so text never sits on sharp content.
    val blur = rememberWindowBlurSupported()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = if (blur) TmusicColors.GlassSheet else TmusicColors.GlassSheetOpaque,
        contentColor = TmusicColors.TextPrimary,
        tonalElevation = 0.dp,
        scrimColor = if (blur) TmusicColors.Scrim.copy(alpha = 0.35f) else TmusicColors.Scrim,
        dragHandle = null,
        // Insets are applied inside so the border runs all the way down behind the nav bar.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        BlurBehindWindow()
        Column(
            Modifier
                .fillMaxWidth()
                .drawWithCache {
                    // Border on the top and sides only; the bottom edge sits at the screen edge.
                    val stroke = 1.dp.toPx()
                    val outline = SheetShape.createOutline(size, layoutDirection, this)
                    onDrawWithContent {
                        drawContent()
                        clipRect(bottom = size.height - stroke) {
                            drawOutline(
                                outline,
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(TmusicColors.GlassEdgeTop, TmusicColors.GlassEdgeBottom),
                                ),
                                style = Stroke(stroke),
                            )
                        }
                    }
                }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = Gutter, end = Gutter, bottom = 24.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 10.dp, bottom = 18.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(TmusicColors.Border),
            )
            if (title != null) {
                Text(
                    title, style = TmusicType.SectionHeading, color = TmusicColors.TextPrimary,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(16.dp))
            }
            content()
        }
    }
}

/** A row inside a sheet or menu: optional icon, label, tap target 48dp. */
@Composable
fun SheetAction(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Each menu row is its own frosted tile; the icon sits in a glass disc.
    Row(
        modifier
            .padding(vertical = 3.dp)
            .fillMaxWidth()
            .glassTile()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(TmusicColors.GlassButton)
                    .glassEdge(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                TmusicIcon(icon, null, tint = TmusicColors.TextPrimary, size = 18.dp)
            }
            Spacer(Modifier.width(14.dp))
        }
        Text(label, style = TmusicType.Body, color = TmusicColors.TextPrimary)
    }
}
