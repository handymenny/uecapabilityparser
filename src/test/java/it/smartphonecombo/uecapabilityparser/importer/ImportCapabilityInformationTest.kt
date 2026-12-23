package it.smartphonecombo.uecapabilityparser.importer

import org.junit.jupiter.api.Test

internal class ImportCapabilityInformationTest :
    AbstractImportCapabilities(
        ImportCapabilityInformation,
        "src/test/resources/capabilityInformation/",
    ) {
    @Test
    fun ueCapEutraCombinationAdd() {
        parse("ueCapEutraCombinationAdd.json", "ueCapEutraCombinationAdd.json")
    }

    @Test
    fun ueCapEutraCombinationReduced() {
        parse("ueCapEutraCombinationReduced.json", "ueCapEutraCombinationReduced.json")
    }

    @Test
    fun ueCapEutra1024qam() {
        parse("ueCapEutra1024qam.json", "ueCapEutra1024qam.json")
    }

    @Test
    fun ueCapEutraCombinationReduced1024qam() {
        parse(
            "ueCapEutraCombinationReduced1024qam.json",
            "ueCapEutraCombinationReduced1024qam.json",
        )
    }

    @Test
    fun ueCapEutra64qamDLMimoUL() {
        parse("ueCapEutra64qamDLMimoUL.json", "ueCapEutra64qamDLMimoUL.json")
    }

    @Test
    fun ueCapEutra256qamDLMimoUL() {
        parse("ueCapEutra256qamDLMimoUL.json", "ueCapEutra256qamDLMimoUL.json")
    }

    @Test
    fun ueCapEutraCombinationReducedMimoPerCC() {
        parse(
            "ueCapEutraCombinationReducedMimoPerCC.json",
            "ueCapEutraCombinationReducedMimoPerCC.json",
        )
    }

    @Test
    fun ueCapEutraOmitEnDc() {
        parse("ueCapEutraOmitEnDc.json", "ueCapEutraOmitEnDc.json")
    }

    @Test
    fun ueCapEutraRequestDiffFallback() {
        parse("ueCapEutraRequestDiffFallback.json", "ueCapEutraRequestDiffFallback.json")
    }

    @Test
    fun ueCapEutraSegSupported() {
        parse("ueCapEutraSegSupported.json", "ueCapEutraSegSupported.json")
    }

    @Test
    fun ueCapEutraSegNotSupported() {
        parse("ueCapEutraSegNotSupported.json", "ueCapEutraSegNotSupported.json")
    }

    @Test
    fun ueCapNrOneCC() {
        parse("ueCapNrOneCC.json", "ueCapNrOneCC.json")
    }

    @Test
    fun ueCapNrThreeCC() {
        parse("ueCapNrThreeCC.json", "ueCapNrThreeCC.json")
    }

    @Test
    fun ueCapMrdcDefaultBws() {
        parse("ueCapMrdcDefaultBws.json", "ueCapMrdcDefaultBws.json")
    }

    @Test
    fun ueCapMrdcFR2() {
        parse("ueCapMrdcFR2.json", "ueCapMrdcFR2.json")
    }

    @Test
    fun ueCapMrdcExynos() {
        parse("ueCapMrdcExynos.json", "ueCapMrdcExynos.json")
    }

    @Test
    fun ueCapMrdcIntraEnDc() {
        parse("ueCapMrdcIntraEnDc.json", "ueCapMrdcIntraEnDc.json")
    }

    @Test
    fun ueCapMrdcIntraEnDcV1590() {
        parse("ueCapMrdcIntraEnDcV1590.json", "ueCapMrdcIntraEnDcV1590.json")
    }

    @Test
    fun ueCapMrdcFake90mhz() {
        parse("ueCapMrdcFake90mhz.json", "ueCapMrdcFake90mhz.json")
    }

    @Test
    fun ueCapMrdcFake90mhzBis() {
        parse("ueCapMrdcFake90mhzBis.json", "ueCapMrdcFake90mhzBis.json")
    }

    @Test
    fun ueCapEutraNrOnlyIntraBcsAll() {
        parse("ueCapEutraNrOnlyIntraBcsAll.json", "ueCapEutraNrOnlyIntraBcsAll.json")
    }

    @Test
    fun ueCapNrDc() {
        parse("ueCapNrDc.json", "ueCapNrDc.json")
    }

    @Test
    fun ueCapNrDcShannon() {
        parse("ueCapNrDcShannon.json", "ueCapNrDcShannon.json")
    }

    @Test
    fun ueCapNrCaMmWave() {
        parse("ueCapNrCaMmWave.json", "ueCapNrCaMmWave.json")
    }

    @Test
    fun ueCapNrFr2Bw400() {
        parse("ueCapNrFr2Bw400.json", "ueCapNrFr2Bw400.json")
    }

    @Test
    fun ueCapNrSUL() {
        parse("ueCapNrSUL.json", "ueCapNrSUL.json")
    }

    @Test
    fun ueCapNrOmitEnDc() {
        parse("ueCapNrOmitEnDc.json", "ueCapNrOmitEnDc.json")
    }

    @Test
    fun ueCapNrBwRequested() {
        parse("ueCapNrBwRequested.json", "ueCapNrBwRequested.json")
    }

    @Test
    fun ueCapNrUnfiltered() {
        parse("ueCapNrUnfiltered.json", "ueCapNrUnfiltered.json")
    }

    @Test
    fun ueCapNrSegAllowed() {
        parse("ueCapNrSegAllowed.json", "ueCapNrSegAllowed.json")
    }

    @Test
    fun ueCapNrDc1024qam() {
        parse("ueCapNrDc1024qam.json", "ueCapNrDc1024qam.json")
    }

    @Test
    fun ueCapNr35MHzR15() {
        parse("ueCapNr35MHzR15.json", "ueCapNr35MHzR15.json")
    }

    @Test
    fun ueRedCapSegNotSupported() {
        parse("ueRedCapSegNotSupported.json", "ueRedCapSegNotSupported.json")
    }

    @Test
    fun ueRedCapFDD() {
        parse("ueRedCapFDD.json", "ueRedCapFDD.json")
    }

    @Test
    fun ueRedCapTDD() {
        parse("ueRedCapTDD.json", "ueRedCapTDD.json")
    }

    @Test
    fun ueCapNrUlTxSwitchR16() {
        parse("ueCapNrUlTxSwitchR16.json", "ueCapNrUlTxSwitchR16.json")
    }

    @Test
    fun ueCapNrUlTxSwitchR16_2() {
        parse("ueCapNrUlTxSwitchR16_2.json", "ueCapNrUlTxSwitchR16_2.json")
    }

    // R16 combos with 2 UL layers on both bands, not valid for R16
    // Source: https://uecaps.hennes.xyz/store/getInput?id=9b56104c-5384-4d2f-ad4f-d4e216142be7-0
    @Test
    fun ueCapNrUlTxSwitchR16_3() {
        parse("ueCapNrUlTxSwitchR16_3.json", "ueCapNrUlTxSwitchR16_3.json")
    }

    @Test
    fun ueCapNrUlTxSwitchR17() {
        parse("ueCapNrUlTxSwitchR17.json", "ueCapNrUlTxSwitchR17.json")
    }

    @Test
    fun ueCapNrUlTxSwitchR17_2() {
        parse("ueCapNrUlTxSwitchR17_2.json", "ueCapNrUlTxSwitchR17_2.json")
    }

    @Test
    fun ueCapNrUlTxSwitchR17_3() {
        parse("ueCapNrUlTxSwitchR17_3.json", "ueCapNrUlTxSwitchR17_3.json")
    }

    // Decoded from the raw bytes, the text in the log misses the 2T2T option
    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=275e2dbc-ed2b-4eb4-a979-d41ab40f7ab3-0
    @Test
    fun ueCapNrUlTxSwitchR17_4() {
        parse("ueCapNrUlTxSwitchR17_4.json", "ueCapNrUlTxSwitchR17_4.json")
    }

    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=631912a6-f4fb-4c5d-865d-4dd32bd23c00-1
    @Test
    fun ueCapNrUlTxSwitchR17_5() {
        parse("ueCapNrUlTxSwitchR17_5.json", "ueCapNrUlTxSwitchR17_5.json")
    }

    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=a2806a78-db95-41c5-bed5-dc5b7cb285e8-0
    @Test
    fun ueCapNrUlTxSwitchR18() {
        parse("ueCapNrUlTxSwitchR18.json", "ueCapNrUlTxSwitchR18.json")
    }

    // Source: https://uecaps.hennes.xyz/store/getInput?id=27e455e2-35cc-41df-9518-4d7483fbef8c-0
    @Test
    fun ueCapNrUlTxSwitchR18_2() {
        parse("ueCapNrUlTxSwitchR18_2.json", "ueCapNrUlTxSwitchR18_2.json")
    }

    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=cc504e70-4c31-4962-9ab8-d1b15ae195ba-0
    @Test
    fun ueCapNrUlTxSwitchR18_3() {
        parse("ueCapNrUlTxSwitchR18_3.json", "ueCapNrUlTxSwitchR18_3.json")
    }

    @Test
    fun ueCapNrWithEutraAndMrdc() {
        parse("ueCapNrWithEutraAndMrdc.json", "ueCapNrWithEutraAndMrdc.json")
    }

    // The carriers with the widest bandwidth don't always have the highest mimo
    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=7c8c4471-b6c2-47e8-8516-128e09ede359-0
    @Test
    fun ueCapNrMixedMimoAndBw() {
        parse("ueCapNrMixedMimoAndBw.json", "ueCapNrMixedMimoAndBw.json")
    }
}
