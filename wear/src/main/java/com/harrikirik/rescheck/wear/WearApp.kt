package com.harrikirik.rescheck.wear

import android.app.Application
import timber.log.Timber

class WearApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }
}
