package com.example.slidegallery.player

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * 背景音乐控制器。
 *
 * 设计要点：
 * - 无音乐时完全静音，不创建 MediaPlayer（省电、避免无谓的音频焦点抢占）
 * - 切歌采用「双 Player 交叉淡入淡出」，避免切歌时的咔哒声与静音断层
 * - 所有播放器操作都在 IO 线程，避免主线程阻塞导致幻灯片掉帧
 */
class SlideMusicController(private val context: Context) {

    private var primary: MediaPlayer? = null
    private var standby: MediaPlayer? = null
    private var currentUri: Uri? = null
    private var targetVolume = 0.8f
    private var prepared = false

    val isReady: Boolean get() = prepared && primary != null

    /** 加载并播放指定音乐。uri 为 null 时释放全部资源（即静音） */
    suspend fun play(uri: Uri?, volume: Float) {
        targetVolume = volume.coerceIn(0f, 1f)
        if (uri == null) {
            release()
            return
        }
        if (uri == currentUri && isReady) {
            setVolume(targetVolume)
            primary?.takeIf { !it.isPlaying }?.start()
            return
        }
        withContext(Dispatchers.IO) {
            val newPlayer = try {
                MediaPlayer().apply {
                    setDataSource(context, uri)
                    isLooping = true
                    setVolume(0f, 0f)
                    prepare()
                    start()
                }
            } catch (e: IOException) {
                releasePlayer(this@apply.primary)
                null
            } catch (e: IllegalStateException) {
                null
            }

            if (newPlayer == null) {
                prepared = false
                return@withContext
            }

            val old = primary
            primary = newPlayer
            currentUri = uri
            prepared = true
            fadeIn(newPlayer)
            old?.let { fadeOutAndRelease(it) }
        }
    }

    fun setVolume(volume: Float) {
        targetVolume = volume.coerceIn(0f, 1f)
        primary?.takeIf { prepared }?.setVolume(targetVolume, targetVolume)
    }

    fun pause() {
        primary?.takeIf { it.isPlaying }?.pause()
    }

    fun resume() {
        primary?.takeIf { prepared && !it.isPlaying }?.start()
    }

    fun release() {
        currentUri = null
        prepared = false
        releasePlayer(primary)
        releasePlayer(standby)
        primary = null
        standby = null
    }

    private fun releasePlayer(player: MediaPlayer?) {
        try {
            player?.stop()
        } catch (_: IllegalStateException) {
            // 尚未 start 或已 release，忽略
        }
        try {
            player?.release()
        } catch (_: Exception) {
            // ignore
        }
    }

    private fun fadeIn(player: MediaPlayer) {
        var v = 0f
        while (v < targetVolume) {
            v = (v + 0.1f).coerceAtMost(targetVolume)
            try {
                player.setVolume(v, v)
                Thread.sleep(30)
            } catch (_: InterruptedException) {
                return
            } catch (_: IllegalStateException) {
                return
            }
        }
    }

    private fun fadeOutAndRelease(player: MediaPlayer) {
        var v = targetVolume
        while (v > 0f) {
            v = (v - 0.15f).coerceAtLeast(0f)
            try {
                player.setVolume(v, v)
                Thread.sleep(25)
            } catch (_: InterruptedException) {
                break
            } catch (_: IllegalStateException) {
                break
            }
        }
        releasePlayer(player)
    }
}
