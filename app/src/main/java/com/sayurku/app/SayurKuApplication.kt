package com.sayurku.app

import android.app.Application
import com.sayurku.app.data.database.SayurDatabase

class SayurKuApplication : Application() {
    val database: SayurDatabase by lazy {
        SayurDatabase.getInstance(this)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: SayurKuApplication
            private set
    }
}
