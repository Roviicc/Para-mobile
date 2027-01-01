package ph.para.app.map

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import ph.para.shared.model.LandmarkKind
import ph.para.shared.model.LngLat
import ph.para.shared.model.MapLandmark
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class BasemapTest {
    private val served =
        Json.parseToJsonElement(
            """{"version":8,"sprite":"s","glyphs":"g","sources":{"openmaptiles":{"type":"vector"}},
              "layers":[{"id":"theirs"}]}""",
        ) as JsonObject
    private val website = File("src/main/assets/map")
    private val layers =
        Json.parseToJsonElement(File(website, "layers.json").readText()).jsonArray

    @Test
    fun theTilesSpriteAndLettersAreTheServersAndTheLayersAreTheWebsites() {
        val style = dressed(served, layers)
        assertEquals(layers, style["layers"])
        assertEquals(setOf("openmaptiles", LANDMARKS), style.getValue("sources").jsonObject.keys)
        listOf("version", "sprite", "glyphs").forEach { assertEquals(served[it], style[it], it) }
    }

    @Test
    fun everySourceALayerNamesIsInTheStyle() {
        val sources = dressed(served, layers).getValue("sources").jsonObject.keys
        val named = layers.mapNotNull { it.jsonObject["source"] }.map { it.toString().trim('"') }
        assertEquals(emptySet(), named.toSet() - sources)
    }

    @Test
    fun everyLandmarksPictureIsInTheApp() {
        val places =
            LandmarkKind.entries.map { kind ->
                MapLandmark(kind, LngLat(121.0, 14.6), fromZoom = 11.0, areaHa = 1.0, name = "A")
            }
        landmarkFeatures(places).features().orEmpty().forEach { place ->
            val picture = File(website, "pictures/${place.getStringProperty("image")}.png")
            assertEquals(true, picture.exists(), picture.name)
        }
    }

    @Test
    fun everyPictureALayerNamesIsInTheApp() {
        val ids =
            layers
                .map {
                    it.jsonObject
                        .getValue("id")
                        .toString()
                        .trim('"')
                }.toSet()
        val named =
            Regex("establishment-[a-z-]+[a-z]")
                .findAll(layers.toString())
                .map { it.value }
                .toSet() - ids
        val missing = named.filterNot { File(website, "pictures/$it.png").exists() }
        assertEquals(emptyList(), missing)
        assertEquals(true, named.isNotEmpty())
    }
}
