package it.smartphonecombo.uecapabilityparser.extension

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.io.path.Path

/** Remove all extensions * */
internal fun File.nameWithoutAnyExtension() = this.name.substringBefore(".")

/** Move file to the given path, replacing an existing file if it exists */
internal fun File.moveTo(path: String) {
    Files.move(this.toPath(), Path(path), StandardCopyOption.REPLACE_EXISTING)
}

/** Copy file to the given path, replacing an existing file if it exists */
internal fun File.copyTo(path: String) {
    Files.copy(this.toPath(), Path(path), StandardCopyOption.REPLACE_EXISTING)
}

/**
 * Replace this file with the one produced by [write]. The content is first written to a ".part"
 * file and then renamed, so this file is never partial or missing, and it's left untouched on
 * failure.
 *
 * @throws IOException if the file can't be replaced
 */
internal fun File.replaceAtomically(write: (partial: File) -> Unit) {
    val partial = File("$path.part")

    try {
        write(partial)
        // without ATOMIC_MOVE the existing file is deleted before renaming
        Files.move(partial.toPath(), toPath(), StandardCopyOption.ATOMIC_MOVE)
    } catch (ex: IOException) {
        partial.delete()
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
