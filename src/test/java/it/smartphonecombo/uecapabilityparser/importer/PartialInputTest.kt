package it.smartphonecombo.uecapabilityparser.importer

import it.smartphonecombo.uecapabilityparser.extension.decodeHex
import it.smartphonecombo.uecapabilityparser.extension.preformatHex
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.ImportQcHelpers
import it.smartphonecombo.uecapabilityparser.util.MultiParsing
import java.io.File
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

/** The valid parts of a partially damaged input are kept */
internal class PartialInputTest {
    /** 0xB826 v3 with two combos: NR n78 and LTE B1 */
    private val mixedCombos =
        "03000000020002" + "4e000300000000000000" + "02" + "01000200000000000000"

    private val eutraHex =
        File("src/test/resources/cli/input/ueCapHexMrdcSplit_eutra.hex").readText().preformatHex()

    /** Random bytes that can't be decoded as a NR capability */
    private val damaged = "ff".repeat(8)

    @Test
    fun comboTypesAreNotMixed() {
        val capabilities = Import0xB826.parse(mixedCombos.decodeHex().toInputSource())

        Assertions.assertEquals(1, capabilities.nrCombos.size)
        Assertions.assertEquals(1, capabilities.enDcCombos.size)
    }

    @Test
    fun invalidHexdumpIsSkipped() {
        val capabilities = ImportQcHelpers.parseMultiple0xB826("$mixedCombos\n\nzz")

        Assertions.assertEquals(1, capabilities.nrCombos.size)
    }

    // A line with the log item is a packet only if the rest is a hexdump
    @Test
    fun titleWithLogItemIsSkipped() {
        for (title in listOf("0xB826 log", "0xB826 combos", "# 0xB826 v9")) {
            val capabilities = ImportQcHelpers.parseMultiple0xB826("$title\n\n$mixedCombos")

            Assertions.assertEquals(1, capabilities.nrCombos.size, title)
        }
    }

    // The 0x at the beginning of a hexdump isn't a log item
    @Test
    fun hexdumpWith0xIsNotSplit() {
        val capabilities = ImportQcHelpers.parseMultiple0xB826("0x$mixedCombos")

        Assertions.assertEquals(1, capabilities.nrCombos.size)
    }

    @Test
    fun onlyInvalidHexdumps() {
        Assertions.assertThrows(IllegalArgumentException::class.java) {
            ImportQcHelpers.parseMultiple0xB826("zz")
        }
    }

    @Test
    fun damagedInputIsSkipped() = assertSameAsEutra(listOf(eutraHex, damaged), listOf("LTE", "NR"))

    @Test
    fun damagedContainerIsSkipped() {
        // UL-DCCH ueCapabilityInformation with two containers: eutra and nr
        val bits =
            "00111000" +
                "0000" +
                "0010" +
                "0000" +
                octetString(eutraHex.decodeHex()) +
                "0101" +
                octetString(damaged.decodeHex())
        val message =
            bits.chunked(8).joinToString("") {
                it.padEnd(8, '0').toInt(2).toString(16).padStart(2, '0')
            }

        assertSameAsEutra(listOf(message), listOf("LTE"))
    }

    /** Unaligned PER encoding: length followed by the bytes */
    private fun octetString(bytes: ByteArray): String {
        val length =
            if (bytes.size < 128) {
                bytes.size.toString(2).padStart(8, '0')
            } else {
                "10" + bytes.size.toString(2).padStart(14, '0')
            }
        return length + bytes.joinToString("") { it.toUByte().toString(2).padStart(8, '0') }
    }

    private fun assertSameAsEutra(inputs: List<String>, subTypes: List<String>) {
        val expected = parse(listOf(eutraHex), listOf("LTE"))

        Assertions.assertTrue(expected.lteCombos.isNotEmpty())
        Assertions.assertEquals(expected.lteCombos, parse(inputs, subTypes).lteCombos)
    }

    private fun parse(inputs: List<String>, subTypes: List<String>) =
        MultiParsing(
                listOf(inputs.map { it.toInputSource() }),
                listOf(LogType.H),
                listOf(subTypes),
            )
            .parsingList
            .single()
            .capabilities
}
