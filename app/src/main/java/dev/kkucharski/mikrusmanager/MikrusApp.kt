package dev.kkucharski.mikrusmanager

import android.app.Application
import dev.kkucharski.mikrusmanager.di.AppContainer

class MikrusApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
