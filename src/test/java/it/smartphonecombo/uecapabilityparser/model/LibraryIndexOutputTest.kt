package it.smartphonecombo.uecapabilityparser.model

import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import it.smartphonecombo.uecapabilityparser.extension.custom
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.io.IOUtils
import it.smartphonecombo.uecapabilityparser.model.index.IndexLine
import it.smartphonecombo.uecapabilityparser.model.index.LibraryIndex
import java.io.File
import java.nio.file.Path
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

internal class LibraryIndexOutputTest {
    @TempDir lateinit var tmpDir: Path
    private val index = LibraryIndex(null)

    @AfterEach
    fun teardown() {
        unmockkObject(IOUtils)
    }

    @Test
    fun outputReplacedWhileReadingIsNotCached() {
        test(oldTimestamp = 1, newTimestamp = 2)
    }

    private fun test(oldTimestamp: Long, newTimestamp: Long) {
        File("$tmpDir/output").mkdirs()
        replaceOutput(oldTimestamp)

        // the item is replaced after the old file has been read, but before it's cached
        mockkObject(IOUtils)
        every { IOUtils.getInputSource(any(), any()) } answers
            {
                val old = File("$tmpDir/output/id.json").readBytes().toInputSource()
                replaceOutput(newTimestamp)
                old
            } andThenAnswer
            {
                callOriginal()
            }

        assertEquals(oldTimestamp, index.getOutput("id", "$tmpDir")?.timestamp)
        assertEquals(newTimestamp, index.getOutput("id", "$tmpDir")?.timestamp)
    }

    private fun replaceOutput(timestamp: Long) {
        val capabilities = Capabilities().also { it.timestamp = timestamp }
        val text = Json.custom().encodeToString(capabilities)
        IOUtils.outputFile(text.toByteArray(), "$tmpDir/output/id.json", false)
        index.putLine(IndexLine("id", timestamp, parserVersion = ""))
    }
}
