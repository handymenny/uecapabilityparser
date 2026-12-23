package it.smartphonecombo.uecapabilityparser.model

import it.smartphonecombo.uecapabilityparser.extension.indexOfMin
import it.smartphonecombo.uecapabilityparser.io.IOUtils.echoSafe
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface Mimo : Comparable<Mimo> {
    fun toCompactStr(): String

    fun average(): Double

    fun max(): Int

    override fun compareTo(other: Mimo): Int = average().compareTo(other.average())

    companion object {
        fun from(int: Int): Mimo {
            val result =
                if (int == 0) {
                    EmptyMimo
                } else if (int > 10) {
                    from(int.toString().map(Char::digitToInt))
                } else {
                    SingleMimo(int)
                }

            return result
        }

        fun from(list: List<Int>): Mimo {
            val result =
                if (list.isEmpty()) {
                    EmptyMimo
                } else if (list.size == 1 || list.distinct().count() == 1) {
                    from(list.first())
                } else {
                    MixedMimo(list)
                }

            return result
        }

        /**
         * Return mimo from Qualcomm diag index.
         *
         * The sequence generator is guessed, so it can be wrong or incomplete.
         */
        fun fromQcIndex(index: Int): Mimo {
            // for index > 80 we can't use generator
            if (index > 80) {
                return when (index) {
                    81 -> SingleMimo(8)
                    82 -> MixedMimo(listOf(8, 4))
                    // 8_8
                    84 -> SingleMimo(8)
                    85 -> SingleMimo(6)
                    86 -> MixedMimo(listOf(4, 8))
                    87 -> MixedMimo(listOf(6, 4))
                    88 -> MixedMimo(listOf(4, 6))
                    // 6_6
                    89 -> SingleMimo(6)
                    else -> {
                        echoSafe("Unknown Qc Mimo index $index", err = true)
                        EmptyMimo
                    }
                }
            }

            /*
                Some examples:
                0 -> 0
                1 -> 1
                2 -> 2
                3 -> 4
                4 -> 1_1
                5 -> 2_1
                6 -> 2_2
                7 -> 4_2
                8 -> 4_4
                9 -> 1_1_1
                10 -> 2_1_1
                ...
                80 -> 4_4_4_4_4_4_4_4
            */
            var result = intArrayOf(0)
            repeat(index) {
                val indexOfMin = result.indexOfMin()
                when (result[indexOfMin]) {
                    4 -> result = IntArray(result.size + 1) { 1 }
                    2 -> result[indexOfMin] += 2
                    else -> result[indexOfMin] += 1
                }
            }

            val resultMimo = from(result.toList())
            return resultMimo
        }
    }
}

@Serializable
@SerialName("empty")
object EmptyMimo : Mimo {
    override fun toCompactStr(): String = ""

    override fun toString(): String = ""

    override fun average(): Double = 0.0

    override fun max(): Int = 0
}

@Serializable
@SerialName("single")
data class SingleMimo(@SerialName("value") private val mimo: Int) : Mimo {
    override fun toCompactStr(): String = mimo.toString()

    override fun toString(): String = mimo.toString()

    override fun average(): Double = mimo.toDouble()

    override fun max(): Int = mimo
}

@Serializable
@SerialName("mixed")
data class MixedMimo(@SerialName("value") val list: List<Int>) : Mimo {
    override fun toCompactStr(): String = list.joinToString("")

    override fun toString(): String = list.joinToString(", ")

    override fun average(): Double = list.average()

    override fun max(): Int = list.max()
}

fun Int.toMimo(): Mimo = Mimo.from(this)

/**
 * Return:
 * - 1 if [string] contains "one"
 * - 2 if [string] contains "two"
 * - 4 if [string] contains "four"
 * - 8 if [string] contains "eight"
 * - 0 otherwise
 *
 * The function is case-insensitive.
 */
internal fun Int.Companion.fromLiteral(string: String?): Int {
    val lowerCaseString = string?.lowercase()

    return when {
        lowerCaseString == null -> 0
        "one" in lowerCaseString -> 1
        "two" in lowerCaseString -> 2
        "four" in lowerCaseString -> 4
        "eight" in lowerCaseString -> 8
        else -> 0
    }
}
