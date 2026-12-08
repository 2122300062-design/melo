/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.data.youtube.AutoplayStyles
import `in`.melo.presentation.icons.MeloIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The foot of the queue: autoplay's switch and, while it is on and the playing song is on YouTube
 * Music, the styles YouTube offers for its radio ("Popular", "Deep cuts" ...).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueAutoplaySection(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    seedVideoId: String?,
    onStyle: (String?) -> Unit,
) {
    val offer by AutoplayStyles.offer.collectAsStateWithLifecycle()
    val chosen by AutoplayStyles.chosen.collectAsStateWithLifecycle()
    LaunchedEffect(seedVideoId, enabled) {
        if (enabled && seedVideoId != null) withContext(Dispatchers.IO) { AutoplayStyles.show(seedVideoId) }
    }
    val styles = offer?.takeIf { it.songId == seedVideoId }?.styles.orEmpty()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(MeloIcons.Infinity, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.queue_autoplay_title), style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    stringResource(R.string.queue_autoplay_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        if (enabled && styles.size > 1) {
            val shown = AutoplayStyles.shownId(styles).takeIf { chosen != null } ?: styles.firstOrNull { it.isDefault }?.id
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(styles, key = { it.id }) { style ->
                    FilterChip(
                        selected = style.id == (AutoplayStyles.shownId(styles) ?: shown),
                        onClick = { onStyle(style.id) },
                        label = { Text(style.label) },
                    )
                }
            }
        }
    }
}
