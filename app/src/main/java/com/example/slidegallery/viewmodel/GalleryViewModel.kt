package com.example.slidegallery.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.slidegallery.data.datastore.SlideSettingsStore
import com.example.slidegallery.data.model.Photo
import com.example.slidegallery.data.model.PhotoGroup
import com.example.slidegallery.data.model.SlideSettings
import com.example.slidegallery.data.repository.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 首页/详情页共享的 UI 状态 */
data class GalleryUiState(
    val photos: List<Photo> = emptyList(),
    val groups: List<PhotoGroup> = emptyList(),
    val isLoading: Boolean = true,
    val selectedIds: Set<Long> = emptySet(),
    val gridColumns: Int = SlideSettingsStore.DEFAULT_COLUMNS,
    val settings: SlideSettings = SlideSettings(),
    val errorHint: String? = null
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val selectedPhotos: List<Photo>
        get() = photos.filter { it.id in selectedIds }
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val mediaRepository = MediaRepository(application)
    private val settingsStore = SlideSettingsStore(application)

    private val photosState = MutableStateFlow<List<Photo>>(emptyList())
    private val loadingState = MutableStateFlow(true)
    private val selectedIdsState = MutableStateFlow<Set<Long>>(emptySet())
    private val errorHintState = MutableStateFlow<String?>(null)

    val uiState: StateFlow<GalleryUiState> = combine<Any?, GalleryUiState>(
        photosState,
        selectedIdsState,
        settingsStore.gridColumns,
        settingsStore.settings,
        loadingState,
        errorHintState
    ) { v: List<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val photos = v[0] as List<Photo>
        val selectedIds = v[1] as Set<Long>
        val columns = v[2] as Int
        val settings = v[3] as SlideSettings
        val loading = v[4] as Boolean
        val errorHint = v[5] as String?
        GalleryUiState(
            photos = photos,
            groups = mediaRepository.groupByDate(photos),
            isLoading = loading,
            selectedIds = selectedIds,
            gridColumns = columns,
            settings = settings,
            errorHint = errorHint
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GalleryUiState()
    )

    init {
        loadPhotos()
    }

    private fun loadPhotos() {
        loadingState.value = true
        viewModelScope.launch {
            mediaRepository.observePhotos().collect { photos ->
                photosState.value = photos
                loadingState.value = false
                // 媒体库变化后清理已失效的选中项，避免幻灯片里出现已删除照片
                val validIds = photos.map { it.id }.toSet()
                selectedIdsState.value = selectedIdsState.value.intersect(validIds)
            }
        }
    }

    /** 权限状态变化时由 UI 层调用：拒绝则清空列表并给出提示 */
    fun onPermissionChanged(granted: Boolean, partialAccess: Boolean = false) {
        if (!granted) {
            photosState.value = emptyList()
            loadingState.value = false
            errorHintState.value = null
            return
        }
        errorHintState.value =
            if (partialAccess) "permission_partial_hint" else null
        if (photosState.value.isEmpty()) loadPhotos()
    }

    fun toggleSelection(photo: Photo) {
        selectedIdsState.value = selectedIdsState.value.toMutableSet().apply {
            if (!add(photo.id)) remove(photo.id)
        }
    }

    fun selectAll() {
        selectedIdsState.value = photosState.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        selectedIdsState.value = emptySet()
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { settingsStore.saveGridColumns(columns) }
    }

    fun updateSettings(settings: SlideSettings) {
        viewModelScope.launch { settingsStore.saveSettings(settings) }
    }

    fun setMusicUri(uri: Uri?) {
        val current = uiState.value.settings
        viewModelScope.launch {
            settingsStore.saveSettings(current.copy(musicUri = uri?.toString()))
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        val current = uiState.value.settings
        viewModelScope.launch {
            settingsStore.saveSettings(current.copy(musicEnabled = enabled))
        }
    }

    fun setLoop(loop: Boolean) {
        val current = uiState.value.settings
        viewModelScope.launch { settingsStore.saveSettings(current.copy(loop = loop)) }
    }

    fun setInterval(seconds: Int) {
        val current = uiState.value.settings
        viewModelScope.launch {
            settingsStore.saveSettings(
                current.copy(
                    interval = com.example.slidegallery.data.model.SlideInterval.fromSeconds(seconds)
                )
            )
        }
    }

    fun setTransition(transition: com.example.slidegallery.data.model.SlideTransition) {
        val current = uiState.value.settings
        viewModelScope.launch { settingsStore.saveSettings(current.copy(transition = transition)) }
    }

    /** 供幻灯片页确认某张照片是否仍可读 */
    fun checkReadable(uri: Uri): Boolean = mediaRepository.isUriReadable(uri)

    fun clearErrorHint() {
        errorHintState.value = null
    }
}
