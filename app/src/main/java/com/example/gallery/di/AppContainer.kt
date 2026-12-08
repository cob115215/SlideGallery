package com.example.origin.gallery.di

import android.content.Context
import com.example.origin.gallery.data.media.AndroidMediaRepository
import com.example.origin.gallery.data.settings.DataStoreSettingsRepository
import com.example.origin.gallery.domain.repository.MediaRepository
import com.example.origin.gallery.domain.repository.SettingsRepository
import com.example.origin.gallery.player.AudioPlaybackController
import com.example.origin.gallery.player.SilentAudioPlaybackController

class AppContainer(context: Context) {
    val mediaRepository: MediaRepository = AndroidMediaRepository(context.applicationContext)
    val settingsRepository: DataStoreSettingsRepository = DataStoreSettingsRepository(context.applicationContext)
    val audioController: AudioPlaybackController = SilentAudioPlaybackController()
}
