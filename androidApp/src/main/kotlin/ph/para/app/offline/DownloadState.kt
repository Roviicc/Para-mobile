package ph.para.app.offline

import ph.para.shared.data.DownloadResult

/** Why a download ended with no map. Asking again by itself would not help. */
enum class DownloadFailure {
    /** The server has no offline map for this app. */
    NotOffered,

    /** The phone hasn't the room. */
    NoRoom,

    /** It came whole and was not what the server promised. */
    Broken,
    ;

    companion object {
        fun of(result: DownloadResult): DownloadFailure? =
            when (result) {
                DownloadResult.NotOffered -> NotOffered
                DownloadResult.NoRoom -> NoRoom
                DownloadResult.Broken -> Broken
                DownloadResult.Done, is DownloadResult.Stopped -> null
            }
    }
}

/** The commuter's own download, as Android has it. */
sealed interface DownloadState {
    /** None was asked for, or it is over. */
    data object None : DownloadState

    /**
     * Asked for, and not running: it waits for a signal, or for Wi-Fi.
     *
     * @property isOnWifiOnly whether any other signal is no use to it.
     * @property hasStopped it ran and broke off, and goes on by itself in a while.
     */
    data class Waiting(
        val isOnWifiOnly: Boolean,
        val hasStopped: Boolean = false,
    ) : DownloadState

    /** @property totalBytes nought until the server has said how large it is. */
    data class Running(
        val isOnWifiOnly: Boolean,
        val doneBytes: Long,
        val totalBytes: Long,
    ) : DownloadState

    data class Failed(
        val why: DownloadFailure,
    ) : DownloadState
}
