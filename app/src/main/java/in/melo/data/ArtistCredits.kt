/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import java.text.Normalizer
import java.util.Locale

/**
 * Reading a track's artist credit as the artists it names.
 *
 * "Porter Robinson, Imaginary Cities" is a Porter Robinson track and an Imaginary Cities track, not
 * the work of a third artist with that whole string for a name. Commas, semicolons, a spaced slash,
 * a bullet and a featuring credit always separate artists, apart from the few real names written
 * with a comma ([KEEP_WHOLE]). "&", "and", " x ", "+" and "vs." are part of too many names
 * ("Simon & Garfunkel", "Florence + the Machine") to be read as separators on sight, so they only
 * split a credit when every side of them is an artist already known on their own ([knownArtists]).
 */
object ArtistCredits {
    // Declared ahead of [KEEP_WHOLE], whose initialiser folds through [key].
    private val MARKS = Regex("\\p{M}+")
    private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")

    /** Real names that a comma would otherwise cut in two. Matched folded. */
    private val KEEP_WHOLE = listOf(
        "Tyler, The Creator",
        "Earth, Wind & Fire",
        "Crosby, Stills, Nash & Young",
        "Crosby, Stills & Nash",
        "Emerson, Lake & Palmer",
        "Peter, Paul and Mary",
        "Blood, Sweat & Tears",
        "Black Country, New Road",
        "Now, Now",
        "Me, Myself and I",
        "Hello, Dolly",
        "Lily, Rosemary and the Jack of Hearts",
    ).mapTo(HashSet()) { key(it) }

    /** "(feat. B)" and "[ft. B]": a credit in brackets, read as a separated one. */
    private val BRACKETED_FEATURE = Regex("\\s*[(\\[]\\s*(?:feat\\.?|ft\\.?|featuring)\\s+([^)\\]]*)[)\\]]", RegexOption.IGNORE_CASE)
    private val FEATURE = Regex("\\s+(?:feat\\.?|ft\\.?|featuring)\\s+", RegexOption.IGNORE_CASE)

    /** Always a separator. A comma between digits is a number ("10,000 Maniacs"). */
    private val HARD = Regex("\\s*(?:(?<!\\d),|,(?!\\d)|;|，|；|、|\\s/\\s|／|\\s[•·]\\s)\\s*")

    /** A separator only when every side is an artist of its own. */
    private val SOFT = Regex("\\s+(?:&|＆|\\+|x|×|and|vs\\.?)\\s+", RegexOption.IGNORE_CASE)

    /** One spelling of a name for comparing: no case, accents or punctuation. */
    fun key(name: String): String =
        Normalizer.normalize(name.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace(NOT_WORD, "")
            .ifEmpty { name.trim().lowercase(Locale.ROOT) }

    /** The names [credit] states before any "&"-style split. */
    private fun hardSplit(credit: String): List<String> {
        val text = credit.trim()
            .removeSuffix(" - Topic")
            .replace(BRACKETED_FEATURE) { ", " + it.groupValues[1] }
            .replace(FEATURE, ", ")
        val tokens = text.split(HARD).map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.size < 2) return tokens
        // Put a comma-written name back together, longest match first.
        val out = ArrayList<String>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            var taken = 1
            for (end in tokens.size downTo i + 2) {
                if (key(tokens.subList(i, end).joinToString("")) in KEEP_WHOLE) {
                    taken = end - i
                    break
                }
            }
            out += tokens.subList(i, i + taken).joinToString(", ")
            i += taken
        }
        return out
    }

    /** Every name credited on its own somewhere, by [key]: what decides whether "A & B" is two artists. */
    fun knownArtists(credits: Iterable<String>): Set<String> =
        credits.flatMapTo(HashSet()) { credit -> hardSplit(credit).map(::key) }

    /** The artists [credit] names, in order and once each. */
    fun split(credit: String, known: Set<String> = emptySet()): List<String> {
        val names = hardSplit(credit).flatMap { name ->
            val parts = name.split(SOFT).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size > 1 && parts.all { key(it) in known }) parts else listOf(name)
        }
        return names.distinctBy(::key).ifEmpty { listOf(credit.trim()).filter { it.isNotEmpty() } }
    }

    /** The lead artist of [credit], or blank. */
    fun primary(credit: String, known: Set<String> = emptySet()): String = split(credit, known).firstOrNull().orEmpty()

    /**
     * Every way [credit] may be read as separate artists: the strict split plus the "&"-style one.
     * For matching a credit against another service's, whose own spelling of a pair is unknown.
     */
    fun candidates(credit: String): List<String> {
        val strict = hardSplit(credit)
        val loose = strict.flatMap { name -> name.split(SOFT).map { it.trim() }.filter { it.isNotEmpty() } }
        return (strict + loose).distinctBy(::key)
    }

    /** Who a release is by: the artist credited on most of its [credits], so one guest does not take it over. */
    fun albumArtist(credits: List<String>): String {
        val known = knownArtists(credits)
        val counts = LinkedHashMap<String, Int>()
        val names = HashMap<String, String>()
        credits.forEach { credit ->
            split(credit, known).forEach { name ->
                val k = key(name)
                names.getOrPut(k) { name }
                counts[k] = (counts[k] ?: 0) + 1
            }
        }
        val best = counts.maxByOrNull { it.value }?.key ?: return credits.firstOrNull().orEmpty()
        return names.getValue(best)
    }
}
