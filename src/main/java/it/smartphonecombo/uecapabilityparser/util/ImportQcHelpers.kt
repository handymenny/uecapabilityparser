package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.extension.decodeHex
import it.smartphonecombo.uecapabilityparser.extension.preformatHex
import it.smartphonecombo.uecapabilityparser.extension.readUShortLE
import it.smartphonecombo.uecapabilityparser.extension.skipBytes
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.Import0xB0CDBin
import it.smartphonecombo.uecapabilityparser.importer.Import0xB826
import it.smartphonecombo.uecapabilityparser.importer.ImportCapabilities
import it.smartphonecombo.uecapabilityparser.io.IOUtils.echoSafe
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import java.io.InputStream
import java.nio.ByteBuffer

object ImportQcHelpers {
    private const val HEADER_SIZE = 12
    private const val ADDITIONAL_HEADER_SIZE = 12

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
     * hexdumps that are unreadable or without a known source are kept with RF.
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
                // The same packet can be logged more than once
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

    private fun mergeCapabilities(hexdumps: List<Hexdump>): Capabilities {
        val list = hexdumps.mapNotNull(Hexdump::capabilities)

        // The importers only fill the combos of their log item, so the other lists are empty.
        val lteCombos = list.flatMap(Capabilities::lteCombos)
        val enDcCombos = list.flatMap(Capabilities::enDcCombos)
        val nrCombos = list.flatMap(Capabilities::nrCombos)
        val nrDcCombos = list.flatMap(Capabilities::nrDcCombos)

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
     * Return a view of the content of a Qualcomm diag packet, without the optional header because
     * its timestamp changes when the same packet is logged again.
     */
    private fun getQcDiagContent(bytes: ByteArray): ByteBuffer {
        val firstShort = if (bytes.size < 2) -1 else bytes.inputStream().readUShortLE()
        val start = minOf(getQcDiagHeaderSize(firstShort, bytes.size), bytes.size)
        return ByteBuffer.wrap(bytes, start, bytes.size - start)
    }

    /**
     * Return the header size of a Qualcomm diag packet, 0 if the header is missing.
     *
     * [firstShort] is the first short of the packet and [packetSize] is the size of the packet.
     */
    private fun getQcDiagHeaderSize(firstShort: Int, packetSize: Int): Int =
        when (firstShort) {
            // standard header, it starts with the packet size
            packetSize -> HEADER_SIZE
            // additional header (0x9801 + 10 bytes) before the standard one
            0x0198 -> ADDITIONAL_HEADER_SIZE + HEADER_SIZE
            else -> 0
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
        val headerSize = getQcDiagHeaderSize(fileSize, streamLength)

        if (headerSize == 0) {
            // header missing, logSize is stream length
            stream.reset()
            return streamLength
        }

        if (headerSize > HEADER_SIZE) {
            // skip the rest of the additional header
            stream.skipBytes(ADDITIONAL_HEADER_SIZE - 2L)
            fileSize = stream.readUShortLE()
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
