package it.smartphonecombo.uecapabilityparser.importer.multi

import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.Import0xB826
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.ImportQcHelpers
import it.smartphonecombo.uecapabilityparser.util.Parsing
import kotlinx.serialization.json.Json

/**
 * Import 0xB826 hexdumps, the RF and PM (carrier policy) lists of combos are returned as separate
 * capabilities.
 *
 * It isn't an [ImportMultiCapabilities] because each list is still a [LogType.QNR], so a
 * MultiParsing of the lists would call this importer again without end.
 */
object ImportMulti0xB826 {

    /**
     * Return one [Parsing] for each list of combos in [input], the first one is RF and the second
     * one is PM (carrier policy). Everything that isn't carrier policy is kept with RF, also the
     * hexdumps that are empty, with an unknown source or with an invalid header.
     *
     * A list that is unreadable or without combos is dropped. There is a single [Parsing] with the
     * whole [input] if there is nothing to split or if both lists are dropped.
     */
    fun parseLists(input: InputSource, description: String, jsonFormat: Json): List<Parsing> {
        val (carrierPolicy, rf) =
            ImportQcHelpers.splitHexdumps(input.readText()).partition(Import0xB826::isCarrierPolicy)

        if (carrierPolicy.isNotEmpty() && rf.isNotEmpty()) {
            val prefix = if (description.isEmpty()) "" else "$description - "
            val lists =
                listOfNotNull(
                    parseList(rf, "${prefix}RF", jsonFormat),
                    parseList(carrierPolicy, "${prefix}PM (carrier policy)", jsonFormat),
                )
            if (lists.isNotEmpty()) return lists
        }

        // Fallback: there is only one list or both are dropped, parse the input as a whole
        return listOf(parse(input, description, jsonFormat))
    }

    /** Return null if [hexdumps] are unreadable or don't have combos */
    private fun parseList(
        hexdumps: List<String>,
        description: String,
        jsonFormat: Json,
    ): Parsing? =
        try {
            parse(hexdumps.joinToString("\n\n").toInputSource(), description, jsonFormat).takeIf {
                it.capabilities.hasNrCombos()
            }
        } catch (ex: Exception) {
            System.err.println("Warning: $description combos are skipped: $ex")
            null
        }

    private fun parse(input: InputSource, description: String, jsonFormat: Json) =
        Parsing(
            input,
            null,
            null,
            type = LogType.QNR,
            description = description,
            jsonFormat = jsonFormat,
        )

    private fun Capabilities.hasNrCombos() =
        enDcCombos.isNotEmpty() || nrCombos.isNotEmpty() || nrDcCombos.isNotEmpty()
}
