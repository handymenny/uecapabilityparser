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

    // Valid header, but the hexdump is too short for its combos
    @Test
    fun dontSplitTruncatedRf() {
        val truncatedRf = rf.split(" ").take(20).joinToString(" ")
        val actual = parse(truncatedRf, pm).single()

        assertEquals(parse(pm).single().enDcCombos, actual.enDcCombos)
    }

    // The input of each list is stored, so it must give the same combos when it's parsed alone
    @Test
    fun reparseSplitInputs() {
        val input = listOf("Log captured today", pm, rf).joinToString("\n\n").toInputSource()
        val lists = ImportMulti0xB826.parse(input).parsingList

        assertEquals(2, lists.size)
        for (list in lists) {
            assertEquals(list.capabilities.enDcCombos, parse(list.ueLog).single().enDcCombos)
            assertEquals(list.capabilities.nrDcCombos, parse(list.ueLog).single().nrDcCombos)
        }
    }

    // Same bytes with a different format, a parsed packet always adds its source to the metadata
    @Test
    fun parseRepeatedHexdumpsOnce() {
        val actual = parse(pm, pm.uppercase(), pm.replace(" ", "")).single()

        assertEquals("PM", actual.getStringMetadata("source"))
        assertEquals(parse(pm).single().enDcCombos, actual.enDcCombos)
    }

    // The header has the length, the log item and the timestamp
    @Test
    fun parseRepeatedHexdumpsWithHeaderOnce() {
        val length =
            (pm.trim().split(" ").size + 12).let { "%02x%02x".format(it and 0xff, it shr 8) }
        val actual =
            parse("$length 26b8 0000000000000001 $pm", "$length 26b8 0000000000000002 $pm").single()

        assertEquals("PM", actual.getStringMetadata("source"))
        assertEquals(parse(pm).single().enDcCombos, actual.enDcCombos)
    }

    // There are 50 combos: 3 look like another one, but only 2 of them also have the same bytes
    @Test
    fun removeOnlyCombosWithSameBytes() {
        val actual = parse(pm).single().enDcCombos

        assertEquals(48, actual.size)
        assertEquals(47, actual.distinct().size)
    }
}
