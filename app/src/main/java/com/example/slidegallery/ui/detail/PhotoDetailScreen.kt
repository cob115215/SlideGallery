package com.example.slidegallery.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.slidegallery.R
import com.example.slidegallery.data.model.Photo
import com.example.slidegallery.ui.components.BrokenPhotoPlaceholder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 全屏沉浸式照片详情。
 *
 * - 黑底，单击切换控件显隐，控件 3 秒后自动隐藏
 * - HorizontalPager 左右滑动切换；beyondViewportPageCount 预加载相邻页，配合 Coil 内存缓存实现秒开
 * - 双指缩放 1f..5f，松手小于 1.15 倍自动归位
 * - 底部缩略图条可点击跳转
 * - 返回时把当前索引传回，供上层恢复位置
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoDetailScreen(
    photos: List<Photo>,
    initialIndex: Int,
    onBack: (currentIndex: Int) -> Unit,
    onStartSlideshow: (List<Photo>, Int) -> Unit
) {
    val safeInitial = initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { photos.size })
    var controlsVisible by remember { mutableStateOf(true) }
    var menuExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BackHandler { onBack(pagerState.currentPage) }

    LaunchedEffect(controlsVisible, pagerState.currentPage) {
        if (controlsVisible) {
            delay(3000)
            controlsVisible = false
        }
    }

    if (photos.isEmpty()) {
        BrokenPhotoPlaceholder(
            message = stringResource(R.string.empty_photos_title),
            onRetry = null
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { controlsVisible = !controlsVisible })
            }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { photos[it].id }
        ) { page ->
            ZoomablePhoto(photo = photos[page])
        }

        // 顶部栏：返回 / 页码+时间 / 更多
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .alpha(if (controlsVisible) 1f else 0f)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onBack(pagerState.currentPage) }) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.slide_paging,
                        pagerState.currentPage + 1,
                        photos.size
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = photos[pagerState.currentPage].timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "更多",
                        tint = Color.White
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_slideshow)) },
                        leadingIcon = { Icon(Icons.Outlined.Slideshow, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            // 从当前这张开始播到末尾，符合「想接着往下看」的直觉
                            onStartSlideshow(photos.drop(pagerState.currentPage), 0)
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ThumbnailStrip(
                photos = photos,
                currentIndex = pagerState.currentPage,
                onSelect = { index ->
                    scope.launch { pagerState.animateScrollToPage(index) }
                    controlsVisible = true
                }
            )
        }
    }
}

/* ------------------------------ 缩放手势 ------------------------------ */

@Composable
private fun ZoomablePhoto(photo: Photo) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var failed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitPointerEvent()
                    down.changes.forEach { it.consume() }

                    var totalZoom = 1f
                    var pan = Offset.Zero
                    var finished = false

                    while (!finished) {
                        val event = awaitPointerEvent()
                        finished = event.changes.any { it.pressed.not() }
                        if (finished) break
                        event.changes.forEach { it.consume() }

                        totalZoom = (totalZoom * event.calculateZoom()).coerceIn(1f, 5f)
                        scale = totalZoom
                        if (totalZoom > 1.01f) {
                            pan += event.calculatePan()
                            offset = pan
                        }
                    }

                    // 松手：放大不足 1.15 倍则归位，否则保留放大状态
                    if (totalZoom < 1.15f) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }
            }
    ) {
        if (failed) {
            BrokenPhotoPlaceholder(
                message = stringResource(R.string.slide_load_failed),
                onRetry = { failed = false }
            )
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .size(2048)
                    .crossfade(150)
                    .build(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Fit,
                onError = { failed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        }
    }
}

/* ------------------------------ 缩略图条 ------------------------------ */

@Composable
private fun ThumbnailStrip(
    photos: List<Photo>,
    currentIndex: Int,
    onSelect: (Int) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val raw = configuration.screenWidthDp.dp / 7
    val itemSize: Dp = if (raw < 36.dp) 36.dp else if (raw > 56.dp) 56.dp else raw
    val baseShape = RoundedCornerShape(8.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.5f))
            .padding(vertical = 10.dp)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            items(photos.size, key = { photos[it].id }) { index ->
                val selected = index == currentIndex
                Box(
                    modifier = Modifier
                        .size(itemSize)
                        .clip(baseShape)
                        .then(
                            if (selected) Modifier.background(Color.White) else Modifier
                        )
                        .padding(if (selected) 2.dp else 0.dp)
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(photos[index].uri)
                            .size(160)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                    )
                    if (!selected) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.3f))
                        )
                    }
                }
            }
        }
    }
}
