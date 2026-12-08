// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import com.srvideo.settings.LockType
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.srvideo.settings.SortBy
import com.srvideo.settings.SortOrder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.srvideo.R
import com.srvideo.VideoViewModel
import com.srvideo.media.SelectionTarget
import com.srvideo.media.VideoFolder
import com.srvideo.media.VideoFormatters
import com.srvideo.media.VideoItem
import com.srvideo.media.VideoThumbnailCache

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: VideoViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentFolderPath by viewModel.currentFolderPath.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedTarget by viewModel.selectedTarget.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var isSearchFocused by remember { mutableStateOf(false) }

    fun dismissSearch() {
        viewModel.setSearchQuery("")
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    LaunchedEffect(currentFolderPath) {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val currentFolder = remember(folders, currentFolderPath) {
        folders.firstOrNull { it.path == currentFolderPath }
    }

    val trimmedQuery = remember(searchQuery) { searchQuery.trim() }

    val visibleFolders = remember(folders, settings.lockedFolderPaths, settings.hideLockedFromHome, settings.lockType) {
        if (settings.lockType != LockType.NONE && settings.hideLockedFromHome) {
            folders.filter { it.path !in settings.lockedFolderPaths }
        } else {
            folders
        }
    }

    val filteredFolders = remember(visibleFolders, trimmedQuery, settings.sortBy, settings.sortOrder) {
        val matching = if (trimmedQuery.isEmpty()) visibleFolders
        else visibleFolders.filter { it.name.contains(trimmedQuery, ignoreCase = true) }
        sortFolders(matching, settings.sortBy, settings.sortOrder)
    }

    val searchedRootVideos = remember(visibleFolders, trimmedQuery, settings.sortBy, settings.sortOrder) {
        if (trimmedQuery.isEmpty()) emptyList()
        else sortVideos(
            visibleFolders.flatMap { it.videos }.filter { it.nameWithExt.contains(trimmedQuery, ignoreCase = true) },
            settings.sortBy,
            settings.sortOrder
        )
    }

    val filteredVideos = remember(currentFolder, trimmedQuery, settings.sortBy, settings.sortOrder) {
        val list = currentFolder?.videos.orEmpty()
        val matching = if (trimmedQuery.isEmpty()) list
        else list.filter { it.nameWithExt.contains(trimmedQuery, ignoreCase = true) }
        sortVideos(matching, settings.sortBy, settings.sortOrder)
    }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var infoTarget by remember { mutableStateOf<SelectionTarget?>(null) }
    var pendingUnlockFolder by remember { mutableStateOf<VideoFolder?>(null) }

    BackHandler(
        enabled = selectedTarget != null || isSearchFocused || searchQuery.isNotEmpty() || currentFolder != null
    ) {
        when {
            selectedTarget != null -> viewModel.selectTarget(null)
            isSearchFocused || searchQuery.isNotEmpty() -> dismissSearch()
            else -> viewModel.closeFolder()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (hasPermission && folders.isNotEmpty() && selectedTarget == null) {
                FloatingActionButton(
                    onClick = { viewModel.resumeLast() },
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.resume_play),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .pointerInput(isSearchFocused) {
                    if (isSearchFocused) {
                        detectTapGestures {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    }
                }
        ) {
            HomeTopBar(
                selectedTarget = selectedTarget,
                currentFolder = currentFolder,
                searchQuery = searchQuery,
                isSearchFocused = isSearchFocused,
                isGridMode = settings.isGridMode,
                onSearchChange = viewModel::setSearchQuery,
                onSearchFocusChange = { isSearchFocused = it },
                onClearSearch = ::dismissSearch,
                onDoneSearch = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                sortBy = settings.sortBy,
                sortOrder = settings.sortOrder,
                onSelectSortBy = viewModel.settingsStore::setSortBy,
                onSelectSortOrder = viewModel.settingsStore::setSortOrder,
                onSetGridMode = viewModel.settingsStore::setGridMode,
                onSettingsClick = onSettingsClick,
                onFolderBack = viewModel::closeFolder,
                onCancelSelection = { viewModel.selectTarget(null) },
                onRenameClick = { showRenameDialog = true },
                onInfoClick = { infoTarget = selectedTarget },
                onDeleteClick = { showDeleteDialog = true },
                onShareClick = {
                    if (!viewModel.shareSelected()) {
                        Toast.makeText(context, context.getString(R.string.share_failed), Toast.LENGTH_SHORT).show()
                    }
                }
            )

            if (!hasPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.permission_required),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onRequestPermission) {
                            Text(stringResource(R.string.grant_permission))
                        }
                    }
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refreshLibrary() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (currentFolder == null) {
                        if (filteredFolders.isEmpty() && searchedRootVideos.isEmpty()) {
                            EmptyState(
                                text = stringResource(R.string.empty_videos),
                                onTap = {
                                    if (isSearchFocused) {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                }
                            )
                        } else if (settings.isGridMode) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 92.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(filteredFolders, key = { "f_${it.path}" }) { folder ->
                                    val isSelected = (selectedTarget as? SelectionTarget.FolderTarget)?.folder?.path == folder.path
                                    val isLockedFolder = settings.lockType != LockType.NONE && folder.path in settings.lockedFolderPaths
                                    FolderGridItem(
                                        folder = folder,
                                        selected = isSelected,
                                        locked = isLockedFolder,
                                        onClick = {
                                            if (selectedTarget != null) viewModel.selectTarget(null)
                                            else if (isLockedFolder) pendingUnlockFolder = folder
                                            else viewModel.openFolder(folder)
                                        },
                                        onLongClick = { viewModel.selectTarget(SelectionTarget.FolderTarget(folder)) }
                                    )
                                }
                                items(searchedRootVideos, key = { "v_${it.path}" }) { video ->
                                    val isSelected = (selectedTarget as? SelectionTarget.VideoTarget)?.video?.path == video.path
                                    val isLastPlayed = video.path == settings.lastVideoPath
                                    VideoGridItem(
                                        video = video,
                                        selected = isSelected,
                                        isLastPlayed = isLastPlayed,
                                        onClick = {
                                            if (selectedTarget != null) viewModel.selectTarget(null)
                                            else viewModel.playVideo(video, searchedRootVideos)
                                        },
                                        onLongClick = { viewModel.selectTarget(SelectionTarget.VideoTarget(video)) }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredFolders, key = { "f_${it.path}" }) { folder ->
                                    val isSelected = (selectedTarget as? SelectionTarget.FolderTarget)?.folder?.path == folder.path
                                    val isLockedFolder = settings.lockType != LockType.NONE && folder.path in settings.lockedFolderPaths
                                    FolderListItem(
                                        folder = folder,
                                        selected = isSelected,
                                        locked = isLockedFolder,
                                        onClick = {
                                            if (selectedTarget != null) viewModel.selectTarget(null)
                                            else if (isLockedFolder) pendingUnlockFolder = folder
                                            else viewModel.openFolder(folder)
                                        },
                                        onLongClick = { viewModel.selectTarget(SelectionTarget.FolderTarget(folder)) }
                                    )
                                }
                                items(searchedRootVideos, key = { "v_${it.path}" }) { video ->
                                    val isSelected = (selectedTarget as? SelectionTarget.VideoTarget)?.video?.path == video.path
                                    val isLastPlayed = video.path == settings.lastVideoPath
                                    VideoListItem(
                                        video = video,
                                        selected = isSelected,
                                        isLastPlayed = isLastPlayed,
                                        onClick = {
                                            if (selectedTarget != null) viewModel.selectTarget(null)
                                            else viewModel.playVideo(video, searchedRootVideos)
                                        },
                                        onLongClick = { viewModel.selectTarget(SelectionTarget.VideoTarget(video)) }
                                    )
                                }
                            }
                        }
                    } else {
                        if (filteredVideos.isEmpty()) {
                            EmptyState(
                                text = stringResource(R.string.empty_videos),
                                onTap = {
                                    if (isSearchFocused) {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                }
                            )
                        } else if (settings.isGridMode) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 92.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(filteredVideos, key = { it.path }) { video ->
                                    val isSelected = (selectedTarget as? SelectionTarget.VideoTarget)?.video?.path == video.path
                                    val isLastPlayed = video.path == settings.lastVideoPath
                                    VideoGridItem(
                                        video = video,
                                        selected = isSelected,
                                        isLastPlayed = isLastPlayed,
                                        onClick = {
                                            if (selectedTarget != null) viewModel.selectTarget(null)
                                            else viewModel.playVideo(video, filteredVideos)
                                        },
                                        onLongClick = { viewModel.selectTarget(SelectionTarget.VideoTarget(video)) }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredVideos, key = { it.path }) { video ->
                                    val isSelected = (selectedTarget as? SelectionTarget.VideoTarget)?.video?.path == video.path
                                    val isLastPlayed = video.path == settings.lastVideoPath
                                    VideoListItem(
                                        video = video,
                                        selected = isSelected,
                                        isLastPlayed = isLastPlayed,
                                        onClick = {
                                            if (selectedTarget != null) viewModel.selectTarget(null)
                                            else viewModel.playVideo(video, filteredVideos)
                                        },
                                        onLongClick = { viewModel.selectTarget(SelectionTarget.VideoTarget(video)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog && selectedTarget != null) {
        val currentName = when (val t = selectedTarget) {
            is SelectionTarget.FolderTarget -> t.folder.name
            is SelectionTarget.VideoTarget -> t.video.nameNoExt
            null -> ""
        }
        RenameDialog(
            initial = currentName,
            onSave = { name ->
                if (!viewModel.renameSelected(name)) {
                    Toast.makeText(context, context.getString(R.string.rename_failed), Toast.LENGTH_SHORT).show()
                }
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showDeleteDialog && selectedTarget != null) {
        val itemName = when (val t = selectedTarget) {
            is SelectionTarget.FolderTarget -> t.folder.name
            is SelectionTarget.VideoTarget -> t.video.nameWithExt
            null -> ""
        }
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.delete_confirm_title, itemName)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    if (!viewModel.deleteSelected()) {
                        Toast.makeText(context, context.getString(R.string.delete_failed), Toast.LENGTH_SHORT).show()
                    }
                    showDeleteDialog = false
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    infoTarget?.let { target ->
        InfoDialog(
            target = target,
            onDismiss = {
                infoTarget = null
                viewModel.selectTarget(null)
            }
        )
    }

    pendingUnlockFolder?.let { lockedFolder ->
        VaultUnlockDialog(
            lockType = settings.lockType,
            targetLength = settings.lockLength,
            biometricEnabled = settings.biometricEnabled,
            onVerify = { viewModel.settingsStore.verifyVaultSecret(it) },
            onUnlocked = {
                pendingUnlockFolder = null
                viewModel.openFolder(lockedFolder)
            },
            onDismiss = { pendingUnlockFolder = null }
        )
    }


}

@Composable
private fun HomeTopBar(
    selectedTarget: SelectionTarget?,
    currentFolder: VideoFolder?,
    searchQuery: String,
    isSearchFocused: Boolean,
    isGridMode: Boolean,
    sortBy: SortBy,
    sortOrder: SortOrder,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onClearSearch: () -> Unit,
    onDoneSearch: () -> Unit,
    onSelectSortBy: (SortBy) -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onSetGridMode: (Boolean) -> Unit,
    onSettingsClick: () -> Unit,
    onFolderBack: () -> Unit,
    onCancelSelection: () -> Unit,
    onRenameClick: () -> Unit,
    onInfoClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: () -> Unit
) {
    var showViewSortPopup by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (selectedTarget != null) {
            CircleHeaderButton(onClick = onCancelSelection) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
            }
            Spacer(modifier = Modifier.weight(1f))
            CircleHeaderButton(onClick = onRenameClick) {
                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.rename))
            }
            CircleHeaderButton(onClick = onInfoClick) {
                Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.info))
            }
            CircleHeaderButton(onClick = onDeleteClick) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete))
            }
            CircleHeaderButton(onClick = onShareClick) {
                Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share))
            }
        } else {
            if (currentFolder != null) {
                CircleHeaderButton(onClick = onFolderBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            } else {
                Surface(
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.video_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            val searchActive = isSearchFocused || searchQuery.isNotEmpty()
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (searchActive) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onClearSearch)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty() && !isSearchFocused) {
                            Text(
                                text = currentFolder?.name ?: stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onDoneSearch() }),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { onSearchFocusChange(it.isFocused) }
                        )
                    }
                }
            }

            Box {
                CircleHeaderButton(onClick = { showViewSortPopup = !showViewSortPopup }) {
                    Icon(
                        imageVector = if (isGridMode) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                        contentDescription = stringResource(R.string.sort_by)
                    )
                }
                ViewSortPopup(
                    expanded = showViewSortPopup,
                    sortBy = sortBy,
                    sortOrder = sortOrder,
                    isGridMode = isGridMode,
                    onSelectSortBy = onSelectSortBy,
                    onSelectSortOrder = onSelectSortOrder,
                    onSetGridMode = onSetGridMode,
                    onDismiss = { showViewSortPopup = false }
                )
            }
            CircleHeaderButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.settings)
                )
            }
        }
    }
}

@Composable
internal fun CircleHeaderButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderListItem(
    folder: VideoFolder,
    selected: Boolean,
    locked: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.background
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            modifier = Modifier.size(60.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetaPill(stringResource(R.string.video_count, folder.videoCount))
                MetaPill(VideoFormatters.formatSize(folder.totalSizeBytes))
            }
        }

        if (locked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGridItem(
    folder: VideoFolder,
    selected: Boolean,
    locked: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.background
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(86.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            if (locked) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(15.dp)
                )
            }
        }
        Text(
            text = folder.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.video_count, folder.videoCount),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VideoListItem(
    video: VideoItem,
    selected: Boolean,
    isLastPlayed: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val titleColor = if (isLastPlayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.background
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VideoThumbnailBox(
            video = video,
            modifier = Modifier
                .width(126.dp)
                .aspectRatio(16f / 10f)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = video.nameWithExt,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetaPill(VideoFormatters.formatSize(video.sizeBytes), highlighted = isLastPlayed)
                MetaPill(VideoFormatters.formatQuality(video.width, video.height), highlighted = isLastPlayed)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VideoGridItem(
    video: VideoItem,
    selected: Boolean,
    isLastPlayed: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val titleColor = if (isLastPlayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.background
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        VideoThumbnailBox(
            video = video,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
        )
        Text(
            text = video.nameWithExt,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = titleColor
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MetaPill(VideoFormatters.formatSize(video.sizeBytes), highlighted = isLastPlayed)
            MetaPill(VideoFormatters.formatQuality(video.width, video.height), highlighted = isLastPlayed)
        }
    }
}

@Composable
internal fun VideoThumbnailBox(
    video: VideoItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(video.path) { mutableStateOf<ImageBitmap?>(VideoThumbnailCache.peek(video.path)) }

    LaunchedEffect(video.path) {
        if (bitmap == null) {
            bitmap = VideoThumbnailCache.load(context, video)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }

        if (video.durationMs > 0L) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.72f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Text(
                    text = VideoFormatters.formatDuration(video.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun MetaPill(text: String, highlighted: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1
        )
    }
}

@Composable
internal fun EmptyState(text: String, onTap: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .pointerInput(Unit) {
                detectTapGestures { onTap() }
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RenameDialog(
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var fieldValue by remember(initial) {
        mutableStateOf(
            TextFieldValue(
                text = initial,
                selection = TextRange(initial.length)
            )
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
                value = fieldValue,
                onValueChange = { next ->
                    fieldValue = next.copy(text = next.text.replace("\n", ""))
                },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                label = { Text(stringResource(R.string.new_name)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(fieldValue.text) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun InfoDialog(
    target: SelectionTarget,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.info)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (target) {
                    is SelectionTarget.FolderTarget -> {
                        InfoLine(stringResource(R.string.info_name), target.folder.name)
                        InfoLine(stringResource(R.string.info_count), target.folder.videoCount.toString())
                        InfoLine(stringResource(R.string.info_size), VideoFormatters.formatSize(target.folder.totalSizeBytes))
                        InfoLine(stringResource(R.string.info_path), target.folder.path)
                    }
                    is SelectionTarget.VideoTarget -> {
                        InfoLine(stringResource(R.string.info_name), target.video.nameWithExt)
                        InfoLine(stringResource(R.string.info_size), VideoFormatters.formatSize(target.video.sizeBytes))
                        InfoLine(stringResource(R.string.info_quality), VideoFormatters.formatQuality(target.video.width, target.video.height))
                        InfoLine(stringResource(R.string.info_duration), VideoFormatters.formatDuration(target.video.durationMs))
                        InfoLine(stringResource(R.string.info_path), target.video.path)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.ok))
            }
        }
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}


private fun sortFolders(
    folders: List<VideoFolder>,
    sortBy: SortBy,
    sortOrder: SortOrder
): List<VideoFolder> {
    val sorted = when (sortBy) {
        SortBy.TITLE -> folders.sortedBy { it.name.lowercase() }
        SortBy.DATE -> folders.sortedWith(compareBy<VideoFolder> { it.lastModifiedMs }.thenBy { it.name.lowercase() })
        SortBy.SIZE -> folders.sortedWith(compareBy<VideoFolder> { it.totalSizeBytes }.thenBy { it.name.lowercase() })
    }
    return if (sortOrder == SortOrder.DESCENDING) sorted.asReversed() else sorted
}

private fun sortVideos(
    videos: List<VideoItem>,
    sortBy: SortBy,
    sortOrder: SortOrder
): List<VideoItem> {
    val sorted = when (sortBy) {
        SortBy.TITLE -> videos.sortedBy { it.nameWithExt.lowercase() }
        SortBy.DATE -> videos.sortedWith(compareBy<VideoItem> { it.dateModifiedMs }.thenBy { it.nameWithExt.lowercase() })
        SortBy.SIZE -> videos.sortedWith(compareBy<VideoItem> { it.sizeBytes }.thenBy { it.nameWithExt.lowercase() })
    }
    return if (sortOrder == SortOrder.DESCENDING) sorted.asReversed() else sorted
}

@Composable
private fun ViewSortPopup(
    expanded: Boolean,
    sortBy: SortBy,
    sortOrder: SortOrder,
    isGridMode: Boolean,
    onSelectSortBy: (SortBy) -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onSetGridMode: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded
    if (!visibleState.currentState && !visibleState.targetState) return

    val offsetPx = with(LocalDensity.current) { IntOffset(0, 48.dp.roundToPx()) }

    Popup(
        alignment = Alignment.TopEnd,
        offset = offsetPx,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(140, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.92f,
                    transformOrigin = TransformOrigin(1f, 0f),
                    animationSpec = tween(160, easing = FastOutSlowInEasing)
                ),
            exit = fadeOut(tween(110)) +
                scaleOut(
                    targetScale = 0.92f,
                    transformOrigin = TransformOrigin(1f, 0f),
                    animationSpec = tween(110)
                )
        ) {
            Surface(
                modifier = Modifier.width(236.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PopupMenuRow(
                        icon = Icons.Rounded.SortByAlpha,
                        label = stringResource(R.string.sort_title),
                        selected = sortBy == SortBy.TITLE,
                        onClick = { onSelectSortBy(SortBy.TITLE) }
                    )
                    PopupMenuRow(
                        icon = Icons.Rounded.Schedule,
                        label = stringResource(R.string.sort_date),
                        selected = sortBy == SortBy.DATE,
                        onClick = { onSelectSortBy(SortBy.DATE) }
                    )
                    PopupMenuRow(
                        icon = Icons.Rounded.Storage,
                        label = stringResource(R.string.sort_size),
                        selected = sortBy == SortBy.SIZE,
                        onClick = { onSelectSortBy(SortBy.SIZE) }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OrderToggleChip(
                            icon = Icons.Rounded.ArrowUpward,
                            label = stringResource(R.string.sort_ascending),
                            selected = sortOrder == SortOrder.ASCENDING,
                            onClick = { onSelectSortOrder(SortOrder.ASCENDING) },
                            modifier = Modifier.weight(1f)
                        )
                        OrderToggleChip(
                            icon = Icons.Rounded.ArrowDownward,
                            label = stringResource(R.string.sort_descending),
                            selected = sortOrder == SortOrder.DESCENDING,
                            onClick = { onSelectSortOrder(SortOrder.DESCENDING) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    PopupMenuRow(
                        icon = Icons.Rounded.GridView,
                        label = stringResource(R.string.grid_mode),
                        selected = isGridMode,
                        onClick = { onSetGridMode(true) }
                    )
                    PopupMenuRow(
                        icon = Icons.AutoMirrored.Rounded.ViewList,
                        label = stringResource(R.string.list_mode),
                        selected = !isGridMode,
                        onClick = { onSetGridMode(false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PopupMenuRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun OrderToggleChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
