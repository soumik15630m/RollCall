package com.rollcall.app

import android.app.Application
import com.rollcall.app.service.DailyAlarmWorker
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class RollCallApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DailyAlarmWorker.enqueue(this)
    }
}
