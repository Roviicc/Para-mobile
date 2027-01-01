package ph.para.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ph.para.app.daily.scheduleDailyCheck
import ph.para.app.design.Stillness

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Here and not as the app starts, which is also how Android runs the check itself.
        scheduleDailyCheck(this)
        setContent {
            Stillness { ParaApp() }
        }
    }
}
