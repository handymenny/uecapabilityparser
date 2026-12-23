package it.smartphonecombo.uecapabilityparser.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
enum class UplinkTxSwitchOption {
    NONE,
    SWITCHED_UL,
    DUAL_UL,
    BOTH;

    companion object {
        fun valueOf(name: String?): UplinkTxSwitchOption {
            return when (name) {
                "switchedUL" -> SWITCHED_UL
                "dualUL" -> DUAL_UL
                "both" -> BOTH
                else -> NONE
            }
        }
    }
}

@Serializable
enum class UplinkTxSwitchMode {
    MODE_1T1T, // 1Tx-1Tx
    MODE_1T2T, // 1Tx-2Tx
    MODE_2T2T, // 2Tx-2Tx
}

@Serializable
data class UplinkTxSwitchConfig(
    val release: Int,
    val modes: List<UplinkTxSwitchMode>,
    val option: UplinkTxSwitchOption,
    // configured1T1T-OnTwoBands-r18, used only for parsing
    @Transient internal val twoBands1T1T: Boolean = false,
)
