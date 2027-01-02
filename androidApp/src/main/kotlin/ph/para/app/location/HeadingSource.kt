package ph.para.app.location

import kotlinx.coroutines.flow.Flow

/** Which way the phone faces. What it gives stays on the phone: it goes in no request and no log. */
interface HeadingSource {
    /**
     * Degrees clockwise from north, from the phone's own compass alone. It reads for as long as this
     * is collected, and no longer. A phone with no compass never says anything.
     */
    fun headings(): Flow<Float>
}
