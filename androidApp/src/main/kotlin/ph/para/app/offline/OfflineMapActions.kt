package ph.para.app.offline

/** What can be done with the offline map. */
internal class OfflineMapActions(
    val onDownload: () -> Unit,
    val onRemove: () -> Unit,
    val onAskAgain: () -> Unit,
    val onWifiOnly: (Boolean) -> Unit,
)
