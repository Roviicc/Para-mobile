package ph.para.app.map

import ph.para.app.design.ParaMotion

/** A mark starts at this share of its size. */
private const val STARTS_AT = 0.4f

/** A stop's name comes a beat after its dot. */
internal const val STOP_NAMES_WAIT_MS = 60f

/** Until the last of a trip's marks is whole. */
internal const val POPPED_MS = ParaMotion.BASE_MS + STOP_NAMES_WAIT_MS

/** How big and how clear a mark is on its way onto the map (hintuan-pin.css, end-titles.css). */
internal class Pop(
    val scale: Float,
    val opacity: Float,
) {
    companion object {
        /** @param ms since it began. Before that it is not there yet. */
        fun of(ms: Float): Pop {
            val share = ParaMotion.enter.transform((ms / ParaMotion.BASE_MS).coerceIn(0f, 1f))
            return Pop(scale = STARTS_AT + (1 - STARTS_AT) * share, opacity = share)
        }
    }
}
