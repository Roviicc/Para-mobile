package ph.para.shared.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/** A day in Manila, `YYYY-MM-DD`. An earlier one is less than a later one. */
@JvmInline
@Serializable
public value class ManilaDay(
    public val date: String,
) : Comparable<ManilaDay> {
    override fun compareTo(other: ManilaDay): Int = date.compareTo(other.date)
}

/** Within how many seconds of the app's start the streets and the routes were both drawn. */
@Serializable
public enum class MapLoad {
    @SerialName("2")
    Within2,

    @SerialName("4")
    Within4,

    @SerialName("8")
    Within8,

    @SerialName("15")
    Within15,

    @SerialName("30")
    Within30,

    /** Not by 30 seconds, or not before the commuter left after waiting a while. */
    @SerialName("none")
    NotDrawn,
}

/** The furthest a phone got on its first day with Para. */
@Serializable
public enum class FirstDay {
    @SerialName("none")
    Nothing,

    /** A list of routes, but no trip. */
    @SerialName("routes")
    Routes,

    @SerialName("trip")
    Trip,
}

/**
 * What one phone did in one day, as it is sent to Para: the whole of what leaves the phone. Para's
 * ADR 0024 says what it may hold. Every field is a number with a ceiling, a date, the app's version
 * or a value from a fixed list, so that none can hold a place, a route, a word or an ID.
 *
 * Para's `src/shared/lib/usage-note-schema.ts` checks it, and refuses what is not in it. A version
 * of the app in a store sends its shape for months, so a field is only ever added, never changed.
 *
 * @property refused how often Para's servers answered that they are asked too much.
 * @property mapLoad null when it was not timed.
 * @property isStale the day ended with the map unchecked for more than two weeks.
 * @property isWeekFirst the phone's first day with the app open this week.
 * @property firstDay null on every day but the phone's first.
 */
@OptIn(ExperimentalSerializationApi::class) // For EncodeDefault: the two that never vary are sent.
@Serializable
public data class UsageNote(
    val day: ManilaDay,
    val version: String,
    val opens: Int,
    val opensOffline: Int,
    val trips: Int,
    val tripsShort: Int,
    val searches: Int,
    val searchesNone: Int,
    val nearEmpty: Int,
    val refused: Int,
    val isStale: Boolean,
    val isWeekFirst: Boolean,
    val mapLoad: MapLoad? = null,
    val firstDay: FirstDay? = null,
    @EncodeDefault val schema: Int = 1,
    @EncodeDefault val source: String = "android",
)
