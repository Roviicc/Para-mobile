package ph.para.app.locator

import android.os.SystemClock
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import ph.para.app.R
import ph.para.app.design.CssEasings
import ph.para.app.design.LocalIsStill
import kotlin.random.Random

/** How often it may think of another face. */
private const val THINKS_EVERY_MS = 1_000L

/** One face turns into another over this long, and its eyes to what they look at. */
private const val MORPH_MS = 250

/**
 * The commuter on the map: Para's dot, which breathes, looks about and has its moods, as on the
 * website (locator.css). With no animations it wears each face and holds it. A soft beam goes out of
 * it the way the phone faces, and its eyes look there too while nothing was just picked.
 *
 * @param isFollowed the map is kept on them.
 * @param isSpent the routes near are worked out from elsewhere, and the dot lies still and grey.
 * @param pokes how often it was tapped.
 * @param heading which way the phone faces, in degrees clockwise from north. Null draws no beam.
 * @param place where it is now, read as it is drawn. Null while that is not known.
 */
@Composable
internal fun LocatorDot(
    commuter: Commuter,
    isFollowed: Boolean,
    isSpent: Boolean,
    pokes: Int,
    pick: Pick,
    heading: Float?,
    place: () -> DotPlace?,
    onPoke: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isStill = LocalIsStill.current
    val name = stringResource(R.string.locator_dot)
    val ring = remember { dotRing() }
    val beam = remember { beamPicture() }
    val ms by rememberRunningMs(isRunning = !isStill && !isSpent)
    val life = rememberLife(commuter, isFollowed, touches = commuter.asks + pokes)
    val face by rememberFace(life)
    val gaze =
        rememberGaze(commuter, pick)
            ?: heading?.let { gazeAlong(Math.toRadians(it.toDouble())) }
    val look by animateOffsetAsState(
        targetValue = gaze ?: Offset.Zero,
        animationSpec = tween(MORPH_MS, easing = CssEasings.easeOut),
        label = "look",
    )
    val worn = remember { Worn(face) }
    // Read unseen, or the dot would be composed again with every frame.
    val now = Snapshot.withoutReadObservation { ms }
    worn.wear(face, life.lastTapAt, now, isLooking = gaze != null)
    Canvas(
        modifier
            .size(DOT_ROOM)
            .graphicsLayer {
                val middle = place()?.middle
                // Out of sight until the map can say where.
                alpha = if (middle == null) 0f else 1f
                translationX = (middle?.x ?: 0f) - size.width / 2
                translationY = (middle?.y ?: 0f) - size.height / 2
            }.semantics {
                contentDescription = name
                role = Role.Button
                onClick {
                    onPoke()
                    true
                }
            },
    ) {
        val at = place() ?: return@Canvas
        scale(at.scale, at.scale * at.flat) {
            rotate(-at.degrees) {
                heading?.let { drawBeam(beam, it, isSpent) }
                when {
                    isSpent -> drawSpentDot(ring)
                    isStill -> drawDot(ring, Body(), face.stillEyes(gaze != null), look)
                    else -> drawDot(ring, worn.bodyAt(ms), worn.eyesAt(ms), look)
                }
            }
        }
    }
}

/** The face that is on, and the look it came from. */
private class Worn(
    private var face: DotFace,
) {
    private var tapAt: Long? = null
    private var isLooking = false

    /** When it began to act, and when its eyes began to turn into these, on the dot's clock. */
    private var actsFrom = 0f
    private var morphsFrom = 0f
    private var before: Eyes? = null

    /** @param tapAt another tap has the same face act again. */
    fun wear(
        face: DotFace,
        tapAt: Long?,
        ms: Float,
        isLooking: Boolean,
    ) {
        val isAnother = face != this.face
        if (isAnother || isLooking != this.isLooking) {
            before = eyesAt(ms)
            morphsFrom = ms
        }
        if (isAnother || tapAt != this.tapAt) actsFrom = ms
        this.face = face
        this.tapAt = tapAt
        this.isLooking = isLooking
    }

    fun bodyAt(ms: Float): Body = face.bodyAt(ms, wornMs = ms - actsFrom)

    fun eyesAt(ms: Float): Eyes {
        val now = face.eyesAt(ms, isLooking)
        val share = ((ms - morphsFrom) / MORPH_MS).coerceIn(0f, 1f)
        return before?.takeIf { share < 1 }?.towards(now, CssEasings.easeOut.transform(share))
            ?: now
    }
}

@Composable
private fun rememberLife(
    commuter: Commuter,
    isFollowed: Boolean,
    touches: Int,
): DotLife {
    var life by remember { mutableStateOf(DotLife()) }
    var seen by remember { mutableStateOf(touches) }
    var hasCome by remember { mutableStateOf(false) }
    LaunchedEffect(touches) {
        // Each counts, however many came at once.
        repeat(touches - seen) {
            life = life.tapped(SystemClock.uptimeMillis(), Random.nextFloat())
        }
        seen = touches
    }
    LaunchedEffect(isFollowed) {
        if (isFollowed || !hasCome) life = life.arrived(SystemClock.uptimeMillis())
        hasCome = true
    }
    LaunchedEffect(commuter.speedMps) {
        life = life.moving(commuter.speedMps, SystemClock.uptimeMillis())
    }
    return life
}

@Composable
private fun rememberFace(life: DotLife) =
    produceState(DotFace.Glance, life) {
        while (true) {
            value = life.faceAt(SystemClock.uptimeMillis())
            delay(THINKS_EVERY_MS)
        }
    }

/** Toward what was just picked, for a while. Null when it looks about by itself. */
@Composable
private fun rememberGaze(
    commuter: Commuter,
    pick: Pick,
): Offset? {
    val trail = remember { PickTrail(pick.key) }
    val at by rememberUpdatedState(commuter.where.at)
    val picked by rememberUpdatedState(pick)
    var gaze by remember { mutableStateOf<Offset?>(null) }
    var picks by remember { mutableIntStateOf(0) }
    LaunchedEffect(pick.key) {
        if (trail.isPick(pick.key)) {
            gaze = nearestOn(picked.lines, at)?.let { gazeToward(at, it) }
            picks++
        }
    }
    // Its time runs on whatever is closed meanwhile.
    LaunchedEffect(picks) {
        delay(GAZE_MS)
        gaze = null
    }
    return gaze
}
