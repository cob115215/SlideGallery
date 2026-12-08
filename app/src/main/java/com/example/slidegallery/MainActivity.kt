package com.example.slidegallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.slidegallery.data.model.Photo
import com.example.slidegallery.data.model.SlideSettings
import com.example.slidegallery.ui.detail.PhotoDetailScreen
import com.example.slidegallery.ui.home.HomeScreen
import com.example.slidegallery.ui.home.rememberPhotoPermissionState
import com.example.slidegallery.ui.slide.SlidePlayerScreen
import com.example.slidegallery.ui.theme.SlideGalleryTheme
import com.example.slidegallery.viewmodel.GalleryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SlideGalleryTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SlideGalleryApp()
                }
            }
        }
    }
}

/**
 * 页面栈。仅用可 rememberSaveable 的原始类型描述当前位置：
 * 幻灯片播哪些图不参与保存，旋转屏幕后按 detailIndex 从相册重新取，
 * 这样既不会因 Parcelable 丢失崩溃，也能在配置变化后回到同一张。
 */
private data class NavState(
    val screen: String = SCREEN_HOME,
    /** 详情页/恢复位置用的相册下标 */
    val detailIndex: Int = 0,
    /** 幻灯片起始下标（相对传入列表） */
    val playerStartIndex: Int = 0,
    /** 幻灯片源：SELECTED=多选；DETAIL=从详情页那张起播到末尾 */
    val playerSource: String = SOURCE_NONE
) {
    companion object {
        const val SCREEN_HOME = "home"
        const val SCREEN_DETAIL = "detail"
        const val SCREEN_PLAYER = "player"

        const val SOURCE_NONE = "none"
        const val SOURCE_SELECTED = "selected"
        const val SOURCE_DETAIL = "detail"
    }
}

@Composable
private fun SlideGalleryApp() {
    val viewModel: GalleryViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val permission = rememberPhotoPermissionState()

    // 权限结果同步给 ViewModel（含 Android 14 的「仅选中照片」模式）
    LaunchedEffect(permission.status.granted, permission.status.partialAccess) {
        viewModel.onPermissionChanged(
            granted = permission.status.granted,
            partialAccess = permission.status.partialAccess
        )
    }

    var nav by rememberSaveable { mutableStateOf(NavState()) }

    // 待播放列表：由 nav 的描述 + 当前相册实时推导，配置变化后可重建
    val playerPhotos: List<Photo> = remember(nav, uiState.photos, uiState.selectedIds) {
        when (nav.playerSource) {
            NavState.SOURCE_SELECTED -> {
                val selected = uiState.selectedIds
                uiState.photos.filter { it.id in selected }
            }
            NavState.SOURCE_DETAIL -> {
                val from = nav.detailIndex.coerceIn(0, uiState.photos.lastIndex.coerceAtLeast(0))
                uiState.photos.drop(from)
            }
            else -> emptyList()
        }
    }

    when (nav.screen) {
        NavState.SCREEN_HOME -> HomeScreen(
            photos = uiState.photos,
            groups = uiState.groups,
            isLoading = uiState.isLoading,
            columns = uiState.gridColumns,
            selectedIds = uiState.selectedIds,
            errorHint = uiState.errorHint,
            onPhotoClick = { _, index ->
                nav = nav.copy(screen = NavState.SCREEN_DETAIL, detailIndex = index)
            },
            onPhotoLongClick = { viewModel.toggleSelection(it) },
            onStartSlideshow = { selected ->
                // 保持相册原有顺序而非选中顺序，避免幻灯片乱序；进入播放即退出多选态
                nav = nav.copy(
                    screen = NavState.SCREEN_PLAYER,
                    playerSource = NavState.SOURCE_SELECTED,
                    playerStartIndex = 0
                )
                viewModel.clearSelection()
            },
            onColumnsChange = { viewModel.setGridColumns(it) },
            onPermissionHintDismiss = { viewModel.clearErrorHint() },
            onClearSelection = { viewModel.clearSelection() },
            onSelectAll = { viewModel.selectAll() }
        )

        NavState.SCREEN_DETAIL -> {
            PhotoDetailScreen(
                photos = uiState.photos,
                initialIndex = nav.detailIndex,
                onBack = { index ->
                    nav = nav.copy(screen = NavState.SCREEN_HOME, detailIndex = index)
                },
                onStartSlideshow = { _, startIndex ->
                    // 详情页进入：从当前这张播到末尾
                    nav = nav.copy(
                        screen = NavState.SCREEN_PLAYER,
                        playerSource = NavState.SOURCE_DETAIL,
                        playerStartIndex = startIndex.coerceAtLeast(0)
                    )
                }
            )
        }

        NavState.SCREEN_PLAYER -> {
            if (playerPhotos.isEmpty()) {
                // 照片被清空/权限收回等异常：直接退回首页，不留黑屏
                LaunchedEffect(Unit) {
                    nav = nav.copy(screen = NavState.SCREEN_HOME, playerSource = NavState.SOURCE_NONE)
                }
            } else {
                SlidePlayerScreen(
                    photos = playerPhotos,
                    startIndex = nav.playerStartIndex.coerceIn(0, playerPhotos.lastIndex),
                    settings = uiState.settings,
                    onSettingsChange = { viewModel.updateSettings(it) },
                    onExit = {
                        // 退出后回到原位置：详情页进入的回详情页并停在这张，多选进入的回首页
                        val resumeIndex =
                            (nav.detailIndex + nav.playerStartIndex).coerceIn(
                                0, uiState.photos.lastIndex.coerceAtLeast(0)
                            )
                        val backToDetail = nav.playerSource == NavState.SOURCE_DETAIL
                        nav = if (backToDetail) {
                            nav.copy(
                                screen = NavState.SCREEN_DETAIL,
                                detailIndex = resumeIndex,
                                playerSource = NavState.SOURCE_NONE
                            )
                        } else {
                            nav.copy(
                                screen = NavState.SCREEN_HOME,
                                detailIndex = resumeIndex,
                                playerSource = NavState.SOURCE_NONE
                            )
                        }
                    }
                )
            }
        }

        else -> HomeScreen(
            photos = uiState.photos,
            groups = uiState.groups,
            isLoading = uiState.isLoading,
            columns = uiState.gridColumns,
            selectedIds = uiState.selectedIds,
            errorHint = uiState.errorHint,
            onPhotoClick = { _, index ->
                nav = nav.copy(screen = NavState.SCREEN_DETAIL, detailIndex = index)
            },
            onPhotoLongClick = { viewModel.toggleSelection(it) },
            onStartSlideshow = {
                nav = nav.copy(
                    screen = NavState.SCREEN_PLAYER,
                    playerSource = NavState.SOURCE_SELECTED,
                    playerStartIndex = 0
                )
                viewModel.clearSelection()
            },
            onColumnsChange = { viewModel.setGridColumns(it) },
            onPermissionHintDismiss = { viewModel.clearErrorHint() },
            onClearSelection = { viewModel.clearSelection() },
            onSelectAll = { viewModel.selectAll() }
        )
    }
}

/** 供预览与测试使用的设置默认值 */
internal fun defaultSlideSettings(): SlideSettings = SlideSettings()
