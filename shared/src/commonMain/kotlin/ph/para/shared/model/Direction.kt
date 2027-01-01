package ph.para.shared.model

/**
 * What a route's vehicles are.
 *
 * @property code the word every published file has for it.
 */
public enum class TransportMode(
    public val code: String,
) {
    Jeepney("jeepney"),
    EJeepney("e_jeepney"),
    UvExpress("uv_express"),
    Bus("bus"),
    P2p("p2p"),
    Tricycle("tricycle"),
    Lrt("lrt"),
    Mrt("mrt"),
    Ferry("ferry"),
    Busway("busway"),
}

/** Whether an editor drew a direction, or someone checked it on the ground too. */
public enum class Confidence { Drawn, Verified }

/**
 * A named pair of ends that vehicles run between, or a loop.
 *
 * @property signboard what is painted on the windshield, when an editor was sure of it.
 * @property headHotspotId the end the jeeps are based at. Null only on a loop.
 * @property tailHotspotId the other end. Null only on a loop.
 * @property via the one place that tells apart two routes sharing both ends.
 * @property name generated from the two ends, or a loop's signboard.
 * @property routeCode the train or ferry line, `LRT-1`.
 * @property isLoop goes round one way, with no ends.
 */
public data class Route(
    val id: String,
    val signboard: String?,
    val longName: String?,
    val mode: TransportMode,
    val fareNote: String?,
    val headHotspotId: String?,
    val tailHotspotId: String?,
    val via: String?,
    val name: String,
    val routeCode: String? = null,
    val isLoop: Boolean = false,
)

/**
 * One way of riding a route.
 *
 * @property name `SM Fairview → Tala`, generated.
 * @property line its overview until its line file is read, then its full line. Null for a slot.
 * @property reversed false from head to tail, true for the way back.
 * @property metres the length of the full line. Distances and fares read this, never an overview.
 * @property signboards file names of its signboard pictures, in order.
 * @property laneSide 1 or -1, which its lane is multiplied by: the side of the road its stripe takes.
 * @property pass what its line file says of the hintuans it passes. Null until that file is read.
 */
public data class Direction(
    val id: String,
    val routeId: String,
    val name: String?,
    val originTerminal: String?,
    val destinationTerminal: String?,
    val line: Line?,
    val reversed: Boolean,
    val confidence: Confidence,
    val route: Route,
    val metres: Double? = null,
    val signboards: List<String> = emptyList(),
    val laneSide: Int = 1,
    val pass: LinePass? = null,
)
