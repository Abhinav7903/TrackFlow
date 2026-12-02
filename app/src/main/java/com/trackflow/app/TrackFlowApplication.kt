package com.trackflow.app

import android.app.Application
import com.trackflow.app.di.AppContainer

class TrackFlowApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}
