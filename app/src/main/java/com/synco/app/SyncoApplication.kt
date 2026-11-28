package com.synco.app

import android.app.Application
import com.synco.app.data.Settings
import com.synco.app.net.RemoteClient

class SyncoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        RemoteClient.init(this, settings)
    }

    companion object {
        lateinit var settings: Settings
            private set
    }
}
