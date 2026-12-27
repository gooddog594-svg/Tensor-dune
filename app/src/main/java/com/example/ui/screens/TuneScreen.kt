package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImpactLevel
import com.example.data.OptimizationCategory
import com.example.data.OptimizationItem
import com.example.data.VisualFilter
import com.example.data.VisualImpact
import com.example.ui.components.SegmentedProgressBar
import com.example.ui.components.VisualImpactBadge
import com.example.ui.theme.TensorThemeExtras
import com.example.viewmodel.StatusFilter
import com.example.viewmodel.TensorTuneUiState

@Composable
fun TuneScreen(
    uiState: TensorTuneUiState,
    onSelectCategory: (OptimizationCategory?) -> Unit,
    onSelectStatus: (StatusFilter) -> Unit,
    onSelectVisualFilter: (VisualFilter) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onToggleOptimization: (String) -> Unit,
    onLaunchSettings: (OptimizationItem) -> Unit,
    onSaveBackupClick: () -> Unit,
    onOpenRevertGuideClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalCount = uiState.allItems.size
    val doneCount = uiState.completedCount
    val progress = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.tune_screen_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.tune_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Progress + quick Backup / Revert strip
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            MaterialTheme.shapes.medium,
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Profile: ${uiState.preferences.activeProfile.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${uiState.noVisualChangeCount} of $totalCount tweaks cause zero visual change",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TensorThemeExtras.statusColors.optimal,
                                )
                            }
                            Text(
                                text = "$doneCount / $totalCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        SegmentedProgressBar(
                            progress = progress,
                            activeColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(),
                            height = 7.dp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onSaveBackupClick,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tune_save_backup_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.quick_backup_action))
                            }
                            OutlinedButton(
                                onClick = onOpenRevertGuideClick,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tune_revert_guide_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Restore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("${stringResource(R.string.quick_revert_guide_action)} ($doneCount)")
                            }
                        }
                    }
                }
            }

            // Status filter + Visual impact filter row
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.statusFilter == StatusFilter.ALL,
                            onClick = { onSelectStatus(StatusFilter.ALL) },
                            label = { Text(stringResource(R.string.filter_all)) },
                            modifier = Modifier.testTag("status_filter_all"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.statusFilter == StatusFilter.PENDING,
                            onClick = { onSelectStatus(StatusFilter.PENDING) },
                            label = { Text(stringResource(R.string.filter_pending)) },
                            modifier = Modifier.testTag("status_filter_pending"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.statusFilter == StatusFilter.DONE,
                            onClick = { onSelectStatus(StatusFilter.DONE) },
                            label = { Text(stringResource(R.string.filter_completed)) },
                            modifier = Modifier.testTag("status_filter_done"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.visualFilter == VisualFilter.NO_VISUAL_CHANGE,
                            onClick = {
                                onSelectVisualFilter(
                                    if (uiState.visualFilter == VisualFilter.NO_VISUAL_CHANGE) {
                                        VisualFilter.ALL
                                    } else {
                                        VisualFilter.NO_VISUAL_CHANGE
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            label = { Text("No Visual Change") },
                            modifier = Modifier.testTag("visual_filter_none"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.visualFilter == VisualFilter.VISUAL_ONLY,
                            onClick = {
                                onSelectVisualFilter(
                                    if (uiState.visualFilter == VisualFilter.VISUAL_ONLY) {
                                        VisualFilter.ALL
                                    } else {
                                        VisualFilter.VISUAL_ONLY
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            label = { Text("Changes Look") },
                            modifier = Modifier.testTag("visual_filter_visible"),
                        )
                    }
                }
            }

            // Category horizontal chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text(stringResource(R.string.filter_all)) },
                            modifier = Modifier.testTag("category_chip_all"),
                        )
                    }
                    items(OptimizationCategory.entries, key = { it.name }) { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = { onSelectCategory(category) },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(category),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(category.label) },
                            modifier = Modifier.testTag("category_chip_${category.name.lowercase()}"),
                        )
                    }
                }
            }

            if (uiState.filteredItems.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = stringResource(R.string.empty_filter_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.empty_filter_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(uiState.filteredItems, key = { it.id }) { item ->
                    val isDone = item.id in uiState.preferences.completedOptimizationIds
                    val isRecommended = uiState.preferences.activeProfile in item.recommendedFor
                    val isExpanded = uiState.expandedItemId == item.id

                    OptimizationPlaybookCard(
                        item = item,
                        isDone = isDone,
                        isRecommended = isRecommended,
                        isExpanded = isExpanded,
                        onToggleExpanded = { onToggleExpanded(item.id) },
                        onToggleDone = { onToggleOptimization(item.id) },
                        onLaunchSettings = { onLaunchSettings(item) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun OptimizationPlaybookCard(
    item: OptimizationItem,
    isDone: Boolean,
    isRecommended: Boolean,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleDone: () -> Unit,
    onLaunchSettings: () -> Unit,
) {
    val statusColors = TensorThemeExtras.statusColors
    val impactColor = when (item.impact) {
        ImpactLevel.HIGH -> statusColors.optimal
        ImpactLevel.MEDIUM -> statusColors.cool
        ImpactLevel.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val visualColor = when (item.visualImpact) {
        VisualImpact.NONE -> statusColors.optimal
        VisualImpact.SUBTLE -> statusColors.cool
        VisualImpact.HIGH -> statusColors.warm
    }
    val visualIcon = when (item.visualImpact) {
        VisualImpact.NONE -> Icons.Rounded.VisibilityOff
        VisualImpact.SUBTLE -> Icons.Rounded.AutoAwesomeMotion
        VisualImpact.HIGH -> Icons.Rounded.Visibility
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isDone) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = when {
                    isDone -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    isExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
                shape = MaterialTheme.shapes.medium,
            ),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(start = 6.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier.testTag("toggle_opt_${item.id}"),
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isDone) "Mark as pending" else "Mark as verified",
                        tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TagChip(
                            label = item.category.label,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        TagChip(
                            label = item.impact.label,
                            color = impactColor,
                        )
                        if (isRecommended && !isDone) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = stringResource(R.string.recommended_for_profile),
                                tint = statusColors.warm,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isDone) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                    )
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    VisualImpactBadge(visualImpact = item.visualImpact)
                }

                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.testTag("expand_opt_${item.id}"),
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse details" else "Expand details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Visual Impact explanation callout
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(visualColor.copy(alpha = 0.12f))
                            .border(
                                1.dp,
                                visualColor.copy(alpha = 0.35f),
                                RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = visualIcon,
                            contentDescription = item.visualImpact.badgeLabel,
                            tint = visualColor,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${stringResource(R.string.visual_impact_label).uppercase()}: ${item.visualImpact.badgeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = visualColor,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = item.visualImpactNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.why_it_helps_label).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = item.pixel8aRationale,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.menu_path_label).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = item.menuPath,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.stock_default_label).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = item.stockDefault,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.how_to_revert_label).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.warm,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = item.revertSteps,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onLaunchSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("launch_settings_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDone) {
                                    stringResource(R.string.revert_this_item_action)
                                } else {
                                    stringResource(R.string.launch_settings_action)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagChip(
    label: String,
    color: Color,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

private fun categoryIcon(category: OptimizationCategory): ImageVector = when (category) {
    OptimizationCategory.BATTERY -> Icons.Rounded.BatterySaver
    OptimizationCategory.THERMAL -> Icons.Rounded.Thermostat
    OptimizationCategory.DISPLAY -> Icons.Rounded.LightMode
    OptimizationCategory.NETWORK -> Icons.Rounded.NetworkCheck
    OptimizationCategory.STORAGE -> Icons.Rounded.Storage
    OptimizationCategory.PERFORMANCE -> Icons.Rounded.Speed
    OptimizationCategory.CAMERA -> Icons.Rounded.PhotoCamera
    OptimizationCategory.PRIVACY -> Icons.Rounded.Security
}
