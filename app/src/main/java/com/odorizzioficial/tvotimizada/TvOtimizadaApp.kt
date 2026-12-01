package com.odorizzioficial.tvotimizada

import android.app.Application
import com.odorizzioficial.tvotimizada.data.AppForeground

class TvOtimizadaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(AppForeground.callbacks)
    }
}
