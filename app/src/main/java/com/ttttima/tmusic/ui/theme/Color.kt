package com.ttttima.tmusic.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Tmusic colour tokens (spec section 7). There is no brand colour: hierarchy comes from brightness.
 * Colour appears only in the tiny status dots.
 */
object TmusicColors {
    val Background = Color(0xFF08090A)
    val Surface = Color(0xFF101112)
    val SurfaceRaised = Color(0xFF161718)

    val Border = Color.White.copy(alpha = 0.08f)
    val BorderSubtle = Color.White.copy(alpha = 0.06f)

    val TextPrimary = Color(0xFFF7F8F8)
    val TextSecondary = Color(0xFF8A8F98)

    /** Fails 4.5:1 on Background. Only for timestamps, eyebrows, disabled and unselected nav. */
    val TextTertiary = Color(0xFF62666D)

    val ButtonPrimary = Color(0xFFE5E5E6)
    val OnButtonPrimary = Background

    val SliderTrack = Color.White.copy(alpha = 0.12f)
    val Scrim = Color.Black.copy(alpha = 0.6f)

    // Frosted glass. The blur does the work; the tint keeps text readable over busy content.
    /** Tint laid over blurred content (bars, mini player). */
    val GlassTint = Color(0xFF101112).copy(alpha = 0.62f)
    /** Fill for glass surfaces with nothing to blur (cards on the flat page). */
    val GlassFill = Color.White.copy(alpha = 0.035f)
    /** Sheets/dialogs when the window behind can be blurred, and when it can't. */
    val GlassSheet = Color(0xFF101112).copy(alpha = 0.78f)
    val GlassSheetOpaque = Color(0xFF101112).copy(alpha = 0.97f)
    /** Frosted area behind buttons, icon buttons and menu rows so none look blank. */
    val GlassButton = Color.White.copy(alpha = 0.07f)
    /** Same, for an active/selected control (shuffle on, current tab). */
    val GlassButtonActive = Color.White.copy(alpha = 0.16f)
    /** Lighter fill for text-only buttons and menu tiles. */
    val GlassTile = Color.White.copy(alpha = 0.045f)
    /** Hairline edge: a little brighter at the top, like light catching glass. */
    val GlassEdgeTop = Color.White.copy(alpha = 0.14f)
    val GlassEdgeBottom = Color.White.copy(alpha = 0.04f)

    val StatusDone = Color(0xFF4CB782)
    val StatusRunning = Color(0xFFF2C94C)
    val StatusFailed = Color(0xFFEB5757)
}
