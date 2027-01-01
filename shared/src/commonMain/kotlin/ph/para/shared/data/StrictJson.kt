package ph.para.shared.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Reads the published files. A field this build does not know is ignored, as the contract asks. */
internal val publishedJson = Json { ignoreUnknownKeys = true }

/**
 * The JSON `text` holds, or null when it is none, such as the page the site answers with for a file
 * it does not have.
 */
internal fun jsonOrNull(text: String): JsonElement? =
    try {
        publishedJson.parseToJsonElement(text).takeIf(::isJson)
    } catch (_: SerializationException) {
        null
    }

private val JSON_WORD =
    Regex("""null|true|false|-?(0|[1-9][0-9]*)([.][0-9]+)?([eE][+-]?[0-9]+)?""")

/** Whether every unquoted word is one JSON has. kotlinx.serialization takes any. */
private fun isJson(element: JsonElement): Boolean =
    when (element) {
        is JsonObject -> element.values.all(::isJson)
        is JsonArray -> element.all(::isJson)
        is JsonPrimitive -> element.isString || JSON_WORD.matches(element.content)
    }

/** The value as a number, or null when it is anything else. A quoted number is text. */
internal fun JsonElement.numberOrNull(): Double? =
    (this as? JsonPrimitive)
        ?.takeUnless { it.isString }
        ?.content
        ?.toDoubleOrNull()
        ?.takeIf { it.isFinite() }

/** The value as text, or null when it is anything else. */
internal fun JsonElement.textOrNull(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** Whether the field is not there, or is null. */
internal fun JsonElement?.isMissing(): Boolean = this == null || this is JsonNull

/** A serializer that only reads, from what [read] makes of the JSON. Null refuses the value. */
internal abstract class ReadOnlySerializer<T : Any>(
    private val what: String,
    private val read: (JsonElement) -> T?,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ph.para.shared.$what", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): T {
        val element = (decoder as JsonDecoder).decodeJsonElement()
        return read(element) ?: throw SerializationException("Not $what")
    }

    override fun serialize(
        encoder: Encoder,
        value: T,
    ): Unit = throw SerializationException("The published files are only read")
}

/** A number, never a quoted one, which kotlinx.serialization would take. */
internal object StrictNumber : ReadOnlySerializer<Double>("a number", { it.numberOrNull() })

/** A whole number from nought up, never a quoted one. */
internal object WholeNumber : ReadOnlySerializer<Int>("a whole number", { element ->
    element.numberOrNull()?.takeIf { it >= 0 && it <= Int.MAX_VALUE && it % 1 == 0.0 }?.toInt()
})

/** `true` or `false`, never quoted, which kotlinx.serialization would take. */
internal object StrictBoolean : ReadOnlySerializer<Boolean>("true or false", { element ->
    (element as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toBooleanStrictOrNull()
})
