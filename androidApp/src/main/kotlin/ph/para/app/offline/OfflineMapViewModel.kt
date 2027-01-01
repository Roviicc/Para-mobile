package ph.para.app.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.para.shared.data.FileUnavailableException
import ph.para.shared.data.KeptOfflineMap
import ph.para.shared.data.OfflineMapSource
import ph.para.shared.data.RefusedFileException

/** What the server has to offer, once it has been asked. */
sealed interface Offer {
    data object Asking : Offer

    /** No answer. Asking again may help. */
    data object Unknown : Offer

    /** It has no offline map for this app yet. */
    data object None : Offer

    data class Map(
        val bytes: Long,
    ) : Offer
}

/**
 * The offline map, as settings shows it.
 *
 * @property kept the one on the phone, or null.
 * @property isOnWifiOnly whether a download waits for Wi-Fi.
 */
data class OfflineMapState(
    val kept: KeptOfflineMap?,
    val download: DownloadState,
    val offer: Offer,
    val isOnWifiOnly: Boolean,
)

/** Holds the offline map's settings. The download itself goes on without it. */
class OfflineMapViewModel(
    private val source: OfflineMapSource,
    private val downloads: OfflineMapDownloads,
) : ViewModel() {
    private val offer = MutableStateFlow<Offer>(Offer.Asking)

    /** On each time the app is opened, so that nobody pays for 80 MB by a tap of long ago. */
    private val isOnWifiOnly = MutableStateFlow(true)
    private var asking: Job? = null

    /** Null until what the phone holds is read. */
    val state: StateFlow<OfflineMapState?> =
        flow {
            source.load()
            emitAll(combine(source.kept, downloads.state, offer, isOnWifiOnly, ::stateOf))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /**
     * Each time the commuter's own download ends with the map on the phone. Not one that was over
     * before this is collected, nor the monthly one, which nobody asked for just then.
     */
    val finishes: Flow<Unit> =
        flow {
            var wasUnderWay = false
            downloads.state.collect { download ->
                val isOver = wasUnderWay && download == DownloadState.None
                wasUnderWay = download.isOnWifiOnly != null
                if (isOver && source.kept.value != null) emit(Unit)
            }
        }

    /** Asks what the server offers, as settings is opened or the commuter tries again. */
    fun ask() {
        if (asking?.isActive == true || offer.value is Offer.Map) return
        offer.value = Offer.Asking
        asking =
            viewModelScope.launch {
                offer.value =
                    try {
                        Offer.Map(source.offered().bytes)
                    } catch (none: FileUnavailableException) {
                        if (none.isMissing) Offer.None else Offer.Unknown
                    } catch (_: RefusedFileException) {
                        Offer.None
                    }
            }
    }

    fun download() = downloads.start(isOnWifiOnly.value)

    /** A download that is under way goes on, by the new rule. */
    fun setOnWifiOnly(isOn: Boolean) {
        isOnWifiOnly.value = isOn
        val isUnderWay = state.value?.download?.isOnWifiOnly != null
        if (isUnderWay) downloads.start(isOn)
    }

    /** Takes the map off the phone, or gives up one that is still coming, with what came of it. */
    fun remove() {
        downloads.stop()
        // To its end, also when the app is closed meanwhile: no part of a map is to be left.
        viewModelScope.launch { withContext(NonCancellable) { source.remove() } }
    }
}

private fun stateOf(
    kept: KeptOfflineMap?,
    download: DownloadState,
    offer: Offer,
    isOnWifiOnly: Boolean,
) = OfflineMapState(kept, download, offer, download.isOnWifiOnly ?: isOnWifiOnly)

/** The rule a download under way goes by. Null when none is. */
private val DownloadState.isOnWifiOnly: Boolean?
    get() =
        when (this) {
            is DownloadState.Waiting -> isOnWifiOnly
            is DownloadState.Running -> isOnWifiOnly
            DownloadState.None, is DownloadState.Failed -> null
        }
