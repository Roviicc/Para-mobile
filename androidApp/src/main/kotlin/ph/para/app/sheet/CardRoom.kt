package ph.para.app.sheet

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp

/** What a card is given to lay itself out with. */
internal class CardRoom(
    /** What a list ends with, so that its last row can be scrolled clear of everything. */
    val listEnd: PaddingValues,
    /** The tallest it may be. */
    val atMost: Dp,
)
