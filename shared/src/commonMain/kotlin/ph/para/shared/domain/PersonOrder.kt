package ph.para.shared.domain

/*
 * Text in the order a person sorts it. The website's `localeCompare` asks the browser, and every
 * platform's own answer differs (Java's skips spaces), so the core has one of its own: the Unicode
 * order for the characters names in Metro Manila use.
 */

/** Punctuation, symbols and digits, in their order. Letters come after them all. */
private const val BEFORE_LETTERS =
    " _-–—,;:!¡?¿.·'‘’\"“”()[]{}§¶@*/\\&#%•`^°©®+÷×<=>|~¢\$£¥€₱0123456789"

private const val ACCENTED = "áàâäãéèêëẽíìîïĩóòôöõúùûüũñç"
private const val ITS_LETTER = "aaaaaeeeeeiiiiiooooouuuuunc"
private const val ITS_MARK = "´`^¨~´`^¨~´`^¨~´`^¨~´`^¨~~¸"

/** Accents, in their order. */
private const val MARK_ORDER = "´`^¨~¸"

/** Past every character listed, where the rest go by their own code. */
private const val LETTERS_FROM = 0x100

private fun letterOf(char: Char): Char {
    val lower = char.lowercaseChar()
    val at = ACCENTED.indexOf(lower)
    return if (at < 0) lower else ITS_LETTER[at]
}

private fun weightOf(char: Char): Int {
    val at = BEFORE_LETTERS.indexOf(char)
    return if (at >= 0) at else LETTERS_FROM + letterOf(char).code
}

/** The marks of the text's letters: a zero for each letter, and its mark's place after it. */
private fun marksOf(text: String): List<Int> =
    text.flatMap { char ->
        val at = ACCENTED.indexOf(char.lowercaseChar())
        if (at < 0) listOf(0) else listOf(0, MARK_ORDER.indexOf(ITS_MARK[at]) + 1)
    }

private fun compareLists(
    a: List<Int>,
    b: List<Int>,
): Int {
    for (i in 0 until minOf(a.size, b.size)) if (a[i] != b[i]) return a[i].compareTo(b[i])
    return a.size.compareTo(b.size)
}

/** By letters first, then by accents, then small letters before capitals. */
internal val personOrder: Comparator<String> =
    Comparator { a, b ->
        PARTS.firstNotNullOfOrNull { partOf ->
            compareLists(partOf(a), partOf(b)).takeIf { it != 0 }
        } ?: 0
    }

private val PARTS: List<(String) -> List<Int>> =
    listOf(
        { text -> text.map(::weightOf) },
        ::marksOf,
        { text -> text.map { if (it.isUpperCase()) 1 else 0 } },
    )
