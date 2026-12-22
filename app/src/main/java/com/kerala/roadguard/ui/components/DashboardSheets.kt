package com.kerala.roadguard.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.kerala.roadguard.ui.motion.AudioWaveformIndicator
import com.kerala.roadguard.ui.motion.pressScaleClickable
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kerala.roadguard.BuildConfig
import com.kerala.roadguard.data.local.PassLogEntity
import com.kerala.roadguard.data.preferences.RadarSettings
import com.kerala.roadguard.radar.AlertRadiusMode
import com.kerala.roadguard.ui.theme.RoadGuardColors
import com.kerala.roadguard.update.AppUpdateInfo
import java.util.Locale

@Composable
private fun SheetHandle() {
    Box(
        modifier = Modifier
            .padding(top = 12.dp, bottom = 16.dp)
            .width(36.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(RoadGuardColors.Stone.copy(alpha = 0.4f))
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    settings: RadarSettings,
    hasFineLocation: Boolean,
    hasBackgroundLocation: Boolean,
    voiceClipCount: Int,
    currentVersionName: String,
    isCheckingUpdate: Boolean,
    onSelectRadiusMode: (AlertRadiusMode) -> Unit,
    onToggleAutoArm: (Boolean) -> Unit,
    onPreviewVoice: () -> Unit,
    onOpenLocationSetup: () -> Unit,
    onToggleUpdateNotifications: (Boolean) -> Unit,
    onCheckForUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = RoadGuardColors.Smoked,
        contentColor = RoadGuardColors.Alabaster,
        dragHandle = { SheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Radar Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = RoadGuardColors.Alabaster
            )
            Spacer(modifier = Modifier.height(20.dp))

            // Alert Distance Segmented Control
            Text(
                text = "ALERT DISTANCE",
                style = MaterialTheme.typography.labelSmall,
                color = RoadGuardColors.Stone
            )
            Spacer(modifier = Modifier.height(10.dp))
            RadiusSegmentedControl(
                selectedMode = settings.alertRadiusMode,
                onSelect = onSelectRadiusMode
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when (settings.alertRadiusMode) {
                    AlertRadiusMode.FIXED_300M -> "Fixed 300 m forward trigger — tight city driving."
                    AlertRadiusMode.FIXED_500M -> "Fixed 500 m forward trigger — highway balance."
                    AlertRadiusMode.SPEED_SCALED -> "18-second dynamic lookahead (clamped 300–700 m)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = RoadGuardColors.StoneMuted
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Preview Voice Alert Card with live animated 5-bar waveform
            var isPreviewPlaying by remember { mutableStateOf(false) }
            LaunchedEffect(isPreviewPlaying) {
                if (isPreviewPlaying) {
                    delay(2200)
                    isPreviewPlaying = false
                }
            }
            val haptics = LocalHapticFeedback.current

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RoadGuardColors.RecessedWell,
                border = BorderStroke(
                    1.dp,
                    if (isPreviewPlaying) RoadGuardColors.Terracotta.copy(alpha = 0.45f) else RoadGuardColors.Hairline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScaleClickable(pressedScale = 0.98f) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isPreviewPlaying = true
                        onPreviewVoice()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(RoadGuardColors.TerracottaTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = RoadGuardColors.Terracotta,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPreviewPlaying) "Playing Voice Clip…" else "Preview Voice Alert",
                            style = MaterialTheme.typography.titleMedium,
                            color = RoadGuardColors.Alabaster
                        )
                        Text(
                            text = "Cycles $voiceClipCount ElevenLabs clips with ducking",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoadGuardColors.Stone
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    AudioWaveformIndicator(isPlaying = isPreviewPlaying)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Auto-arm Android Auto + Location status grouped card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RoadGuardColors.RecessedWell,
                border = BorderStroke(1.dp, RoadGuardColors.Hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = RoadGuardColors.Stone,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-arm on Android Auto",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RoadGuardColors.Alabaster
                            )
                            Text(
                                text = "Starts radar when projection connects",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoadGuardColors.StoneMuted
                            )
                        }
                        Switch(
                            checked = settings.autoArmOnAndroidAuto,
                            onCheckedChange = onToggleAutoArm,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = RoadGuardColors.Alabaster,
                                checkedTrackColor = RoadGuardColors.Terracotta,
                                uncheckedThumbColor = RoadGuardColors.Stone,
                                uncheckedTrackColor = RoadGuardColors.SmokedElevated,
                                uncheckedBorderColor = RoadGuardColors.HairlineStrong
                            )
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = RoadGuardColors.Divider
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenLocationSetup)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = RoadGuardColors.Stone,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Location access",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadGuardColors.Alabaster,
                            modifier = Modifier.weight(1f)
                        )
                        val statusLabel = when {
                            hasBackgroundLocation -> "Always"
                            hasFineLocation -> "While in use"
                            else -> "Needed"
                        }
                        val statusColor = when {
                            hasBackgroundLocation -> RoadGuardColors.Stone
                            hasFineLocation -> RoadGuardColors.Alabaster
                            else -> RoadGuardColors.Terracotta
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = RoadGuardColors.StoneMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (BuildConfig.SUPPORTS_OTA_NOTIFICATIONS) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = RoadGuardColors.Divider
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = RoadGuardColors.Stone,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update notifications",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RoadGuardColors.Alabaster
                                )
                                Text(
                                    text = "Checks over data & Wi-Fi · manual download",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RoadGuardColors.StoneMuted
                                )
                            }
                            Switch(
                                checked = settings.updateNotificationsEnabled,
                                onCheckedChange = onToggleUpdateNotifications,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = RoadGuardColors.Alabaster,
                                    checkedTrackColor = RoadGuardColors.Terracotta,
                                    uncheckedThumbColor = RoadGuardColors.Stone,
                                    uncheckedTrackColor = RoadGuardColors.SmokedElevated,
                                    uncheckedBorderColor = RoadGuardColors.HairlineStrong
                                )
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = RoadGuardColors.Divider
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isCheckingUpdate, onClick = onCheckForUpdate)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = RoadGuardColors.Stone,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isCheckingUpdate) "Checking for updates…" else "Check for updates",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadGuardColors.Alabaster,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "v$currentVersionName",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = RoadGuardColors.StoneMuted
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = RoadGuardColors.StoneMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadiusSegmentedControl(
    selectedMode: AlertRadiusMode,
    onSelect: (AlertRadiusMode) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val entries = AlertRadiusMode.entries
    val selectedIndex = entries.indexOf(selectedMode).coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RoadGuardColors.RecessedWell,
        border = BorderStroke(1.dp, RoadGuardColors.Hairline),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            val pillWidth = maxWidth / entries.size
            val indicatorOffsetX by animateDpAsState(
                targetValue = pillWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "segment_pill_x"
            )

            // Sliding spring-driven active pill indicator
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = RoadGuardColors.SmokedElevated,
                border = BorderStroke(1.dp, RoadGuardColors.SelectionStroke.copy(alpha = 0.85f)),
                modifier = Modifier
                    .offset(x = indicatorOffsetX)
                    .width(pillWidth)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxWidth()) {
                entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (!isSelected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(mode)
                                }
                            }
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isSelected) RoadGuardColors.Alabaster else RoadGuardColors.Stone,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPermissionSheet(
    hasFineLocation: Boolean,
    hasBackgroundLocation: Boolean,
    onRequestForeground: () -> Unit,
    onRequestBackground: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val needsForeground = !hasFineLocation
    val needsBackground = hasFineLocation && !hasBackgroundLocation

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = RoadGuardColors.Smoked,
        contentColor = RoadGuardColors.Alabaster,
        dragHandle = { SheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Calm dark radar-cone vignette inspired by map-preview permission sheets
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = RoadGuardColors.Basalt,
                border = BorderStroke(1.dp, RoadGuardColors.Hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    RadarRingVignette(
                        isArmed = true,
                        showCone = true,
                        modifier = Modifier.size(132.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = when {
                    needsForeground -> "Enable precise location"
                    needsBackground -> "Allow all the time"
                    else -> "Location ready"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = RoadGuardColors.Alabaster,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = when {
                    needsForeground ->
                        "RoadGuard KL collects location data on-device to enable offline Kerala MVD camera awareness alerts and pass logs, even when the app is closed or not in use (including alongside Google Maps and Android Auto). Your location never leaves your phone."
                    needsBackground ->
                        "RoadGuard KL collects location data in the background to keep offline camera awareness alerts active even when the app is closed or not in use — while Google Maps is on screen, the display is off, or Android Auto connects. Choose \"Allow all the time\" to enable this. Your location never leaves your phone."
                    else ->
                        "Precise and background location are enabled. RoadGuard KL runs offline alongside Google Maps and Android Auto."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = RoadGuardColors.Stone,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(22.dp))

            if (needsForeground) {
                Button(
                    onClick = onRequestForeground,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoadGuardColors.Terracotta,
                        contentColor = RoadGuardColors.Alabaster
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = "Allow Location Access",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Not now",
                        color = RoadGuardColors.Stone
                    )
                }
            } else if (needsBackground) {
                Button(
                    onClick = onRequestBackground,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoadGuardColors.Terracotta,
                        contentColor = RoadGuardColors.Alabaster
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = "Open Location Settings",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Keep While Using App",
                        color = RoadGuardColors.Stone
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, RoadGuardColors.HairlineStrong),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Done",
                        color = RoadGuardColors.Alabaster,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraActionSheet(
    pass: PassLogEntity,
    onMarkInactive: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = RoadGuardColors.Smoked,
        contentColor = RoadGuardColors.Alabaster,
        dragHandle = { SheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(RoadGuardColors.RecessedWell),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOff,
                        contentDescription = null,
                        tint = RoadGuardColors.Terracotta,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pass.cameraName,
                        style = MaterialTheme.typography.titleMedium,
                        color = RoadGuardColors.Alabaster
                    )
                    Text(
                        text = "ID: ${pass.cameraId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RoadGuardColors.StoneMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Has this camera been removed or relocated? Marking it inactive mutes future alerts for this spot locally while keeping your saved history.",
                style = MaterialTheme.typography.bodyMedium,
                color = RoadGuardColors.Stone
            )

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onMarkInactive,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoadGuardColors.Terracotta,
                    contentColor = RoadGuardColors.Alabaster
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "Mark Camera Inactive",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Cancel",
                    color = RoadGuardColors.Stone
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAvailableSheet(
    updateInfo: AppUpdateInfo,
    currentVersionName: String,
    isDownloading: Boolean,
    downloadProgress: Float,
    needsInstallPermission: Boolean,
    onInstallClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sizeMb = if (updateInfo.apkSizeBytes > 0) {
        String.format(Locale.ENGLISH, "%.1f MB", updateInfo.apkSizeBytes / (1024.0 * 1024.0))
    } else {
        null
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = RoadGuardColors.Smoked,
        contentColor = RoadGuardColors.Alabaster,
        dragHandle = { SheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(RoadGuardColors.TerracottaTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = RoadGuardColors.Terracotta,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update available",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoadGuardColors.Alabaster
                    )
                    Text(
                        text = buildString {
                            append("v$currentVersionName → v${updateInfo.versionName}")
                            if (sizeMb != null) append(" · $sizeMb")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = RoadGuardColors.Stone
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = updateInfo.releaseNotes,
                style = MaterialTheme.typography.bodyMedium,
                color = RoadGuardColors.Stone
            )

            if (isDownloading) {
                Spacer(modifier = Modifier.height(18.dp))
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    color = RoadGuardColors.Terracotta,
                    trackColor = RoadGuardColors.RecessedWell,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Downloading… ${(downloadProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = RoadGuardColors.StoneMuted
                )
            } else if (needsInstallPermission && !BuildConfig.IS_PLAY_DISTRIBUTION) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Allow RoadGuard KL to install updates once in Android Settings, then tap Install.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RoadGuardColors.Terracotta
                )
            } else if (!BuildConfig.IS_PLAY_DISTRIBUTION) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Downloads only when you tap below (works over mobile data or Wi-Fi).",
                    style = MaterialTheme.typography.bodySmall,
                    color = RoadGuardColors.StoneMuted
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onInstallClick,
                enabled = !isDownloading,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoadGuardColors.Terracotta,
                    contentColor = RoadGuardColors.Alabaster
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = when {
                        isDownloading -> "Downloading…"
                        BuildConfig.IS_PLAY_DISTRIBUTION -> "Update on Google Play"
                        needsInstallPermission -> "Allow Install Source"
                        else -> "Download & Install"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (!isDownloading) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Later",
                        color = RoadGuardColors.Stone
                    )
                }
            }
        }
    }
}
