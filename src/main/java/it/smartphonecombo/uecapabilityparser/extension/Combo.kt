package it.smartphonecombo.uecapabilityparser.extension

import it.smartphonecombo.uecapabilityparser.model.combo.ICombo
import it.smartphonecombo.uecapabilityparser.model.component.IComponent

/** Compare component by component, if all the common ones are equal the longest list is higher */
private val componentsComparator =
    Comparator<List<IComponent>> { a, b ->
        a.indices.firstNotNullOfOrNull { i ->
            b.getOrNull(i)?.let { a[i].compareTo(it) }?.takeIf { it != 0 }
        } ?: a.size.compareTo(b.size)
    }

private val comboComparator =
    compareByDescending(componentsComparator, ICombo::masterComponents)
        .thenByDescending(componentsComparator, ICombo::secondaryComponents)
        // The components order ignores some fields, make the result independent of the input order
        .thenByDescending { it.toString() }

/** Remove the identical combos and sort the others in descending order, like their components */
internal fun <T : ICombo> List<T>.distinctAndSorted(): List<T> =
    distinct().sortedWith(comboComparator)
