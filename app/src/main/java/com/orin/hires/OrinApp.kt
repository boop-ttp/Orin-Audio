package com.orin.hires

import android.app.Application
import com.orin.hires.data.OrinRepository

class OrinApp : Application() {
    lateinit var repository: OrinRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = OrinRepository(applicationContext)
    }
}
