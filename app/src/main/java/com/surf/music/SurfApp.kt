package com.surf.music

import android.app.Application
import com.surf.music.core.audio.SurfPlayerController
import com.surf.music.core.data.SurfDataContainer

class SurfApp : Application() {

    lateinit var dataContainer: SurfDataContainer
        private set

    lateinit var playerController: SurfPlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        dataContainer = SurfDataContainer(this)
        playerController = SurfPlayerController(this, dataContainer)
    }

    override fun onTerminate() {
        playerController.release()
        super.onTerminate()
    }
}
