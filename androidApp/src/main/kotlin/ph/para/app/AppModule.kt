package ph.para.app

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import ph.para.app.daily.DailyCheck
import ph.para.app.filter.FilterViewModel
import ph.para.app.location.HeadingSource
import ph.para.app.location.LocationSource
import ph.para.app.location.LocationViewModel
import ph.para.app.location.PhoneHeadingSource
import ph.para.app.location.PhoneLocationSource
import ph.para.app.map.BasemapAssets
import ph.para.app.map.BasemapDressing
import ph.para.app.map.BasemapViewModel
import ph.para.app.map.MapCameraViewModel
import ph.para.app.map.fontStacksOf
import ph.para.app.map.mapClient
import ph.para.app.near.NearViewModel
import ph.para.app.offline.OfflineMapDownloads
import ph.para.app.offline.OfflineMapViewModel
import ph.para.app.offline.WorkManagerDownloads
import ph.para.app.published.FaresViewModel
import ph.para.app.published.PublishedMapViewModel
import ph.para.app.search.SearchViewModel
import ph.para.app.shell.ShellViewModel
import ph.para.app.usage.countingRefusals
import ph.para.app.walk.WalkViewModel
import ph.para.shared.data.BasemapSource
import ph.para.shared.data.FareSource
import ph.para.shared.data.FolderMapFileStore
import ph.para.shared.data.FolderOfflineMapStore
import ph.para.shared.data.MapFileStore
import ph.para.shared.data.OfflineMapSource
import ph.para.shared.data.OfflineMapStore
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.data.UsageCounter
import ph.para.shared.data.androidHttpClient
import ph.para.shared.model.UsageEvent
import java.io.File
import kotlin.time.Clock

/** The fares as they were when the app was built, copied from Para (parity-fixtures/README.md). */
private const val SHIPPED_FARES = "published/fares.v1.json"

/** What the app is made of. One of each, for as long as the app runs, but for the view models. */
val appModule =
    module {
        // Not the cache folder, which Android empties when the phone is short of space: the last
        // good copy is what a commuter with no signal opens.
        single<MapFileStore> {
            FolderMapFileStore(File(androidContext().noBackupFilesDir, "published-map"))
        }
        single<LocationSource> { PhoneLocationSource(androidContext()) }
        single<HeadingSource> { PhoneHeadingSource(androidContext()) }
        single { androidHttpClient() }
        single {
            PublishedMapSource(
                client = get(),
                store = get(),
                onRefused = countingRefusals(),
                onUnanswered = { get<UsageCounter>().count(UsageEvent.Unanswered) },
            )
        }
        single { BasemapSource(client = get(), store = get(), onRefused = countingRefusals()) }
        single {
            val assets = androidContext().assets
            FareSource(
                client = get(),
                store = get(),
                shipped = { withContext(Dispatchers.IO) { assets.textOf(SHIPPED_FARES) } },
                onRefused = countingRefusals(),
            )
        }
        single<OfflineMapStore> {
            FolderOfflineMapStore(File(androidContext().noBackupFilesDir, "offline-map"))
        }
        single {
            val dressing = get<BasemapDressing>()
            OfflineMapSource(
                client = get(),
                files = get(),
                store = get(),
                fontStacks = { withContext(Dispatchers.IO) { fontStacksOf(dressing.layers()) } },
                onRefused = countingRefusals(),
            )
        }
        single { mapClient(onRefused = countingRefusals()) }
        single<OfflineMapDownloads> { WorkManagerDownloads(androidContext()) }
        single { DailyCheck(map = get(), fares = get()) }
        single<BasemapDressing> { BasemapAssets(androidContext().assets) }

        viewModel { PublishedMapViewModel(source = get(), clock = Clock.System) }
        viewModel { FaresViewModel(source = get(), clock = Clock.System) }
        viewModel { LocationViewModel(source = get(), compass = get()) }
        viewModel { MapCameraViewModel() }
        viewModel { SearchViewModel(savedState = get(), watch = get()) }
        viewModel { WalkViewModel() }
        viewModel { NearViewModel(noneNear = get()) }
        viewModel { FilterViewModel(savedState = get()) }
        viewModel { BasemapViewModel(source = get(), offline = get(), dressing = get()) }
        viewModel { OfflineMapViewModel(source = get(), downloads = get()) }
        viewModel { ShellViewModel(savedState = get(), source = get(), trips = get()) }
    }

private fun AssetManager.textOf(path: String): String =
    open(path).bufferedReader().use { it.readText() }
