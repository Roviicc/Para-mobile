package ph.para.shared.parity

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import ph.para.shared.data.readFareFile
import ph.para.shared.domain.Fares

/** The fares the cases ask about, read with the core's own reader. */
internal object ParityFares {
    val publishedFile: JsonObject by lazy { file("fare-file-published.json") }
    val published: Fares by lazy { Fares(readFareFile(publishedFile)) }
    val madeUp: Fares by lazy { Fares(readFareFile(file("fare-file-made-up.json"))) }

    private fun file(name: String) = Json.parseToJsonElement(readFixture(name)).jsonObject
}
