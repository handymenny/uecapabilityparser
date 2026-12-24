package it.smartphonecombo.uecapabilityparser.importer

import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.multi.ImportMulti0xB826
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class ImportMulti0xB826Test {
    private val hexdumps =
        File("src/test/resources/cli/input/0xB826MultiV14.txt").readLines().filterNot {
            it.isBlank() || it.startsWith("#")
        }

    private val pm = hexdumps[0]
    private val rf = hexdumps[1]

    // header of the RF hexdump, without combos
    private val emptyRf =
        rf.split(" ").let { it.take(4) + List(6) { "00" } + it[10] }.joinToString(" ")

    private fun parse(vararg blocks: String) =
        ImportMulti0xB826.parse(blocks.joinToString("\n\n").toInputSource()).parsingList.map {
            it.capabilities
        }

    @Test
    fun splitRfAndPm() {
        val actual = parse(pm, rf)

        assertEquals(listOf("RF", "PM"), actual.map { it.getStringMetadata("description") })
        assertEquals(parse(rf).single().enDcCombos, actual[0].enDcCombos)
        assertEquals(parse(pm).single().enDcCombos, actual[1].enDcCombos)
    }

    @Test
    fun dontSplitUnreadableText() {
        val actual = parse("Log captured today", pm).single()

        assertEquals(parse(pm).single().enDcCombos, actual.enDcCombos)
    }

    @Test
    fun dontSplitEmptyRf() {
        val actual = parse(emptyRf, pm).single()

        assertEquals(parse(pm).single().enDcCombos, actual.enDcCombos)
    }
}
