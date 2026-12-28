package com.latch.btguard

import android.app.Application
import android.os.Build
import com.latch.btguard.engine.ShizukuBridge
import com.latch.btguard.util.NotificationHelper
import org.lsposed.hiddenapibypass.HiddenApiBypass

class LatchApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
        }
        NotificationHelper.createChannels(this)
        ShizukuBridge.init()
    }
}
