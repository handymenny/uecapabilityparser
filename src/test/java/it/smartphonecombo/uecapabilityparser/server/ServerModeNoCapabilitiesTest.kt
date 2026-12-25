package it.smartphonecombo.uecapabilityparser.server

import io.javalin.http.HttpStatus
import io.javalin.testtools.JavalinTest
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import it.smartphonecombo.uecapabilityparser.UtilityForTests.deleteDirectory
import it.smartphonecombo.uecapabilityparser.UtilityForTests.multiPartRequest
import it.smartphonecombo.uecapabilityparser.UtilityForTests.scatAvailable
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.Config
import java.io.File
import java.util.*
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Uploads without capabilities are rejected and nothing is stored */
internal class ServerModeNoCapabilitiesTest {
    private val tmpStorePath = UUID.randomUUID().toString() + "-tmp"

    @TempDir lateinit var tempDir: File

    @AfterEach
    fun teardown() {
        Config.remove("store")
        if (File(tmpStorePath).exists()) deleteDirectory(tmpStorePath)
    }

    @Test fun invalidNsgJson() = assertRejected("NSG", "{".toByteArray())

    @Test
    fun unrelatedText() {
        for (type in
            listOf("W", "N", "O", "QC", "T", "A", "C", "CNR", "Q", "QLTE", "M", "MNR", "RF")) {
            assertRejected(type, "Lorem ipsum\n".toByteArray())
        }
    }

    @Test
    fun unrelatedTextWithValidInput() {
        val unrelated = File(tempDir, "input").apply { writeText("Lorem ipsum\n") }
        val request = buildJsonArray {
            listOf("N", "C").forEachIndexed { index, type ->
                addJsonObject {
                    put("type", type)
                    putJsonArray("inputIndexes") { add(index) }
                }
            }
        }
        val files = listOf(unrelated.path, "src/test/resources/cli/input/carrierPolicy.xml")

        JavalinTest.test(JavalinApp().newServer()) { _, client ->
            val url = client.origin + "/parse/multiPart"
            val response = client.request(multiPartRequest(url, request, files))

            Assertions.assertEquals(HttpStatus.OK.code, response.code)
        }
    }

    @Test
    fun pcapWithoutCapabilities() =
        assertRejected("P", File("src/test/resources/pcap/input/exportedPduUtra.pcap").readBytes())

    @Test
    fun invalidScatLog() {
        Assumptions.assumeTrue(scatAvailable)
        assertRejected("QMDL", Random(0).let { r -> ByteArray(4096).also(r::nextBytes) })
    }

    @Test
    fun scatNotAvailable() {
        val withoutScat = LogType.entries.drop(1).dropLast(4)
        mockkObject(LogType.Companion)
        try {
            every { LogType.validEntries } returns withoutScat
            assertRejected("QMDL", File("src/test/resources/scat/input/hwcombos.qmdl").readBytes())
        } finally {
            unmockkObject(LogType.Companion)
        }
    }

    private fun assertRejected(type: String, content: ByteArray) {
        val input = File(tempDir, "input").apply { writeBytes(content) }
        val request = buildJsonArray {
            addJsonObject {
                put("type", type)
                putJsonArray("inputIndexes") { add(0) }
            }
        }
        Config["store"] = tmpStorePath

        JavalinTest.test(JavalinApp().newServer()) { _, client ->
            val url = client.origin + "/parse/multiPart"
            val response = client.request(multiPartRequest(url, request, listOf(input.path)))

            Assertions.assertEquals(HttpStatus.BAD_REQUEST.code, response.code)
            Assertions.assertTrue(File(tmpStorePath).walk().none(File::isFile))
        }
    }
}
