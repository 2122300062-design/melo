/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.ui.glass.meloLightGlass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.label
import `in`.melo.ui.theme.secondaryLabel

/** The Liquid Glass pill behind the search fields on Search and Settings. */
@Composable
fun searchFieldSurface(): Modifier = Modifier.meloLightGlass(MeloLayout.PillShape, carriesText = true)

/** How tall the search pill is. Its row is padded out to a full touch target by its caller. */
val SearchFieldHeight = 40.dp

/**
 * What a page shows in place of its content when there is none to show: nothing found,
 * nothing saved yet, offline, a failed load. A quiet glyph, a short title, a line saying
 * why, and at most one way out ([action]), centred on the page.
 */
@Composable
fun MeloMessageState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = MeloLayout.Space8, vertical = MeloLayout.Space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2),
    ) {
        if (icon != null) Icon(
            icon, null, Modifier.padding(bottom = MeloLayout.Space2).size(MessageIconSize), tint = colors.secondaryLabel,
        )
        Text(
            title, Modifier.widthIn(max = MessageMaxWidth), style = MaterialTheme.typography.titleLarge,
            color = colors.label, textAlign = TextAlign.Center,
        )
        if (message != null) Text(
            message, Modifier.widthIn(max = MessageMaxWidth), style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryLabel, textAlign = TextAlign.Center,
        )
        if (action != null && onAction != null) TextButton(onClick = onAction) {
            Text(action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary)
        }
    }
}

private val MessageIconSize = 48.dp
private val MessageMaxWidth = 320.dp
