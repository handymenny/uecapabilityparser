package it.smartphonecombo.uecapabilityparser.importer

import org.junit.jupiter.api.Test

internal class Import0xB826Test :
    AbstractImportCapabilities(Import0xB826, "src/test/resources/0xB826/") {
    @Test
    fun parseV2NSA() {
        // Modulation UL invalid
        parse("0xB826-v2-NSA.bin", "0xB826-v2-NSA.json")
    }

    @Test
    fun parseV3NSA() {
        parse("0xB826-v3-NSA.bin", "0xB826-v3-NSA.json")
    }

    @Test
    fun parseV3NSAmmWave() {
        parse("0xB826-v3-NSA-mmWave.bin", "0xB826-v3-NSA-mmWave.json")
    }

    @Test
    fun parseV3NSA64qamUL() {
        // LTE UL 256qam and 64qam
        parse("0xB826-v3-NSA-64qamUL.bin", "0xB826-v3-NSA-64qamUL.json")
    }

    @Test
    fun parseV3SA() {
        parse("0xB826-v3-SA.bin", "0xB826-v3-SA.json")
    }

    @Test
    fun parseV4NSA() {
        parse("0xB826-v4-NSA.bin", "0xB826-v4-NSA.json")
    }

    @Test
    fun parseV4NSAmmWave() {
        parse("0xB826-v4-NSA-mmWave.bin", "0xB826-v4-NSA-mmWave.json")
    }

    @Test
    fun parseV4SA() {
        parse("0xB826-v4-SA.bin", "0xB826-v4-SA.json")
    }

    @Test
    fun parseV6NSA() {
        parse("0xB826-v6-NSA.bin", "0xB826-v6-NSA.json")
    }

    @Test
    fun parseV6NSAmmWave() {
        parse("0xB826-v6-NSA-mmWave.bin", "0xB826-v6-NSA-mmWave.json")
    }

    @Test
    fun parseV6SA() {
        parse("0xB826-v6-SA.bin", "0xB826-v6-SA.json")
    }

    @Test
    fun parseV7NSA() {
        parse("0xB826-v7-NSA.bin", "0xB826-v7-NSA.json")
    }

    @Test
    fun parseV7NSA2() {
        parse("0xB826-v7-NSA2.bin", "0xB826-v7-NSA2.json")
    }

    @Test
    fun parseV7NSAmmWave() {
        parse("0xB826-v7-NSA-mmWave.bin", "0xB826-v7-NSA-mmWave.json")
    }

    @Test
    fun parseV7NSAmmWave2() {
        parse("0xB826-v7-NSA-mmWave2.bin", "0xB826-v7-NSA-mmWave2.json")
    }

    @Test
    fun parseV7NSAmmWave3() {
        parse("0xB826-v7-SA2.bin", "0xB826-v7-SA2.json")
    }

    @Test
    fun parseV7NSA64qamUL() {
        // LTE UL 64qam
        parse("0xB826-v7-NSA-64qamUL.bin", "0xB826-v7-NSA-64qamUL.json")
    }

    @Test
    fun parseV7NSAInvalidBw() {
        parse("0xB826-v7-NSA-invalidBw.bin", "0xB826-v7-NSA-invalidBw.json")
    }

    @Test
    fun parseV8NSA() {
        parse("0xB826-v8-NSA.bin", "0xB826-v8-NSA.json")
    }

    @Test
    fun parseV8NSA2() {
        parse("0xB826-v8-NSA2.bin", "0xB826-v8-NSA2.json")
    }

    @Test
    fun parseV8NSAmmWave() {
        parse("0xB826-v8-NSA-mmWave.bin", "0xB826-v8-NSA-mmWave.json")
    }

    @Test
    fun parseV8NSAmmWave2() {
        parse("0xB826-v8-NSA-mmWave2.bin", "0xB826-v8-NSA-mmWave2.json")
    }

    @Test
    fun parseV8SA() {
        parse("0xB826-v8-SA.bin", "0xB826-v8-SA.json")
    }

    @Test
    fun parseV8SA2() {
        parse("0xB826-v8-SA2.bin", "0xB826-v8-SA2.json")
    }

    @Test
    fun parseV9NSA() {
        parse("0xB826-v9-NSA-header.bin", "0xB826-v9-NSA-header.json")
    }

    @Test
    fun parseV9NSA2() {
        parse("0xB826-v9-NSA2.bin", "0xB826-v9-NSA2.json")
    }

    @Test
    fun parseV9NSAmmWave() {
        parse("0xB826-v9-NSA-mmWave.bin", "0xB826-v9-NSA-mmWave.json")
    }

    @Test
    fun parseV9NSAmmWave2() {
        parse("0xB826-v9-NSA-mmWave2.bin", "0xB826-v9-NSA-mmWave2.json")
    }

    @Test
    fun parseV9SA() {
        parse("0xB826-v9-SA.bin", "0xB826-v9-SA.json")
    }

    @Test
    fun parseV9SA2() {
        parse("0xB826-v9-SA2.bin", "0xB826-v9-SA2.json")
    }

    @Test
    fun parseV9NrDc() {
        parse("0xB826-v9-NRDC.bin", "0xB826-v9-NRDC.json")
    }

    @Test
    fun parseV10NSA() {
        parse("0xB826-v10-NSA.bin", "0xB826-v10-NSA.json")
    }

    @Test
    fun parseV10NSA2() {
        parse("0xB826-v10-NSA2.bin", "0xB826-v10-NSA2.json")
    }

    @Test
    fun parseV10NSAmmWave() {
        parse("0xB826-v10-NSAmmWave.bin", "0xB826-v10-NSAmmWave.json")
    }

    @Test
    fun parseV10NrDc() {
        parse("0xB826-v10-NRDC.bin", "0xB826-v10-NRDC.json")
    }

    @Test
    fun parseV13NSA() {
        parse("0xB826-v13-NSA.bin", "0xB826-v13-NSA.json")
    }

    @Test
    fun parseV13NSA2() {
        parse("0xB826-v13-NSA2.bin", "0xB826-v13-NSA2.json")
    }

    @Test
    fun parseV13SA() {
        parse("0xB826-v13-SA.bin", "0xB826-v13-SA.json")
    }

    @Test
    fun parseV13SA2() {
        parse("0xB826-v13-SA2.bin", "0xB826-v13-SA2.json")
    }

    @Test
    fun parseV13SAulTxSwitch() {
        parse("0xB826-v13-SA-ulTxSwitch.bin", "0xB826-v13-SA-ulTxSwitch.json")
    }

    @Test
    fun parseV13NRDC() {
        parse("0xB826-v13-NRDC.bin", "0xB826-v13-NRDC.json")
    }

    @Test
    fun parseV14NSA() {
        parse("0xB826-v14-NSA.bin", "0xB826-v14-NSA.json")
    }

    @Test
    fun parseV14SA() {
        parse("0xB826-v14-SA.bin", "0xB826-v14-SA.json")
    }

    @Test
    fun parseV14SAulTxSwitch() {
        parse("0xB826-v14-SA-ulTxSwitch.bin", "0xB826-v14-SA-ulTxSwitch.json")
    }

    // Source: https://uecaps.hennes.xyz/store/getInput?id=27bbbf60-8131-482a-9e7d-72b6db3fbe55-0
    @Test
    fun parseV14SAmixedBw() {
        parse("0xB826-v14-SA-mixedBw.bin", "0xB826-v14-SA-mixedBw.json")
    }

    @Test
    fun parseV17NSA() {
        parse("0xB826-v17-NSA.bin", "0xB826-v17-NSA.json")
    }

    @Test
    fun parseV17SA() {
        parse("0xB826-v17-SA.bin", "0xB826-v17-SA.json")
    }

    @Test
    fun parseV17SAulTxSwitch() {
        parse("0xB826-v17-SA-ulTxSwitch.bin", "0xB826-v17-SA-ulTxSwitch.json")
    }

    @Test
    fun parseV17SA6rx8rx() {
        parse("0xB826-v17-SA-6rx8rx.bin", "0xB826-v17-SA-6rx8rx.json")
    }

    @Test
    fun parseV17NRDC() {
        parse("0xB826-v17-NRDC.bin", "0xB826-v17-NRDC.json")
    }

    @Test
    fun parseV21NSA() {
        parse("0xB826-v21-NSA.bin", "0xB826-v21-NSA.json")
    }

    @Test
    fun parseV21NSAPM() {
        parse("0xB826-v21-NSA-PM.bin", "0xB826-v21-NSA-PM.json")
    }

    @Test
    fun parseV21SA() {
        parse("0xB826-v21-SA.bin", "0xB826-v21-SA.json")
    }

    @Test
    fun parseV21SAulTxSwitch() {
        parse("0xB826-v21-SA-ulTxSwitch.bin", "0xB826-v21-SA-ulTxSwitch.json")
    }

    @Test
    fun parseV22NSA() {
        parse("0xB826-v22-NSA.bin", "0xB826-v22-NSA.json")
    }

    @Test
    fun parseV22SA() {
        parse("0xB826-v22-SA.bin", "0xB826-v22-SA.json")
    }

    @Test
    fun parseV22SAulTxSwitch() {
        parse("0xB826-v22-SA-ulTxSwitch.bin", "0xB826-v22-SA-ulTxSwitch.json")
    }

    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=fc3d3389-338a-47c9-a53f-522102ebcd81-0
    @Test
    fun parseV22SA6rxContiguous() {
        parse("0xB826-v22-SA-6rxContiguous.bin", "0xB826-v22-SA-6rxContiguous.json")
    }

    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=ec3a38f0-dd68-41fa-9df1-b9c2973f1a1e-0
    @Test
    fun parseV23SA8rxContiguous() {
        parse("0xB826-v23-SA-8rxContiguous.bin", "0xB826-v23-SA-8rxContiguous.json")
    }

    // Source:
    // https://uecapability.smartphonecombo.it/store/getInput?id=5794ced2-545a-4b54-8ec7-02e27de6c13a-0
    @Test
    fun parseV23SAmixedBw() {
        parse("0xB826-v23-SA-mixedBw.bin", "0xB826-v23-SA-mixedBw.json")
    }

    // Source: https://uecaps.hennes.xyz/store/getInput?id=6f22125a-faef-480b-ac4c-76916a0b387e-0
    @Test
    fun parseV24SA6rxContiguous() {
        parse("0xB826-v24-SA-6rxContiguous.bin", "0xB826-v24-SA-6rxContiguous.json")
    }

    // Source: https://uecaps.hennes.xyz/store/getInput?id=834f0139-a7a3-4919-befa-45133a2942a6-0
    @Test
    fun parseV25NSA() {
        parse("0xB826-v25-NSA.bin", "0xB826-v25-NSA.json")
    }

    // Source: https://uecaps.hennes.xyz/store/getInput?id=834f0139-a7a3-4919-befa-45133a2942a6-0
    @Test
    fun parseV25SA() {
        parse("0xB826-v25-SA.bin", "0xB826-v25-SA.json")
    }

    // Source: https://uecaps.hennes.xyz/store/getInput?id=6cf469d9-bd08-4c0b-92a7-52214c431c1f-0
    @Test
    fun parseV26NSA() {
        parse("0xB826-v26-NSA.bin", "0xB826-v26-NSA.json")
    }

    // Source: https://uecaps.hennes.xyz/store/getInput?id=417972c0-59ac-41ee-9e3d-8290ab6c0064-0
    @Test
    fun parseV26SAulTxSwitch() {
        parse("0xB826-v26-SA-ulTxSwitch.bin", "0xB826-v26-SA-ulTxSwitch.json")
    }
}
