package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.OptimizationItem
import com.example.data.TuningProfile
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.OptimizationScoreRing
import com.example.ui.components.TelemetryMetricCard
import com.example.ui.components.formatBytesToGb
import com.example.ui.theme.TensorThemeExtras
import com.example.viewmodel.TensorTuneUiState
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    uiState: TensorTuneUiState,
    onRefresh: () -> Unit,
    onSelectProfile: (TuningProfile) -> Unit,
    onToggleOptimization: (String) -> Unit,
    onLaunchSettings: (OptimizationItem) -> Unit,
    onNavigateToTune: () -> Unit,
    onNavigateToDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetry = uiState.telemetry
    val statusColors = TensorThemeExtras.statusColors
    val unit = uiState.preferences.temperatureUnit

    val batteryAccent = when {
        telemetry.battery.temperatureCelsius >= 40f -> statusColors.hot
        telemetry.battery.temperatureCelsius >= 36f -> statusColors.warm
        telemetry.battery.isCharging -> statusColors.cool
        else -> statusColors.optimal
    }
    val ramAccent = if (telemetry.memory.isLowMemory || telemetry.memory.usedFraction > 0.85f) {
        statusColors.warm
    } else {
        statusColors.cool
    }
    val storageAccent = if (telemetry.storage.freePercent < 15) statusColors.warm else statusColors.optimal
    val thermalAccent = when {
        telemetry.thermalLevel.severity >= 3 -> statusColors.hot
        telemetry.thermalLevel.severity >= 2 -> statusColors.warm
        else -> statusColors.cool
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.hero_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LivePulseBadge(label = stringResource(R.string.live_badge))
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("overview_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh_tooltip),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Hero banner with Score Ring & Device Identity
            item {
                HeroScoreBanner(
                    uiState = uiState,
                    onInspectClick = onNavigateToDiagnostics,
                )
            }

            // Profile selector chips strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.active_profile_label),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${uiState.completedCount}/${uiState.allItems.size} tuned",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(TuningProfile.entries, key = { it.id }) { profile ->
                            val isSelected = profile == uiState.preferences.activeProfile
                            Surface(
                                onClick = { onSelectProfile(profile) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .testTag("profile_chip_${profile.id}")
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                    ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = profile.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Text(
                                        text = profile.refreshTarget,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2x2 Live Telemetry Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TelemetryMetricCard(
                            title = stringResource(R.string.metric_battery),
                            value = "${telemetry.battery.levelPercent}%",
                            subtitle = "${unit.format(telemetry.battery.temperatureCelsius)} • ${telemetry.battery.plugSource}",
                            icon = Icons.Rounded.BatteryChargingFull,
                            accentColor = batteryAccent,
                            progress = telemetry.battery.levelPercent / 100f,
                            onClick = onNavigateToDiagnostics,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("metric_card_battery"),
                        )
                        TelemetryMetricCard(
                            title = stringResource(R.string.metric_memory),
                            value = formatBytesToGb(telemetry.memory.availableBytes),
                            subtitle = "Free of ${formatBytesToGb(telemetry.memory.totalBytes)}",
                            icon = Icons.Rounded.Memory,
                            accentColor = ramAccent,
                            progress = telemetry.memory.usedFraction,
                            onClick = onNavigateToDiagnostics,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("metric_card_memory"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TelemetryMetricCard(
                            title = stringResource(R.string.metric_storage),
                            value = "${telemetry.storage.freePercent}%",
                            subtitle = "${formatBytesToGb(telemetry.storage.availableBytes)} free",
                            icon = Icons.Rounded.Storage,
                            accentColor = storageAccent,
                            progress = telemetry.storage.usedFraction,
                            onClick = onNavigateToDiagnostics,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("metric_card_storage"),
                        )
                        TelemetryMetricCard(
                            title = stringResource(R.string.metric_thermal),
                            value = "${telemetry.display.currentRefreshRateHz.roundToInt()} Hz",
                            subtitle = telemetry.thermalLevel.label,
                            icon = Icons.Rounded.Thermostat,
                            accentColor = thermalAccent,
                            onClick = onNavigateToDiagnostics,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("metric_card_thermal"),
                        )
                    }
                }
            }

            // Priority Actions header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.priority_actions_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    TextButton(
                        onClick = onNavigateToTune,
                        modifier = Modifier.testTag("see_all_actions_button"),
                    ) {
                        Text(text = stringResource(R.string.see_all_action))
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            if (uiState.priorityItems.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.all_tuned_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = stringResource(R.string.all_tuned_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            } else {
                items(uiState.priorityItems, key = { it.id }) { item ->
                    PriorityActionCard(
                        item = item,
                        onLaunchSettings = { onLaunchSettings(item) },
                        onMarkDone = { onToggleOptimization(item.id) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HeroScoreBanner(
    uiState: TensorTuneUiState,
    onInspectClick: () -> Unit,
) {
    val identity = uiState.telemetry.identity
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_pixel_hero_banner_1798394429705)
    } else {
        null
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = Color(0xFF0E1419),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                shape = MaterialTheme.shapes.extraLarge,
            ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_pixel_hero_banner_1798394429705,
                contentDescription = "Hardware architecture background",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize(),
            )
            // Legibility gradient scrim
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xF00B1014),
                                Color(0xD60B1014),
                                Color(0x880B1014),
                            ),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OptimizationScoreRing(
                    score = uiState.scoreBreakdown.totalScore,
                    statusLabel = uiState.scoreBreakdown.statusLabel,
                    size = 126.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = if (identity.isPixel8a) Icons.Rounded.Verified else Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (identity.isPixel8a) {
                                stringResource(R.string.device_match_pixel_8a)
                            } else {
                                stringResource(R.string.device_other_mode)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFEAF1F5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = identity.model.ifBlank { "Android Device" },
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFF3F8FA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = "Android ${identity.androidVersion} • ${uiState.telemetry.cpu.socModel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB3C4CF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    // Breakdown mini-pills
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniScorePill(label = "CHK ${uiState.scoreBreakdown.checklistScore}/50")
                        MiniScorePill(label = "THM ${uiState.scoreBreakdown.thermalScore}/20")
                    }

                    Button(
                        onClick = onInspectClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .testTag("hero_inspect_button")
                            .padding(top = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Live Telemetry",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniScorePill(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFFD6E6EE),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun PriorityActionCard(
    item: OptimizationItem,
    onLaunchSettings: () -> Unit,
    onMarkDone: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.medium,
            ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.category.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "• ${item.impact.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        com.example.ui.components.VisualImpactBadge(
                            visualImpact = item.visualImpact,
                            compact = true,
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onLaunchSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("priority_open_${item.id}"),
                ) {
                    Text(
                        text = stringResource(R.string.open_settings),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                FilledTonalIconButton(
                    onClick = onMarkDone,
                    modifier = Modifier.testTag("priority_done_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(R.string.mark_done),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
