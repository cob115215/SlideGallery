package com.example.slidegallery.ui.slide

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.slidegallery.R
import com.example.slidegallery.data.model.SlideInterval
import com.example.slidegallery.data.model.SlideSettings
import com.example.slidegallery.data.model.SlideTransition

/**
 * 幻灯片设置面板。
 * 首页多选入口与播放页内入口共用，改动即时生效并写回 DataStore。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlideSettingsSheet(
    settings: SlideSettings,
    onSettingsChange: (SlideSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // 用 ACTION_GET_CONTENT 而非 ACTION_OPEN_DOCUMENT：范围覆盖文件管理器与音乐 App，兼容性更好
    val pickMusic = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = result.data?.data
            if (uri != null) {
                // 取得持久读权限，否则重启后 Uri 会失效
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                onSettingsChange(settings.copy(musicUri = uri.toString(), musicEnabled = true))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.slide_settings),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, null)
                }
            }

            Spacer(Modifier.height(8.dp))

            SectionTitle(stringResource(R.string.slide_interval))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SlideInterval.entries.forEach { interval ->
                    val selected = interval == settings.interval
                    Chip(
                        label = stringResource(R.string.interval_sec, interval.seconds),
                        selected = selected,
                        modifier = Modifier.weight(1f),
                        onClick = { onSettingsChange(settings.copy(interval = interval)) }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.slide_transition))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SlideTransition.entries.forEach { transition ->
                    Chip(
                        label = stringResource(transition.labelRes),
                        selected = transition == settings.transition,
                        modifier = Modifier.weight(1f),
                        onClick = { onSettingsChange(settings.copy(transition = transition)) }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.slide_loop))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (settings.loop) "播完后回到第一张" else "播完最后一张即停止",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = settings.loop,
                    onCheckedChange = { onSettingsChange(settings.copy(loop = it)) }
                )
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.slide_music))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = settings.musicEnabled,
                    onCheckedChange = { enabled ->
                        onSettingsChange(
                            settings.copy(
                                musicEnabled = enabled,
                                // 首次开启且没选过音乐时直接拉起选择器
                                musicUri = if (enabled && settings.musicUri == null) {
                                    settings.musicUri
                                } else settings.musicUri
                            )
                        )
                        if (enabled && settings.musicUri == null) {
                            pickMusic.launch(
                                Intent(Intent.ACTION_GET_CONTENT).apply {
                                    type = "audio/*"
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                            )
                        }
                    }
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (settings.musicEnabled) "开启" else stringResource(R.string.slide_music_off),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }

            if (settings.musicEnabled) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (settings.musicUri != null) Icons.Outlined.LibraryMusic else Icons.Outlined.MusicOff,
                        null,
                        modifier = Modifier.padding(end = 10.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = settings.musicUri?.let { musicDisplayName(context, it) }
                            ?: stringResource(R.string.slide_music_pick),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        pickMusic.launch(
                            Intent(Intent.ACTION_GET_CONTENT).apply {
                                type = "audio/*"
                                addCategory(Intent.CATEGORY_OPENABLE)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        )
                    }) { Text(if (settings.musicUri != null) "更换" else "选择") }
                }

                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "音量",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Slider(
                        value = settings.musicVolume,
                        onValueChange = { onSettingsChange(settings.copy(musicVolume = it)) },
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Icon(
                Icons.Outlined.CheckCircle,
                null,
                tint = content,
                modifier = Modifier.padding(end = 4.dp).height(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = content,
            maxLines = 1
        )
    }
}

/** 从 Uri 反查文件名，失败时回退到末段路径 */
private fun musicDisplayName(context: android.content.Context, uriString: String): String {
    return runCatching {
        val uri = Uri.parse(uriString)
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(
                android.provider.OpenableColumns.DISPLAY_NAME
            )
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "本地音乐"
    }.getOrElse {
        uriString.substringAfterLast('/').substringAfterLast('%').ifBlank { "本地音乐" }
    }
}
