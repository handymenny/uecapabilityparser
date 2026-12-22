package it.smartphonecombo.uecapabilityparser.extension

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.io.path.Path

/** Remove all extensions * */
internal fun File.nameWithoutAnyExtension() = this.name.substringBefore(".")

/** Move file to the given path, atomically replacing an existing file if it exists */
internal fun File.moveTo(path: String) {
    // without ATOMIC_MOVE the existing file is deleted before renaming
    Files.move(this.toPath(), Path(path), StandardCopyOption.ATOMIC_MOVE)
}

/**
 * Copy file to the given path, replacing an existing file if it exists. On failure the existing
 * file is left untouched.
 *
 * @throws IOException if the file can't be copied
 */
internal fun File.copyTo(path: String) =
    replaceAtomically(path) {
        Files.copy(this.toPath(), it.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

/**
 * Write [bytes] to this file. On failure this file is left untouched.
 *
 * @throws IOException if the file can't be written
 */
internal fun File.writeAtomically(bytes: ByteArray) =
    replaceAtomically(path) { it.writeBytes(bytes) }

/** [write] a ".part" file, then rename it to [path] */
private fun replaceAtomically(path: String, write: (File) -> Unit) {
    val partial = File("$path.part")

    try {
        write(partial)
        partial.moveTo(path)
    } catch (ex: IOException) {
        partial.deleteIgnoreException()
        throw IOException("Can't write $path: ${ex.message}", ex)
    }
}

internal fun File.deleteIgnoreException() {
    try {
        Files.delete(toPath())
    } catch (ex: Exception) {
        ex.printStackTrace()
    }
}
