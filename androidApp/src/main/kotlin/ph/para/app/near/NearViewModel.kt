package ph.para.app.near

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ph.para.app.published.TodaysFares
import ph.para.app.usage.NoneNearWatch
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.NearRouteCard
import ph.para.shared.domain.NearbyFrom
import ph.para.shared.domain.NearbyPoint
import ph.para.shared.domain.RoutesNear
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.hasMovedEnough
import ph.para.shared.domain.hasMovedMapNow
import ph.para.shared.domain.nearRouteCard
import ph.para.shared.domain.nearbyFrom
import ph.para.shared.domain.nearbyPoint
import ph.para.shared.domain.passesModePicks
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap

/**
 * The routes that can be caught near a point.
 *
 * @property isFromMiddle near the middle of the map in sight, and not the commuter.
 * @property at the point they are near. It may be the commuter's.
 * @property turn goes up each time they are worked out anew, for a list to start from its top.
 */
data class NearRoutes(
    val cards: List<NearRouteCard> = emptyList(),
    val isFromMiddle: Boolean = false,
    val turn: Int = 0,
    val at: LngLat? = null,
) {
    /** Without the point or the routes, which tell where it is, so that no log carries them. */
    override fun toString(): String = "NearRoutes(${cards.size} cards)"
}

/** What the point is worked out from. Kept in memory only, and in no text a log could carry. */
private class Whereabouts(
    val commuterAt: LngLat? = null,
    val isOnCommuter: Boolean = false,
    val hasMovedMap: Boolean = false,
    val middleAt: LngLat? = null,
) {
    val from: NearbyFrom? = nearbyFrom(commuterAt != null, isOnCommuter, hasMovedMap)

    fun point(): NearbyPoint = nearbyPoint(from, commuterAt, middleAt)
}

/** All that the routes near a point are worked out from. */
private class Question(
    val routes: RoutesNear,
    val fares: TodaysFares,
    val picks: Set<ModePick>,
    val point: NearbyPoint,
) {
    /** Every route round the commuter, and not those the filter leaves or round the map's middle. */
    val isAllRoundCommuter: Boolean
        get() = point.from == NearbyFrom.Commuter && picks.isEmpty()
}

/** Holds the routes near the commuter, or near the middle of the map once they have moved it. */
@OptIn(ExperimentalCoroutinesApi::class)
class NearViewModel(
    private val noneNear: NoneNearWatch,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val map = MutableStateFlow<PublishedMap?>(null)
    private val fares = MutableStateFlow<TodaysFares?>(null)
    private val picks = MutableStateFlow(emptySet<ModePick>())
    private var turn = 0
    private val whereabouts = MutableStateFlow(Whereabouts())

    val near: StateFlow<NearRoutes> =
        combine(
            map.filterNotNull().map(::RoutesNear),
            fares.filterNotNull(),
            picks,
            whereabouts.map { it.point() }.distinctUntilChanged { old, new ->
                old.from == new.from && !hasMovedEnough(old.at, new.at)
            },
            ::Question,
        ).mapLatest { asked -> asked to nearRoutes(asked) }
            .flowOn(dispatcher)
            .onEach { (asked, near) ->
                when {
                    asked.point.at == null -> noneNear.onPlaceLost()
                    asked.isAllRoundCommuter -> noneNear.onList(near.cards.isEmpty())
                }
            }.map { (_, near) -> near }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), NearRoutes())

    /**
     * Whether the routes will be those near the middle, from the moment a finger moves the map. The
     * list itself waits until the map rests.
     */
    val isFromMiddle: StateFlow<Boolean> =
        whereabouts
            .map { it.from == NearbyFrom.Middle }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    /** @param fares null until they are read. The routes wait for them. */
    fun show(
        map: PublishedMap?,
        fares: TodaysFares?,
        picks: Set<ModePick>,
    ) {
        this.map.value = map
        this.fares.value = fares
        this.picks.value = picks
    }

    /** @param isFollowing the map is kept on the commuter. */
    fun onCommuter(
        at: LngLat?,
        isFollowing: Boolean,
    ) = whereabouts.update { last ->
        // Asked where they are and not found yet, they are nowhere the map could be on.
        val isOnCommuter = isFollowing && at != null
        Whereabouts(
            commuterAt = at,
            isOnCommuter = isOnCommuter,
            hasMovedMap = hasMovedMapNow(last.isOnCommuter, isOnCommuter, last.hasMovedMap),
            middleAt = last.middleAt.takeUnless { isOnCommuter },
        )
    }

    /** The last middle holds until the map rests, so the list stays under a moving finger. */
    fun onMapMoveByHand() =
        whereabouts.update { last ->
            Whereabouts(
                commuterAt = last.commuterAt,
                isOnCommuter = false,
                hasMovedMap = true,
                middleAt = last.middleAt,
            )
        }

    /** Where the map rests counts only once the commuter has moved it there. */
    fun onMapRest(middle: LngLat) =
        whereabouts.update { last ->
            Whereabouts(
                commuterAt = last.commuterAt,
                isOnCommuter = last.isOnCommuter,
                hasMovedMap = last.hasMovedMap,
                middleAt = if (last.hasMovedMap) middle else last.middleAt,
            )
        }

    private fun nearRoutes(asked: Question): NearRoutes {
        val point = asked.point
        val at = point.at ?: return NearRoutes()
        val (fares, date) = asked.fares
        val isFromMiddle = point.from == NearbyFrom.Middle
        val way = compassWay(near = at.takeUnless { isFromMiddle })
        return NearRoutes(
            cards =
                asked.routes
                    .at(at, isKept = { passesModePicks(it, asked.picks) }, way)
                    .map { nearRouteCard(it, fares, date) },
            isFromMiddle = isFromMiddle,
            turn = ++turn,
            at = at,
        )
    }
}
