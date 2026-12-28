package it.smartphonecombo.uecapabilityparser.query

import it.smartphonecombo.uecapabilityparser.io.IOUtils.echoSafe
import it.smartphonecombo.uecapabilityparser.model.combo.ICombo
import it.smartphonecombo.uecapabilityparser.model.component.IComponent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface IComboValue {
    fun matches(combo: ICombo): Boolean

    fun matchesAny(list: List<ICombo>): Boolean = list.any { matches(it) }
}

@Serializable
@SerialName("simple")
data class ComboValue(
    @SerialName("dl") val dlComponents: List<IComponentValue>,
    @SerialName("ul") val ulComponents: List<IComponentValue>,
) : IComboValue {
    override fun matches(combo: ICombo): Boolean {
        val components = combo.masterComponents
        val res = componentsCheck(components, dlComponents, ulComponents)
        if (res) echoSafe("Matched: " + combo.toCompactStr())
        return res
    }
}

@Serializable
@SerialName("mrdc")
data class ComboMrDcValue(
    @SerialName("dlMaster") val dlMasterComponents: List<IComponentValue>,
    @SerialName("ulMaster") val ulMasterComponents: List<IComponentValue>,
    @SerialName("dlSecondary") val dlSecondaryComponents: List<IComponentValue>,
    @SerialName("ulSecondary") val ulSecondaryComponents: List<IComponentValue>,
) : IComboValue {
    override fun matches(combo: ICombo): Boolean {
        val masterComponents = combo.masterComponents
        val secondaryComponents = combo.secondaryComponents
        val res =
            componentsCheck(masterComponents, dlMasterComponents, ulMasterComponents) &&
                componentsCheck(secondaryComponents, dlSecondaryComponents, ulSecondaryComponents)

        if (res) echoSafe("Matched: " + combo.toCompactStr())
        return res
    }
}

internal fun componentsCheck(
    components: List<IComponent>,
    dlCriteria: List<IComponentValue>,
    ulCriteria: List<IComponentValue>,
): Boolean {
    return if (components.size < ulCriteria.size || components.size < dlCriteria.size) {
        false
    } else {
        meetsCriteriaReduced(ulCriteria, components) && meetsCriteriaReduced(dlCriteria, components)
    }
}

internal fun meetsCriteriaReduced(
    criteria: List<IComponentValue>,
    components: List<IComponent>,
): Boolean {
    val indexes = criteria.map {
        val res = it.allIndexes(components)
        if (res.isEmpty()) return false
        res
    }

    return reducedResult(indexes)
}

// Return true if each sub-list (criterion) can have its own value (component).
// Bipartite matching with augmenting paths (Kuhn's algorithm): if a value is already taken, the
// sub-list that has it tries to move to another one. Each value is tried at most once for each
// sub-list to place, so the cost is at most k * k * n, with k sub-lists and n values.
internal fun reducedResult(list: List<List<Int>>): Boolean {
    // Component index -> criterion that has it
    val takenBy = mutableMapOf<Int, Int>()

    fun assign(criterion: Int, visited: MutableSet<Int>): Boolean {
        for (component in list[criterion]) {
            if (!visited.add(component)) continue
            val other = takenBy[component]
            if (other == null || assign(other, visited)) {
                takenBy[component] = criterion
                return true
            }
        }
        return false
    }

    return list.indices.all { assign(it, mutableSetOf()) }
}
