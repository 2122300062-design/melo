/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.sharedui.theme

import androidx.compose.runtime.staticCompositionLocalOf

/** True when Android's Remove animations option is on: shimmer and other loops hold still. */
val LocalReducedMotion = staticCompositionLocalOf { false }
