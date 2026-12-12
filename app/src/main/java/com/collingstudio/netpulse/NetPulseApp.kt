package com.collingstudio.netpulse

import android.app.Application
import com.collingstudio.netpulse.service.NotificationHelper

class NetPulseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifications.createChannels()
    }
}
