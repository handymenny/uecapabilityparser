package it.smartphonecombo.uecapabilityparser.importer.multi

import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.ImportQcHelpers
import it.smartphonecombo.uecapabilityparser.util.MultiParsing
import it.smartphonecombo.uecapabilityparser.util.Parsing
import kotlin.time.measureTimedValue

/** Import 0xB826 hexdumps, the RF and PM lists of combos are returned as separate capabilities */
object ImportMulti0xB826 : ImportMultiCapabilities {

    override fun parse(input: InputSource): MultiParsing =
        MultiParsing(listOf(listOf(input)), listOf(LogType.QNR), emptyList())

    /** Return one [Parsing] for each list of combos in [input], each hexdump is parsed only once */
    fun parseLists(input: InputSource, description: String): List<Parsing> {
        val (lists, time) = measureTimedValue { ImportQcHelpers.parse0xB826Lists(input) }
        val prefix = if (description.isEmpty()) "" else "$description - "
        val descriptions =
            if (lists.size > 1) listOf("${prefix}RF", "${prefix}PM") else listOf(description)

        return lists.zip(descriptions) { (listInput, capabilities), listDescription ->
            // The lists are parsed together, so they have the same processing time
            capabilities.setMetadata("processingTime", "${time.inWholeMilliseconds}ms")
            Parsing(
                listInput,
                null,
                null,
                type = LogType.QNR,
                description = listDescription,
                parsedCapabilities = capabilities,
            )
        }
    }
}
