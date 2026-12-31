package ph.para.shared.domain

/**
 * cyrb53 (public domain): a 53-bit hash of a string, the same on every platform. For telling two
 * texts apart, not for secrets. The numbers are the algorithm's own.
 */
@Suppress("MagicNumber") // Naming a hash's multipliers and shifts would say nothing about them.
internal fun hash53(text: String): Long {
    var h1 = 0xdeadbeef.toInt()
    var h2 = 0x41c6ce57
    for (char in text) {
        h1 = (h1 xor char.code) * 2654435761.toInt()
        h2 = (h2 xor char.code) * 1597334677
    }
    h1 = (h1 xor (h1 ushr 16)) * 2246822507.toInt()
    h1 = h1 xor (h2 xor (h2 ushr 13)) * 3266489909.toInt()
    h2 = (h2 xor (h2 ushr 16)) * 2246822507.toInt()
    h2 = h2 xor (h1 xor (h1 ushr 13)) * 3266489909.toInt()
    return ((h2 and 0x1fffff).toLong() shl 32) + (h1.toLong() and 0xffffffff)
}
