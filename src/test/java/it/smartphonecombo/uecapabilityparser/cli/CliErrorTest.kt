package it.smartphonecombo.uecapabilityparser.cli

import com.github.ajalt.clikt.testing.test
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

internal class CliErrorTest {
    @TempDir lateinit var tempDir: File

    // magic, version 2.4, timezone, sigfigs, snaplen 65535, Ethernet; no packets
    private val pcapHeader = "d4c3b2a1020004000000000000000000ffff000001000000".hexToByteArray()

    @Test fun noCapabilitiesJson() = assertParsingFailed(pcapHeader, "-j")

    @Test fun noCapabilitiesCsv() = assertParsingFailed(pcapHeader, "-c")

    @Test fun emptyPcap() = assertParsingFailed(byteArrayOf(), "-j")

    @Test
    fun encrypted0xB826() {
        val output = File(tempDir, "output")

        val result =
            Cli.test(
                "-i",
                "src/test/resources/cli/input/0xB826Encrypted.txt",
                "-t",
                "QNR",
                "-j",
                output.path,
                "--suppress-annoying-messages",
            )

        assertEquals(1, result.statusCode)
        assertTrue(HelpMessage.ERROR_PARSING_FAILED in result.stderr)
        assertFalse(output.exists())
    }

    @Test
    fun unrelatedText() {
        val input = File(tempDir, "input.txt").apply { writeText("Lorem ipsum\n") }
        val output = File(tempDir, "output")

        val result =
            Cli.test(
                "-i",
                input.path,
                "-t",
                "N",
                "-j",
                output.path,
                "--suppress-annoying-messages",
            )

        assertEquals(1, result.statusCode)
        assertTrue(HelpMessage.ERROR_PARSING_FAILED in result.stderr)
        assertFalse(output.exists())
    }

    @Test
    fun unrelatedTextWithValidInput() {
        val input = File(tempDir, "input.txt").apply { writeText("Lorem ipsum\n") }
        val output = File(tempDir, "output")

        val result =
            Cli.test(
                "-i",
                input.path,
                "-t",
                "N",
                "-i",
                "src/test/resources/cli/input/carrierPolicy.xml",
                "-t",
                "C",
                "-j",
                output.path,
                "--suppress-annoying-messages",
            )

        assertEquals(0, result.statusCode)
        val capabilities = Json.decodeFromString<List<Capabilities>>(output.readText())
        assertEquals(listOf(false, true), capabilities.map { it.hasData() })
    }

    @Test fun unwritableJson() = assertWriteFailed("-j")

    @Test fun unwritableCsv() = assertWriteFailed("-c")

    @Test fun unwritableUeLog() = assertWriteFailed("-l")

    private fun assertParsingFailed(pcap: ByteArray, outputOption: String) {
        val input = File(tempDir, "input.pcap").apply { writeBytes(pcap) }
        val output = File(tempDir, "output")

        val result =
            Cli.test(
                "-i",
                input.path,
                "-t",
                "P",
                outputOption,
                output.path,
                "--suppress-annoying-messages",
            )

        assertEquals(1, result.statusCode)
        assertTrue(HelpMessage.ERROR_PARSING_FAILED in result.stderr)
        assertFalse(output.exists())
    }

    private fun assertWriteFailed(outputOption: String) {
        val output = File(tempDir, "missing/output")

        val result =
            Cli.test(
                "-i",
                "src/test/resources/cli/input/carrierPolicy.xml",
                "-t",
                "C",
                outputOption,
                output.path,
                "--suppress-annoying-messages",
            )

        assertEquals(1, result.statusCode)
        assertTrue("missing" in result.stderr)
    }
}
