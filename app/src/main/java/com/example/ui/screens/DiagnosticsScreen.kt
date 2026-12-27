package com.example.ui.screens

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.SegmentedProgressBar
import com.example.ui.components.SpecRow
import com.example.ui.components.ThermalSparkline
import com.example.ui.components.formatBytesToGb
import com.example.ui.components.formatTimeoutLabel
import com.example.ui.theme.MetricCompactStyle
import com.example.ui.theme.MetricDisplayStyle
import com.example.ui.theme.TensorThemeExtras
import com.example.viewmodel.TensorTuneUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DiagnosticsScreen(
    uiState: TensorTuneUiState,
    onRefresh: () -> Unit,
    onOpenSettingsAction: (String, String?) -> Unit,
    onOpenOledInspector: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = uiState.telemetry
    val unit = uiState.preferences.temperatureUnit
    val statusColors = TensorThemeExtras.statusColors
    val haptics = LocalHapticFeedback.current

    var isMotionTestRunning by remember { mutableStateOf(false) }

    val tempAccent = when {
        t.battery.temperatureCelsius >= 40f || t.thermalLevel.severity >= 3 -> statusColors.hot
        t.battery.temperatureCelsius >= 36f || t.thermalLevel.severity >= 2 -> statusColors.warm
        else -> statusColors.optimal
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.diagnostics_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.diagnostics_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LivePulseBadge(label = stringResource(R.string.live_badge))
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("diagnostics_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh_tooltip),
                            )
                        }
                    }
                }
            }

            // Battery & Thermal live card
            item {
                DiagnosticsCard(
                    title = stringResource(R.string.section_power_thermal),
                    icon = Icons.Rounded.BatteryChargingFull,
                    accent = tempAccent,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text(
                                text = unit.format(t.battery.temperatureCelsius),
                                style = MetricDisplayStyle,
                                color = tempAccent,
                            )
                            Text(
                                text = "Thermal state: ${t.thermalLevel.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${t.battery.levelPercent}% • ${t.battery.plugSource}",
                                style = MetricCompactStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val wattsLabel = t.battery.powerWatts?.let {
                                String.format(Locale.US, "%.1f W", it)
                            } ?: "${t.battery.voltageMv} mV"
                            Text(
                                text = wattsLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.temp_history_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ThermalSparkline(
                        samples = uiState.thermalHistory,
                        lineColor = tempAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.6f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                    if (uiState.thermalHistory.size < 2) {
                        Text(
                            text = stringResource(R.string.waiting_for_samples),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SpecRow("Battery Health", t.battery.healthLabel)
                    SpecRow("Voltage", if (t.battery.voltageMv > 0) "${t.battery.voltageMv} mV" else "Unavailable")
                    SpecRow(
                        "Live Current",
                        t.battery.currentNowMa?.let { "$it mA" } ?: "Not reported by kernel",
                    )
                    SpecRow("Chemistry", t.battery.technology)
                    t.battery.chargeCounterMah?.let {
                        SpecRow("Charge Counter", "$it mAh")
                    }
                    SpecRow(
                        "Power Saver",
                        if (t.isPowerSaveMode) "Active" else "Off",
                        valueColor = if (t.isPowerSaveMode) statusColors.warm else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Memory & Storage card
            item {
                DiagnosticsCard(
                    title = stringResource(R.string.section_memory_storage),
                    icon = Icons.Rounded.Memory,
                    accent = statusColors.cool,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("RAM Used", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${formatBytesToGb(t.memory.usedBytes)} / ${formatBytesToGb(t.memory.totalBytes)}",
                                style = MetricCompactStyle,
                            )
                        }
                        SegmentedProgressBar(
                            progress = t.memory.usedFraction,
                            activeColor = if (t.memory.isLowMemory) statusColors.hot else statusColors.cool,
                            modifier = Modifier.fillMaxWidth(),
                            height = 8.dp,
                        )
                        Text(
                            text = "Available: ${formatBytesToGb(t.memory.availableBytes)} • Low-mem threshold: ${formatBytesToGb(t.memory.thresholdBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Internal Storage", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${formatBytesToGb(t.storage.availableBytes)} free (${t.storage.freePercent}%)",
                                style = MetricCompactStyle,
                            )
                        }
                        SegmentedProgressBar(
                            progress = t.storage.usedFraction,
                            activeColor = if (t.storage.freePercent < 15) statusColors.warm else statusColors.optimal,
                            modifier = Modifier.fillMaxWidth(),
                            height = 8.dp,
                        )
                        Text(
                            text = "Total partition: ${formatBytesToGb(t.storage.totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.clear_memory_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                onOpenSettingsAction(
                                    Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
                                    Settings.ACTION_SETTINGS,
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("diag_storage_settings_button"),
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Storage")
                        }
                        OutlinedButton(
                            onClick = {
                                onOpenSettingsAction(
                                    Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                                    Settings.ACTION_DEVICE_INFO_SETTINGS,
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("diag_dev_options_button"),
                        ) {
                            Text(stringResource(R.string.open_dev_options))
                        }
                    }
                }
            }

            // Display & 120Hz Motion Fluidity Meter
            item {
                DiagnosticsCard(
                    title = stringResource(R.string.section_display_motion),
                    icon = Icons.Rounded.DisplaySettings,
                    accent = MaterialTheme.colorScheme.primary,
                ) {
                    SpecRow("Active Refresh Rate", "${t.display.currentRefreshRateHz.roundToInt()} Hz")
                    SpecRow(
                        "Supported Modes",
                        t.display.supportedRefreshRatesHz.joinToString(" / ") { "${it.roundToInt()}Hz" }.ifBlank { "60Hz" },
                    )
                    SpecRow("Resolution", "${t.display.widthPx} × ${t.display.heightPx} (${t.display.densityDpi} dpi)")
                    SpecRow(
                        "Brightness",
                        t.display.brightnessPercent?.let { "$it%" } ?: "Unavailable",
                    )
                    SpecRow("Screen Timeout", formatTimeoutLabel(t.display.screenTimeoutSeconds))
                    SpecRow(
                        "OLED Dark Theme",
                        if (t.display.isDarkModeEnabled) "Enabled" else "Off",
                        valueColor = if (t.display.isDarkModeEnabled) statusColors.optimal else statusColors.warm,
                    )
                    SpecRow("HDR Support", if (t.display.isHdrSupported) "Supported" else "Standard SDR")

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = stringResource(R.string.motion_test_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.motion_test_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    MotionFluidityMeter(
                        isRunning = isMotionTestRunning,
                        accentColor = MaterialTheme.colorScheme.primary,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { isMotionTestRunning = !isMotionTestRunning },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("motion_test_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (isMotionTestRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isMotionTestRunning) {
                                    stringResource(R.string.stop_motion_test)
                                } else {
                                    stringResource(R.string.start_motion_test)
                                },
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenOledInspector,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("oled_check_button"),
                        ) {
                            Text(stringResource(R.string.launch_oled_check))
                        }
                    }
                }
            }

            // Hardware, CPU & Network specs
            item {
                DiagnosticsCard(
                    title = stringResource(R.string.section_hardware_specs),
                    icon = Icons.Rounded.NetworkCheck,
                    accent = statusColors.cool,
                ) {
                    SpecRow("Model", "${t.identity.manufacturer} ${t.identity.model}")
                    SpecRow("Device Codename", t.identity.deviceCode.ifBlank { "unknown" })
                    SpecRow("Android / API", "${t.identity.androidVersion} (API ${t.identity.sdkInt})")
                    SpecRow("Security Patch", t.identity.securityPatch)
                    SpecRow("SoC / Hardware", "${t.cpu.socModel} • ${t.cpu.coreCount} cores")
                    SpecRow("Primary ABI", t.cpu.primaryAbi)
                    if (t.cpu.sampleFrequenciesMhz.isNotEmpty()) {
                        SpecRow(
                            "CPU Clocks",
                            t.cpu.sampleFrequenciesMhz.take(4).joinToString(" / ") { "${it}MHz" },
                        )
                    }
                    SpecRow("Network Transport", t.network.transportLabel)
                    SpecRow("Metered Link", if (t.network.isMetered) "Yes" else "No")
                    if (t.network.downstreamKbps > 0) {
                        SpecRow(
                            "Est. Link Capacity",
                            "${t.network.downstreamKbps / 1000} ↓ / ${t.network.upstreamKbps / 1000} ↑ Mbps",
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_battery_status_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (t.isIgnoringBatteryOptimizations) {
                                    stringResource(R.string.app_battery_unrestricted)
                                } else {
                                    stringResource(R.string.app_battery_optimized)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                onOpenSettingsAction(
                                    Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                                    Settings.ACTION_BATTERY_SAVER_SETTINGS,
                                )
                            },
                            modifier = Modifier.testTag("manage_battery_opt_button"),
                        ) {
                            Text(stringResource(R.string.manage_battery_access))
                        }
                    }

                    OutlinedButton(
                        onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("haptic_test_button"),
                    ) {
                        Icon(Icons.Rounded.Vibration, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.haptic_test_action))
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun MotionFluidityMeter(
    isRunning: Boolean,
    accentColor: Color,
) {
    var phase by remember { mutableFloatStateOf(0f) }
    var measuredFps by remember { mutableFloatStateOf(0f) }
    var frameTimeMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isRunning) {
        if (!isRunning) {
            measuredFps = 0f
            frameTimeMs = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        var accumulatedNanos = 0L
        var frames = 0
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = now - lastNanos
                    phase = (phase + (dt / 1_600_000_000f)) % 1f
                    accumulatedNanos += dt
                    frames++
                    if (accumulatedNanos >= 250_000_000L && frames > 0) {
                        val avgMs = (accumulatedNanos.toFloat() / frames) / 1_000_000f
                        frameTimeMs = avgMs
                        measuredFps = if (avgMs > 0f) 1000f / avgMs else 0f
                        accumulatedNanos = 0L
                        frames = 0
                    }
                }
                lastNanos = now
            }
        }
    }

    val trackColor = MaterialTheme.colorScheme.surfaceContainerLowest
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(trackColor)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    RoundedCornerShape(12.dp),
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barW = 28.dp.toPx()
                val travel = (size.width - barW - 16.dp.toPx()).coerceAtLeast(1f)
                val triangle = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
                val x = 8.dp.toPx() + travel * triangle
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(x, 8.dp.toPx()),
                    size = Size(barW, size.height - 16.dp.toPx()),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isRunning && measuredFps > 0f) {
                    String.format(Locale.US, "Measured: %.1f FPS", measuredFps)
                } else {
                    "Measured: Idle"
                },
                style = MetricCompactStyle,
                color = if (isRunning) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (isRunning && frameTimeMs > 0f) {
                    String.format(Locale.US, "Frame time: %.1f ms", frameTimeMs)
                } else {
                    "Tap Start to sample"
                },
                style = MetricCompactStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DiagnosticsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                MaterialTheme.shapes.large,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
fun OledUniformityInspectorOverlay(
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val colors = remember {
        listOf(
            "Pure Black (#000000)" to Color(0xFF000000),
            "Neutral White (#FFFFFF)" to Color(0xFFFFFFFF),
            "5% Dark Gray (#0D0D0D)" to Color(0xFF0D0D0D),
            "Pure Red (#FF0000)" to Color(0xFFFF0000),
            "Pure Green (#00FF00)" to Color(0xFF00FF00),
            "Pure Blue (#0000FF)" to Color(0xFF0000FF),
        )
    }
    var index by remember { mutableIntStateOf(0) }
    val (label, bgColor) = colors[index]
    val fgColor = if (bgColor == Color(0xFFFFFFFF) || bgColor == Color(0xFF00FF00)) {
        Color.Black
    } else {
        Color.White
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable { index = (index + 1) % colors.size }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
    ) {
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .testTag("oled_inspector_close_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close screen check",
                tint = fgColor,
            )
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = fgColor.copy(alpha = 0.72f),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.oled_tap_hint),
                style = MaterialTheme.typography.labelSmall,
                color = fgColor.copy(alpha = 0.55f),
            )
        }
    }
}
