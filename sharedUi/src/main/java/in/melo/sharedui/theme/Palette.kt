package `in`.melo.sharedui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

/** The accent a fresh install starts with; the user can change it. */
val DefaultAccent = Color(0xFF8FE3BC)

/** The Light theme's page: a soft grey rather than white, so cards and sheets still stand off it. */
val LightBackground = Color(0xFFEDEDED)

val DarkPalette: ColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0D0D0F),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFF8E8E93),
    outline = Color(0xFF2C2C2E),
)

val LightPalette: ColorScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    background = LightBackground,
    onBackground = Color.Black,
    surface = Color(0xFFF7F7F9),
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF6E6E73),
    outline = Color(0xFFE5E5EA),
)

/** The Vibrant theme's page colour where the app is in it; null otherwise. */
val LocalVibrantBackground = staticCompositionLocalOf<Color?> { null }

/** Dark's colours on [background] in place of black, surfaces and grey text lifted off it by fixed steps. */
fun vibrantPalette(background: Color): ColorScheme = DarkPalette.copy(
    background = background,
    surface = lerp(background, Color.White, 0.05f),
    surfaceVariant = lerp(background, Color.White, 0.12f),
    onSurfaceVariant = lerp(background, Color.White, 0.70f),
    outline = lerp(background, Color.White, 0.18f),
)

/** The Vibrant theme's colours for an [accent]. */
fun vibrantScheme(accent: Color): ColorScheme = vibrantPalette(vibrantBackground(accent))

private const val VIBRANT_DARKEN = 0.22134f
private const val VIBRANT_MIN_VALUE = 0.08568f
private const val VIBRANT_MAX_VALUE = 0.16422f

/** The accent's own hue, darkened so the page is plainly that colour and white text still reads on it. */
fun vibrantBackground(accent: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    hsv[1] = if (hsv[1] < 0.08f) hsv[1] else hsv[1].coerceIn(0.45f, 0.88f)
    hsv[2] = (hsv[2] * VIBRANT_DARKEN).coerceIn(VIBRANT_MIN_VALUE, VIBRANT_MAX_VALUE)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** The same hue as [accent], a little brighter. */
fun vibrantBrighter(accent: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    hsv[1] = hsv[1] * 0.82f
    hsv[2] = (hsv[2] * 1.18f + 0.08f).coerceAtMost(1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** One of the Vibrant theme's moving colours: [color] held to the page's brightness band, then made [brighter]. */
fun vibrantBlob(color: Color, brighter: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[2] = (hsv[2].coerceIn(0.6f, 0.85f) * (1f + brighter)).coerceAtMost(1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** The Vibrant page colour easing to a new [accent]; null when the theme is off. */
@Composable
fun rememberVibrantFill(vibrantOn: Boolean, accent: Color): Color? {
    if (!vibrantOn) return null
    val fill by animateColorAsState(
        targetValue = vibrantBackground(accent),
        animationSpec = tween(900),
        label = "vibrantBackground",
    )
    return fill
}
