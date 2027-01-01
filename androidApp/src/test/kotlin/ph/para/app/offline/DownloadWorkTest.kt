package ph.para.app.offline

import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.workDataOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import ph.para.app.map.MemoryOfflineMaps
import ph.para.shared.data.DownloadResult
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class DownloadWorkTest {
    private fun info(
        state: WorkInfo.State,
        output: Data = Data.EMPTY,
        progress: Data = Data.EMPTY,
        attempts: Int = 0,
        signal: NetworkType = NetworkType.UNMETERED,
    ) = WorkInfo(
        id = UUID.randomUUID(),
        state = state,
        tags = emptySet(),
        outputData = output,
        progress = progress,
        runAttemptCount = attempts,
        constraints = Constraints.Builder().setRequiredNetworkType(signal).build(),
    )

    @Test
    fun whatAndroidSaysOfTheWorkIsWhatSettingsShows() {
        assertEquals(
            DownloadState.Waiting(isOnWifiOnly = true),
            stateOf(info(WorkInfo.State.ENQUEUED)),
        )
        assertEquals(
            DownloadState.Waiting(isOnWifiOnly = false, hasStopped = true),
            stateOf(info(WorkInfo.State.ENQUEUED, attempts = 1, signal = NetworkType.CONNECTED)),
        )
        val progress = workDataOf(DONE_BYTES to 5L, TOTAL_BYTES to 79L)
        assertEquals(
            DownloadState.Running(isOnWifiOnly = true, doneBytes = 5, totalBytes = 79),
            stateOf(info(WorkInfo.State.RUNNING, progress = progress)),
        )
        assertEquals(DownloadState.None, stateOf(info(WorkInfo.State.SUCCEEDED)))
        assertEquals(DownloadState.None, stateOf(info(WorkInfo.State.CANCELLED)))
        assertEquals(
            DownloadState.Failed(DownloadFailure.NoRoom),
            stateOf(info(WorkInfo.State.FAILED, output = workDataOf(WHY to "NoRoom"))),
        )
        assertEquals(
            DownloadState.Failed(DownloadFailure.Broken),
            stateOf(info(WorkInfo.State.FAILED)),
        )
    }

    @Test
    fun onlyADownloadThatCanGoOnIsStartedAgainByItself() {
        assertEquals(Result.success(), outcomeOf(DownloadResult.Done))
        assertEquals(Result.retry(), outcomeOf(DownloadResult.Stopped()))
        val ended =
            mapOf(
                DownloadResult.NoRoom to "NoRoom",
                DownloadResult.Broken to "Broken",
                DownloadResult.NotOffered to "NotOffered",
            )
        for ((result, why) in ended) {
            assertEquals(Result.failure(workDataOf(WHY to why)), outcomeOf(result))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class) // For the test's clock.
    @Test
    fun aRefusedDownloadGoesOnOnceItsWaitIsOver() =
        runTest {
            val answers =
                ArrayDeque(
                    listOf(
                        DownloadResult.Stopped(65.seconds),
                        DownloadResult.Stopped(70.seconds),
                        DownloadResult.Done,
                    ),
                )
            assertEquals(DownloadResult.Done, patiently { answers.removeFirst() })
            assertEquals(135_000, currentTime)
            // One that broke off is for Android to start again, as the signal comes back.
            assertEquals(DownloadResult.Stopped(), patiently { DownloadResult.Stopped() })
        }

    @Test
    fun theMonthlyWorkDownloadsNoFirstMapButMendsOneThatLacksLetters() =
        runTest {
            val none = MemoryOfflineMaps(StandardTestDispatcher(testScheduler))
            none.source.load()
            assertEquals(false, isWorthRefreshing(none.source))

            val whole = MemoryOfflineMaps(StandardTestDispatcher(testScheduler))
            whole.keep("first")
            whole.source.load()
            assertEquals(true, isWorthRefreshing(whole.source))

            val newFont = setOf(listOf("New Font"))
            val lacking = MemoryOfflineMaps(StandardTestDispatcher(testScheduler), newFont)
            lacking.keep("first")
            lacking.source.load()
            assertEquals(null, lacking.source.kept.value)
            assertEquals(true, isWorthRefreshing(lacking.source))
        }
}
