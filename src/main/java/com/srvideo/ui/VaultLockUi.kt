// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.srvideo.R
import com.srvideo.VideoViewModel
import com.srvideo.media.VideoFolder
import com.srvideo.media.VideoFormatters
import com.srvideo.settings.LockType
import kotlinx.coroutines.delay

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

fun canUseBiometric(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
    if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bm = context.getSystemService(BiometricManager::class.java) ?: return false
        return bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
    }
    return true
}

private fun launchSystemBiometric(
    activity: Activity,
    title: String,
    subtitle: String,
    cancelText: String,
    onSuccess: () -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val builder = BiometricPrompt.Builder(activity)
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButton(cancelText, activity.mainExecutor) { _, _ -> }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        builder.setConfirmationRequired(false)
    }
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
            onSuccess()
        }
    }
    try {
        builder.build().authenticate(CancellationSignal(), activity.mainExecutor, callback)
    } catch (_: Exception) {
    }
}

@Composable
private fun PatternLockGrid(
    onPatternComplete: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    val activeDots = remember { mutableStateListOf<Int>() }
    var fingerPos by remember { mutableStateOf<Offset?>(null) }

    val activeColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val idleDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val haloColor = activeColor.copy(alpha = 0.18f)

    Canvas(
        modifier = modifier
            .size(216.dp)
            .pointerInput(Unit) {
                val cellW = size.width / 3f
                val cellH = size.height / 3f
                val hitRadius = minOf(cellW, cellH) * 0.36f
                fun dotCenter(index: Int): Offset {
                    val col = index % 3
                    val row = index / 3
                    return Offset(col * cellW + cellW / 2f, row * cellH + cellH / 2f)
                }
                fun findHit(pos: Offset): Int? {
                    for (i in 0 until 9) {
                        if ((pos - dotCenter(i)).getDistance() <= hitRadius) return i
                    }
                    return null
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    activeDots.clear()
                    findHit(down.position)?.let { activeDots.add(it) }
                    fingerPos = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.pressed) {
                            change.consume()
                            fingerPos = change.position
                            findHit(change.position)?.let { idx ->
                                if (idx !in activeDots) activeDots.add(idx)
                            }
                        } else {
                            change.consume()
                            break
                        }
                    }
                    fingerPos = null
                    if (activeDots.isNotEmpty()) {
                        onPatternComplete(activeDots.joinToString(""))
                    }
                    activeDots.clear()
                }
            }
    ) {
        val cellW = size.width / 3f
        val cellH = size.height / 3f
        fun dotCenter(index: Int): Offset {
            val col = index % 3
            val row = index / 3
            return Offset(col * cellW + cellW / 2f, row * cellH + cellH / 2f)
        }

        if (activeDots.size >= 2) {
            for (i in 0 until activeDots.lastIndex) {
                drawLine(
                    color = activeColor,
                    start = dotCenter(activeDots[i]),
                    end = dotCenter(activeDots[i + 1]),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        val tail = fingerPos
        if (tail != null && activeDots.isNotEmpty()) {
            drawLine(
                color = activeColor.copy(alpha = 0.6f),
                start = dotCenter(activeDots.last()),
                end = tail,
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        for (i in 0 until 9) {
            val center = dotCenter(i)
            val active = i in activeDots
            if (active) {
                drawCircle(color = haloColor, radius = 22.dp.toPx(), center = center)
            }
            drawCircle(
                color = if (active) activeColor else idleDotColor,
                radius = if (active) 9.dp.toPx() else 7.dp.toPx(),
                center = center
            )
        }
    }
}

@Composable
private fun NumericKeypad(
    showBiometricButton: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometricClick: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { digit ->
                    KeypadButton(onClick = { onDigit(digit) }) {
                        Text(
                            text = digit,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showBiometricButton) {
                KeypadButton(onClick = onBiometricClick, containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = stringResource(R.string.use_fingerprint),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(54.dp))
            }
            KeypadButton(onClick = { onDigit("0") }) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            KeypadButton(onClick = onBackspace) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = stringResource(R.string.cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun KeypadButton(
    onClick: () -> Unit,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
fun VaultSetupDialog(
    initialType: LockType,
    initialBiometric: Boolean,
    onSave: (LockType, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val biometricSupported = remember(context) { canUseBiometric(context) }
    var selectedType by remember {
        mutableStateOf(if (initialType == LockType.NONE) LockType.PATTERN else initialType)
    }
    var pinInput by remember { mutableStateOf("") }
    var patternInput by remember { mutableStateOf("") }
    var useBiometric by remember { mutableStateOf(initialBiometric && biometricSupported) }

    val currentSecret = if (selectedType == LockType.PIN) pinInput else patternInput

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.setup_lock),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Pair(LockType.PATTERN, stringResource(R.string.lock_pattern)),
                        Pair(LockType.PIN, stringResource(R.string.lock_pin))
                    ).forEach { (type, label) ->
                        val active = selectedType == type
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedType = type },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (selectedType == LockType.PATTERN) {
                    Text(
                        text = if (patternInput.isEmpty()) stringResource(R.string.pattern_hint) else "•".repeat(patternInput.length),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (patternInput.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    )
                    PatternLockGrid(
                        onPatternComplete = { patternInput = it },
                        isError = false
                    )
                } else {
                    Text(
                        text = if (pinInput.isEmpty()) stringResource(R.string.pin_hint) else "•".repeat(pinInput.length),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (pinInput.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    )
                    NumericKeypad(
                        showBiometricButton = false,
                        onDigit = { d -> if (pinInput.length < 12) pinInput += d },
                        onBackspace = { if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1) },
                        onBiometricClick = {}
                    )
                }

                if (biometricSupported) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { useBiometric = !useBiometric },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.use_fingerprint),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = useBiometric,
                                onCheckedChange = { useBiometric = it },
                                modifier = Modifier.scale(0.85f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val canSave = currentSecret.isNotEmpty() ||
                (initialType != LockType.NONE && useBiometric != initialBiometric)
            Button(
                enabled = canSave,
                onClick = { onSave(selectedType, currentSecret, useBiometric) }
            ) {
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
fun VaultUnlockDialog(
    lockType: LockType,
    targetLength: Int,
    biometricEnabled: Boolean,
    onVerify: (String) -> Boolean,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context, view) { view.context.findHostActivity() ?: context.findHostActivity() }
    val showBio = remember(context, biometricEnabled) { biometricEnabled && canUseBiometric(context) }

    val bioTitle = stringResource(R.string.unlock_folder)
    val bioSub = stringResource(R.string.use_fingerprint)
    val bioCancel = stringResource(R.string.cancel)

    var pinInput by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(isError) {
        if (isError) {
            delay(450L)
            isError = false
            pinInput = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(
                    if (lockType == LockType.PIN) R.string.enter_pin else R.string.draw_pattern
                ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isError) {
                    Text(
                        text = stringResource(R.string.wrong_passcode),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (lockType == LockType.PIN) {
                    Text(
                        text = if (pinInput.isEmpty()) " " else "•".repeat(pinInput.length),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (lockType == LockType.PATTERN) {
                    PatternLockGrid(
                        onPatternComplete = { attempt ->
                            if (onVerify(attempt)) {
                                onUnlocked()
                            } else {
                                isError = true
                            }
                        },
                        isError = isError
                    )
                    if (showBio) {
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    activity?.let {
                                        launchSystemBiometric(it, bioTitle, bioSub, bioCancel, onUnlocked)
                                    }
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = stringResource(R.string.use_fingerprint),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                } else {
                    NumericKeypad(
                        showBiometricButton = showBio,
                        onDigit = { digit ->
                            if (!isError) {
                                val next = pinInput + digit
                                pinInput = next
                                if (targetLength > 0 && next.length >= targetLength) {
                                    if (onVerify(next)) {
                                        onUnlocked()
                                    } else {
                                        isError = true
                                    }
                                }
                            }
                        },
                        onBackspace = { if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1) },
                        onBiometricClick = {
                            activity?.let {
                                launchSystemBiometric(it, bioTitle, bioSub, bioCancel, onUnlocked)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun VaultScreen(
    viewModel: VideoViewModel,
    onBack: () -> Unit
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentFolderPath by viewModel.currentFolderPath.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isSearchFocused by remember { mutableStateOf(false) }
    var showChangeLockDialog by remember { mutableStateOf(false) }

    val currentFolder = remember(folders, currentFolderPath) {
        folders.firstOrNull { it.path == currentFolderPath }
    }
    val trimmedQuery = remember(searchQuery) { searchQuery.trim() }
    val filteredFolders = remember(folders, trimmedQuery) {
        if (trimmedQuery.isEmpty()) folders
        else folders.filter { it.name.contains(trimmedQuery, ignoreCase = true) }
    }
    val filteredVideos = remember(currentFolder, trimmedQuery) {
        val list = currentFolder?.videos.orEmpty()
        if (trimmedQuery.isEmpty()) list else list.filter { it.nameWithExt.contains(trimmedQuery, ignoreCase = true) }
    }

    fun dismissSearch() {
        viewModel.setSearchQuery("")
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    LaunchedEffect(currentFolderPath) {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    BackHandler(enabled = true) {
        when {
            isSearchFocused || searchQuery.isNotEmpty() -> dismissSearch()
            currentFolder != null -> viewModel.closeFolder()
            else -> {
                viewModel.closeFolder()
                onBack()
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircleHeaderButton(
                    onClick = {
                        if (currentFolder != null) {
                            viewModel.closeFolder()
                        } else {
                            viewModel.closeFolder()
                            onBack()
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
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
                                    .clickable(onClick = ::dismissSearch)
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
                                    text = currentFolder?.name ?: stringResource(R.string.encrypt_folder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = viewModel::setSearchQuery,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                ),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isSearchFocused = it.isFocused }
                            )
                        }
                    }
                }

                CircleHeaderButton(onClick = { viewModel.settingsStore.setGridMode(!settings.isGridMode) }) {
                    Icon(
                        imageVector = if (settings.isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = stringResource(if (settings.isGridMode) R.string.list_mode else R.string.grid_mode)
                    )
                }
                CircleHeaderButton(onClick = { showChangeLockDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = stringResource(R.string.change_lock)
                    )
                }
            }

            if (currentFolder == null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { viewModel.settingsStore.setHideLockedFromHome(!settings.hideLockedFromHome) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.hide_from_home),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.hide_from_home_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = settings.hideLockedFromHome,
                            onCheckedChange = { viewModel.settingsStore.setHideLockedFromHome(it) },
                            modifier = Modifier.scale(0.85f)
                        )
                    }
                }

                if (filteredFolders.isEmpty()) {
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
                        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filteredFolders, key = { it.path }) { folder ->
                            val isLockedFolder = folder.path in settings.lockedFolderPaths
                            VaultFolderGridItem(
                                folder = folder,
                                isLockedFolder = isLockedFolder,
                                onOpen = { viewModel.openFolder(folder) },
                                onToggleLock = { viewModel.settingsStore.toggleLockedFolder(folder.path) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredFolders, key = { it.path }) { folder ->
                            val isLockedFolder = folder.path in settings.lockedFolderPaths
                            VaultFolderListItem(
                                folder = folder,
                                isLockedFolder = isLockedFolder,
                                onOpen = { viewModel.openFolder(folder) },
                                onToggleLock = { viewModel.settingsStore.toggleLockedFolder(folder.path) }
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
                        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filteredVideos, key = { it.path }) { video ->
                            VideoGridItem(
                                video = video,
                                selected = false,
                                isLastPlayed = video.path == settings.lastVideoPath,
                                onClick = { viewModel.playVideo(video, filteredVideos) },
                                onLongClick = {}
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredVideos, key = { it.path }) { video ->
                            VideoListItem(
                                video = video,
                                selected = false,
                                isLastPlayed = video.path == settings.lastVideoPath,
                                onClick = { viewModel.playVideo(video, filteredVideos) },
                                onLongClick = {}
                            )
                        }
                    }
                }
            }
        }
    }

    if (showChangeLockDialog) {
        VaultSetupDialog(
            initialType = settings.lockType,
            initialBiometric = settings.biometricEnabled,
            onSave = { type, secret, bio ->
                if (secret.isNotEmpty()) {
                    viewModel.settingsStore.setVaultLock(type, secret, bio)
                } else {
                    viewModel.settingsStore.setBiometricEnabled(bio)
                }
                showChangeLockDialog = false
            },
            onDismiss = { showChangeLockDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultFolderListItem(
    folder: VideoFolder,
    isLockedFolder: Boolean,
    onOpen: () -> Unit,
    onToggleLock: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onToggleLock)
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

        Surface(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleLock),
            shape = CircleShape,
            color = if (isLockedFolder) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isLockedFolder) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = if (isLockedFolder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultFolderGridItem(
    folder: VideoFolder,
    isLockedFolder: Boolean,
    onOpen: () -> Unit,
    onToggleLock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onToggleLock)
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
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleLock),
                shape = CircleShape,
                color = if (isLockedFolder) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isLockedFolder) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = if (isLockedFolder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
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
