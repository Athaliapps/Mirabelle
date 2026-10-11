package com.mirabelle.app

import android.app.Application
import com.mirabelle.app.auth.AuthCredentialStore
import com.mirabelle.app.di.allModules
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class MirabelleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthCredentialStore.initialize(this)
        initializeAndroidAuth()
        com.mirabelle.app.auth.initializeAndroidImageLoader(this)
        startKoin {
            androidContext(this@MirabelleApplication)
            modules(allModules)
        }
    }
}
