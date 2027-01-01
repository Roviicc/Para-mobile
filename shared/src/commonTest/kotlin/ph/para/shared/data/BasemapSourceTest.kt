package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.runTest
import ph.para.shared.model.LandmarkKind
import ph.para.shared.model.LngLat
import ph.para.shared.model.MapLandmark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BasemapSourceTest {
    private object KeepsNothing : MapFileStore {
        override suspend fun read(url: String): KeptFile? = null

        override suspend fun write(
            url: String,
            file: KeptFile,
        ) = Unit

        override suspend fun markChecked(url: String) = Unit
    }

    private fun sourceGiving(text: String) =
        BasemapSource(HttpClient(MockEngine { respond(text) }), KeepsNothing)

    @Test
    fun aStyleIsHandedOnAsItCame() =
        runTest {
            val style = sourceGiving("""{"sources":{},"layers":[],"sprite":"s"}""")
            assertEquals(
                setOf("sources", "layers", "sprite"),
                style.style(BasemapStyle.Positron).keys,
            )
        }

    @Test
    fun jsonThatIsNoStyleIsRefused() =
        runTest {
            assertFailsWith<UnreadableFileException> {
                sourceGiving("""{"layers":1}""").style(BasemapStyle.Positron)
            }
        }

    @Test
    fun aLandmarkIsReadFromItsRow() =
        runTest {
            val file = """{"schema":1,"landmarks":[["w1","mall",121.05,14.58,11,40.5,"Mega"]]}"""
            val mall = MapLandmark(LandmarkKind.Mall, LngLat(121.05, 14.58), 11.0, 40.5, "Mega")
            assertEquals(listOf(mall), sourceGiving(file).landmarks())
        }

    @Test
    fun aRowThatCannotBeReadRefusesTheLandmarks() =
        runTest {
            listOf(
                """{"schema":1,"landmarks":[["w1","stadium",121.05,14.58,11,40.5,"Mega"]]}""",
                """{"schema":2,"landmarks":[]}""",
            ).forEach { file ->
                assertFailsWith<UnreadableFileException>(file) { sourceGiving(file).landmarks() }
            }
        }
}
