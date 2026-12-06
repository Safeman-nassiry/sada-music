package com.sadamusic.player

import android.app.Application
import com.sadamusic.player.audio.SadaPlaybackController
import com.sadamusic.player.data.ArtworkLoader
import com.sadamusic.player.data.LocalStore
import com.sadamusic.player.data.MusicLibraryRepository

class SadaApplication : Application() {
    lateinit var localStore: LocalStore
        private set
    lateinit var libraryRepository: MusicLibraryRepository
        private set
    lateinit var artworkLoader: ArtworkLoader
        private set
    lateinit var playbackController: SadaPlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        localStore = LocalStore(this)
        libraryRepository = MusicLibraryRepository(this)
        artworkLoader = ArtworkLoader(this)
        playbackController = SadaPlaybackController(
            context = this,
            store = localStore,
            artworkLoader = artworkLoader
        )
    }
}
