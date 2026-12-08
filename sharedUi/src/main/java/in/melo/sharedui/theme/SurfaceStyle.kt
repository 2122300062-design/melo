package `in`.melo.sharedui.theme

import androidx.compose.runtime.staticCompositionLocalOf

/** How cards, bars and sheets are drawn: blurred glass, a lighter frost, or flat. */
enum class SurfaceStyle { LiquidGlass, Frost, Solid }

val LocalSurfaceStyle = staticCompositionLocalOf { SurfaceStyle.LiquidGlass }
