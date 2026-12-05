package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.example.data.local.FreeVideoDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.MediaDiscoveryScanner
import com.example.data.repository.MediaRepository
import com.example.player.PlayerController
import com.example.security.VaultCryptoManager

class FreeVideoApplication : Application(), ImageLoaderFactory {

    lateinit var database: FreeVideoDatabase
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var vaultCryptoManager: VaultCryptoManager
        private set
    lateinit var mediaRepository: MediaRepository
        private set
    lateinit var playerController: PlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        database = FreeVideoDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        vaultCryptoManager = VaultCryptoManager(this)
        val scanner = MediaDiscoveryScanner(this)
        mediaRepository = MediaRepository(this, database, scanner, vaultCryptoManager)
        playerController = PlayerController(this, mediaRepository, preferencesRepository)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
