package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.Import0xB826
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
        assertEquals("PM (carrier policy)", actualPm.getStringMetadata("description"))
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

    // Only the readable list is returned, with its own input
    @Test
    fun keepOnlyReadableList() {
        val actual = parsingList("Log captured today", pm).single()

        assertEquals(
            "PM (carrier policy)",
            actual.capabilities.getStringMetadata("description"),
        )
        assertEquals(pm.filterNot(Char::isWhitespace), actual.ueLog)
    }

    // A PM packet without combos is common in the real logs
    @Test
    fun dontSplitEmptyPm() {
        val emptyPm = emptyRf.trim().dropLast(2) + "01"
        val actual = parsingList(rf, emptyPm).single()

        assertEquals(parse(rf).single().combos, actual.capabilities.combos)
        assertEquals("RF_NRDC, PM", actual.capabilities.getStringMetadata("source"))
        assertEquals("$rf\n\n$emptyPm", actual.ueLog)
    }

    @Test
    fun failIfBothListsAreDamaged() {
        assertThrows(IllegalArgumentException::class.java) { parse("$rf zz", "$pm zz") }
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

    // The parser skips the damaged hexdump, the source is still read from its header
    @Test
    fun skipPmWithInvalidCombos() {
        val (actualRf, actualPm) = parse(rf, "$pm zz", pm)

        assertEquals(parse(rf).single().combos, actualRf.combos)
        assertEquals(parse(pm).single().combos, actualPm.combos)
    }

    @Test
    fun keepOnlyRfIfPmIsDamaged() {
        val blocks = arrayOf(rf, "$pm zz")
        val actual = parsingList(*blocks).single()

        assertEquals(parse(rf).single().combos, actual.capabilities.combos)
        assertEquals("RF", actual.capabilities.getStringMetadata("description"))
        assertEquals(rf.filterNot(Char::isWhitespace), actual.ueLog)
    }

    @Test
    fun skipPmWithInvalidHeader() {
        val (actualRf, actualPm) = parse(rf, "zz $pm", pm)

        assertEquals(parse(rf).single().combos, actualRf.combos)
        assertEquals(parse(pm).single().combos, actualPm.combos)
    }

    // Shorter than the header or than the first combo
    @Test
    fun skipShortPackets() {
        val expected = listOf(rf, pm).map { parse(it).single().combos }

        for (packet in listOf(rf, pm, addHeader(pm), addAdditionalHeader(pm))) {
            val bytes = packet.trim().split(" ")
            for (size in 0 until Import0xB826.MAX_HEADER_SIZE) {
                val actual = parse(bytes.take(size).joinToString(" "), rf, pm)

                assertEquals(expected, actual.map { it.combos }, "$size bytes")
            }
        }
    }

    @Test
    fun splitPacketsWithHeader() {
        val expected = listOf(rf, pm).map { parse(it).single().combos }

        assertEquals(expected, parse(addHeader(pm), addHeader(rf)).map { it.combos })
        assertEquals(
            expected,
            parse(addAdditionalHeader(pm), addAdditionalHeader(rf)).map { it.combos },
        )
    }

    @Test
    fun split0xB826MixedWith0xB0CD() {
        val b0cd = File("src/test/resources/0xB0CDBin/input/0xB0CD-v32.bin").readBytes()
        val (actualRf, actualPm) = parse(b0cd.toHexString(), pm, rf)

        assertEquals(parse(rf).single().combos, actualRf.combos)
        assertEquals(parse(pm).single().combos, actualPm.combos)
    }

    // The header has the length, the log item and the timestamp
    private fun addHeader(packet: String): String {
        val length = packet.trim().split(" ").size + 12
        return "%02x %02x 26 b8 ".format(length and 0xff, length shr 8) + "00 ".repeat(8) + packet
    }

    private fun addAdditionalHeader(packet: String) =
        "98 01 " + "00 ".repeat(10) + addHeader(packet)
}
