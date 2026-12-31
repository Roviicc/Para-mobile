package ph.para.shared.parity

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import ph.para.shared.data.MapTooNewException
import ph.para.shared.data.RefusedFileException
import ph.para.shared.data.UnreadableFileException
import ph.para.shared.data.readIndexFile
import ph.para.shared.data.readLineFile
import kotlin.test.Test

class ReaderParityTest {
    @Test
    fun anIndexIsReadOrRefusedAsTheWebsiteDoes() =
        checkReader("readIndexFile", count = 19) { input ->
            try {
                val map = readIndexFile(input.getValue("file").jsonObject)
                buildJsonObject {
                    put("index", json(map))
                    put("skipped", map.skipped)
                }
            } catch (error: RefusedFileException) {
                buildJsonObject {
                    put("isRefused", true)
                    put("isTooNew", error is MapTooNewException)
                }
            }
        }

    @Test
    fun aLineFileIsReadOrRefusedAsTheWebsiteDoes() =
        checkReader("readLineFile", count = 4) { input ->
            val directionId = input.getValue("direction").jsonPrimitive.content
            try {
                val file = readLineFile(input.getValue("file").jsonObject, directionId)
                buildJsonObject { put("shape", lineString(file.line?.points)) }
            } catch (_: UnreadableFileException) {
                buildJsonObject { put("isRefused", true) }
            }
        }

    private fun checkReader(
        rule: String,
        count: Int,
        answer: (JsonObject) -> JsonElement,
    ) = checkParity(
        file = "reader.json",
        count = count,
        isAsked = { it.rule == rule },
        prepare = ::withoutNulls,
    ) { answer(it.input) }
}
