package it.smartphonecombo.uecapabilityparser.model

enum class DiffNumerologyWithinPUCCH {
    NONE,
    LARGER,
    SMALLER,
    ANY
}

data class DiffNumerology(val withinPUCCH: DiffNumerologyWithinPUCCH, val acrossPUCCH: Boolean) {
    val numOfDiffNumerologiesSupported: Int
        get() = if (acrossPUCCH || withinPUCCH != DiffNumerologyWithinPUCCH.NONE) 2 else 1
}
