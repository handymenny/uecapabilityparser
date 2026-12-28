package it.smartphonecombo.uecapabilityparser.server

import io.mockk.every
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.verify
import it.smartphonecombo.uecapabilityparser.UtilityForTests.RECREATE_ORACLES
import it.smartphonecombo.uecapabilityparser.UtilityForTests.copyDirectory
import it.smartphonecombo.uecapabilityparser.UtilityForTests.deleteDirectory
import it.smartphonecombo.uecapabilityparser.UtilityForTests.dirsSimilar
import it.smartphonecombo.uecapabilityparser.UtilityForTests.recreateDirOracles
import it.smartphonecombo.uecapabilityparser.cli.Main
import it.smartphonecombo.uecapabilityparser.extension.custom
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.io.Custom
import it.smartphonecombo.uecapabilityparser.io.IOUtils
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.model.index.LibraryIndex
import it.smartphonecombo.uecapabilityparser.util.Config
import it.smartphonecombo.uecapabilityparser.util.MultiParsing
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import java.util.*
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

internal class ServerModeReparseTest {
    private val resourcesPath = "src/test/resources/server"
    private val tmpStorePath = UUID.randomUUID().toString() + "-tmp"
    private val parserVersion = Config.getOrDefault("project.version", "")

    @BeforeEach
    fun setup() {
        try {
            deleteDirectory(tmpStorePath)
        } catch (_: Exception) {}
        try {
            createEmptyDirs("$resourcesPath/oracleForReparse")
            copyDirectory("$resourcesPath/inputForReparse", tmpStorePath)
            replaceVersion("$tmpStorePath/good", "staging", parserVersion)
            replaceVersion("$tmpStorePath/withIndex", "staging", parserVersion)
        } catch (_: Exception) {}
    }

    @AfterEach
    fun teardown() {
        unmockkObject(IOUtils)
        try {
            deleteDirectory(tmpStorePath)
        } catch (_: Exception) {}
        Config.clear()
    }

    @Test
    fun testReparseAuto() {
        test(
            arrayOf("server", "-p", "0", "--store", "$tmpStorePath/good", "--reparse", "auto"),
            "$resourcesPath/oracleForReparse/auto",
            "$tmpStorePath/good",
        )
    }

    @Test
    fun testReparseAutoCompression() {
        test(
            arrayOf(
                "server",
                "-p",
                "0",
                "--store",
                "$tmpStorePath/good",
                "--reparse",
                "auto",
                "--compression",
            ),
            "$resourcesPath/oracleForReparse/autoCompress",
            "$tmpStorePath/good",
        )
    }

    @Test
    fun testReparseForce() {
        test(
            arrayOf("server", "-p", "0", "--store", "$tmpStorePath/good", "--reparse", "force"),
            "$resourcesPath/oracleForReparse/force",
            "$tmpStorePath/good",
        )
    }

    @Test
    fun testReparseForceCompression() {
        test(
            arrayOf(
                "server",
                "-p",
                "0",
                "--store",
                "$tmpStorePath/good",
                "--reparse",
                "force",
                "--compression",
            ),
            "$resourcesPath/oracleForReparse/forceCompress",
            "$tmpStorePath/good",
        )
    }

    @Test
    fun testReparseForceBad() {
        test(
            arrayOf(
                "server",
                "-p",
                "0",
                "--store",
                "$tmpStorePath/bad",
                "--reparse",
                "force",
                "--compression",
            ),
            "$resourcesPath/oracleForReparse/forceBad",
            "$tmpStorePath/bad",
        )
    }

    @Test
    fun testReparseAutoWithIndex() {
        test(
            arrayOf(
                "server",
                "-p",
                "0",
                "--store",
                "$tmpStorePath/withIndex",
                "--reparse",
                "auto",
                "--compression",
            ),
            "$resourcesPath/oracleForReparse/autoWithIndex",
            "$tmpStorePath/withIndex",
        )
    }

    // The device is only in the NSG file, not in the stored inputs
    @Test
    fun testReparseForceNsg() {
        val oracle = "$resourcesPath/oracleForReparse/forceNsg"

        test(
            arrayOf("server", "-p", "0", "--store", "$tmpStorePath/nsg", "--reparse", "force"),
            oracle,
            "$tmpStorePath/nsg",
        )

        // the sizes compared above are too coarse to notice missing metadata
        assertEquals(
            readCapabilities(oracle).map(Capabilities::metadata),
            readCapabilities("$tmpStorePath/nsg").map(Capabilities::metadata),
        )
    }

    // Upload stored before the RF and PM lists were split, its id is used by the existing links
    @Test
    fun reparseKeepsMerged0xB826() {
        val store = "$tmpStorePath/mixed0xB826"
        val expected = readCapabilities(store).single()
        assertEquals(50, expected.enDcCombos.size)
        assertEquals(4, expected.nrDcCombos.size)

        assertReparseKeepsCapabilities(store)
    }

    @Test
    fun reparseKeepsSplit0xB826() {
        assertSplit0xB826IsKept("cli/input/0xB826MultiV14.txt", LogType.QNR)
    }

    @Test
    fun reparseKeepsSplit0xB826FromPcap() {
        assertSplit0xB826IsKept("pcap/input/0xB826MixedRfPm.pcap", LogType.P)
    }

    /** Store a log with both the RF and PM lists, then check that a reparse doesn't change them */
    private fun assertSplit0xB826IsKept(inputPath: String, type: LogType) {
        val store = "$tmpStorePath/split"
        listOf("input", "output", "multi").forEach { IOUtils.createDirectories("$store/$it") }
        val input = File("src/test/resources/$inputPath").toInputSource()
        MultiParsing(listOf(listOf(input)), listOf(type), emptyList())
            .store(LibraryIndex(0), store, false)
        assertEquals(2, readCapabilities(store).size)

        assertReparseKeepsCapabilities(store)
    }

    private fun assertReparseKeepsCapabilities(store: String) {
        val expected = readCapabilities(store)

        Main.main(arrayOf("server", "-p", "0", "--store", store, "--reparse", "force"))
        dispatcher.scheduler.advanceUntilIdle()

        // the backup proves that the store was reparsed
        assertEquals(expected.size, File("$store/backup/output").listFiles()?.size)
        val actual = readCapabilities(store)
        assertEquals(expected.map(Capabilities::id), actual.map(Capabilities::id))
        assertEquals(expected, actual)
    }

    /** Capabilities in [store] sorted by id, without the processing time because it can change */
    private fun readCapabilities(store: String): List<Capabilities> =
        File("$store/output")
            .listFiles()!!
            .map { Json.custom().decodeFromString<Capabilities>(it.readText()) }
            .onEach { it.metadata.remove("processingTime") }
            .sortedBy(Capabilities::id)

    @Test
    fun reparseKeepsFilesIfTempWriteFails() {
        assertReparseKeepsFiles { store -> File("$store/temp").writeText("") }
    }

    @Test
    fun reparseKeepsFilesIfReplaceFails() {
        assertReparseKeepsFiles("--compression") { store ->
            // a non-empty directory can't be replaced, inputs are already moved at this point
            uncompressedFiles("$store/output").forEach { File("$it.gz/blocker").mkdirs() }
        }

        assertTrue(File("$tmpStorePath/good/temp").walk().none(File::isFile))
    }

    @Test
    fun skippedItemsAreReported() {
        mockkObject(IOUtils)

        // failed at the first start, skipped at the second one
        reparseAuto("$tmpStorePath/bad")
        reparseAuto("$tmpStorePath/bad")
        verify(exactly = 2) {
            IOUtils.echoSafe(match { "Items that can't be reparsed: 3." in "$it" }, true)
        }
    }

    @Test
    fun nothingIsReportedWithoutErrors() {
        mockkObject(IOUtils)

        reparseAuto("$tmpStorePath/good")
        verify(exactly = 0) { IOUtils.echoSafe(any(), true) }
    }

    private fun reparseAuto(store: String) {
        Main.main(arrayOf("server", "-p", "0", "--store", store, "--reparse", "auto"))
        dispatcher.scheduler.advanceUntilIdle()
    }

    /** Reparse a store after [breakStore], then check that its uncompressed files are unchanged */
    private fun assertReparseKeepsFiles(vararg extraArgs: String, breakStore: (String) -> Unit) {
        val store = "$tmpStorePath/good"
        val files = uncompressedFiles("$store/input") + uncompressedFiles("$store/output")
        val contents = files.map { it.readBytes() }
        breakStore(store)

        Main.main(arrayOf("server", "-p", "0", "--store", store, "--reparse", "force", *extraArgs))
        dispatcher.scheduler.advanceUntilIdle()

        files.zip(contents).forEach { (file, content) ->
            assertArrayEquals(content, file.readBytes())
        }
    }

    private fun uncompressedFiles(dir: String) =
        File(dir).listFiles()!!.filter { it.extension != "gz" }

    fun test(args: Array<String>, oraclePath: String, storePath: String) {
        Main.main(args)
        dispatcher.scheduler.advanceUntilIdle()

        if (RECREATE_ORACLES) recreateDirOracles(oraclePath, storePath)

        assertTrue(dirsSimilar(oraclePath, storePath))
    }

    private fun createEmptyDirs(path: String) {
        File(path).listFiles()?.filter(File::isDirectory)?.forEach {
            IOUtils.createDirectories(it.absolutePath + "/multi")
            IOUtils.createDirectories(it.absolutePath + "/backup/input")
            IOUtils.createDirectories(it.absolutePath + "/backup/output")
            IOUtils.createDirectories(it.absolutePath + "/temp/input")
            IOUtils.createDirectories(it.absolutePath + "/temp/output")
        }
    }

    private fun replaceVersion(directory: String, search: String, replace: String) {
        Files.walk((Paths.get(directory)))
            .filter { it.name.endsWith(".json") || it.name.endsWith(".json.gz") }
            .forEach { path ->
                val compression = path.extension == "gz"
                val text = path.toFile().toInputSource(compression).readText()
                val newText = text.replace(search, replace)
                IOUtils.outputFile(
                    newText.toByteArray(),
                    path.toString().substringBeforeLast(".gz"),
                    compression,
                )
            }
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
