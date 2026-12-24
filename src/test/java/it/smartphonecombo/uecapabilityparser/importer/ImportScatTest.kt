package it.smartphonecombo.uecapabilityparser.importer

import it.smartphonecombo.uecapabilityparser.UtilityForTests.scatAvailable
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.importer.multi.ImportScat
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.Config
import java.io.File
import java.util.concurrent.TimeoutException
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

internal class ImportScatTest :
    AbstractImportMultiCapabilities(ImportScat, "src/test/resources/scat/") {
    @Test
    fun testDLF() {
        parse("uecap.dlf", "uecap.dlf.json", LogType.DLF)
    }

    // Synthetic log with one RF and one PM packet, both copied from 0xB826MultiV14.txt.
    // The PM packet is repeated on purpose.
    @Test
    fun testDLF0xB826MixedRfPm() {
        parse("0xB826MixedRfPm.dlf", "0xB826MixedRfPm.dlf.json", LogType.DLF)
    }

    @Test
    fun testQMDL() {
        parse("hwcombos.qmdl", "hwcombos.qmdl.json", LogType.QMDL)
    }

    @Test
    fun testHDF() {
        parse("hwcombos.hdf", "hwcombos.hdf.json", LogType.HDF)
    }

    @Test
    fun testSDM() {
        parse("uecap.sdm", "uecap.sdm.json", LogType.SDM)
    }

    @Test
    fun testTimeout() {
        // 0 is an artificial value, rejected by --scat-timeout, which only accepts 1 or more.
        Config["scatTimeout"] = "0"
        try {
            val input = File("src/test/resources/scat/input/hwcombos.qmdl").toInputSource()

            assertThrows(TimeoutException::class.java) {
                ImportScat.parse(input, LogType.QMDL)
            }
        } finally {
            Config.clear()
        }
    }

    companion object {
        @BeforeAll
        @JvmStatic
        fun setup() {
            // Skip tests if scat isn't available
            Assumptions.assumeTrue(scatAvailable)
        }
    }
}
