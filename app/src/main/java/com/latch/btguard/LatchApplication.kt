package com.latch.btguard

import android.app.Application
import com.latch.btguard.util.NotificationHelper

class LatchApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }
}
