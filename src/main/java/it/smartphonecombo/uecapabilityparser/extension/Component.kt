package it.smartphonecombo.uecapabilityparser.extension

import it.smartphonecombo.uecapabilityparser.model.Duplex
import it.smartphonecombo.uecapabilityparser.model.Mimo
import it.smartphonecombo.uecapabilityparser.model.MixedMimo
import it.smartphonecombo.uecapabilityparser.model.band.DuplexBandTable
import it.smartphonecombo.uecapabilityparser.model.bandwidth.Bandwidth
import it.smartphonecombo.uecapabilityparser.model.bandwidth.MixedBandwidth
import it.smartphonecombo.uecapabilityparser.model.component.ComponentNr
import it.smartphonecombo.uecapabilityparser.model.component.IComponent
import it.smartphonecombo.uecapabilityparser.model.modulation.MixedModulation
import it.smartphonecombo.uecapabilityparser.model.modulation.Modulation

val ComponentNr.isSUL
    get() = DuplexBandTable.getNrDuplex(this.band) == Duplex.SUL

/** Sort the mixed features of every component and then the components, both in descending order */
internal fun <T : IComponent> MutableList<T>.sortComponentsDescending() {
    forEach(IComponent::sortMixedFeatures)
    sortDescending()
}

/** Like [sortComponentsDescending], but return a new list. The components are still updated. */
internal fun <T : IComponent> List<T>.sortedComponentsDescending(): List<T> =
    toMutableList().apply { sortComponentsDescending() }

/**
 * Sort the carriers of the mixed features by bandwidth, then mimo, then modulation.
 *
 * Return null if there is nothing to sort.
 */
internal fun sortMixedFeaturesOrNull(
    bw: Bandwidth,
    mimo: Mimo,
    mod: Modulation,
): Triple<Bandwidth, Mimo, Modulation>? {
    val bwList = (bw as? MixedBandwidth)?.list
    val mimoList = (mimo as? MixedMimo)?.list
    val modList = (mod as? MixedModulation)?.list

    // No mixed features
    val size = (bwList ?: mimoList ?: modList)?.size ?: return null

    // Mixed features describe the same carriers, if they have different sizes the input is wrong
    if (listOfNotNull(bwList, mimoList, modList).any { it.size != size }) return null

    val order =
        (0 until size).sortedWith(
            // If a feature isn't mixed its list is null: all carriers tie and the next one decides
            compareByDescending<Int> { bwList?.get(it) }
                .thenByDescending { mimoList?.get(it) }
                .thenByDescending { modList?.get(it) },
        )

    return Triple(
        if (bwList == null) bw else Bandwidth.from(order.map(bwList::get)),
        if (mimoList == null) mimo else Mimo.from(order.map(mimoList::get)),
        if (modList == null) mod else Modulation.from(order.map(modList::get)),
    )
}
