package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.extension.decodeHex
import it.smartphonecombo.uecapabilityparser.extension.mutableListWithCapacity
import it.smartphonecombo.uecapabilityparser.extension.preformatHex
import it.smartphonecombo.uecapabilityparser.extension.readUShortLE
import it.smartphonecombo.uecapabilityparser.extension.skipBytes
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.Import0xB0CDBin
import it.smartphonecombo.uecapabilityparser.importer.Import0xB826
import it.smartphonecombo.uecapabilityparser.io.IOUtils.echoSafe
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.ByteArrayDeepEquals
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import java.io.InputStream

object ImportQcHelpers {
    /** Standard header: packet length (2 bytes), log item (2 bytes), timestamp (8 bytes). */
    private const val HEADER_SIZE = 12

    /**
     * Additional header that some tools leave before the standard one. It starts with 0x9801 and
     * ends with the packet length (2 bytes).
     */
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
     * Split the 0xB826 hexdumps in [input] by the source of their combos: the first item has the RF
     * ones and the second item has the PM ones. The hexdumps without a known source or with an
     * invalid header are kept with RF.
     *
     * It returns only [input] if there is nothing to split.
     */
    fun split0xB826(input: InputSource): List<InputSource> {
        val hexdumps = splitHex(input.readText()).filterNot(String::isBlank)
        val (pm, rf) = hexdumps.map { it.preformatHex() }.partition(::isPm0xB826)
        if (pm.isEmpty() || rf.isEmpty()) return listOf(input)

        return listOf(rf, pm).map { it.joinToString("\n\n").toInputSource() }
    }

    private fun isPm0xB826(hexdump: String): Boolean =
        try {
            Import0xB826.getSource(getQcDiagContent(hexdump.decodeHex())) == "PM"
        } catch (_: IllegalArgumentException) {
            // not a hexdump
            false
        }

    /** Fail if the fields of a packet aren't consistent */
    fun requireValidHeader(valid: Boolean) =
        require(valid) { "the log may be invalid or encrypted" }

    fun parseMultiple0xB826(input: String): Capabilities {
        return parseMultipleQcDiag(input, false)
    }

    fun parseMultiple0xBOCD(input: String): Capabilities {
        return parseMultipleQcDiag(input, true)
    }

    private fun parseMultipleQcDiag(input: String, lte: Boolean): Capabilities {
        val inputArray = splitHex(input)
        val list = mutableListWithCapacity<Capabilities>(inputArray.size)
        val importer = if (lte) Import0xB0CDBin else Import0xB826
        val packets = hashSetOf<ByteArrayDeepEquals>()
        var error: Exception? = null
        for (it in inputArray) {
            if (it.isBlank()) continue
            try {
                val bytes = it.preformatHex().decodeHex()
                // The same packet can be logged more than once
                if (!packets.add(ByteArrayDeepEquals(getQcDiagContent(bytes)))) continue
                list.add(importer.parse(bytes.toInputSource()))
            } catch (err: Exception) {
                System.err.println("Warning: skipped invalid hexdump: $err")
                error = err
            }
        }
        if (list.isEmpty() && error != null) {
            throw IllegalArgumentException("Invalid hexdump: ${error.message}", error)
        }

        val lteCombos = if (lte) list.flatMap(Capabilities::lteCombos) else emptyList()
        val enDcCombos = if (!lte) list.flatMap(Capabilities::enDcCombos) else emptyList()
        val nrCombos = if (!lte) list.flatMap(Capabilities::nrCombos) else emptyList()
        val nrDcCombos = if (!lte) list.flatMap(Capabilities::nrDcCombos) else emptyList()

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
     * Return the content of a Qualcomm diag packet, without the optional header because its
     * timestamp changes when the same packet is logged again.
     */
    private fun getQcDiagContent(bytes: ByteArray): ByteArray {
        val firstShort = if (bytes.size < 2) -1 else bytes.inputStream().readUShortLE()
        val start = minOf(getQcDiagHeaderSize(firstShort, bytes.size), bytes.size)
        return if (start == 0) bytes else bytes.copyOfRange(start, bytes.size)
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
