package com.raellacerda.developer.cotapass

import android.app.Application
import com.cotapass.core.di.initKoinAndroid

class CotaPassApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoinAndroid(this)
    }
}
