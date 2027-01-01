package ph.para.app

import android.content.ComponentName
import androidx.activity.ComponentActivity
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * Lets Android know of the empty activity that Compose's tests draw in. Compose's own way is a line
 * in the app's manifest, which every debug build would carry. Order it before the Compose rule.
 */
class EmptyActivity : ExternalResource() {
    override fun before() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager)
            .addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    }
}
