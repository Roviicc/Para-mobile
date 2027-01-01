package ph.para.app.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember

/** Where the lists were left that stay under what is opened from them. */
@Stable
internal class CardLists(
    val near: LazyListState,
    val found: LazyListState,
)

@Composable
internal fun rememberCardLists(): CardLists {
    val near = rememberLazyListState()
    val found = rememberLazyListState()
    return remember(near, found) { CardLists(near, found) }
}
