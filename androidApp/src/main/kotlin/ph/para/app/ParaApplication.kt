package ph.para.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import ph.para.app.signboard.signboardImageLoader
import ph.para.app.usage.usageModule
import ph.para.shared.data.UsageCounter
import ph.para.shared.model.UsageEvent

class ParaApplication :
    Application(),
    SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ParaApplication)
            modules(appModule, usageModule)
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        signboardImageLoader(context, client = get()) {
            get<UsageCounter>().count(UsageEvent.Refused)
        }
}
