package ph.para.app.design

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/*
 * What the hand can feel. They are Android's own effects, so each phone makes them as it can, and
 * none are felt with its touch feedback turned off. Taps on the map have none: they come all the
 * time, and show their answer.
 */

/** The lightest there is, for a sheet that reaches its lowest or its full height. */
internal fun View.tick() {
    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

/** Something worked that the commuter waited for. Older phones have no effect that says so. */
internal fun View.confirm() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    performHapticFeedback(HapticFeedbackConstants.CONFIRM)
}
