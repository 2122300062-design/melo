/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import `in`.melo.data.YouTubeWatchTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * One of the chips YouTube Music shows above a radio queue ("Popular", "Deep cuts", "1990s" ...): a
 * different selection of songs for the same seed. YouTube makes the list for each seed song, in the
 * listener's language, so [id] is the only stable name of a style.
 */
data class RadioStyle(
    val id: String,
    val label: String,
    /** The watch queue that gives this style's songs for the seed. */
    val target: YouTubeWatchTarget,
    /** The selection a radio plays when no chip is chosen ("All"). */
    val isDefault: Boolean = false,
)

/**
 * The style the listener chose for autoplay and the styles on offer for the playing song. A song that
 * offers the chosen style plays on in it; one that does not plays on in the default radio.
 */
object AutoplayStyles {
    data class Offer(val songId: String, val styles: List<RadioStyle>)

    private val mutableChosen = MutableStateFlow<String?>(null)

    /** The id of the chosen style; null is the default selection. */
    val chosen: StateFlow<String?> = mutableChosen.asStateFlow()

    private val mutableOffer = MutableStateFlow<Offer?>(null)

    /** The styles the queue shows: those of the song last asked for with [show]. */
    val offer: StateFlow<Offer?> = mutableOffer.asStateFlow()

    private val known = object : LinkedHashMap<String, List<RadioStyle>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<RadioStyle>>?): Boolean = size > MAX_KNOWN
    }

    /** Chooses [id]; the default style and null both clear the choice. */
    fun choose(id: String?, styles: List<RadioStyle> = mutableOffer.value?.styles.orEmpty()) {
        mutableChosen.value = id?.takeUnless { chosen -> styles.any { it.id == chosen && it.isDefault } }
    }

    /** The styles YouTube offers for [videoId], read once and kept. Blocking: call off the main thread. */
    fun stylesFor(videoId: String): List<RadioStyle> {
        synchronized(known) { known[videoId] }?.let { return it }
        val styles = runCatching { YouTubeMusic.radioStyles(videoId) }.getOrDefault(emptyList())
        // An empty answer may be a failed request; kept, the song would show no chips for the session.
        if (styles.isNotEmpty()) synchronized(known) { known[videoId] = styles }
        return styles
    }

    /** Puts [videoId]'s styles on [offer]. Blocking. */
    fun show(videoId: String) {
        if (mutableOffer.value?.songId != videoId) mutableOffer.value = Offer(videoId, emptyList())
        mutableOffer.value = Offer(videoId, stylesFor(videoId))
    }

    /** The style to play [styles] in: the chosen one if this seed offers it, else null for the default. */
    fun styleToLoad(styles: List<RadioStyle>): RadioStyle? =
        mutableChosen.value?.let { id -> styles.firstOrNull { it.id == id && !it.isDefault } }

    /** The id of the chip to show as selected: the chosen style if offered, else the default one. */
    fun shownId(styles: List<RadioStyle>): String? =
        styleToLoad(styles)?.id ?: styles.firstOrNull { it.isDefault }?.id

    /** A new queue starts with the default selection. */
    fun reset() {
        mutableChosen.value = null
    }

    private const val MAX_KNOWN = 32
}

/** The chips above a radio queue, from the same `next` response as its tracks. */
internal fun parseRadioStyles(root: JSONObject): List<RadioStyle> {
    val chips = findKey(root, "musicQueueRenderer")?.optJSONObject("subHeaderChipCloud")
        ?.optJSONObject("chipCloudRenderer")?.optJSONArray("chips") ?: return emptyList()
    return (0 until chips.length()).mapNotNull { index ->
        val chip = chips.optJSONObject(index)?.optJSONObject("chipCloudChipRenderer") ?: return@mapNotNull null
        val label = chip.optJSONObject("text")?.optJSONArray("runs")?.let { runs ->
            (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text").orEmpty() }
        }?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val endpoint = chip.optJSONObject("navigationEndpoint")?.optJSONObject("queueUpdateCommand")
            ?.optJSONObject("fetchContentsCommand")?.optJSONObject("watchEndpoint") ?: return@mapNotNull null
        val playlistId = endpoint.optString("playlistId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        RadioStyle(
            id = chip.optString("uniqueId").takeIf { it.isNotBlank() } ?: label,
            label = label,
            target = YouTubeWatchTarget(playlistId, params = endpoint.optString("params").takeIf { it.isNotBlank() }),
            isDefault = chip.optBoolean("isSelected", false),
        )
    }.distinctBy { it.id }
}

private fun findKey(node: Any?, key: String): JSONObject? = when (node) {
    is JSONObject -> node.optJSONObject(key) ?: node.keys().asSequence().firstNotNullOfOrNull { findKey(node.opt(it), key) }
    is JSONArray -> (0 until node.length()).firstNotNullOfOrNull { findKey(node.opt(it), key) }
    else -> null
}
