package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.asn1.KotlinJsonFormatWriter
import it.smartphonecombo.uecapabilityparser.asn1.converter.AbstractConverter
import it.smartphonecombo.uecapabilityparser.asn1.converter.ConverterAmarisoft
import it.smartphonecombo.uecapabilityparser.asn1.converter.ConverterNSG
import it.smartphonecombo.uecapabilityparser.asn1.converter.ConverterOsix
import it.smartphonecombo.uecapabilityparser.asn1.converter.ConverterQcat
import it.smartphonecombo.uecapabilityparser.asn1.converter.ConverterTems
import it.smartphonecombo.uecapabilityparser.asn1.converter.ConverterWireshark
import it.smartphonecombo.uecapabilityparser.extension.indexOf
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.io.SequenceInputSource
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.model.Rat
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

object ImportCapabilitiesHelpers {
    fun convertUeCapabilityToJson(
        type: LogType,
        input: InputSource,
        inputNR: InputSource?,
        inputENDC: InputSource?,
        defaultRat: Rat,
    ): JsonObject {
        val ratContainerMap =
            if (type == LogType.H) {
                jsonFromHex(input, inputNR, inputENDC, defaultRat)
            } else {
                val list = listOfNotNull(input, inputNR, inputENDC)
                val inputSource = if (list.size > 1) SequenceInputSource(list) else list.first()
                jsonFromText(inputSource, type)
            }
        return JsonObject(ratContainerMap)
    }

    private fun jsonFromText(textSource: InputSource, type: LogType): Map<String, JsonElement> {

        lateinit var eutraIdentifier: Regex
        lateinit var nrIdentifier: Regex
        lateinit var mrdcIdentifier: Regex
        lateinit var converter: AbstractConverter

        when (type) {
            LogType.W -> {
                eutraIdentifier = "${Rat.EUTRA.ratCapabilityIdentifier}\\s".toRegex()
                nrIdentifier = "${Rat.NR.ratCapabilityIdentifier}\\s".toRegex()
                mrdcIdentifier = "${Rat.EUTRA_NR.ratCapabilityIdentifier}\\s".toRegex()
                converter = ConverterWireshark()
            }
            LogType.N -> {
                eutraIdentifier = "rat-Type : ${Rat.EUTRA}\\s".toRegex()
                nrIdentifier = "rat-Type : ${Rat.NR}\\s".toRegex()
                mrdcIdentifier = "rat-Type : ${Rat.EUTRA_NR}\\s".toRegex()
                converter = ConverterNSG()
            }
            LogType.O -> {
                eutraIdentifier = "${Rat.EUTRA.ratCapabilityIdentifier}\\s".toRegex()
                nrIdentifier = "${Rat.NR.ratCapabilityIdentifier}\\s".toRegex()
                mrdcIdentifier = "${Rat.EUTRA_NR.ratCapabilityIdentifier}\\s".toRegex()
                converter = ConverterOsix()
            }
            LogType.QC -> {
                eutraIdentifier = "value ${Rat.EUTRA.ratCapabilityIdentifier} ::=\\s".toRegex()
                nrIdentifier = "value ${Rat.NR.ratCapabilityIdentifier} ::=\\s".toRegex()
                mrdcIdentifier = "value ${Rat.EUTRA_NR.ratCapabilityIdentifier} ::=\\s".toRegex()
                converter = ConverterQcat()
            }
            LogType.T -> {
                eutraIdentifier =
                    "${Rat.EUTRA.ratCapabilityIdentifier.replace("-", " ")}\\s"
                        .toRegex(RegexOption.IGNORE_CASE)
                nrIdentifier =
                    "${Rat.NR.ratCapabilityIdentifier}\\s".toRegex(RegexOption.IGNORE_CASE)
                mrdcIdentifier =
                    "${Rat.EUTRA_NR.ratCapabilityIdentifier}\\s".toRegex(RegexOption.IGNORE_CASE)
                converter = ConverterTems()
            }
            LogType.A -> {
                eutraIdentifier =
                    "rat-Type ${Rat.EUTRA},\\s+ue-CapabilityRAT-Container\\s\\{".toRegex()
                nrIdentifier = "rat-Type ${Rat.NR},\\s+ue-CapabilityRAT-Container\\s\\{".toRegex()
                mrdcIdentifier =
                    "rat-Type ${Rat.EUTRA_NR},\\s+ue-CapabilityRAT-Container\\s\\{".toRegex()
                converter = ConverterAmarisoft()
            }
            else -> {
                throw IllegalArgumentException()
            }
        }
        val formatWriter = KotlinJsonFormatWriter()
        val ratContainerMap = mutableMapOf<String, JsonElement>()

        val input = textSource.readText()
        val list =
            listOf(
                    Rat.EUTRA to input.indexOf(eutraIdentifier),
                    Rat.EUTRA_NR to input.indexOf(mrdcIdentifier),
                    Rat.NR to input.indexOf(nrIdentifier),
                )
                .filter { it.second != -1 }
                .sortedBy { it.second }
        var eutra = ""
        var eutraNr = ""
        var nr = ""
        for (i in list.indices) {
            val (rat, start) = list[i]
            val end = list.getOrNull(i + 1)?.second ?: input.length
            when (rat) {
                Rat.EUTRA ->
                    eutra = input.substring(start + eutraIdentifier.toString().length - 1, end)
                Rat.EUTRA_NR ->
                    eutraNr = input.substring(start + mrdcIdentifier.toString().length - 1, end)
                Rat.NR -> nr = input.substring(start + nrIdentifier.toString().length - 1, end)
                else -> {
                    // Do nothing
                }
            }
        }
        if (eutra.isNotBlank()) {
            MtsAsn1Helpers.getAsn1Converter(Rat.EUTRA, converter)
                .convert(Rat.EUTRA.ratCapabilityIdentifier, eutra.byteInputStream(), formatWriter)
            formatWriter.jsonNode?.let { ratContainerMap.put(Rat.EUTRA.toString(), it) }
        }
        if (eutraNr.isNotBlank() || nr.isNotBlank()) {
            val nrConverter = MtsAsn1Helpers.getAsn1Converter(Rat.NR, converter)
            if (eutraNr.isNotBlank()) {
                nrConverter.convert(
                    Rat.EUTRA_NR.ratCapabilityIdentifier,
                    eutraNr.byteInputStream(),
                    formatWriter,
                )
                formatWriter.jsonNode?.let { ratContainerMap.put(Rat.EUTRA_NR.toString(), it) }
            }
            if (nr.isNotBlank()) {
                nrConverter.convert(
                    Rat.NR.ratCapabilityIdentifier,
                    nr.byteInputStream(),
                    formatWriter,
                )
                formatWriter.jsonNode?.let { ratContainerMap.put(Rat.NR.toString(), it) }
            }
        }
        return ratContainerMap
    }

    private fun jsonFromHex(
        inputMainText: InputSource,
        inputNRText: InputSource?,
        inputENDCText: InputSource?,
        defaultRat: Rat,
    ): Map<String, JsonElement> {
        val inputs =
            listOf(
                defaultRat to inputMainText,
                Rat.NR to inputNRText,
                Rat.EUTRA_NR to inputENDCText,
            )
        val ratContainerMap = mutableMapOf<String, JsonElement>()
        var error: Exception? = null

        for ((rat, input) in inputs) {
            if (input == null) continue
            try {
                ratContainerMap += MtsAsn1Helpers.getUeCapabilityJsonFromHex(rat, input)
            } catch (ex: Exception) {
                System.err.println("Warning: skipped unreadable $rat input: $ex")
                error = ex
            }
        }
        if (ratContainerMap.isEmpty()) error?.let { throw it }

        return ratContainerMap
    }
}
