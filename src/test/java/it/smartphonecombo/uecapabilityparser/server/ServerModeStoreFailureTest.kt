package it.smartphonecombo.uecapabilityparser.server

import io.javalin.http.HttpStatus
import io.javalin.testtools.JavalinTest
import io.mockk.every
import io.mockk.mockkStatic
import it.smartphonecombo.uecapabilityparser.UtilityForTests.copyDirectory
import it.smartphonecombo.uecapabilityparser.UtilityForTests.deleteDirectory
import it.smartphonecombo.uecapabilityparser.UtilityForTests.multiPartRequest
import it.smartphonecombo.uecapabilityparser.cli.Main
import it.smartphonecombo.uecapabilityparser.io.Custom
import it.smartphonecombo.uecapabilityparser.util.Config
import java.io.File
import java.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

internal class ServerModeStoreFailureTest {
    private val tmpStorePath = UUID.randomUUID().toString() + "-tmp"
    private val uncompressedId = "0dfbcad1-41be-4dc1-bcea-8407f6a2c908"

    @BeforeEach
    fun setup() {
        Config.clear()
    }

    @AfterEach
    fun teardown() {
        try {
            deleteDirectory(tmpStorePath)
        } catch (_: Exception) {}
        Config.clear()
    }

    @Test
    fun uploadFailsIfOutputCantBeStored() {
        assertUploadNotStored("output")
    }

    @Test
    fun uploadFailsIfInputCantBeStored() {
        assertUploadNotStored("input")
    }

    @Test
    fun uploadFailsIfMultiIndexCantBeStored() {
        assertUploadNotStored("multi")
    }

    @Test
    fun reparseKeepsItemIfTempWriteFails() {
        assertReparseKeepsItem("temp/output/$uncompressedId.json.part")
    }

    @Test
    fun reparseKeepsItemIfBackupFails() {
        assertReparseKeepsItem("backup/output/$uncompressedId.json.part/blocker")
    }

    @Test
    fun reparseKeepsItemIfReplaceFails() {
        // a non-empty directory can't be replaced, inputs are already moved at this point
        assertReparseKeepsItem("output/$uncompressedId.json.gz/blocker", "--compression")
    }

    /** Replace [brokenDir] of an empty store with a file, then upload */
    private fun assertUploadNotStored(brokenDir: String) {
        Config["store"] = tmpStorePath

        JavalinTest.test(JavalinApp().newServer()) { _, client ->
            dispatcher.scheduler.advanceUntilIdle()
            val broken = File("$tmpStorePath/$brokenDir")
            broken.delete()
            broken.writeText("")

            val request = buildJsonArray {
                addJsonObject {
                    put("type", "H")
                    putJsonArray("inputIndexes") { add(0) }
                    putJsonArray("subTypes") { add("LTE") }
                }
            }
            val input =
                "src/test/resources/server/oracleForStore/input/" +
                    "65bafa64-2e00-4525-a277-5f1d71992efb-0"
            val response =
                client.request(
                    multiPartRequest("${client.origin}/parse/multiPart", request, listOf(input)),
                )

            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.code, response.code)
            assertEquals(
                """{"items":[]}""",
                client.get("/store/list").body.string(),
            )
            assertEquals(
                emptyList<File>(),
                File(tmpStorePath).walk().filter { it.isFile && it != broken }.toList(),
            )
        }
    }

    /** Reparse a store where [blocker] is a directory, then check that nothing was lost */
    private fun assertReparseKeepsItem(blocker: String, vararg extraArgs: String) {
        copyDirectory("src/test/resources/server/inputForReparse", tmpStorePath)
        val store = "$tmpStorePath/good"
        listOf("temp/output", "backup/output").forEach { File("$store/$it").mkdirs() }
        File("$store/$blocker").mkdirs()

        val files =
            listOf("input/$uncompressedId-0", "output/$uncompressedId.json").map {
                File("$store/$it")
            }
        val contents = files.map { it.readBytes() }

        Main.main(arrayOf("server", "-p", "0", "--store", store, "--reparse", "force", *extraArgs))
        dispatcher.scheduler.advanceUntilIdle()

        files.zip(contents).forEach { (file, content) ->
            assertArrayEquals(content, file.readBytes())
        }
        assertFalse(File("$store/input/$uncompressedId-0.gz").exists())
        assertFalse(File("$store/temp/input/$uncompressedId-0").exists())
        assertFalse(File("$store/temp/input/$uncompressedId-0.gz").exists())
    }

    companion object {
        private val dispatcher = StandardTestDispatcher()

        @JvmStatic
        @BeforeAll
        fun mockDispatchers() {
            mockkStatic(Dispatchers::Custom)
            every { Dispatchers.Custom } returns dispatcher
        }
    }
}
