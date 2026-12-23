package it.smartphonecombo.uecapabilityparser.importer.multi

import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.ImportQcHelpers
import it.smartphonecombo.uecapabilityparser.util.MultiParsing

/** Import 0xB826 hexdumps, the RF and PM lists of combos are returned as separate capabilities */
object ImportMulti0xB826 : ImportMultiCapabilities {

    override fun parse(input: InputSource): MultiParsing =
        parseIfMixed(input) ?: toMultiParsing(listOf(input), listOf(""), false)

    /** Like [parse], but return null if [input] doesn't contain both lists */
    fun parseIfMixed(
        input: InputSource,
        description: String = "",
        skipUnreadable: Boolean = false,
    ): MultiParsing? {
        val (rf, pm) = ImportQcHelpers.splitPmFrom0xB826(input.readText()) ?: return null
        val prefix = if (description.isEmpty()) "" else "$description - "

        return toMultiParsing(
            listOf(rf.toInputSource(), pm.toInputSource()),
            listOf("${prefix}RF", "${prefix}PM"),
            skipUnreadable,
        )
    }

    private fun toMultiParsing(
        inputs: List<InputSource>,
        descriptions: List<String>,
        skipUnreadable: Boolean,
    ) =
        MultiParsing(
            inputs.map(::listOf),
            inputs.map { LogType.QNR },
            emptyList(),
            descriptions,
            skipUnreadable = skipUnreadable,
        )
}
