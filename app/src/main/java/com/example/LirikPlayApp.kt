package com.example

import android.app.Application
import com.example.data.local.LirikPlayDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.remote.LrcLibApi
import com.example.data.repository.LyricsRepository
import com.example.data.repository.MusicRepository
import com.example.player.EqualizerManager
import com.example.player.PlaybackController

class LirikPlayApp : Application() {

    val database: LirikPlayDatabase by lazy { LirikPlayDatabase.getInstance(this) }
    val userPreferencesStore: UserPreferencesStore by lazy { UserPreferencesStore(applicationContext) }
    val lrcLibApi: LrcLibApi by lazy { LrcLibApi.create() }
    val musicRepository: MusicRepository by lazy {
        MusicRepository(applicationContext, database.lirikPlayDao())
    }
    val lyricsRepository: LyricsRepository by lazy {
        LyricsRepository(applicationContext, database.lirikPlayDao(), lrcLibApi)
    }
    val equalizerManager: EqualizerManager by lazy { EqualizerManager() }
    val playbackController: PlaybackController by lazy {
        PlaybackController(applicationContext)
    }
}
