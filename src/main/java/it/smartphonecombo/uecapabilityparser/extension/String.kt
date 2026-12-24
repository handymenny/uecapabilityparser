package it.smartphonecombo.uecapabilityparser.extension

internal fun String.repeat(n: Int, separator: String) =
    plus(separator).repeat(n).dropLast(separator.length)

@Throws(IllegalArgumentException::class)
internal fun String.decodeHex(): ByteArray {
    return ByteArray(length / 2) {
        val i = it * 2
        this[i + 1].digitToInt(16).insert(this[i].digitToInt(16), 4).toByte()
    }
}

internal fun String.preformatHex(): String {
    return filterNot(Char::isWhitespace).replace(",", "").replace("0x", "").let {
        if (it.length.isEven()) it else "${it}0"
    }
}

/**
 * Appends the given string before the last dot in the filename. If there isn't any dot, it appends
 * it to the end of the string.
 */
internal fun String.appendBeforeExtension(strToAppend: String): String {
    val split = split(".")

    if (split.size < 2) {
        return this + strToAppend
    }

    return split.dropLast(1).joinToString(".", postfix = "$strToAppend.${split.last()}")
}

internal fun List<String>.commonPrefix(ignoreCase: Boolean): String {
    val indexOfDiff = indexOfDiff(ignoreCase)

    return if (indexOfDiff > 0) first().substring(0, indexOfDiff) else ""
}

private fun List<String>.indexOfDiff(ignoreCase: Boolean): Int {
    if (isEmpty()) return 0
    if (size == 1) return this[0].length

    val minLen = minOf(String::length)

    for (charIndex in 0 until minLen) {
        val charFirst = this[0][charIndex]

        for (arrayIndex in 1 until size) {
            val charCurrent = this[arrayIndex][charIndex]
            if (!charCurrent.equals(charFirst, ignoreCase)) {
                return charIndex
            }
        }
    }

    return minLen
}

internal fun String.capitalize() = replaceFirstChar { it.uppercaseChar() }

/**
 * For each regex, returns the text from the end of its first match to the next match of another
 * regex, or to the end of the string. If a regex doesn't match, its text is empty.
 */
internal fun String.textAfterEach(vararg regexes: Regex): List<String> {
    val matches = regexes.map { it.find(this)?.range }
    val matchStarts = matches.mapNotNull { it?.first }

    return matches.map { match ->
        if (match == null) return@map ""

        val start = match.last + 1
        val end = matchStarts.filter { it >= start }.minOrNull() ?: length
        substring(start, end)
    }
}
