package ph.para.app

import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import ph.para.app.location.LocationSource
import ph.para.app.location.LocationViewModel
import ph.para.app.location.PhoneLocationSource
import ph.para.app.map.MapCameraViewModel
import ph.para.app.published.PublishedMapViewModel
import ph.para.app.shell.ShellViewModel
import ph.para.shared.data.FolderMapFileStore
import ph.para.shared.data.MapFileStore
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.data.androidHttpClient
import java.io.File
import kotlin.time.Clock

/** What the app is made of. One of each, for as long as the app runs, but for the view models. */
val appModule =
    module {
        // Not the cache folder, which Android empties when the phone is short of space: the last
        // good copy is what a commuter with no signal opens.
        single<MapFileStore> {
            FolderMapFileStore(File(androidContext().noBackupFilesDir, "published-map"))
        }
        single<LocationSource> { PhoneLocationSource(androidContext()) }
        single { androidHttpClient() }
        single { PublishedMapSource(client = get(), store = get()) }

        viewModel { PublishedMapViewModel(source = get(), clock = Clock.System) }
        viewModel { LocationViewModel(source = get()) }
        viewModel { MapCameraViewModel() }
        viewModel { ShellViewModel(savedState = get(), source = get()) }
    }
