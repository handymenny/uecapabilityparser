package it.smartphonecombo.uecapabilityparser.importer

import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.multi.ImportPcap
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.MultiParsing
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

internal class ImportPcapTest :
    AbstractImportMultiCapabilities(ImportPcap, "src/test/resources/pcap/") {
    // Only utra
    @Test
    fun testPduUtra() {
        parse("exportedPduUtra.pcap", "exportedPduUtra-capabilities.json")
    }

    // One eutra
    @Test
    fun testPduEutra() {
        parse("exportedPduEutra.pcap", "exportedPduEutra-capabilities.json")
    }

    // different filters, one duplicate
    @Test
    fun testPduEutraDifferentFilters() {
        parse(
            "exportedPduEutraDifferentFilters.pcap",
            "exportedPduEutraDifferentFilters-capabilities.json",
        )
    }

    // nr rrc + lte rrc
    @Test
    fun testPDUNrRrcLteRrc() {
        parse("exportedPduNrRrcLteRrc.pcap", "exportedPduNrRrcLteRrc-capabilities.json")
    }

    // different MRDC capabilities all split
    @Test
    fun testPduMrdcFullSplit() {
        parse("exportedPduMrdcFullSplit.pcap", "exportedPduMrdcFullSplit-capabilities.json")
    }

    // different capabilities mixed split
    @Test
    fun testPduMrdcMixedSplit() {
        parse("exportedPduMrdcMixedSplit.pcap", "exportedPduMrdcMixedSplit-capabilities.json")
    }

    // SIM 1: 127.0.0.1, SIM 2: 127.0.0.2
    @Test
    fun testGsmTapDualSim() {
        parse("gsmTapDualSim.pcap", "gsmTapDualSim-capabilities.json")
    }

    // SIM 1: 127.0.0.1, SIM 2: 127.0.0.1
    @Test
    fun testGsmTapDualSimSameIp() {
        parse("gsmTapDualSimSameIP.pcap", "gsmTapDualSimSameIP-capabilities.json")
    }

    // many capabilities
    @Test
    fun testGsmTapComplex() {
        parse("gsmTapComplex.pcap", "gsmTapComplex-capabilities.json")
    }

    // 0xB826 packets with both RF and PM combos
    @Test
    fun testGsmTap0xB826MixedRfPm() {
        val input = File("src/test/resources/pcap/input/0xB826MixedRfPm.pcap").toInputSource()
        val actual = ImportPcap.parse(input).parsingList.map { it.capabilities }

        Assertions.assertEquals(
            listOf("0xB826 packets from PCAP - RF", "0xB826 packets from PCAP - PM"),
            actual.map { it.getStringMetadata("description") },
        )
        Assertions.assertEquals(
            listOf("RF_ENDC", "PM"),
            actual.map { it.getStringMetadata("source") },
        )
    }

    // eutra + nr/eutra-nr, no 0xB826
    @Test
    fun testGsmTapMrdcSemiSplit() {
        parse("gsmTapMrdcSemiSplit.pcap", "gsmTapMrdcSemiSplit-capabilities.json")
    }

    // shannon
    @Test
    fun testGsmTapShannon() {
        parse("gsmTapShannon.pcap", "gsmTapShannon-capabilities.json")
    }

    // 0xB826 + spurious data
    @Test
    fun testGsmTapSpuriousData() {
        parse("gsmTapSpuriousData.pcap", "gsmTapSpuriousData-capabilities.json")
    }

    // NGAP radio cap + S1AP radio cap + spurious data
    @Test
    fun testSCTP() {
        parse("sctpS1apNgap.pcap", "sctpS1apNgap-capabilities.json")
    }

    // GSMTAPv3 Draft/proposal
    @Test
    fun testGsmTapV3() {
        parse("gsmTapV3.pcap", "gsmTapV3.json")
    }

    // GSMTAPv3 Draft/proposal  NR ue capability segmented
    @Test
    fun testGsmTapV3NrRrcSegmented() {
        parse("gsmTapV3NrRrcSegmented.pcap", "gsmTapV3NrRrcSegmented.json")
    }

    // GSMTAPv2 MRDC ue capability segmented
    @Test
    fun testGsmTapMrdcSegmented() {
        parse("gsmTapMrdcSegmented.pcap", "gsmTapMrdcSegmented.json")
    }

    // Exported PDU MRDC ue capability segmented
    @Test
    fun testPduSegmented() {
        parse("exportedPduMrdcSegmented.pcap", "exportedPduMrdcSegmented.json")
    }

    private val pcap = File("src/test/resources/pcap/input/gsmTapDualSim.pcap").readBytes()

    @Test
    fun truncatedFile() {
        // the first record again, cut after 10 bytes of data
        assertSameAsUndamaged(pcap + pcap.copyOfRange(24, 50))
    }

    @Test
    fun unreadablePacket() {
        // the first record, cut after 2 bytes of GSMTAP header, inserted before all the others
        val record = pcap.copyOfRange(24, 84)
        ByteBuffer.wrap(record).order(ByteOrder.LITTLE_ENDIAN).putInt(8, 44).putInt(12, 44)

        assertSameAsUndamaged(pcap.copyOfRange(0, 24) + record + pcap.copyOfRange(24, pcap.size))
    }

    @Test
    fun unreadableCapabilityIsSkipped() {
        val inputs = listOf(listOf("invalid".toInputSource()), listOf("".toInputSource()))
        val types = listOf(LogType.E, LogType.QLTE)

        val multi = MultiParsing(inputs, types, emptyList(), skipUnreadable = true)

        Assertions.assertEquals(1, multi.parsingList.size)
    }

    private fun assertSameAsUndamaged(damaged: ByteArray) {
        val expected = combos(pcap)

        Assertions.assertTrue(expected.isNotEmpty())
        Assertions.assertEquals(expected, combos(damaged))
    }

    private fun combos(bytes: ByteArray) =
        ImportPcap.parse(bytes.toInputSource()).parsingList.map {
            val capabilities = it.capabilities
            Triple(capabilities.lteCombos, capabilities.enDcCombos, capabilities.nrCombos)
        }
}
