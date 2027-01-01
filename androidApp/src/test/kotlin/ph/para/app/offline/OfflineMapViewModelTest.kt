package ph.para.app.offline

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.app.map.MemoryOfflineMaps
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val OFFER =
    """{"schema":1,"file":"parapo.pmtiles","bytes":79113922,"built_at":"2026-12-18T12:00:00Z",
    "sha256":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}"""

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineMapViewModelTest {
    private class Downloads : OfflineMapDownloads {
        override val state = MutableStateFlow<DownloadState>(DownloadState.None)
        val started = mutableListOf<Boolean>()
        var stops = 0

        override fun start(isOnWifiOnly: Boolean) {
            started += isOnWifiOnly
            state.value = DownloadState.Waiting(isOnWifiOnly)
        }

        override fun stop() {
            stops++
            state.value = DownloadState.None
        }
    }

    private val dispatcher = StandardTestDispatcher()
    private val maps = MemoryOfflineMaps(dispatcher)
    private val downloads = Downloads()

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.(OfflineMapViewModel) -> Unit) =
        runTest(dispatcher) {
            maps.source.load()
            val viewModel = OfflineMapViewModel(maps.source, downloads)
            backgroundScope.launch { viewModel.state.collect {} }
            runCurrent()
            block(viewModel)
        }

    private fun OfflineMapViewModel.shown() = assertNotNull(state.value)

    @Test
    fun itsSizeIsShownBeforeAnythingIsDownloaded() =
        test { viewModel ->
            maps.offer = OFFER
            viewModel.ask()
            advanceUntilIdle()
            assertEquals(Offer.Map(79_113_922), viewModel.shown().offer)
            assertEquals(emptyList(), downloads.started)
        }

    @Test
    fun aServerWithNoMapYetIsSaidAsItIsAndCanBeAskedAgain() =
        test { viewModel ->
            viewModel.ask()
            advanceUntilIdle()
            assertEquals(Offer.None, viewModel.shown().offer)
            maps.offer = OFFER
            viewModel.ask()
            advanceUntilIdle()
            assertEquals(Offer.Map(79_113_922), viewModel.shown().offer)
        }

    @Test
    fun aDownloadWaitsForWifiUnlessTheCommuterSaysOtherwise() =
        test { viewModel ->
            // Turned before the download, nothing starts yet.
            assertEquals(true, viewModel.shown().isOnWifiOnly)
            viewModel.setOnWifiOnly(false)
            viewModel.setOnWifiOnly(true)
            runCurrent()
            assertEquals(emptyList(), downloads.started)

            viewModel.download()
            runCurrent()
            viewModel.setOnWifiOnly(false)
            runCurrent()
            assertEquals(listOf(true, false), downloads.started)
            assertEquals(false, viewModel.shown().isOnWifiOnly)
        }

    @Test
    fun removedTheMapIsGoneAndNoDownloadGoesOn() {
        maps.keep("first")
        test { viewModel ->
            assertNotNull(viewModel.shown().kept)
            viewModel.remove()
            advanceUntilIdle()
            assertNull(viewModel.shown().kept)
            assertEquals(1, downloads.stops)
        }
    }
}
