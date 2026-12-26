package com.example

import android.app.Application
import com.example.data.WorldRepository
import com.example.data.YcpeDatabase
import com.example.engine.SoundManager

class YcpeApplication : Application() {
    lateinit var worldRepository: WorldRepository
        private set

    lateinit var soundManager: SoundManager
        private set

    override fun onCreate() {
        super.onCreate()
        val database = YcpeDatabase.getInstance(this)
        worldRepository = WorldRepository(
            worldDao = database.worldDao(),
            settingsDao = database.settingsDao()
        )
        soundManager = SoundManager()
    }
}
