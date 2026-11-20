package org.totschnig.myexpenses

import kotlinx.coroutines.Dispatchers
import org.totschnig.myexpenses.di.AppComponent
import org.totschnig.myexpenses.di.AppModule
import org.totschnig.myexpenses.di.ConfigurationModule
import org.totschnig.myexpenses.di.CoroutineModule
import org.totschnig.myexpenses.di.CrashHandlerModule
import org.totschnig.myexpenses.di.DaggerAppComponent
import org.totschnig.myexpenses.di.NoOpTracker
import org.totschnig.myexpenses.di.UiModule
import org.totschnig.myexpenses.preference.PrefHandler
import org.totschnig.myexpenses.ui.IDiscoveryHelper
import org.totschnig.myexpenses.util.config.Configurator
import org.totschnig.myexpenses.util.crashreporting.CrashHandler

//Used by Robolectric
class TestMyApplication : MyApplication() {
    override fun buildAppComponent(): AppComponent {
        return DaggerAppComponent.builder()
            .applicationContext(this)
            .uiModule(object : UiModule() {
                override fun provideDiscoveryHelper(prefHandler: PrefHandler) =
                    IDiscoveryHelper.NO_OP
            })
            .crashHandlerModule(object: CrashHandlerModule() {
                override fun providesCrashHandler(prefHandler: PrefHandler) = CrashHandler.NO_OP
            })
            .appmodule(object : AppModule() {
                override fun provideTracker() = NoOpTracker
            })
            .coroutineModule(object: CoroutineModule() {
                override fun provideCoroutineDispatcher() = Dispatchers.Main.immediate
            })
            .configurationModule(object : ConfigurationModule() {
                override fun providesConfigurator(prefHandler: PrefHandler) = Configurator.NO_OP
            })
            .build()
    }
}
