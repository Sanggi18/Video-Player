// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.srvideo.media.SelectionTarget
import com.srvideo.media.VideoFileOps
import com.srvideo.media.VideoFolder
import com.srvideo.media.VideoItem
import com.srvideo.media.VideoScanner
import com.srvideo.settings.SettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VideoViewModel(application: Application) : AndroidViewModel(application) {
    val settingsStore = (application as VideoApp).settingsStore
    val settings: StateFlow<SettingsState> = settingsStore.settings

    private val _folders = MutableStateFlow<List<VideoFolder>>(emptyList())
    val folders: StateFlow<List<VideoFolder>> = _folders.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _currentFolderPath = MutableStateFlow<String?>(null)
    val currentFolderPath: StateFlow<String?> = _currentFolderPath.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTarget = MutableStateFlow<SelectionTarget?>(null)
    val selectedTarget: StateFlow<SelectionTarget?> = _selectedTarget.asStateFlow()

    private val _activePlaylist = MutableStateFlow<List<VideoItem>>(emptyList())
    val activePlaylist: StateFlow<List<VideoItem>> = _activePlaylist.asStateFlow()

    private val _activeIndex = MutableStateFlow(-1)
    val activeIndex: StateFlow<Int> = _activeIndex.asStateFlow()

    private var cachedNormal: List<VideoFolder>? = null
    private var cachedAll: List<VideoFolder>? = null
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            settingsStore.settings
                .distinctUntilChangedBy { Pair(it.respectNomedia, it.showHiddenFiles) }
                .drop(1)
                .collect { applyCachedFolders() }
        }
    }

    private fun isShowAllMode(): Boolean {
        val s = settingsStore.settings.value
        return !s.respectNomedia || s.showHiddenFiles
    }

    private fun updateVisibleFolders(list: List<VideoFolder>) {
        _folders.value = list
        val openPath = _currentFolderPath.value
        if (openPath != null && list.isNotEmpty() && list.none { it.path == openPath }) {
            _currentFolderPath.value = null
            _searchQuery.value = ""
        }
    }

    private fun applyCachedFolders() {
        val target = if (isShowAllMode()) cachedAll else cachedNormal
        if (target != null) {
            updateVisibleFolders(target)
        } else {
            refreshLibrary(showSpinner = false)
        }
    }

    fun refreshLibrary(showSpinner: Boolean = true) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (showSpinner) _isRefreshing.value = true
            try {
                val app = getApplication<Application>()
                val mediaItems = withContext(Dispatchers.IO) { VideoScanner.queryMediaStore(app) }
                if (isShowAllMode()) {
                    val all = withContext(Dispatchers.IO) { VideoScanner.buildAll(mediaItems) }
                    cachedAll = all
                    updateVisibleFolders(all)
                    _isRefreshing.value = false
                    cachedNormal = withContext(Dispatchers.Default) { VideoScanner.buildNormal(mediaItems) }
                } else {
                    val normal = withContext(Dispatchers.IO) { VideoScanner.buildNormal(mediaItems) }
                    cachedNormal = normal
                    updateVisibleFolders(normal)
                    _isRefreshing.value = false
                    cachedAll = withContext(Dispatchers.IO) { VideoScanner.buildAll(mediaItems) }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun openFolder(folder: VideoFolder) {
        _selectedTarget.value = null
        _searchQuery.value = ""
        _currentFolderPath.value = folder.path
    }

    fun closeFolder() {
        _selectedTarget.value = null
        _searchQuery.value = ""
        _currentFolderPath.value = null
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTarget(target: SelectionTarget?) {
        _selectedTarget.value = target
    }

    fun renameSelected(newName: String): Boolean {
        val target = _selectedTarget.value ?: return false
        val ok = VideoFileOps.renameTarget(getApplication(), target, newName)
        if (ok) {
            _selectedTarget.value = null
            refreshLibrary()
        }
        return ok
    }

    fun deleteSelected(): Boolean {
        val target = _selectedTarget.value ?: return false
        val ok = VideoFileOps.deleteTarget(getApplication(), target)
        if (ok) {
            _selectedTarget.value = null
            refreshLibrary()
        }
        return ok
    }

    fun shareSelected(): Boolean {
        val target = _selectedTarget.value ?: return false
        val ok = VideoFileOps.shareTarget(getApplication(), target)
        if (ok) _selectedTarget.value = null
        return ok
    }

    fun playVideo(video: VideoItem, playlist: List<VideoItem>) {
        _selectedTarget.value = null
        val list = if (playlist.isEmpty()) listOf(video) else playlist
        val idx = list.indexOfFirst { it.path == video.path }.coerceAtLeast(0)
        _activePlaylist.value = list
        _activeIndex.value = idx
        settingsStore.setLastVideoPath(video.path)
    }

    fun playExternal(video: VideoItem) {
        _activePlaylist.value = listOf(video)
        _activeIndex.value = 0
    }

    fun resumeLast(): Boolean {
        val lastPath = settingsStore.settings.value.lastVideoPath
        for (folder in _folders.value) {
            val found = if (lastPath != null) folder.videos.firstOrNull { it.path == lastPath } else null
            if (found != null) {
                playVideo(found, folder.videos)
                return true
            }
        }
        val fallbackFolder = _folders.value.firstOrNull() ?: return false
        val first = fallbackFolder.videos.firstOrNull() ?: return false
        playVideo(first, fallbackFolder.videos)
        return true
    }

    fun playNext() {
        val list = _activePlaylist.value
        val next = _activeIndex.value + 1
        if (next in list.indices) {
            _activeIndex.value = next
            settingsStore.setLastVideoPath(list[next].path)
        }
    }

    fun playPrevious() {
        val list = _activePlaylist.value
        val prev = _activeIndex.value - 1
        if (prev in list.indices) {
            _activeIndex.value = prev
            settingsStore.setLastVideoPath(list[prev].path)
        }
    }

    fun closePlayer() {
        _activeIndex.value = -1
        _activePlaylist.value = emptyList()
    }
}
