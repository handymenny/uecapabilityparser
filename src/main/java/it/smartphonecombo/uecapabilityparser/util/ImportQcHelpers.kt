package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.extension.decodeHex
import it.smartphonecombo.uecapabilityparser.extension.distinctAndSorted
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

    /** Return the hexdumps in [input], the ones with the same bytes are returned only once */
    private fun distinctHexdumps(input: String): List<String> =
        splitHex(input).filter(String::isNotBlank).map { it.preformatHex().lowercase() }.distinct()

    /**
     * Parse the 0xB826 hexdumps in [input] and merge them in one capability for each list of
     * combos, the first one is from RF and the second one is from PM.
     *
     * There is a single capability, with the original input, unless both lists have combos. The
     * hexdumps that are unreadable or without a source are kept with RF.
     */
    fun parse0xB826Lists(input: InputSource): List<Pair<InputSource, Capabilities>> {
        val hexdumps = distinctHexdumps(input.readText())
        val parsed = parseHexdumps(hexdumps, Import0xB826)
        val (pm, rf) =
            hexdumps.indices.partition { parsed[it]?.getStringMetadata("source") == "PM" }
        val lists = listOf(rf, pm)

        if (lists.any { list -> list.none { parsed[it]?.hasNrCombos() == true } }) {
            return listOf(input to mergeCapabilities(parsed.filterNotNull()))
        }

        return lists.map { list ->
            val text = list.joinToString("\n\n") { hexdumps[it] }
            text.toInputSource() to mergeCapabilities(list.mapNotNull(parsed::get))
        }
    }

    private fun Capabilities.hasNrCombos() =
        enDcCombos.isNotEmpty() || nrCombos.isNotEmpty() || nrDcCombos.isNotEmpty()

    fun parseMultiple0xB826(input: String): Capabilities {
        return mergeCapabilities(
            parseHexdumps(distinctHexdumps(input), Import0xB826).filterNotNull(),
        )
    }

    fun parseMultiple0xBOCD(input: String): Capabilities {
        return mergeCapabilities(
            parseHexdumps(distinctHexdumps(input), Import0xB0CDBin).filterNotNull(),
        )
    }

    /**
     * Parse each one of the [hexdumps], the result is null for the unreadable ones.
     *
     * It throws an exception if there are only unreadable hexdumps.
     */
    private fun parseHexdumps(
        hexdumps: List<String>,
        importer: ImportCapabilities,
    ): List<Capabilities?> {
        var error: Exception? = null
        val list = hexdumps.map {
            try {
                importer.parse(it.decodeHex().toInputSource())
            } catch (err: Exception) {
                System.err.println("Warning: skipped invalid hexdump: $err")
                error = err
                null
            }
        }
        error?.let {
            if (list.all { capabilities -> capabilities == null }) {
                throw IllegalArgumentException("Invalid hexdump: ${it.message}", it)
            }
        }
        return list
    }

    private fun mergeCapabilities(list: List<Capabilities>): Capabilities {
        // The importers only fill the combos of their log item, so the other lists are empty.
        // Packets can be repeated or out of order, don't make the result depend on that.
        val lteCombos = list.flatMap(Capabilities::lteCombos).distinctAndSorted()
        val enDcCombos = list.flatMap(Capabilities::enDcCombos).distinctAndSorted()
        val nrCombos = list.flatMap(Capabilities::nrCombos).distinctAndSorted()
        val nrDcCombos = list.flatMap(Capabilities::nrDcCombos).distinctAndSorted()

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
