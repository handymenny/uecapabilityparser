package it.smartphonecombo.uecapabilityparser.util

import it.smartphonecombo.uecapabilityparser.model.BwClass
import it.smartphonecombo.uecapabilityparser.model.UplinkTxSwitchConfig
import it.smartphonecombo.uecapabilityparser.model.UplinkTxSwitchMode
import it.smartphonecombo.uecapabilityparser.model.UplinkTxSwitchOption
import it.smartphonecombo.uecapabilityparser.model.combo.ComboNr
import it.smartphonecombo.uecapabilityparser.model.component.ComponentNr
import it.smartphonecombo.uecapabilityparser.model.toBwClass

internal object UplinkTxSwitchHelper {
    val modes1T = listOf(UplinkTxSwitchMode.MODE_1T1T, UplinkTxSwitchMode.MODE_1T2T)
    val modes2T = listOf(UplinkTxSwitchMode.MODE_2T2T)
    val allModes = modes1T + modes2T

    private val classA = "A".toBwClass()

    // Keep only the modes supported by the UL layers and carriers, null if there are none
    private fun resolve(
        config: UplinkTxSwitchConfig,
        switchingBands: List<ComponentNr>,
        totalUlBands: Int,
    ): UplinkTxSwitchConfig? {
        var (release, modes, option) = config
        val isR18 = release == 18

        // According to 3GPP TS 38.306 16.7.0, the mode depends on how many bands support 2 layers
        val highestMode =
            when (switchingBands.count { it.mimoUL.max() >= 2 }) {
                0 -> UplinkTxSwitchMode.MODE_1T1T
                1 -> UplinkTxSwitchMode.MODE_1T2T
                else -> UplinkTxSwitchMode.MODE_2T2T
            }
        // R18 always supports the lower modes too (3GPP TS 38.331, supportedBandPairListNR)
        modes = modes.filter { if (isR18) it <= highestMode else it == highestMode }
        if (modes.isEmpty()) return null

        // For 3CCs (1 + 2 contiguous) the applicable release is R17, R16 doesn't support 3CC
        // (comparable order: NONE, INVALID, A, B...)
        if (release == 16 && switchingBands.any { it.classUL > classA }) release = 17

        // 1Tx-1Tx supports only switchedUL, except for R18 across more than two bands
        if (highestMode == UplinkTxSwitchMode.MODE_1T1T && (!isR18 || totalUlBands <= 2)) {
            if (isR18 && !config.twoBands1T1T) return null
            if (option == UplinkTxSwitchOption.DUAL_UL) return null
            option = UplinkTxSwitchOption.SWITCHED_UL
        }

        return UplinkTxSwitchConfig(release, modes, option)
    }

    fun resolve(combo: ComboNr): ComboNr {
        val switchingBands = combo.componentsNr.filter { it.ulTxSwitch }
        if (switchingBands.isEmpty()) return combo

        val totalUlBands = countUlBands(combo.componentsNr)
        val isValidPair = switchingBands.size == 2 && switchingBands.none { it.hasNoUl() }
        val configs =
            if (isValidPair) {
                combo.ulTxSwitchConfigs.mapNotNull { resolve(it, switchingBands, totalUlBands) }
            } else {
                emptyList()
            }

        val bands =
            if (configs.isEmpty()) {
                combo.componentsNr.map { it.copy(ulTxSwitch = false) }
            } else {
                combo.componentsNr
            }
        return ComboNr(bands, combo.featureSet, combo.bcs, configs)
    }

    /**
     * Create a combo from [bands], with release, modes and switching bands inferred from their UL,
     * when only [option] is known
     */
    fun infer(option: UplinkTxSwitchOption, bands: List<ComponentNr>): ComboNr {
        val ulBands = bands.filterNot { it.hasNoUl() }
        val totalUlBands = countUlBands(ulBands)
        if (totalUlBands < 2) return ComboNr(bands)

        val config =
            when {
                ulBands.size > 2 -> UplinkTxSwitchConfig(18, allModes, option, twoBands1T1T = true)
                ulBands.all { it.mimoUL.max() >= 2 } -> UplinkTxSwitchConfig(17, modes2T, option)
                // resolve() changes it to R17 if one of the bands has a class above A
                else -> UplinkTxSwitchConfig(16, modes1T, option)
            }
        val configs = listOfNotNull(resolve(config, ulBands, totalUlBands))

        // With more than two UL bands the switching pair is unknown
        val switchingBands = if (configs.isNotEmpty() && ulBands.size == 2) ulBands else emptyList()
        val newBands = bands.map { it.copy(ulTxSwitch = it in switchingBands) }
        return ComboNr(newBands, ulTxSwitchConfigs = configs)
    }

    private fun ComponentNr.hasNoUl() = classUL == BwClass.NONE

    private fun countUlBands(bands: List<ComponentNr>) =
        bands.filterNot { it.hasNoUl() }.distinctBy { it.band }.size
}
