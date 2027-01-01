package ph.para.shared.domain

/** Letters with a mark, by the plain letter people type for them. */
private val PLAIN_LETTERS: Map<Char, Char> =
    listOf("aáàâäãå", "cç", "eéèêë", "iíìîï", "nñ", "oóòôöõ", "uúùûü", "yýÿ")
        .flatMap { same -> same.drop(1).map { it to same.first() } }
        .toMap()

/** The marks some phones type after a letter, in place of one letter that has its mark. */
private val LOOSE_MARKS = '\u0300'..'\u036F'

/** A name as a search reads it: small plain letters and digits, one space between words. */
internal fun foldForSearch(text: String): String =
    text
        .lowercase()
        .filterNot { it in LOOSE_MARKS }
        .map { PLAIN_LETTERS[it] ?: it }
        .joinToString("") { if (it.isLetterOrDigit()) it.toString() else " " }
        .split(' ')
        .filter { it.isNotEmpty() }
        .joinToString(" ")

/** Typed words of this length with no typo forgiven, and the length from which two are. */
private const val NO_TYPO_UNDER = 4
private const val TWO_TYPOS_FROM = 8

private fun typosAllowed(length: Int): Int =
    when {
        length < NO_TYPO_UNDER -> 0
        length < TWO_TYPOS_FROM -> 1
        else -> 2
    }

/** Both folded. Null when they don't match at all. */
internal fun matchFolded(
    query: String,
    name: String,
): MatchQuality? {
    val limit = typosAllowed(query.length)
    return when {
        query.isEmpty() || name.isEmpty() -> null
        name == query -> MatchQuality.Whole
        name.startsWith(query) -> MatchQuality.Start
        " $query" in " $name" -> MatchQuality.Word
        query in name -> MatchQuality.Inside
        limit > 0 && typosToWordStart(query, name) <= limit -> MatchQuality.Typo
        else -> null
    }
}

/** The best of the names' matches, and which name it is. The first of them on a tie. */
internal fun bestMatch(
    query: String,
    names: List<String>,
): Pair<MatchQuality, String>? =
    names
        .mapNotNull { name -> matchFolded(query, foldForSearch(name))?.let { it to name } }
        .minByOrNull { (quality) -> quality }

/**
 * How many letters to add, drop, change or swap to turn the query into what some word of the name
 * starts with, and goes on from as it likes.
 */
private fun typosToWordStart(
    query: String,
    name: String,
): Int {
    var twoBack = IntArray(0)
    // Nothing typed yet costs nothing at the start of a word, and a letter more for each after it.
    var previous = IntArray(name.length + 1) { at -> at - (name.lastIndexOf(' ', at - 1) + 1) }
    for (i in 1..query.length) {
        val current = IntArray(name.length + 1)
        current[0] = i
        for (j in 1..name.length) {
            val isSame = query[i - 1] == name[j - 1]
            val changed = previous[j - 1] + if (isSame) 0 else 1
            current[j] = minOf(changed, previous[j] + 1, current[j - 1] + 1)
            val isSwapped =
                i > 1 && j > 1 && query[i - 2] == name[j - 1] && query[i - 1] == name[j - 2]
            if (isSwapped) current[j] = minOf(current[j], twoBack[j - 2] + 1)
        }
        twoBack = previous
        previous = current
    }
    return previous.min()
}
