package com.example.slidegallery.data.model

import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 本地照片的轻量视图模型。
 * 只保留幻灯片与网格展示必需的字段，避免把整个 Cursor 行带进 Compose 层。
 */
data class Photo(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val dateTaken: Long,
    val width: Int,
    val height: Int,
    val size: Long
) {
    /** 分组用的标准化日期，形如「2026年12月07日」 */
    val dateGroup: String
        get() = groupFormatter.format(Date(dateTaken))

    /** 详情/幻灯片页展示的时间，形如「2026-12-07 20:56」 */
    val timeLabel: String
        get() = timeFormatter.format(Date(dateTaken))

    /** 是否为宽图（横幅），网格里可用不同裁剪比例 */
    val isWide: Boolean
        get() = width > 0 && height > 0 && width.toFloat() / height > 1.6f

    companion object {
        private val groupFormatter = SimpleDateFormat("yyyy年MM月dd日", Locale.CHINA)
        private val timeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)

        /** 相对日期语义：今天 / 昨天 / 具体日期，用于分组标题 */
        fun relativeGroupLabel(dateTaken: Long): String {
            val now = Calendar.getInstance()
            val then = Calendar.getInstance().apply { timeInMillis = dateTaken }
            val dayDiff = daysBetween(then, now)
            return when (dayDiff) {
                0 -> "今天"
                1 -> "昨天"
                else -> groupFormatter.format(Date(dateTaken))
            }
        }

        private fun daysBetween(a: Calendar, b: Calendar): Int {
            val aDay = Calendar.getInstance().apply {
                set(a.get(Calendar.YEAR), a.get(Calendar.MONTH), a.get(Calendar.DATE))
            }
            val bDay = Calendar.getInstance().apply {
                set(b.get(Calendar.YEAR), b.get(Calendar.MONTH), b.get(Calendar.DATE))
            }
            return ((bDay.timeInMillis - aDay.timeInMillis) / 86_400_000L).toInt()
        }
    }
}

/** 按日期分组后的照片集合，保持组间倒序（新→旧） */
data class PhotoGroup(
    val key: String,
    val label: String,
    val photos: List<Photo>
)
