package ph.para.shared.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ph.para.shared.domain.after
import ph.para.shared.domain.confirmedMap
import ph.para.shared.domain.isDayOver
import ph.para.shared.domain.manilaDay
import ph.para.shared.domain.turned
import ph.para.shared.domain.withDayOver
import ph.para.shared.model.UsageEvent
import ph.para.shared.model.UsageLog
import ph.para.shared.model.UsageNote
import kotlin.time.Clock
import kotlin.time.Instant

/** What an older version of the app kept is read too, and what a newer one added is left out. */
private val LogJson = Json { ignoreUnknownKeys = true }

/** The one thing looked for in counts that can't be read whole. */
@Serializable
private class KeptChoice(
    val isOff: Boolean = false,
)

/**
 * Counts a day's use, on the phone alone. It can't slow the app or stop it: each event is counted
 * off the main thread, in the order they came, and one that can't be is dropped without a word.
 *
 * @param version the app's, `0.1.0`.
 * @param scope for as long as the app runs.
 * @param mapConfirmedAt when the site last said that the phone's map is its newest.
 */
public class UsageCounter(
    private val store: UsageStore,
    private val version: String,
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val mapConfirmedAt: suspend () -> Instant?,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** One at a time, so that they are counted in order. */
    private val inOrder = dispatcher.limitedParallelism(1)
    private val changing = Mutex()
    private var log: UsageLog? = null

    /** A full phone could not keep the last turn off or on. It holds, and is tried again. */
    private var isTurnUnwritten = false
    private val choice = MutableStateFlow<Boolean?>(null)

    /** Whether the commuter shares the counts. Null until what the phone keeps has been read. */
    public val isOn: StateFlow<Boolean?> = choice.asStateFlow()

    public fun count(event: UsageEvent) {
        val today = manilaDay(clock.now())
        scope.launch(inOrder) {
            attempt {
                change {
                    // As the app is left too: after the day's end, the daily check may confirm the
                    // map anew, and how the day ended could no longer be told.
                    val isNoted = event == UsageEvent.Left || it.isDayOver(today)
                    val log = if (isNoted) it.confirmedMap(mapConfirmedAt()) else it
                    log.after(event, today, version)
                }
            }
        }
    }

    /**
     * Makes a day that is over into a note, and lets go of what is too old to send.
     *
     * @return what is kept now. Fails where the phone can't keep it, and always finds that out: a note
     *   sent by a phone that can't let go of it after would be sent again and again.
     */
    public suspend fun closeDay(): UsageLog {
        val today = manilaDay(clock.now())
        return withContext(inOrder) {
            change(isWrittenAnyway = true) {
                val log = if (it.isDayOver(today)) it.confirmedMap(mapConfirmedAt()) else it
                log.withDayOver(today)
            }
        }
    }

    /**
     * Off lets go of the day's counts and of the notes, and nothing more is counted. On begins anew.
     * Either holds for as long as the app runs, on a phone that can't keep it too, and is kept once
     * it can be.
     */
    public suspend fun turn(isOn: Boolean) {
        withContext(inOrder) { attempt { change(isTurn = true) { it.turned(isOn) } } }
    }

    /**
     * Reads what the phone keeps if it has to. What can't be read doesn't say that they are off. A
     * turn that can't be written yet does.
     */
    internal suspend fun isTurnedOff(): Boolean =
        withContext(inOrder) { attempt { change { it }.isOff }.getOrElse { log?.isOff == true } }

    /** Lets go of a note that is finished with. */
    public suspend fun settle(note: UsageNote): UsageLog =
        withContext(inOrder) { change { it.copy(unsent = it.unsent - note) } }

    /** What is not written is not counted, so that the phone never holds two accounts of a day. */
    private suspend fun change(
        isWrittenAnyway: Boolean = false,
        isTurn: Boolean = false,
        step: suspend (UsageLog) -> UsageLog,
    ): UsageLog =
        changing.withLock {
            val before = log ?: (if (isTurn) readOrStartOver() else read()).also(::hold)
            val next = step(before)
            val isChanged = next != before
            if (isTurn && isChanged) {
                isTurnUnwritten = true
                hold(next)
            }
            if (isChanged || isWrittenAnyway || isTurnUnwritten) {
                store.write(LogJson.encodeToString(next))
                isTurnUnwritten = false
                hold(next)
            }
            next
        }

    private fun hold(next: UsageLog) {
        log = next
        choice.value = !next.isOff
    }

    /**
     * For a turn, which has to hold whatever is kept. Which week was last counted is lost with what
     * can't be read, so that one may be counted twice.
     */
    private suspend fun readOrStartOver(): UsageLog =
        attempt { read() }.getOrElse {
            isTurnUnwritten = true
            UsageLog(hasOpenedBefore = true)
        }

    private suspend fun read(): UsageLog {
        val text = store.read() ?: return UsageLog()
        return try {
            LogJson.decodeFromString(text)
        } catch (_: SerializationException) {
            // Something was kept, so this is not the phone's first day.
            UsageLog(hasOpenedBefore = true, isOff = isOffIn(text))
        }
    }

    /** Counts that this version can't make sense of may still say that they were turned off. */
    private fun isOffIn(text: String): Boolean =
        try {
            LogJson.decodeFromString<KeptChoice>(text).isOff
        } catch (_: SerializationException) {
            false
        }
}
