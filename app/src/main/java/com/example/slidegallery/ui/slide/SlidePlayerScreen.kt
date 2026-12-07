package com.example.slidegallery.ui.slide

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.slidegallery.R
import com.example.slidegallery.data.model.Photo
import com.example.slidegallery.data.model.SlideSettings
import com.example.slidegallery.data.model.SlideTransition
import com.example.slidegallery.player.SlideMusicController
import com.example.slidegallery.player.SlidePlayerEngine
import com.example.slidegallery.player.SlidePlayerState
import com.example.slidegallery.ui.components.BrokenPhotoPlaceholder
import com.example.slidegallery.ui.components.KeepScreenOn
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 幻灯片播放页。
 *
 * 交互约定（对应需求）：
 * - 单击：显示/隐藏控制层；显示后 3 秒自动隐藏，任何触摸重新计时
 * - 左右滑动：手动切图，切换后重置自动播放计时
 * - 上滑 / 返回键：退出播放，由上层恢复到原位置
 * - 常亮、隐藏系统栏、横竖屏自适应（横屏控件更紧凑）
 *
 * @param onExit 退出播放，Boolean 表示是否因播放到底自然结束
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SlidePlayerScreen(
    photos: List<Photo>,
    startIndex: Int,
    settings: SlideSettings,
    onSettingsChange: (SlideSettings) -> Unit,
    onExit: (finishedNaturally: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    KeepScreenOn()
    LockOrientationTemporarily()

    // ---------------- 播放引擎 ----------------
    val engine = remember {
        SlidePlayerEngine(
            scope = scope,
            totalCount = { photos.size },
            loop = { settings.loop },
            intervalMs = { settings.interval.seconds * 1000L }
        )
    }
    val playerState by engine.state.collectAsState()

    // 设置变化（间隔/循环）即时作用于正在进行的播放
    LaunchedEffect(settings.interval, settings.loop) { engine.applySettingsChange() }

    DisposableEffect(Unit) {
        engine.start(startIndex)
        onDispose { engine.release() }
    }

    // ---------------- 背景音乐 ----------------
    val musicController = remember { SlideMusicController(context) }
    LaunchedEffect(settings.musicEnabled, settings.musicUri, settings.musicVolume) {
        if (settings.musicEnabled && settings.musicUri != null) {
            musicController.play(
                runCatching { android.net.Uri.parse(settings.musicUri) }.getOrNull(),
                settings.musicVolume
            )
        } else {
            musicController.release()
        }
    }
    // 暂停播放时音乐一并暂停，恢复时继续
    LaunchedEffect(playerState.isPlaying) {
        if (playerState.isPlaying) musicController.resume() else musicController.pause()
    }
    DisposableEffect(Unit) { onDispose { musicController.release() } }

    // ---------------- UI 状态 ----------------
    var controlsVisible by remember { mutableStateOf(true) }
    var settingsOpen by remember { mutableStateOf(false) }
    var manualSwipe by remember { mutableStateOf(false) }
    var swipeDx by remember { mutableFloatStateOf(0f) }
    var swipeDy by remember { mutableFloatStateOf(0f) }

    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
        pageCount = { photos.size }
    )

    // 引擎翻页 → 同步 Pager
    LaunchedEffect(playerState.currentIndex) {
        if (pagerState.currentPage != playerState.currentIndex) {
            manualSwipe = true
            pagerState.animateScrollToPage(
                playerState.currentIndex,
                animationSpec = tween(320)
            )
            manualSwipe = false
        }
    }
    // Pager 翻页（用户手滑）→ 同步引擎并重置计时
    LaunchedEffect(pagerState.currentPage) {
        if (!manualSwipe && pagerState.currentPage != playerState.currentIndex) {
            engine.jumpTo(pagerState.currentPage)
        }
    }

    // 控制层自动隐藏：显示后 3 秒收起，任何手势重新计时
    var hideJob by remember { mutableStateOf<Job?>(null) }
    fun scheduleHide() {
        hideJob?.cancel()
        if (!controlsVisible) return
        hideJob = scope.launch {
            delay(3000)
            controlsVisible = false
        }
    }
    fun revealControls() {
        controlsVisible = true
        scheduleHide()
    }
    LaunchedEffect(controlsVisible) { scheduleHide() }
    DisposableEffect(Unit) { onDispose { hideJob?.cancel() } }

    // 播完（非循环）后自动退出，给用户留出看到最后一张的时间
    LaunchedEffect(playerState.isFinished) {
        if (playerState.isFinished) {
            controlsVisible = true
            delay(1200)
            onExit(true)
        }
    }

    fun exit() = onExit(false)

    BackHandler { exit() }

    // ---------------- 页面主体 ----------------
    if (photos.isEmpty()) {
        BrokenPhotoPlaceholder(message = "没有可播放的照片", onRetry = null)
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    down.changes.forEach { it.consume() }
                    var totalPan = Offset.Zero
                    var finished = false
                    var verticalDominant = false

                    while (!finished) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        finished = event.changes.any { !it.pressed }
                        if (finished) break
                        event.changes.forEach { it.consume() }
                        totalPan += event.calculatePan()
                        if (kotlin.math.abs(totalPan.y) > kotlin.math.abs(totalPan.x) + 8f) {
                            verticalDominant = true
                        }
                    }

                    swipeDx = totalPan.x
                    swipeDy = totalPan.y

                    when {
                        // 上滑退出
                        verticalDominant && totalPan.y < -80f -> exit()
                        // 明显横向滑动交给 Pager 处理，不在这里切图，避免双重翻页
                        kotlin.math.abs(totalPan.x) > 60f -> Unit
                        // 视为单击
                        else -> {
                            if (controlsVisible) {
                                controlsVisible = false
                                hideJob?.cancel()
                            } else {
                                revealControls()
                            }
                        }
                    }
                }
            }
    ) {
        // ------------ 照片层 ------------
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { photos[it].id },
            userScrollEnabled = true
        ) { page ->
            SlidePhoto(
                photo = photos[page],
                transition = settings.transition,
                isCurrent = page == playerState.currentIndex,
                preloadHighRes = page == playerState.currentIndex
            )
        }

        // ------------ 顶部渐变 + 页码 ------------
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopScrim(
                index = playerState.currentIndex,
                total = photos.size,
                isLandscape = isLandscape,
                onBack = { exit() },
                onOpenSettings = {
                    settingsOpen = true
                    controlsVisible = true
                }
            )
        }

        // ------------ 底部控制层 ------------
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            BottomControls(
                state = playerState,
                settings = settings,
                isLandscape = isLandscape,
                onTogglePlay = {
                    engine.toggle()
                    revealControls()
                },
                onPrev = {
                    engine.prev()
                    revealControls()
                },
                onNext = {
                    engine.next()
                    revealControls()
                },
                onToggleLoop = {
                    onSettingsChange(settings.copy(loop = !settings.loop))
                    revealControls()
                },
                onOpenSettings = {
                    settingsOpen = true
                    revealControls()
                }
            )
        }

        // 控制层隐藏时的极简进度条，让玩家知道还有多久翻页
        AnimatedVisibility(
            visible = !controlsVisible && playerState.isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            MinimalProgress(
                progress = playerState.progress,
                label = stringResource(
                    R.string.slide_paging,
                    playerState.currentIndex + 1,
                    photos.size
                )
            )
        }
    }

    if (settingsOpen) {
        SlideSettingsSheet(
            settings = settings,
            onSettingsChange = onSettingsChange,
            onDismiss = { settingsOpen = false }
        )
    }
}

/* ------------------------------- 单张照片 ------------------------------- */

@Composable
private fun SlidePhoto(
    photo: Photo,
    transition: SlideTransition,
    isCurrent: Boolean,
    preloadHighRes: Boolean
) {
    var failed by remember { mutableStateOf(false) }
    val painter = rememberAsyncImagePainter(
        model = ImageRequest.Builder(LocalContext.current)
            .data(photo.uri)
            // 当前图给足尺寸，相邻预加载用小尺寸，兼顾清晰度与内存
            .size(if (preloadHighRes) 2048 else 640)
            .crossfade(250)
            .build(),
        onState = { state ->
            failed = state is AsyncImagePainter.State.Error
        }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (failed) {
            BrokenPhotoPlaceholder(
                message = stringResource(R.string.slide_load_failed),
                onRetry = { failed = false }
            )
        } else {
            Image(
                painter = painter,
                contentDescription = photo.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isCurrent) 1f else 0.999f)
            )
        }
    }
}

/* ------------------------------- 顶部栏 ------------------------------- */

@Composable
private fun TopScrim(
    index: Int,
    total: Int,
    isLandscape: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                )
            )
            .padding(horizontal = 6.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.slide_back),
                    tint = Color.White
                )
            }
            Text(
                text = stringResource(R.string.slide_paging, index + 1, total),
                style = if (isLandscape) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.titleLarge
                },
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenSettings) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.slide_settings),
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        // 全部照片的整体进度
        if (total > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((index + 1).toFloat() / total)
                        .background(Color.White.copy(alpha = 0.85f))
                )
            }
        }
    }
}

/* ------------------------------- 底部控制 ------------------------------- */

@Composable
private fun BottomControls(
    state: SlidePlayerState,
    settings: SlideSettings,
    isLandscape: Boolean,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleLoop: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "progress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                )
            )
            .padding(
                horizontal = if (isLandscape) 20.dp else 12.dp,
                vertical = if (isLandscape) 10.dp else 16.dp
            )
    ) {
        // 当前这张的倒计时进度条
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.2f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f))
            )
        }

        Spacer(Modifier.height(if (isLandscape) 6.dp else 12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = { Icon(Icons.Outlined.SkipPrevious, contentDescription = stringResource(R.string.slide_prev), tint = Color.White) },
                onClick = onPrev,
                enabled = state.currentIndex > 0 || settings.loop
            )
            GlassIconButton(
                icon = {
                    Icon(
                        if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (state.isPlaying) {
                            stringResource(R.string.slide_pause)
                        } else {
                            stringResource(R.string.slide_play)
                        },
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                },
                onClick = onTogglePlay,
                size = 64.dp
            )
            GlassIconButton(
                icon = { Icon(Icons.Outlined.SkipNext, contentDescription = stringResource(R.string.slide_next), tint = Color.White) },
                onClick = onNext,
                enabled = state.currentIndex < state.totalCount - 1 || settings.loop
            )

            if (!isLandscape) {
                Spacer(Modifier.width(8.dp))
                GlassIconButton(
                    icon = {
                        Icon(
                            if (settings.loop) Icons.Outlined.Repeat else Icons.Outlined.RepeatOne,
                            contentDescription = stringResource(R.string.slide_loop),
                            tint = if (settings.loop) Color.White else Color.White.copy(alpha = 0.55f)
                        )
                    },
                    onClick = onToggleLoop
                )
                GlassIconButton(
                    icon = {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.slide_settings),
                            tint = Color.White
                        )
                    },
                    onClick = onOpenSettings
                )
            }
        }

        // 横屏时把次要控件挪到一行文字提示，减少遮挡画面
        if (isLandscape) {
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${settings.interval.seconds}s · ${settings.transition.label()} · ${
                        if (settings.loop) "循环" else "单次"
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun SlideTransition.label(): String = stringResource(
    when (this) {
        SlideTransition.FADE -> R.string.transition_fade
        SlideTransition.SLIDE -> R.string.transition_slide
        SlideTransition.SCALE -> R.string.transition_scale
    }
)

/** 深色半透明毛玻璃质感按钮，替代硬编码圆形背景 */
@Composable
private fun GlassIconButton(
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean = true,
    size: androidx.compose.ui.unit.Dp = 48.dp
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.16f else 0.06f),
        contentColor = Color.White,
        tonalElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            icon()
        }
    }
}

/** 控制层隐藏时的极简进度指示：一条细线 + 页码 */
@Composable
private fun MinimalProgress(progress: Float, label: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(Color.White.copy(alpha = 0.6f))
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

/**
 * 播放期间锁定当前方向，避免误触导致旋转打断观看。
 * 退出页面自动恢复为随传感器旋转。
 */
@Composable
private fun LockOrientationTemporarily() {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    DisposableEffect(activity) {
        activity?.let {
            val current = it.resources.configuration.orientation
            it.requestedOrientation = when (current) {
                android.content.res.Configuration.ORIENTATION_LANDSCAPE ->
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}
