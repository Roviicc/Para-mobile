package ph.para.shared.domain

import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals

class HotspotMapLabelTest {
    private fun box(
        id: String,
        name: String,
        lng: Double,
        kind: HotspotKind = HotspotKind.Hintuan,
    ) = Hotspot(
        id = id,
        name = name,
        informal = null,
        aliases = emptyList(),
        kind = kind,
        point = LngLat(lng, LAT),
        area =
            listOf(
                listOf(
                    LngLat(lng, LAT),
                    LngLat(lng + SIDE, LAT),
                    LngLat(lng + SIDE, LAT + SIDE),
                    LngLat(lng, LAT),
                ),
            ),
        note = null,
        createdAt = "",
    )

    @Test
    fun theTwoSidesOfARoadShareOneNameHalfwayBetweenThem() {
        val labels =
            hotspotMapLabels(listOf(box("a", "Lawton", 121.0), box("b", "lawton ", 121.0005)))
        assertEquals(listOf(listOf("a", "b")), labels.map { it.hotspotIds })
        assertEquals("Lawton", labels.single().name)
        assertEquals(121.0 + SIDE / 2 + 0.00025, labels.single().at.lng, absoluteTolerance = 1e-9)
    }

    @Test
    fun oneNameFarApartOrOfAnotherKindIsWrittenTwice() {
        val far = listOf(box("a", "Lawton", 121.0), box("b", "Lawton", 121.01))
        val kinds = listOf(far[0], box("c", "Lawton", 121.0, HotspotKind.Terminal))
        assertEquals(2, hotspotMapLabels(far).size)
        assertEquals(2, hotspotMapLabels(kinds).size)
    }

    @Test
    fun aHotspotWithNoBoxIsNotNamed() {
        assertEquals(emptyList(), hotspotMapLabels(listOf(box("a", "A", 121.0).copy(area = null))))
    }

    @Test
    fun aBoxWithNoInsideIsNotNamed() {
        val flat = listOf(LngLat(121.0, LAT), LngLat(121.1, LAT), LngLat(121.0, LAT))
        assertEquals(
            emptyList(),
            hotspotMapLabels(listOf(box("a", "A", 121.0).copy(area = listOf(flat)))),
        )
    }

    @Test
    fun aStationIsNamedWithoutItsLine() {
        val station = box("a", "MRT-3 Boni Station", 121.0).copy(line = "MRT-3")
        assertEquals("Boni Station", hotspotMapLabels(listOf(station)).single().name)
    }

    private companion object {
        const val LAT = 14.6
        const val SIDE = 0.0001
    }
}
