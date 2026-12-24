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
}
