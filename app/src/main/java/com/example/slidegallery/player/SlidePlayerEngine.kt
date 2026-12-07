package com.example.slidegallery.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 播放器对外暴露的运行时状态 */
data class SlidePlayerState(
    val currentIndex: Int = 0,
    val isPlaying: Boolean = true,
    val isFinished: Boolean = false,
    /** 当前这张已经播过的毫秒数，用于进度条 */
    val elapsedMs: Long = 0L,
    val intervalMs: Long = 3000L,
    val totalCount: Int = 0
) {
    /** 0f..1f，当前照片的播放进度 */
    val progress: Float
        get() = if (intervalMs <= 0L) 0f
        else (elapsedMs.toFloat() / intervalMs).coerceIn(0f, 1f)
}

/**
 * 幻灯片播放引擎。
 *
 * 职责边界：只负责「播到哪一张、什么时候翻、进度多少」，
 * 不持有任何 Compose / Context 引用，因此可以在单元测试里直接驱动。
 *
 * 关键行为：
 * - 自动按 interval 推进；非循环模式到末张后停止并置 isFinished
 * - 任何手动跳转（next/prev/jumpTo）都会重置计时，符合需求
 * - 进度以 50ms 粒度推进，保证进度条平滑且暂停时位置准确
 */
class SlidePlayerEngine(
    private val scope: CoroutineScope,
    private val totalCount: () -> Int,
    private val loop: () -> Boolean,
    private val intervalMs: () -> Long
) {
    private val _state = MutableStateFlow(SlidePlayerState())
    val state: StateFlow<SlidePlayerState> = _state.asStateFlow()

    private var tickJob: Job? = null

    private companion object {
        const val TICK_MS = 50L
    }

    fun start(startIndex: Int = 0) {
        val size = totalCount()
        if (size <= 0) {
            _state.value = SlidePlayerState(totalCount = 0, isPlaying = false)
            return
        }
        _state.value = SlidePlayerState(
            currentIndex = startIndex.coerceIn(0, size - 1),
            isPlaying = true,
            intervalMs = intervalMs(),
            totalCount = size
        )
        schedule()
    }

    /** 暂停：保留 elapsed，恢复后接着走完这张的剩余时间 */
    fun pause() {
        if (_state.value.isFinished) return
        tickJob?.cancel()
        tickJob = null
        _state.update { it.copy(isPlaying = false) }
    }

    fun resume() {
        val s = _state.value
        if (s.isFinished || s.totalCount <= 0) return
        if (s.isPlaying) return
        _state.update { it.copy(isPlaying = true) }
        schedule()
    }

    fun toggle() {
        if (_state.value.isPlaying) pause() else resume()
    }

    fun next() {
        val s = _state.value
        if (s.totalCount <= 0) return
        val reachedEnd = s.currentIndex >= s.totalCount - 1
        if (reachedEnd && !loop()) {
            tickJob?.cancel()
            _state.update { it.copy(isPlaying = false, isFinished = true, elapsedMs = 0L) }
            return
        }
        val target = if (reachedEnd) 0 else s.currentIndex + 1
        jumpTo(target)
    }

    fun prev() {
        val s = _state.value
        if (s.totalCount <= 0) return
        val target = when {
            s.currentIndex > 0 -> s.currentIndex - 1
            loop() -> s.totalCount - 1
            else -> 0
        }
        jumpTo(target)
    }

    /** 手动跳转：重置计时后重新开始倒计时 */
    fun jumpTo(index: Int) {
        val size = totalCount()
        if (size <= 0) return
        tickJob?.cancel()
        val wasPlaying = _state.value.isPlaying
        _state.update {
            it.copy(
                currentIndex = index.coerceIn(0, size - 1),
                elapsedMs = 0L,
                isFinished = false,
                intervalMs = intervalMs(),
                totalCount = size,
                isPlaying = wasPlaying
            )
        }
        if (wasPlaying) schedule()
    }

    /** 间隔/循环等设置变化时调用，立即按新间隔重排 */
    fun applySettingsChange() {
        tickJob?.cancel()
        _state.update { it.copy(intervalMs = intervalMs()) }
        if (_state.value.isPlaying) schedule()
    }

    private fun schedule() {
        tickJob?.cancel()
        tickJob = scope.launch {
            var elapsed = _state.value.elapsedMs
            while (true) {
                delay(TICK_MS)
                elapsed += TICK_MS
                val limit = intervalMs()
                if (elapsed >= limit) {
                    // 到点：先归零再翻页，避免进度条闪一下满格
                    _state.update { it.copy(elapsedMs = 0L) }
                    elapsed = 0L
                    advance()
                    if (!_state.value.isPlaying) return@launch
                } else {
                    _state.update { it.copy(elapsedMs = elapsed, intervalMs = limit) }
                }
            }
        }
    }

    private fun advance() {
        val s = _state.value
        val reachedEnd = s.currentIndex >= s.totalCount - 1
        if (reachedEnd && !loop()) {
            tickJob?.cancel()
            tickJob = null
            _state.update { it.copy(isPlaying = false, isFinished = true, elapsedMs = 0L) }
            return
        }
        _state.update {
            it.copy(currentIndex = if (reachedEnd) 0 else it.currentIndex + 1)
        }
    }

    fun release() {
        tickJob?.cancel()
        tickJob = null
    }
}
