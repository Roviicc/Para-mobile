package ph.para.app

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import ph.para.app.daily.scheduleDailyCheck

class ParaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ParaApplication)
            modules(appModule)
        }
        scheduleDailyCheck(this)
    }
}
