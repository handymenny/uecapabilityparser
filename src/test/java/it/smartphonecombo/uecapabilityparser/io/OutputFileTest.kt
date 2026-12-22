package it.smartphonecombo.uecapabilityparser.io

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

internal class OutputFileTest {
    @TempDir lateinit var tmpDir: Path

    @Test
    fun writeReplacesFile() {
        val file = File("$tmpDir/file")
        file.writeText("old")

        IOUtils.outputFile("new".toByteArray(), file.path, false)

        assertEquals("new", file.readText())
        assertFalse(File("${file.path}.part").exists())
    }

    @Test
    fun failedWriteThrowsAndKeepsFile() {
        val file = File("$tmpDir/file")
        file.writeText("old")
        // a directory in place of the partial file makes the write fail
        File("${file.path}.part").mkdirs()

        assertThrows<IOException> {
            IOUtils.outputFile("new".toByteArray(), file.path, false)
        }

        assertEquals("old", file.readText())
    }

    @Test
    fun failedReplaceLeavesNoPartialFile() {
        val target = File("$tmpDir/target")
        File(target, "child").mkdirs()

        assertThrows<IOException> {
            IOUtils.outputFile("new".toByteArray(), target.path, false)
        }

        assertFalse(File("${target.path}.part").exists())
    }

    @Test
    fun failedCopyKeepsPreviousFile() {
        File("$tmpDir/source").writeText("new")
        val target = File("$tmpDir/target")
        target.writeText("old")
        File("${target.path}.part/child").mkdirs()

        assertThrows<IOException> { IOUtils.copy("$tmpDir/source", target.path, false) }

        assertEquals("old", target.readText())
    }

    @Test
    fun missingSourceThrows() {
        val source = "$tmpDir/missing"
        val target = "$tmpDir/target"

        assertThrows<FileNotFoundException> { IOUtils.copy(source, target, false) }
        assertThrows<FileNotFoundException> { IOUtils.move(source, target, false) }
    }
}
