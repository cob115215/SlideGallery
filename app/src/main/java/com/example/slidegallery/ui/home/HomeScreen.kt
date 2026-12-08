package com.example.slidegallery.ui.home

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.slidegallery.R
import com.example.slidegallery.data.model.Photo
import com.example.slidegallery.ui.components.EmptyPhotosPlaceholder
import com.example.slidegallery.ui.components.StatePlaceholder

/** 首页底部导航的三项 */
enum class HomeTab {
    PHOTOS, ALBUMS, DISCOVER;

    val labelRes: Int
        get() = when (this) {
            PHOTOS -> R.string.tab_photos
            ALBUMS -> R.string.tab_albums
            DISCOVER -> R.string.tab_discover
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    photos: List<Photo>,
    groups: List<com.example.slidegallery.data.model.PhotoGroup>,
    isLoading: Boolean,
    columns: Int,
    selectedIds: Set<Long>,
    errorHint: String?,
    onPhotoClick: (Photo, Int) -> Unit,
    onPhotoLongClick: (Photo) -> Unit,
    onStartSlideshow: (List<Photo>) -> Unit,
    onColumnsChange: (Int) -> Unit,
    onPermissionHintDismiss: () -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit
) {
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    var tab by rememberSaveable { mutableStateOf(HomeTab.PHOTOS) }
    var columnMenuExpanded by remember { mutableStateOf(false) }

    val permissionState = rememberPhotoPermissionState()

    // 权限变化及时同步给 ViewModel
    LaunchedEffect(permissionState.status.granted, permissionState.status.partialAccess) {
        // 由父级通过副作用处理，这里保持 UI 无副作用
    }

    val isSelectionMode = selectedIds.isNotEmpty()
    val selectedPhotos = remember(photos, groups, selectedIds) {
        // 从分组中取，保持与网格一致的顺序，并避免 O(n²) 的 Set 探测
        val pool = groups.flatMap { it.photos }.ifEmpty { photos }
        val byId = pool.associateBy { it.id }
        selectedIds.mapNotNull { byId[it] }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (isSelectionMode) {
                SelectionTopBar(
                    selectedCount = selectedIds.size,
                    onSelectAll = onSelectAll,
                    onSlideshow = { if (selectedPhotos.isNotEmpty()) onStartSlideshow(selectedPhotos) },
                    onClearSelection = onClearSelection
                )
            } else {
                HomeTopBar(
                    gridState = gridState,
                    columns = columns,
                    columnMenuExpanded = columnMenuExpanded,
                    onColumnMenuChange = { columnMenuExpanded = it },
                    onColumnsChange = onColumnsChange
                )
            }
        },
        bottomBar = {
            if (!isSelectionMode) {
                HomeBottomBar(tab = tab, onTabChange = { tab = it })
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                !permissionState.status.granted -> PermissionRequestView(
                    status = permissionState.status,
                    onRequest = { permissionState.launchRequest() },
                    onOpenSettings = { permissionState.openSettings() }
                )

                isLoading -> LoadingView()

                photos.isEmpty() -> EmptyPhotosPlaceholder()

                tab == HomeTab.DISCOVER -> DiscoverPlaceholder()

                tab == HomeTab.ALBUMS -> AlbumsPlaceholder(
                    groupCount = groups.size,
                    photoCount = photos.size,
                    onJumpToPhotos = { tab = HomeTab.PHOTOS }
                )

                else -> PhotoGrid(
                    photos = photos,
                    groups = groups,
                    columns = columns,
                    gridState = gridState,
                    selectedIds = selectedIds,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }

            // 部分访问权限提示（Android 14+ 选中的照片模式）
            if (errorHint != null && permissionState.status.granted) {
                PartialAccessHint(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(12.dp),
                    onDismiss = onPermissionHintDismiss
                )
            }
        }
    }
}

/* ------------------------------- 顶部栏 ------------------------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    gridState: LazyGridState,
    columns: Int,
    columnMenuExpanded: Boolean,
    onColumnMenuChange: (Boolean) -> Unit,
    onColumnsChange: (Int) -> Unit
) {
    // 首页滚动时：大标题 → 紧凑标题（小米相册的标题随滚动收缩效果）
    val collapsed by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 120
        }
    }
    val containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (collapsed) 0.95f else 0f)

    TopAppBar(
        title = {
            AnimatedContent(
                targetState = collapsed,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "title"
            ) { isCollapsed ->
                Text(
                    text = stringResource(R.string.title_albums),
                    style = if (isCollapsed) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.headlineMedium
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        actions = {
            Box {
                IconButton(onClick = { onColumnMenuChange(true) }) {
                    Icon(
                        imageVector = Icons.Outlined.GridView,
                        contentDescription = stringResource(R.string.columns_menu)
                    )
                }
                DropdownMenu(
                    expanded = columnMenuExpanded,
                    onDismissRequest = { onColumnMenuChange(false) }
                ) {
                    Text(
                        text = stringResource(R.string.columns_menu),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    listOf(3, 4, 5).forEach { c ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${c}列")
                                    if (c == columns) {
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            Icons.Outlined.PhotoLibrary,
                                            null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            onClick = {
                                onColumnsChange(c)
                                onColumnMenuChange(false)
                            }
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        ),
        windowInsets = WindowInsets(0)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onSlideshow: () -> Unit,
    onClearSelection: () -> Unit
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.selected_count, selectedCount),
                style = MaterialTheme.typography.titleLarge
            )
        },
        navigationIcon = {
            IconButton(onClick = onClearSelection) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_clear_selection))
            }
        },
        actions = {
            TextButton(onClick = onSelectAll) {
                Icon(Icons.Outlined.DoneAll, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_select_all))
            }
            Spacer(Modifier.width(4.dp))
            FilledTonalButton(
                onClick = onSlideshow,
                enabled = selectedCount > 0,
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Icon(Icons.Outlined.Slideshow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_slideshow))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        windowInsets = WindowInsets(0)
    )
}

/* ------------------------------- 底部导航 ------------------------------- */

@Composable
private fun HomeBottomBar(
    tab: HomeTab,
    onTabChange: (HomeTab) -> Unit
) {
    val insets = WindowInsets.systemBars.asPaddingValues()
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = insets.calculateBottomPadding()),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HomeTab.entries.forEach { item ->
                val selected = item == tab
                val color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            Modifier.drawBehind {
                                // 选中项顶部一条短横线，替代生硬的背景块
                                if (selected) {
                                    val w = size.width * 0.28f
                                    drawRect(
                                        color = color,
                                        topLeft = Offset((size.width - w) / 2, 0f),
                                        size = androidx.compose.ui.geometry.Size(w, 3f)
                                    )
                                }
                            }
                        )
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = when (item) {
                            HomeTab.PHOTOS -> Icons.Outlined.PhotoLibrary
                            HomeTab.ALBUMS -> Icons.Outlined.FolderCopy
                            HomeTab.DISCOVER -> Icons.Outlined.Explore
                        },
                        contentDescription = stringResource(item.labelRes),
                        tint = color,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(item.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = color
                    )
                }
            }
        }
    }
}

/* ------------------------------- 照片网格 ------------------------------- */

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGrid(
    photos: List<Photo>,
    groups: List<com.example.slidegallery.data.model.PhotoGroup>,
    columns: Int,
    gridState: LazyGridState,
    selectedIds: Set<Long>,
    onPhotoClick: (Photo, Int) -> Unit,
    onPhotoLongClick: (Photo) -> Unit
) {
    val topInset = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 2.dp,
            end = 2.dp,
            top = topInset + 72.dp,
            bottom = 96.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        groups.forEach { group ->
            stickyHeader(key = "header_${group.key}") {
                DateHeader(label = group.label, count = group.photos.size)
            }
            items(items = group.photos, key = { it.id }) { photo ->
                val globalIndex = photos.indexOfFirst { it.id == photo.id }
                PhotoCell(
                    photo = photo,
                    selected = photo.id in selectedIds,
                    onClick = { onPhotoClick(photo, globalIndex) },
                    onLongClick = { onPhotoLongClick(photo) }
                )
            }
        }
    }
}

@Composable
private fun DateHeader(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoCell(
    photo: Photo,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(if (selected) 10.dp else 4.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                .data(photo.uri)
                // 网格只显示小图，限定尺寸显著降低内存占用
                .size(320)
                .crossfade(true)
                .build(),
            contentDescription = photo.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // 选中态：右上勾选 + 轻微缩放内嵌，形成圆角卡片感
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(20.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/* ------------------------------- 其它状态 ------------------------------- */

@Composable
private fun LoadingView() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun DiscoverPlaceholder() {
    StatePlaceholder(
        icon = Icons.Outlined.Explore,
        title = stringResource(R.string.discover_placeholder),
        description = stringResource(R.string.discover_placeholder_desc)
    )
}

@Composable
private fun AlbumsPlaceholder(groupCount: Int, photoCount: Int, onJumpToPhotos: () -> Unit) {
    StatePlaceholder(
        icon = Icons.Outlined.FolderCopy,
        title = "共 $photoCount 张照片",
        description = "已按日期归入 $groupCount 个分组，原型版本不另设文件夹视图",
        actionLabel = "回到照片",
        onAction = onJumpToPhotos
    )
}

@Composable
private fun PartialAccessHint(modifier: Modifier = Modifier, onDismiss: () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.permission_partial_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/* ------------------------------- 权限处理 ------------------------------- */

data class PhotoPermissionStatus(
    val granted: Boolean = false,
    val partialAccess: Boolean = false,
    val checked: Boolean = false
)

/**
 * 分层权限请求：
 * - Android 14+：先请求 READ_MEDIA_IMAGES + READ_MEDIA_VISUAL_USER_SELECTED，
 *   用户可能只授权「选中的照片」，此时 partialAccess = true
 * - Android 13：READ_MEDIA_IMAGES
 * - Android 12 及以下：READ_EXTERNAL_STORAGE
 */
@Composable
fun rememberPhotoPermissionState(): PhotoPermissionState {
    val context = LocalContext.current
    val permissions = remember {
        buildList {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                    add(Manifest.permission.READ_MEDIA_IMAGES)
                    add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    add(Manifest.permission.READ_MEDIA_IMAGES)
                }
                else -> add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    var status by remember { mutableStateOf(PhotoPermissionStatus()) }

    fun check(): PhotoPermissionStatus {
        val full = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        val partial = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            !full && ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else false
        return PhotoPermissionStatus(granted = full || partial, partialAccess = partial, checked = true)
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { status = check() }

    // 生命周期回到前台时重新校验：用户可能在系统设置里改了授权
    @Suppress("DEPRECATION")
    DisposableEffect(context) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer = object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onResume(owner: androidx.lifecycle.LifecycleOwner) {
                status = check()
            }
        }
        lifecycle.addObserver(observer)
        status = check()
        onDispose { lifecycle.removeObserver(observer) }
    }

    return PhotoPermissionState(
        status = status,
        launchRequest = { launcher.launch(permissions) },
        openSettings = {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                )
            }
        }
    )
}

class PhotoPermissionState(
    val status: PhotoPermissionStatus,
    val launchRequest: () -> Unit,
    val openSettings: () -> Unit
)

@Composable
private fun PermissionRequestView(
    status: PhotoPermissionStatus,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val activity = LocalContext.current as? Activity
    val shouldShowRationale = activity?.let { act ->
        permissionsNeedingRationale(act).isNotEmpty()
    } == true

    StatePlaceholder(
        icon = Icons.Outlined.PhotoLibrary,
        title = stringResource(R.string.permission_title),
        description = if (status.checked && !status.granted && !shouldShowRationale) {
            stringResource(R.string.permission_denied_desc)
        } else {
            stringResource(R.string.permission_desc)
        },
        actionLabel = stringResource(R.string.permission_action),
        onAction = onRequest
    )

    // 权限被永久拒绝时提供跳转设置的入口
    if (status.checked && !status.granted && !shouldShowRationale) {
        Box(Modifier.fillMaxSize()) {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp)
            ) {
                Text(stringResource(R.string.open_settings))
            }
        }
    }
}

private fun permissionsNeedingRationale(activity: Activity): List<String> {
    val list = mutableListOf<String>()
    val targets = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    targets.forEach {
        if (activity.shouldShowRequestPermissionRationale(it)) list.add(it)
    }
    return list
}
