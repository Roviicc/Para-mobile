package ph.para.shared.parity

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ph.para.shared.model.LngLat
import kotlin.math.abs
import kotlin.test.assertTrue
import kotlin.test.fail

/** Metres and coordinates may differ by this much: two languages' last digits do (Para's README). */
private const val METRES_WITHIN = 0.05
private const val DEGREES_WITHIN = 0.000002

/** The fields that hold metres. Every other number has to be equal. */
private val METRES =
    setOf("metres", "fromM", "toM", "lineM", "aheadM", "behindM", "distanceM", "rideM")

/** The fields that hold a coordinate worked out by a rule. */
private val COORDINATES = setOf("at", "from")

/** One question, and the answer the website gives. */
internal class ParityCase(
    val number: Int,
    val rule: String?,
    val input: JsonObject,
    val expected: JsonElement,
) {
    /** The map the case asks about. */
    val map: ParityMap
        get() =
            when (val name = text("map")) {
                "kept" -> ParityMap.kept
                "made-up" -> ParityMap.madeUp
                else -> error("No map called $name")
            }

    fun textOrNull(field: String): String? = input.getValue(field).jsonPrimitive.contentOrNull

    fun text(field: String): String = checkNotNull(textOrNull(field)) { "$field is null" }

    fun number(field: String): Double = input.getValue(field).jsonPrimitive.double

    fun flag(field: String): Boolean = input.getValue(field).jsonPrimitive.boolean

    /** A `[lng, lat]` of the input, or null. */
    fun point(field: String): LngLat? = pointOf(input.getValue(field))
}

internal fun pointOf(element: JsonElement): LngLat? =
    (element as? JsonArray)?.let { (lng, lat) ->
        LngLat(lng.jsonPrimitive.double, lat.jsonPrimitive.double)
    }

internal fun parityCases(file: String): List<ParityCase> =
    Json
        .parseToJsonElement(readFixture(file))
        .jsonObject
        .getValue("cases")
        .jsonArray
        .mapIndexed { number, element ->
            val case = element.jsonObject
            ParityCase(
                number = number,
                rule = case["rule"]?.jsonPrimitive?.content,
                input = case.getValue("input").jsonObject,
                expected = case.getValue("expected"),
            )
        }

/**
 * Asks the core every case of `file` that `answer` takes, and fails with the ones it answers
 * otherwise. `count` is how many it must be asked, so that no case is passed over unseen.
 *
 * `isCopied` is for an answer that only copies a file's own values. No last digit is forgiven then,
 * and a null field is one the website leaves out, as the file did.
 */
internal fun checkParity(
    file: String,
    count: Int,
    isAsked: (ParityCase) -> Boolean = { true },
    isCopied: Boolean = false,
    answer: (ParityCase) -> JsonElement,
) {
    val cases = parityCases(file).filter(isAsked)
    val wrong =
        cases.mapNotNull { case ->
            val answered = answer(case)
            val difference =
                if (isCopied) {
                    differenceOf(
                        withoutNulls(case.expected),
                        withoutNulls(answered),
                        isExact = true,
                    )
                } else {
                    differenceOf(case.expected, answered)
                }
            difference?.let { "#${case.number} ${case.input}\n  $it" }
        }
    assertTrue(
        wrong.isEmpty(),
        "$file: ${wrong.size} of ${cases.size} differ\n${wrong.take(5).joinToString("\n")}",
    )
    if (cases.size != count) fail("$file: asked ${cases.size} cases, not $count")
}

/** Where `actual` is not the answer expected, or null when it is. */
internal fun differenceOf(
    expected: JsonElement,
    actual: JsonElement,
    isExact: Boolean = false,
    path: String = "",
    within: Double = 0.0,
): String? =
    when {
        expected is JsonObject && actual is JsonObject -> {
            objectDifference(expected, actual, isExact, path)
        }

        path.endsWith(".rowsOutside") -> {
            setDifference(expected, actual, path)
        }

        expected is JsonArray && actual is JsonArray -> {
            listDifference(expected, actual, isExact, path, within)
        }

        isNumber(expected) && isNumber(actual) -> {
            val apart = abs(expected.jsonPrimitive.double - actual.jsonPrimitive.double)
            if (apart <= within) null else "$path: expected $expected, was $actual"
        }

        expected == actual -> {
            null
        }

        else -> {
            "$path: expected $expected, was $actual"
        }
    }

private fun objectDifference(
    expected: JsonObject,
    actual: JsonObject,
    isExact: Boolean,
    path: String,
): String? {
    if (expected.keys != actual.keys) return "$path: fields ${expected.keys}, was ${actual.keys}"
    return expected.keys.firstNotNullOfOrNull { key ->
        val within =
            when {
                isExact -> 0.0
                key in METRES -> METRES_WITHIN
                key in COORDINATES -> DEGREES_WITHIN
                else -> 0.0
            }
        differenceOf(expected.getValue(key), actual.getValue(key), isExact, "$path.$key", within)
    }
}

private fun listDifference(
    expected: JsonArray,
    actual: JsonArray,
    isExact: Boolean,
    path: String,
    within: Double,
): String? {
    if (expected.size != actual.size) return "$path: expected $expected, was $actual"
    return expected.indices.firstNotNullOfOrNull { i ->
        differenceOf(expected[i], actual[i], isExact, "$path[$i]", within)
    }
}

/** The one list whose order says nothing. */
private fun setDifference(
    expected: JsonElement,
    actual: JsonElement,
    path: String,
): String? =
    if (expected.jsonArray.toSet() == actual.jsonArray.toSet()) {
        null
    } else {
        "$path: expected $expected, was $actual"
    }

private fun isNumber(element: JsonElement): Boolean =
    element is JsonPrimitive &&
        element !is JsonNull &&
        !element.isString &&
        element.booleanOrNull == null
