package `in`.melo.sharedui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun style(
    family: FontFamily,
    size: Int,
    height: Int,
    weight: FontWeight = FontWeight.Normal,
    spacing: Float = 0f,
) = TextStyle(
    fontFamily = family, fontSize = size.sp, lineHeight = height.sp,
    fontWeight = weight, letterSpacing = spacing.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

/**
 * The app's type scale, after the iOS text styles: big text bold and drawn slightly tight,
 * small text at neutral spacing so it stays readable. Each role has one job, so a page
 * title, a section header or a row title is the same size on every screen. Every style is
 * set in [family].
 */
fun sharedTypography(family: FontFamily): Typography = Typography(
    displayLarge = style(family, 38, 44, FontWeight.Bold, -0.6f),
    displayMedium = style(family, 34, 41, FontWeight.Bold, -0.4f),
    displaySmall = style(family, 34, 41, FontWeight.Bold, -0.4f),
    headlineLarge = style(family, 34, 41, FontWeight.Bold, -0.4f),
    headlineMedium = style(family, 28, 34, FontWeight.Bold, -0.3f),
    headlineSmall = style(family, 22, 28, FontWeight.Bold, -0.25f),
    titleLarge = style(family, 20, 25, FontWeight.Bold, -0.2f),
    titleMedium = style(family, 17, 22, FontWeight.SemiBold, -0.2f),
    titleSmall = style(family, 15, 20, FontWeight.SemiBold, -0.1f),
    bodyLarge = style(family, 16, 22, spacing = -0.1f),
    bodyMedium = style(family, 14, 19),
    bodySmall = style(family, 12, 16),
    labelLarge = style(family, 15, 20, FontWeight.SemiBold, -0.1f),
    labelMedium = style(family, 13, 18, FontWeight.Medium),
    labelSmall = style(family, 11, 13, FontWeight.SemiBold, 0.1f),
)
