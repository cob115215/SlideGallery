package com.example.slidegallery.data.model

/** 播放间隔，需求限定 2/3/5/10 秒 */
enum class SlideInterval(val seconds: Int) {
    SEC_2(2), SEC_3(3), SEC_5(5), SEC_10(10);

    companion object {
        fun fromSeconds(value: Int): SlideInterval =
            values().firstOrNull { it.seconds == value } ?: SEC_3
    }
}

/** 转场效果，默认淡入淡出 */
enum class SlideTransition {
    FADE, SLIDE, SCALE;

    val labelRes: Int
        get() = when (this) {
            FADE -> com.example.slidegallery.R.string.transition_fade
            SLIDE -> com.example.slidegallery.R.string.transition_slide
            SCALE -> com.example.slidegallery.R.string.transition_scale
        }
}

/**
 * 幻灯片会话设置。
 * 每次播放都会写回 DataStore，因此「上次设置」会被记住。
 */
data class SlideSettings(
    val interval: SlideInterval = SlideInterval.SEC_3,
    val transition: SlideTransition = SlideTransition.FADE,
    val loop: Boolean = true,
    /** 用户选中的本地音乐 Uri 字符串，null 表示未选择 */
    val musicUri: String? = null,
    /** 是否启用背景音乐，关闭时静音 */
    val musicEnabled: Boolean = false,
    /** 音乐音量 0f..1f */
    val musicVolume: Float = 0.8f
)
