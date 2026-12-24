package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.model.combo.ICombo
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

internal class Split0xB826Test {
    private val hexdumps =
        File("src/test/resources/cli/input/0xB826MultiV14.txt").readLines().filterNot {
            it.isBlank() || it.startsWith("#")
        }

    // The PM packet has 50 EN-DC combos, the RF ones 100 and 4 NR-DC combos
    private val pm = hexdumps[0]
    private val rf = hexdumps[1]
    private val rf2 = hexdumps[2]

    // header of the RF hexdump, without combos
    private val emptyRf =
        rf.split(" ").let { it.take(4) + List(6) { "00" } + it[10] }.joinToString(" ")

    // PM source, but the total is less than the combos of the packet like in an encrypted log
    private val invalidPm =
        pm.split(" ").let { it.take(4) + List(2) { "00" } + it.drop(6) }.joinToString(" ")

    private val Capabilities.combos: List<ICombo>
        get() = enDcCombos + nrCombos + nrDcCombos

    private fun parsingList(vararg blocks: String): List<Parsing> {
        val input = blocks.joinToString("\n\n").toInputSource()
        return MultiParsing(listOf(listOf(input)), listOf(LogType.QNR), emptyList()).parsingList
    }

    private fun parse(vararg blocks: String) = parsingList(*blocks).map(Parsing::capabilities)

    @Test
    fun splitRfAndPm() {
        val (actualRf, actualPm) = parse(pm, rf)

        assertEquals("RF", actualRf.getStringMetadata("description"))
        assertEquals("PM", actualPm.getStringMetadata("description"))
        assertEquals(100, actualRf.nrDcCombos.size)
        assertEquals(parse(rf).single().combos, actualRf.combos)
        assertEquals(parse(pm).single().combos, actualPm.combos)
    }

    @Test
    fun keepLogOrder() {
        val actual = parse(rf2, pm, rf).first()

        assertEquals(parse(rf2).single().combos + parse(rf).single().combos, actual.combos)
    }

    @Test
    fun dontSplitSingleList() {
        assertEquals(104, parse(rf, rf2).single().combos.size)
    }

    @Test
    fun dontSplitUnreadableText() {
        val actual = parse("Log captured today", pm).single()

        assertEquals(parse(pm).single().combos, actual.combos)
    }

    @Test
    fun dontSplitEmptyRf() {
        val actual = parse(emptyRf, pm).single()

        assertEquals(parse(pm).single().combos, actual.combos)
    }

    // Valid header, but the hexdump is too short for its combos
    @Test
    fun dontSplitTruncatedRf() {
        val truncatedRf = rf.split(" ").take(20).joinToString(" ")
        val actual = parse(truncatedRf, pm).single()

        assertEquals(parse(pm).single().combos, actual.combos)
    }

    @Test
    fun dontSplitTruncatedPm() {
        val truncatedPm = pm.split(" ").take(20).joinToString(" ")
        val actual = parse(rf, truncatedPm).single()

        assertEquals(parse(rf).single().combos, actual.combos)
    }

    @Test
    fun dontSplitInvalidPm() {
        val actual = parse(rf, invalidPm).single()

        assertEquals(parse(rf).single().combos, actual.combos)
    }

    @Test
    fun skipInvalidPm() {
        val (actualRf, actualPm) = parse(rf, invalidPm, pm)

        assertEquals(parse(rf).single().combos, actualRf.combos)
        assertEquals(parse(pm).single().combos, actualPm.combos)
    }

    // The input is stored as it is, so nothing is lost if one of the lists is damaged
    @Test
    fun keepInputOfDamagedLog() {
        val blocks = arrayOf("Log captured today", pm)

        assertEquals(blocks.joinToString("\n\n"), parsingList(*blocks).single().ueLog)
    }

    @Test
    fun failIfNothingIsReadable() {
        val expected = assertThrows(IllegalArgumentException::class.java) { parse(invalidPm) }
        val actual =
            assertThrows(IllegalArgumentException::class.java) {
                parse("Log captured today", invalidPm)
            }

        assertEquals("Invalid hexdump: the log may be invalid or encrypted", expected.message)
        assertEquals(expected.message, actual.message)
    }

    // The input of each list is stored, so it must give the same combos when it's parsed alone
    @Test
    fun reparseSplitInputs() {
        val lists = parsingList("Log captured today", pm, rf)

        assertEquals(2, lists.size)
        for (list in lists) {
            assertEquals(list.capabilities.combos, parse(list.ueLog).single().combos)
        }
    }

    // Same bytes with a different format, a parsed packet always adds its source to the metadata
    @Test
    fun parseRepeatedPacketsOnce() {
        val actual = parse(pm, pm.uppercase(), pm.replace(" ", "")).single()

        assertEquals("PM", actual.getStringMetadata("source"))
        assertEquals(parse(pm).single().combos, actual.combos)
    }

    // The header has the length, the log item and the timestamp
    @Test
    fun parseRepeatedPacketsWithHeaderOnce() {
        val length =
            (pm.trim().split(" ").size + 12).let { "%02x%02x".format(it and 0xff, it shr 8) }
        val actual =
            parse("$length 26b8 0000000000000001 $pm", "$length 26b8 0000000000000002 $pm").single()

        assertEquals("PM", actual.getStringMetadata("source"))
        assertEquals(parse(pm).single().combos, actual.combos)
    }

    // Some combos of this packet are repeated, only whole packets are dropped
    @Test
    fun keepRepeatedCombosOfPacket() {
        val actual = parse(pm).single().enDcCombos

        assertEquals(50, actual.size)
        assertEquals(47, actual.distinct().size)
    }
}
