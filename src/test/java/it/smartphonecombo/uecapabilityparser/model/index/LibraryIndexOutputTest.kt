package it.smartphonecombo.uecapabilityparser.model.index

import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import it.smartphonecombo.uecapabilityparser.extension.custom
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.io.IOUtils
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import java.io.File
import java.nio.file.Path
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

internal class LibraryIndexOutputTest {
    @TempDir lateinit var tmpDir: Path
    private val id = "0dfbcad1-41be-4dc1-bcea-8407f6a2c908"
    private val index = LibraryIndex(null)

    @BeforeEach
    fun setup() {
        File("$tmpDir/output").mkdirs()
        replaceOutput(1, compressed = false)
    }

    @AfterEach
    fun teardown() {
        unmockkObject(IOUtils)
    }

    @Test
    fun outputReplacedWhileReadingIsNotCached() {
        // the item is replaced after the old file has been read, but before it's cached
        duringFirstRead {
            val old = File("$tmpDir/output/$id.json").readBytes().toInputSource()
            replaceOutput(2, compressed = false)
            old
        }

        assertEquals(1, readTimestamp())
        assertEquals(2, readTimestamp())
    }

    @Test
    fun outputRemovedWhileReadingIsReadAgain() {
        // compression was switched on, so the old file is deleted
        duringFirstRead {
            replaceOutput(2, compressed = true)
            File("$tmpDir/output/$id.json").delete()
            null
        }

        assertEquals(2, readTimestamp())
    }

    private fun readTimestamp() = index.getOutput(id, "$tmpDir")?.timestamp

    private fun duringFirstRead(read: () -> InputSource?) {
        var first = true
        mockkObject(IOUtils)
        every { IOUtils.getInputSource(any(), any()) } answers
            {
                if (first) {
                    first = false
                    read()
                } else {
                    callOriginal()
                }
            }
    }

    private fun replaceOutput(timestamp: Long, compressed: Boolean) {
        val capabilities = Capabilities().also { it.timestamp = timestamp }
        capabilities.id = id
        val text = Json.custom().encodeToString(capabilities)
        IOUtils.outputFile(text.toByteArray(), "$tmpDir/output/$id.json", compressed)
        index.putLine(IndexLine(id, timestamp, compressed = compressed, parserVersion = ""))
    }
}
