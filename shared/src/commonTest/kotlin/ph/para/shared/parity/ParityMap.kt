package ph.para.shared.parity

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ph.para.shared.data.readIndexFile
import ph.para.shared.data.readLineFile
import ph.para.shared.domain.withLineFile
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LineFile
import ph.para.shared.model.PublishedMap

/** A map the cases ask about, read with the core's own reader. */
internal class ParityMap private constructor(
    val index: JsonObject,
    val published: PublishedMap,
    val lineFiles: Map<String, LineFile>,
) {
    fun direction(id: String): Direction = published.directions.first { it.id == id }

    /** The direction with its full line, or with its overview when it has no line file. */
    fun fullLine(id: String): Direction =
        lineFiles[id]?.let { withLineFile(direction(id), it) } ?: direction(id)

    fun hotspot(id: String): Hotspot = published.hotspots.first { it.id == id }

    companion object {
        val kept: ParityMap by lazy { read("map-kept.json") }
        val madeUp: ParityMap by lazy { read("map-made-up.json") }

        private fun read(file: String): ParityMap {
            val whole = Json.parseToJsonElement(readFixture(file)).jsonObject
            val index = whole.getValue("index").jsonObject
            return ParityMap(
                index = index,
                published = readIndexFile(index),
                lineFiles =
                    whole.getValue("lines").jsonArray.associate { element ->
                        val id =
                            element.jsonObject
                                .getValue("id")
                                .jsonPrimitive.content
                        id to readLineFile(element.jsonObject, id)
                    },
            )
        }
    }
}
