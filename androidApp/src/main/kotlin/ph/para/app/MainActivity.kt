package ph.para.app

import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.koin.android.ext.android.inject
import ph.para.app.daily.scheduleDailyCheck
import ph.para.app.design.Stillness
import ph.para.app.usage.AppFront
import ph.para.app.usage.SendsNotes
import ph.para.app.usage.sinceBoot
import ph.para.shared.data.UsageCounter
import ph.para.shared.model.UsageEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val LEFT_AT = "left-at"

class MainActivity : ComponentActivity() {
    private val front: AppFront by inject()
    private val counter: UsageCounter by inject()
    private val notes: SendsNotes by inject()

    /** When the app was left, where Android has ended it since and now puts it back. */
    private var leftBefore: Duration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark icons whatever the phone's theme: a sheet at the top is white behind them, and the map light.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        leftBefore =
            savedInstanceState?.takeIf { it.containsKey(LEFT_AT) }?.getLong(LEFT_AT)?.milliseconds
        // Here and not as the app starts, which is also how Android runs the check itself.
        scheduleDailyCheck(this)
        setContent {
            Stillness { ParaApp() }
        }
    }

    override fun onStart() {
        // First, as what starts with the app is a part of the open.
        front.onStart(leftBefore)
        notes.plan()
        super.onStart()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        front.onStop()
        // A day may have begun since the app came to the front.
        notes.plan()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Android's own to hold until it puts the app back. The usage counts keep no time.
        outState.putLong(LEFT_AT, sinceBoot().inWholeMilliseconds)
    }

    /** Not onUserInteraction, which pressing Home to leave is too. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) counter.count(UsageEvent.Used)
        return super.dispatchTouchEvent(event)
    }
}
