package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.extension.decodeHex
import it.smartphonecombo.uecapabilityparser.extension.preformatHex
import it.smartphonecombo.uecapabilityparser.extension.readUShortLE
import it.smartphonecombo.uecapabilityparser.extension.skipBytes
import it.smartphonecombo.uecapabilityparser.extension.sortedCombosDescending
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.Import0xB0CDBin
import it.smartphonecombo.uecapabilityparser.importer.Import0xB826
import it.smartphonecombo.uecapabilityparser.importer.ImportCapabilities
import it.smartphonecombo.uecapabilityparser.io.IOUtils.echoSafe
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer

object ImportQcHelpers {
    private val debug
        get() = Config.getOrDefault("debug", "false").toBoolean()

    private val regexEmptyLine = Regex("^\\s*$", RegexOption.MULTILINE)

    private val regexEmptyOrCommentedLine = Regex("^(#.*)?\\s*$", RegexOption.MULTILINE)

    private fun String.emptyLineIndex(): Int {
        return regexEmptyLine.find(this)?.range?.first ?: this.length
    }

    private fun String.notHexLineIndex(): Int {
        val res = indexOfFirst {
            if (it.isDigit() || it.isWhitespace()) {
                false
            } else if (it.isLetter()) {
                it != 'x' && it !in 'A'..'F' && it !in 'a'..'f'
            } else {
                it != ','
            }
        }
        return if (res == -1) length else res
    }

    private fun splitHex(input: String): List<String> {
        // Try payload Prefix
        var splitByPrefix = input.split("Payload:")
        if (splitByPrefix.size == 1) {
            // Try scat Prefix
            splitByPrefix = input.split("CA Combos Raw:")
        }
        if (splitByPrefix.size == 1) {
            // Try 0x9801 Prefix
            splitByPrefix = input.split("0x9801")
            if (splitByPrefix.size > 1) {
                // Re-add 0x9801
                splitByPrefix = splitByPrefix.map { "0x9801$it" }
            }
        }

        return if (splitByPrefix.size > 1) {
            splitByPrefix.drop(1).map {
                it.substring(0, minOf(it.emptyLineIndex(), it.notHexLineIndex()))
            }
        } else {
            input.split(regexEmptyOrCommentedLine)
        }
    }

    /**
     * Parse the 0xB826 hexdumps in [input] and merge them in one capability for each list of
     * combos, the first one is from RF and the second one is from PM.
     *
     * There is a single capability, with the original input, unless both lists have combos. The
     * hexdumps that are unreadable or without a source are kept with RF.
     */
    fun parse0xB826Lists(input: InputSource): List<Pair<InputSource, Capabilities>> {
        val hexdumps = parseHexdumps(input.readText(), Import0xB826)
        val (pm, rf) = hexdumps.partition { it.capabilities?.getStringMetadata("source") == "PM" }
        val lists = listOf(rf, pm)

        if (lists.any { list -> list.none { it.capabilities?.hasNrCombos() == true } }) {
            return listOf(input to mergeCapabilities(hexdumps))
        }

        return lists.map { list ->
            list.joinToString("\n\n", transform = Hexdump::text).toInputSource() to
                mergeCapabilities(list)
        }
    }

    private fun Capabilities.hasNrCombos() =
        enDcCombos.isNotEmpty() || nrCombos.isNotEmpty() || nrDcCombos.isNotEmpty()

    fun parseMultiple0xB826(input: String): Capabilities {
        return mergeCapabilities(parseHexdumps(input, Import0xB826))
    }

    fun parseMultiple0xBOCD(input: String): Capabilities {
        return mergeCapabilities(parseHexdumps(input, Import0xB0CDBin))
    }

    /** [capabilities] is null if the hexdump is unreadable */
    private class Hexdump(val text: String, val capabilities: Capabilities?)

    /**
     * Parse each one of the hexdumps in [input], the repeated ones are parsed only once.
     *
     * It throws an exception if there are only unreadable hexdumps.
     */
    private fun parseHexdumps(input: String, importer: ImportCapabilities): List<Hexdump> {
        val packets = hashSetOf<ByteBuffer>()
        val hexdumps = mutableListOf<Hexdump>()
        var error: Exception? = null
        for (hexdump in splitHex(input)) {
            if (hexdump.isBlank()) continue
            val text = hexdump.preformatHex()
            try {
                val bytes = text.decodeHex()
                if (!packets.add(getQcDiagContent(bytes))) continue
                hexdumps.add(Hexdump(text, importer.parse(bytes.toInputSource())))
            } catch (err: Exception) {
                System.err.println("Warning: skipped invalid hexdump: $err")
                error = err
                hexdumps.add(Hexdump(text, null))
            }
        }
        if (error != null && hexdumps.all { it.capabilities == null }) {
            throw IllegalArgumentException("Invalid hexdump: ${error.message}", error)
        }
        return hexdumps
    }

    /**
     * Return a view of the content of a Qualcomm diag packet, without the optional header because
     * its timestamp changes when the same packet is logged again.
     *
     * The header is detected like in [getQcDiagLogSize].
     */
    private fun getQcDiagContent(bytes: ByteArray): ByteBuffer {
        val firstShort = if (bytes.size < 2) -1 else bytes.inputStream().readUShortLE()
        val headerSize =
            when (firstShort) {
                bytes.size -> 12
                0x0198 -> 24
                else -> 0
            }
        val start = minOf(headerSize, bytes.size)
        return ByteBuffer.wrap(bytes, start, bytes.size - start)
    }

    /**
     * Read [numCombos] combos of a packet and add them to [combos], the ones with the same bytes
     * are added only once.
     *
     * The [stream] must be a stream of [bytes].
     */
    inline fun <T> readDistinctCombos(
        stream: ByteArrayInputStream,
        bytes: ByteArray,
        numCombos: Int,
        combos: MutableList<T>,
        parseCombo: () -> T,
    ) {
        val rawCombos = HashSet<ByteBuffer>(numCombos * 2)
        repeat(numCombos) {
            val start = bytes.size - stream.available()
            val combo = parseCombo()
            val length = bytes.size - stream.available() - start
            if (rawCombos.add(ByteBuffer.wrap(bytes, start, length))) combos.add(combo)
        }
    }

    private fun mergeCapabilities(hexdumps: List<Hexdump>): Capabilities {
        val list = hexdumps.mapNotNull(Hexdump::capabilities)

        // The importers only fill the combos of their log item, so the other lists are empty.
        // Packets can be out of order, don't make the result depend on that.
        val lteCombos = list.flatMap(Capabilities::lteCombos).sortedCombosDescending()
        val enDcCombos = list.flatMap(Capabilities::enDcCombos).sortedCombosDescending()
        val nrCombos = list.flatMap(Capabilities::nrCombos).sortedCombosDescending()
        val nrDcCombos = list.flatMap(Capabilities::nrDcCombos).sortedCombosDescending()

        val metadataList = list.map(Capabilities::metadata)

        val capabilities =
            Capabilities(
                lteCombos = lteCombos,
                enDcCombos = enDcCombos,
                nrCombos = nrCombos,
                nrDcCombos = nrDcCombos,
                metadata = metadataList.firstOrNull() ?: mutableMapOf(),
            )

        if (metadataList.size > 1) {
            val keys = metadataList.flatMap { it.keys }.distinct()

            // Add missing keys to maps
            metadataList.forEach { map -> keys.filter { it !in map }.forEach { map[it] = "" } }

            // Add additional metadata
            metadataList.drop(1).forEach { map ->
                map.forEach { (key, value) -> capabilities.addMetadata(key, value) }
            }
        }

        return capabilities
    }

    /**
     * Return the content size of a Qualcomm diag packet. Also set logItem in [capabilities] if
     * available.
     *
     * It supports qualcomm diag packets with or without header.
     *
     * Note: it advances the [stream].
     */
    fun getQcDiagLogSize(stream: InputStream, streamLength: Int, capabilities: Capabilities): Int {
        // Set mark for future reset
        stream.mark(32)

        // Try to read fileSize from the header
        var fileSize = stream.readUShortLE()

        // if fileSize = stream length 0xB826/0xB0CD has a standard header
        if (fileSize != streamLength) {
            // check if there's an additional header (0x9801 + 8 bytes + file length + header)
            if (fileSize == 0x0198) {
                stream.skipBytes(10)
                fileSize = stream.readUShortLE()
            } else {
                // header missing, logSize is stream length
                stream.reset()
                return streamLength
            }
        }

        val logItem = stream.readUShortLE().toString(16).uppercase()
        capabilities.setMetadata("logItem", "0x$logItem")
        if (debug) {
            echoSafe("Log Item: 0x$logItem")
        }
        // Skip the rest of the header
        stream.skipBytes(8)
        return fileSize
    }
}
