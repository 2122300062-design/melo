package `in`.melo.sharedui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * The colour of the page on top, where it wears its artwork's colours (an album, a playlist, an
 * artist): the Frost and Solid styles' bars (tab bar, mini player, top pills) take it on while the
 * page is up. Kept by owner, the page on top last: a page only takes back what it put there.
 */
object PageChromeAccent {
    private val pages = mutableStateListOf<Pair<Any, Color>>()

    /** The colour of the page on top, or null on the main tabs. */
    val current: Color? get() = pages.lastOrNull()?.second

    fun set(owner: Any, color: Color) {
        val at = pages.indexOfFirst { it.first === owner }
        if (at >= 0) pages[at] = owner to color else pages += owner to color
    }

    fun clear(owner: Any) {
        pages.removeAll { it.first === owner }
    }
}

/** How long the bars take to turn to a page's colour, or back: the length of the page's way in. */
const val PAGE_CHROME_MS = 380

/**
 * [content], a bar, in the colours of the page on top. In Frost the page's colour is the tint of the
 * frost, in Solid the bar's fill; Glass shows the page through itself and is left as it is. Colour
 * and words ease together to the page's, and back to the theme's when the page closes.
 */
@Composable
fun PageChromeTheme(content: @Composable () -> Unit) {
    val style = LocalSurfaceStyle.current
    val base = MaterialTheme.colorScheme
    val page = PageChromeAccent.current.takeIf { style != SurfaceStyle.LiquidGlass }
    val spec = tween<Color>(PAGE_CHROME_MS, easing = FastOutSlowInEasing)
    val fill by animateColorAsState(page ?: base.surface, spec, label = "chromeFill")
    val ink by animateColorAsState(if (page != null) Color.White else base.onSurface, spec, label = "chromeInk")
    val scheme = if (page == null && fill == base.surface) base else accentBarScheme(base, fill, ink)
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

/** [base] with a bar of [fill] and words [ink]: its quieter words and lines drawn from those. */
fun accentBarScheme(base: ColorScheme, fill: Color, ink: Color = Color.White): ColorScheme {
    val solid = fill.copy(alpha = 1f)
    return base.copy(
        surface = solid,
        surfaceContainer = solid,
        onSurface = ink,
        onBackground = ink,
        surfaceVariant = lerp(solid, ink, 0.14f),
        onSurfaceVariant = lerp(solid, ink, 0.78f),
        outline = lerp(solid, ink, 0.24f),
    )
}

/** [color] darkened until white words on it read at 4.5:1, keeping its hue. */
fun whiteReads(color: Color): Color {
    fun lum(c: Color): Float {
        fun ch(v: Float) = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }
    var out = color.copy(alpha = 1f)
    var steps = 0
    while (1.05f / (lum(out) + 0.05f) < 4.5f && steps < 60) {
        out = lerp(out, Color.Black, 0.04f)
        steps++
    }
    return out
}

/** The page's colour as a bar's fill, eased: null in Glass and where no page is wearing one. */
@Composable
fun pageChromeFill(): Color? {
    val style = LocalSurfaceStyle.current
    val page = PageChromeAccent.current.takeIf { style != SurfaceStyle.LiquidGlass }
    val fill by animateColorAsState(page ?: Color.Transparent, tween(PAGE_CHROME_MS, easing = FastOutSlowInEasing), label = "pageChromeFill")
    return fill.takeIf { page != null || it.alpha > 0.01f }
}
