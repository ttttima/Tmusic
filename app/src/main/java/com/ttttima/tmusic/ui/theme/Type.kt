package com.ttttima.tmusic.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ttttima.tmusic.R

/** Inter's variable weight axis lets us use the exact 510 the design asks for. */
val WeightMedium = FontWeight(510)
val WeightRegular = FontWeight(400)

@OptIn(ExperimentalTextApi::class)
private fun interAt(weight: FontWeight) = Font(
    resId = R.font.inter_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

@OptIn(ExperimentalTextApi::class)
private fun monoAt(weight: FontWeight) = Font(
    resId = R.font.jetbrains_mono_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Inter = FontFamily(interAt(WeightRegular), interAt(WeightMedium))
val JetBrainsMono = FontFamily(monoAt(WeightRegular), monoAt(WeightMedium))

/**
 * Type scale from spec section 7. Styles carry no colour; components set it, so a style can be
 * reused at any brightness level.
 */
object TmusicType {
    val ScreenTitle = TextStyle(
        fontFamily = Inter, fontWeight = WeightMedium,
        fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = (-0.022).em,
    )
    val SectionHeading = TextStyle(
        fontFamily = Inter, fontWeight = WeightMedium,
        fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.015).em,
    )
    val RowTitle = TextStyle(
        fontFamily = Inter, fontWeight = WeightMedium,
        fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.01).em,
    )
    val Body = TextStyle(
        fontFamily = Inter, fontWeight = WeightRegular,
        fontSize = 15.sp, lineHeight = 24.sp,
    )
    val Label = TextStyle(
        fontFamily = Inter, fontWeight = WeightRegular,
        fontSize = 13.sp, lineHeight = 18.sp,
    )
    val LabelMedium = Label.copy(fontWeight = WeightMedium)
    val Eyebrow = TextStyle(
        fontFamily = JetBrainsMono, fontWeight = WeightRegular,
        fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.06.em,
    )
    val Mono = TextStyle(
        fontFamily = JetBrainsMono, fontWeight = WeightRegular,
        fontSize = 13.sp, lineHeight = 18.sp,
    )
    val MonoSmall = Mono.copy(fontSize = 11.sp, lineHeight = 14.sp)
    val MonoLarge = TextStyle(
        fontFamily = JetBrainsMono, fontWeight = WeightRegular,
        fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.02).em,
    )
}
