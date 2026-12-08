// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srvideo.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.srvideo.R
import com.srvideo.settings.DefaultRotation
import com.srvideo.settings.LockType
import com.srvideo.settings.SettingsStore
import com.srvideo.settings.ThemeMode
import androidx.compose.material.icons.rounded.Lock

private enum class ItemPosition { TOP, MIDDLE, BOTTOM, SINGLE }

private fun groupItemShape(
    position: ItemPosition,
    cornerRadius: Dp = 20.dp,
    innerRadius: Dp = 4.dp
): RoundedCornerShape = when (position) {
    ItemPosition.SINGLE -> RoundedCornerShape(cornerRadius)
    ItemPosition.TOP -> RoundedCornerShape(cornerRadius, cornerRadius, innerRadius, innerRadius)
    ItemPosition.MIDDLE -> RoundedCornerShape(innerRadius)
    ItemPosition.BOTTOM -> RoundedCornerShape(innerRadius, innerRadius, cornerRadius, cornerRadius)
}

@Composable
private fun FlatGroupCard(
    shape: RoundedCornerShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsStore: SettingsStore,
    onOpenVault: () -> Unit = {},
    onLanguageChanged: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var themeExpanded by remember { mutableStateOf(false) }
    var subtitleExpanded by remember { mutableStateOf(false) }
    var showRotationPopup by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showVaultSetup by remember { mutableStateOf(false) }
    var showVaultUnlock by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (themeExpanded) 180f else 0f,
        label = "themeChevron"
    )
    val subtitleChevronRotation by animateFloatAsState(
        targetValue = if (subtitleExpanded) 180f else 0f,
        label = "subtitleChevron"
    )

    fun ensureAllFilesAccessIfNeeded(enablingHidden: Boolean) {
        if (enablingHidden && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    FlatGroupCard(
                        shape = groupItemShape(if (themeExpanded) ItemPosition.TOP else ItemPosition.SINGLE),
                        onClick = { themeExpanded = !themeExpanded }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingIconBadge(icon = Icons.Rounded.Palette, highlighted = themeExpanded)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.theme),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = themeDisplayName(settings.themeMode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.rotate(chevronRotation)
                            )
                        }
                    }

                    AnimatedVisibility(visible = themeExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            SelectableGroupRow(
                                position = ItemPosition.MIDDLE,
                                label = stringResource(R.string.follow_system),
                                icon = Icons.Rounded.BrightnessAuto,
                                selected = settings.themeMode == ThemeMode.SYSTEM,
                                onClick = { settingsStore.setThemeMode(ThemeMode.SYSTEM) }
                            )
                            SelectableGroupRow(
                                position = ItemPosition.MIDDLE,
                                label = stringResource(R.string.light_mode),
                                icon = Icons.Rounded.LightMode,
                                selected = settings.themeMode == ThemeMode.LIGHT,
                                onClick = { settingsStore.setThemeMode(ThemeMode.LIGHT) }
                            )
                            SelectableGroupRow(
                                position = ItemPosition.MIDDLE,
                                label = stringResource(R.string.dark_mode),
                                icon = Icons.Rounded.DarkMode,
                                selected = settings.themeMode == ThemeMode.DARK,
                                onClick = { settingsStore.setThemeMode(ThemeMode.DARK) }
                            )
                            SelectableGroupRow(
                                position = ItemPosition.BOTTOM,
                                label = stringResource(R.string.amoled_mode),
                                icon = Icons.Rounded.Contrast,
                                selected = settings.themeMode == ThemeMode.AMOLED,
                                onClick = { settingsStore.setThemeMode(ThemeMode.AMOLED) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    FlatGroupCard(
                        shape = groupItemShape(ItemPosition.SINGLE),
                        onClick = { showRotationPopup = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingIconBadge(icon = Icons.Rounded.ScreenRotation, highlighted = showRotationPopup)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.default_rotation),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = rotationDisplayName(settings.defaultRotation),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    DefaultRotationPopup(
                        expanded = showRotationPopup,
                        current = settings.defaultRotation,
                        onSelect = { rotation ->
                            settingsStore.setDefaultRotation(rotation)
                            showRotationPopup = false
                        },
                        onDismiss = { showRotationPopup = false }
                    )
                }

                FlatGroupCard(
                    shape = groupItemShape(ItemPosition.SINGLE),
                    onClick = {
                        if (settings.lockType == LockType.NONE) {
                            showVaultSetup = true
                        } else {
                            showVaultUnlock = true
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingIconBadge(icon = Icons.Rounded.Lock)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.encrypt_folder),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (settings.lockType != LockType.NONE && settings.lockedFolderPaths.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.locked_count, settings.lockedFolderPaths.size),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    FlatGroupCard(
                        shape = groupItemShape(if (subtitleExpanded) ItemPosition.TOP else ItemPosition.SINGLE),
                        onClick = { subtitleExpanded = !subtitleExpanded }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingIconBadge(icon = Icons.Rounded.Subtitles, highlighted = subtitleExpanded)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.subtitle_options),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${settings.subtitleSizeSp.roundToInt()}sp",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.rotate(subtitleChevronRotation)
                            )
                        }
                    }

                    AnimatedVisibility(visible = subtitleExpanded) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = groupItemShape(ItemPosition.BOTTOM),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 88.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF14161A))
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.subtitle_preview),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = settings.subtitleSizeSp.sp,
                                             lineHeight = (settings.subtitleSizeSp * 1.25f).sp,
                                            fontWeight = FontWeight.Bold,
                                            shadow = Shadow(
                                                color = Color.Black,
                                                offset = Offset(0f, 1.5f),
                                                blurRadius = 6f
                                            )
                                        ),
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.subtitle_size),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${settings.subtitleSizeSp.roundToInt()}sp",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { settingsStore.setSubtitleSizeSp(15f) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }

                                CompactSlider(
                                    value = settings.subtitleSizeSp,
                                    valueRange = 15f..40f,
                                    onValueChange = { raw ->
                                        settingsStore.setSubtitleSizeSp(raw.roundToInt().toFloat())
                                    }
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SwitchGroupRow(
                        position = ItemPosition.TOP,
                        title = stringResource(R.string.respect_nomedia),
                        subtitle = stringResource(R.string.respect_nomedia_sub),
                        icon = Icons.Rounded.VisibilityOff,
                        checked = settings.respectNomedia,
                        onCheckedChange = { checked ->
                            settingsStore.setRespectNomedia(checked)
                            ensureAllFilesAccessIfNeeded(!checked)
                        }
                    )
                    SwitchGroupRow(
                        position = ItemPosition.BOTTOM,
                        title = stringResource(R.string.show_hidden_files),
                        subtitle = stringResource(R.string.show_hidden_files_sub),
                        icon = Icons.Rounded.Visibility,
                        checked = settings.showHiddenFiles,
                        onCheckedChange = { checked ->
                            settingsStore.setShowHiddenFiles(checked)
                            ensureAllFilesAccessIfNeeded(checked)
                        }
                    )
                }

                SettingSingleCard(
                    title = stringResource(R.string.language),
                    subtitle = languageDisplayName(settings.languageCode),
                    icon = Icons.Rounded.Language,
                    onClick = { showLanguageDialog = true },
                    trailing = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = stringResource(R.string.footer_copyright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }

    if (showLanguageDialog) {
        LanguageDialog(
            current = settings.languageCode,
            onSelect = { code ->
                val changed = code != settings.languageCode
                settingsStore.setLanguage(code)
                showLanguageDialog = false
                if (changed) onLanguageChanged()
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showVaultSetup) {
        VaultSetupDialog(
            initialType = settings.lockType,
            initialBiometric = settings.biometricEnabled,
            onSave = { type, secret, bio ->
                settingsStore.setVaultLock(type, secret, bio)
                showVaultSetup = false
                onOpenVault()
            },
            onDismiss = { showVaultSetup = false }
        )
    }

    if (showVaultUnlock) {
        VaultUnlockDialog(
            lockType = settings.lockType,
            targetLength = settings.lockLength,
            biometricEnabled = settings.biometricEnabled,
            onVerify = { settingsStore.verifyVaultSecret(it) },
            onUnlocked = {
                showVaultUnlock = false
                onOpenVault()
            },
            onDismiss = { showVaultUnlock = false }
        )
    }
}

@Composable
private fun DefaultRotationPopup(
    expanded: Boolean,
    current: DefaultRotation,
    onSelect: (DefaultRotation) -> Unit,
    onDismiss: () -> Unit
) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded
    if (!visibleState.currentState && !visibleState.targetState) return

    val offsetPx = with(LocalDensity.current) { IntOffset(0, 64.dp.roundToPx()) }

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
            Column(
                modifier = Modifier.width(184.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(
                    Triple(ItemPosition.TOP, stringResource(R.string.rotation_video), DefaultRotation.VIDEO),
                    Triple(ItemPosition.MIDDLE, stringResource(R.string.rotation_portrait), DefaultRotation.PORTRAIT),
                    Triple(ItemPosition.BOTTOM, stringResource(R.string.rotation_landscape), DefaultRotation.LANDSCAPE)
                ).forEach { (pos, label, value) ->
                    val selected = current == value
                    val shape = groupItemShape(pos, cornerRadius = 18.dp, innerRadius = 4.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable { onSelect(value) },
                        shape = shape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingIconBadge(
    icon: ImageVector,
    highlighted: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SelectableGroupRow(
    position: ItemPosition,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer
) {
    FlatGroupCard(
        shape = groupItemShape(position, cornerRadius = cornerRadius),
        containerColor = containerColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                SettingIconBadge(icon = icon, highlighted = selected)
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun SwitchGroupRow(
    position: ItemPosition,
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    FlatGroupCard(
        shape = groupItemShape(position),
        onClick = { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingIconBadge(icon = icon, highlighted = checked)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.scale(0.85f)
            )
        }
    }
}

@Composable
private fun SettingSingleCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    icon: ImageVector,
    highlighted: Boolean = false,
    trailing: @Composable () -> Unit
) {
    FlatGroupCard(
        shape = groupItemShape(ItemPosition.SINGLE),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingIconBadge(icon = icon, highlighted = highlighted)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun LanguageDialog(current: String?, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.language),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf(
                    Triple(ItemPosition.TOP, stringResource(R.string.follow_system_language), null),
                    Triple(ItemPosition.MIDDLE, stringResource(R.string.indonesian), "in"),
                    Triple(ItemPosition.BOTTOM, stringResource(R.string.english), "en")
                ).forEach { (pos, label, code) ->
                    val selected = current == code
                    SelectableGroupRow(
                        position = pos,
                        label = label,
                        selected = selected,
                        onClick = { onSelect(code) },
                        cornerRadius = 16.dp,
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    )
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun themeDisplayName(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.follow_system)
    ThemeMode.LIGHT -> stringResource(R.string.light_mode)
    ThemeMode.DARK -> stringResource(R.string.dark_mode)
    ThemeMode.AMOLED -> stringResource(R.string.amoled_mode)
}

@Composable
private fun rotationDisplayName(rotation: DefaultRotation): String = when (rotation) {
    DefaultRotation.VIDEO -> stringResource(R.string.rotation_video)
    DefaultRotation.PORTRAIT -> stringResource(R.string.rotation_portrait)
    DefaultRotation.LANDSCAPE -> stringResource(R.string.rotation_landscape)
}

@Composable
fun languageDisplayName(code: String?): String = when (code) {
    "in" -> stringResource(R.string.indonesian)
    "en" -> stringResource(R.string.english)
    else -> stringResource(R.string.follow_system_language)
}
