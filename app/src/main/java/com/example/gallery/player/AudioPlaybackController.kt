package com.example.origin.gallery.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioState(val supported: Boolean = false, val playing: Boolean = false, val muted: Boolean = true)

interface AudioPlaybackController {
    val state: StateFlow<AudioState>
}

class SilentAudioPlaybackController : AudioPlaybackController {
    override val state: StateFlow<AudioState> = MutableStateFlow(AudioState()).asStateFlow()
}
