/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import `in`.melo.sharedui.theme.sharedTypography
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import `in`.melo.R

// Bundled fonts: no network request or Google Play Services needed for typography.
// Bundled SF Pro Display weights, used consistently across Melo.
val MeloSans = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.Normal),
    Font(R.font.sf_pro_display_medium, FontWeight.Medium),
    Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_display_bold, FontWeight.Bold),
    Font(R.font.sf_pro_display_heavy, FontWeight.ExtraBold),
)

@OptIn(ExperimentalTextApi::class)
val DotMatrixFamily = FontFamily(Font(
    R.font.doto_variable, weight = FontWeight.Bold,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(700), FontVariation.Setting("ROND", 100f)
    )
))

// Compatibility aliases keep existing screens on the same type system.
val GoogleSansRounded = MeloSans
val MontserratFamily = MeloSans

private fun sans(size: Int, height: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) = TextStyle(
    fontFamily = MeloSans, fontSize = size.sp, lineHeight = height.sp,
    fontWeight = weight, letterSpacing = spacing.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

/**
 * Melo's type scale, after the iOS text styles Apple Music is set in.
 *
 * Big text is bold and drawn slightly tight; small text is drawn at neutral
 * spacing so it stays readable. Each role has one job, so a page title, a
 * section header or a row title is the same size on every screen:
 *
 * - headlineLarge: the large page title (Home, Library, Search).
 * - headlineMedium: a page or sheet title once it is not the large one.
 * - headlineSmall: a section header ("Recently played").
 * - titleLarge: a smaller heading inside a section or card.
 * - titleMedium: a row's or card's title.
 * - titleSmall / labelLarge: emphasised small text and button labels.
 * - bodyLarge / bodyMedium: running text and a row's second line.
 * - bodySmall / labelMedium / labelSmall: captions, metadata and badges.
 */
val Typography = sharedTypography(MeloSans)

/**
 * Font sizes for text that sets its size apart from a [Typography] role, such as a style
 * copied with a new size or text drawn into a share card. Each matches a role's size
 * where one exists.
 */
object MeloTextSize {
    val Badge = 11.sp
    val BadgeLarge = 11.5.sp
    val Caption = 12.sp
    val CaptionLarge = 12.5.sp
    val Label = 13.sp
    val Body = 14.sp
    val Emphasis = 15.sp
    val BodyLarge = 16.sp
    val Title = 17.sp
    val Heading = 20.sp
    val LyricLine = 30.sp
    val Display = 34.sp
}

val ExpTitleTypography = Typography.copy(
    displayLarge = Typography.displayLarge,
    displayMedium = Typography.displayMedium,
    titleMedium = Typography.headlineLarge,
)
