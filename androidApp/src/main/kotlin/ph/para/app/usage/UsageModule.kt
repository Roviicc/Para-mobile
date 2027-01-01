package ph.para.app.usage

import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope
import org.koin.dsl.module
import ph.para.app.BuildConfig
import ph.para.shared.data.FileUsageStore
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.data.UsageCounter
import ph.para.shared.data.UsageNoteSender
import ph.para.shared.data.UsageSending
import ph.para.shared.data.UsageStore
import ph.para.shared.domain.manilaDay
import ph.para.shared.model.UsageEvent
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** What counts a day's use. What is kept and sent of it: `UsageLog` and `UsageNote`, in the core. */
val usageModule =
    module {
        // For as long as the app runs. What is watched is on the main thread.
        single { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
        single<UsageStore> {
            FileUsageStore(File(androidContext().noBackupFilesDir, "usage/counts.json"))
        }
        single {
            val map = get<PublishedMapSource>()
            UsageCounter(
                store = get(),
                version = BuildConfig.VERSION_NAME,
                scope = get(),
                clock = Clock.System,
                mapConfirmedAt = map::confirmedAt,
            )
        }
        single {
            val startedAt = Process.getStartElapsedRealtime().milliseconds
            MapLoadWatch(counting(), get(), startedAt, ::sinceBoot)
        }
        single {
            AppFront(
                counting(),
                get(),
                ::sinceBoot,
                today = { manilaDay(Clock.System.now()) },
            )
        }
        single { TripWatch(counting(), get(), get<AppFront>().isInFront) }
        single { RouteListWatch(counting(), get(), get<AppFront>().isInFront) }
        single { NoneNearWatch(counting(), get(), get()) }
        factory { SearchWatch(counting()) }
        single {
            SendsNotes(
                WorkManagerNoteWork(androidContext()),
                sending = countsAddress?.let { sendingTo(it) },
                scope = get(),
            )
        }
        single { UsageSwitch(counter = get(), notes = get(), scope = get()) }
    }

/** A debug build sends nothing unless it was built with an address to try (README.md). */
private val countsAddress: String? =
    if (BuildConfig.DEBUG) BuildConfig.TRY_COUNTS_AT.ifEmpty { null } else UsageNoteSender.ADDRESS

private fun Scope.sendingTo(url: String) =
    UsageSending(get(), UsageNoteSender(client = get(), url), Clock.System)

/** Goes on while the phone sleeps, which the clock that waits are measured by does not. */
internal fun sinceBoot(): Duration = SystemClock.elapsedRealtime().milliseconds

/** Found only once something happens, as the map's source both tells the counter and is asked by it. */
internal fun Scope.counting(): (UsageEvent) -> Unit = { get<UsageCounter>().count(it) }

/** For whoever asks Para's servers for something. */
internal fun Scope.countingRefusals(): () -> Unit =
    {
        get<UsageCounter>().count(UsageEvent.Refused)
    }
