package it.smartphonecombo.uecapabilityparser.util

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class ImportQcHelpersTest {

    @Test
    fun parseRepeated0xB0CDPacketsOnce() {
        val input = File("src/test/resources/cli/input/0xB0CDMultiHex.txt").readText()
        val expected = ImportQcHelpers.parseMultiple0xBOCD(input)
        val actual = ImportQcHelpers.parseMultiple0xBOCD("$input\n\n$input")

        assertEquals(1769, actual.lteCombos.size)
        assertEquals(expected, actual)
    }

    // The header has the length, the log item and the timestamp
    @Test
    fun parseRepeated0xB0CDPacketsWithHeaderOnce() {
        val packet = File("src/test/resources/0xB0CDBin/input/0xB0CD-v32.bin").readBytes()
        // Same packet, logged at a different time
        val repeated = packet.copyOf().also { it[4] = (it[4] + 1).toByte() }
        val expected = ImportQcHelpers.parseMultiple0xBOCD(packet.toHexString())
        val actual =
            ImportQcHelpers.parseMultiple0xBOCD(
                "${packet.toHexString()}\n\n${repeated.toHexString()}",
            )

        assertEquals("0xB0CD", expected.getStringMetadata("logItem"))
        assertEquals(expected, actual)
    }
}
