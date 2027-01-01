package ph.para.app.map

import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals

class MapCameraViewModelTest {
    private val quiapo = MapCamera.closeTo(LngLat(120.98, 14.6))
    private val cubao = MapCamera.closeTo(LngLat(121.05, 14.62))

    @Test
    fun aMapAlreadyOpenIsNotOpenedAgainElsewhere() {
        val viewModel = MapCameraViewModel()
        viewModel.openAt(quiapo)
        viewModel.onCameraRest(cubao)
        viewModel.openAt(quiapo)
        assertEquals(cubao, viewModel.camera.value)
    }
}
