package ph.para.shared.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Reads the published files. A field this build does not know is ignored, as the contract asks. */
internal val publishedJson = Json { ignoreUnknownKeys = true }

/**
 * The JSON object `text` holds, or null when it is not one, such as the page the site answers
 * with for a file it does not have.
 */
internal fun jsonObjectOrNull(text: String): JsonObject? =
    try {
        publishedJson.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

/** kotlinx.serialization reads any unquoted word, and Kotlin takes `12d` and `0x1p3` as numbers. */
private val JSON_NUMBER = Regex("""-?(0|[1-9][0-9]*)([.][0-9]+)?([eE][+-]?[0-9]+)?""")

/** The value as a number, or null when it is anything else. A quoted number is text. */
internal fun JsonElement.numberOrNull(): Double? =
    (this as? JsonPrimitive)
        ?.takeUnless { it.isString }
        ?.content
        ?.takeIf(JSON_NUMBER::matches)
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

/** `true` or `false`, never quoted, which kotlinx.serialization would take. */
internal object StrictBoolean : ReadOnlySerializer<Boolean>("true or false", { element ->
    (element as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toBooleanStrictOrNull()
})
