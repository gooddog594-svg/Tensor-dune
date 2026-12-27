package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceTelemetry
import com.example.data.DeviceTelemetryRepository
import com.example.data.OptimizationCatalog
import com.example.data.OptimizationCategory
import com.example.data.OptimizationItem
import com.example.data.PreferencesRepository
import com.example.data.RefreshInterval
import com.example.data.TemperatureUnit
import com.example.data.ThermalLevel
import com.example.data.ThermalSample
import com.example.data.TuningProfile
import com.example.data.TuningSnapshot
import com.example.data.UserPreferences
import com.example.data.VisualFilter
import com.example.data.VisualImpact
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class StatusFilter { ALL, PENDING, DONE }

data class ScoreBreakdown(
    val totalScore: Int = 0,
    val checklistScore: Int = 0,
    val thermalScore: Int = 0,
    val storageScore: Int = 0,
    val memoryScore: Int = 0,
    val statusLabel: String = "Evaluating",
)

data class TensorTuneUiState(
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val thermalHistory: List<ThermalSample> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val scoreBreakdown: ScoreBreakdown = ScoreBreakdown(),
    val selectedCategory: OptimizationCategory? = null,
    val statusFilter: StatusFilter = StatusFilter.ALL,
    val visualFilter: VisualFilter = VisualFilter.ALL,
    val expandedItemId: String? = null,
    val isRefreshing: Boolean = false,
) {
    val allItems: List<OptimizationItem> get() = OptimizationCatalog.items

    val changedItems: List<OptimizationItem>
        get() = OptimizationCatalog.items
            .filter { it.id in preferences.completedOptimizationIds }
            .sortedByDescending { it.visualImpact.ordinal }

    val noVisualChangeCount: Int
        get() = OptimizationCatalog.items.count { it.visualImpact == VisualImpact.NONE }

    val priorityItems: List<OptimizationItem>
        get() = OptimizationCatalog.items
            .filter { it.id !in preferences.completedOptimizationIds }
            .sortedWith(
                compareByDescending<OptimizationItem> { preferences.activeProfile in it.recommendedFor }
                    .thenByDescending { it.impact.weight }
                    .thenBy { it.visualImpact.ordinal }
            )
            .take(3)

    val filteredItems: List<OptimizationItem>
        get() = OptimizationCatalog.items.filter { item ->
            val categoryMatch = selectedCategory == null || item.category == selectedCategory
            val isDone = item.id in preferences.completedOptimizationIds
            val statusMatch = when (statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.PENDING -> !isDone
                StatusFilter.DONE -> isDone
            }
            val visualMatch = when (visualFilter) {
                VisualFilter.ALL -> true
                VisualFilter.NO_VISUAL_CHANGE -> item.visualImpact == VisualImpact.NONE
                VisualFilter.VISUAL_ONLY -> item.visualImpact != VisualImpact.NONE
            }
            categoryMatch && statusMatch && visualMatch
        }.sortedWith(
            compareBy<OptimizationItem> { it.id in preferences.completedOptimizationIds }
                .thenByDescending { preferences.activeProfile in it.recommendedFor }
                .thenByDescending { it.impact.weight }
        )

    val completedCount: Int
        get() = preferences.completedOptimizationIds.count { id ->
            OptimizationCatalog.items.any { it.id == id }
        }
}

class TensorTuneViewModel(application: Application) : AndroidViewModel(application) {

    private val telemetryRepo = DeviceTelemetryRepository(application.applicationContext)
    private val preferencesRepo = PreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(TensorTuneUiState())
    val uiState: StateFlow<TensorTuneUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null

    init {
        refreshTelemetry()
        viewModelScope.launch {
            preferencesRepo.preferencesFlow.collect { prefs ->
                val intervalChanged = _uiState.value.preferences.refreshInterval != prefs.refreshInterval
                _uiState.update { state ->
                    val breakdown = computeScore(state.telemetry, prefs.completedOptimizationIds)
                    state.copy(preferences = prefs, scoreBreakdown = breakdown)
                }
                if (intervalChanged || pollingJob == null) {
                    restartPolling(prefs.refreshInterval)
                }
            }
        }
    }

    private fun restartPolling(interval: RefreshInterval) {
        pollingJob?.cancel()
        val delayMs = interval.millis ?: return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                delay(delayMs)
                refreshTelemetryInternal()
            }
        }
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            refreshTelemetryInternal()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    private suspend fun refreshTelemetryInternal() {
        val snapshot = withContext(Dispatchers.IO) { telemetryRepo.snapshot() }
        _uiState.update { state ->
            val newSample = ThermalSample(
                timestampMillis = snapshot.timestampMillis,
                tempCelsius = snapshot.battery.temperatureCelsius,
                batteryPercent = snapshot.battery.levelPercent,
            )
            val updatedHistory = (state.thermalHistory + newSample).takeLast(MAX_HISTORY_SAMPLES)
            val breakdown = computeScore(snapshot, state.preferences.completedOptimizationIds)
            state.copy(
                telemetry = snapshot,
                thermalHistory = updatedHistory,
                scoreBreakdown = breakdown,
            )
        }
    }

    fun toggleOptimization(id: String) {
        viewModelScope.launch {
            preferencesRepo.toggleOptimization(id)
        }
    }

    fun setActiveProfile(profile: TuningProfile) {
        viewModelScope.launch {
            preferencesRepo.setActiveProfile(profile)
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch {
            preferencesRepo.setTemperatureUnit(unit)
        }
    }

    fun setRefreshInterval(interval: RefreshInterval) {
        viewModelScope.launch {
            preferencesRepo.setRefreshInterval(interval)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepo.setThemeMode(mode)
        }
    }

    fun resetChecklist() {
        viewModelScope.launch {
            preferencesRepo.resetChecklist()
        }
    }

    fun saveSnapshot(name: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            preferencesRepo.saveSnapshot(name)
            onSaved()
        }
    }

    fun restoreSnapshot(snapshot: TuningSnapshot, onRestored: () -> Unit = {}) {
        viewModelScope.launch {
            preferencesRepo.restoreSnapshot(snapshot)
            onRestored()
        }
    }

    fun deleteSnapshot(snapshotId: String) {
        viewModelScope.launch {
            preferencesRepo.deleteSnapshot(snapshotId)
        }
    }

    fun undoLastChange(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val restored = preferencesRepo.undoLastChange()
            onResult(restored)
        }
    }

    suspend fun exportBackupJson(): String {
        val t = _uiState.value.telemetry
        val baseline = JSONObject().apply {
            put("model", "${t.identity.manufacturer} ${t.identity.model}")
            put("deviceCode", t.identity.deviceCode)
            put("androidVersion", t.identity.androidVersion)
            put("batteryPercent", t.battery.levelPercent)
            put("batteryTempC", t.battery.temperatureCelsius.toDouble())
            put("storageFreePercent", t.storage.freePercent)
            put("refreshRateHz", t.display.currentRefreshRateHz.toDouble())
        }
        return preferencesRepo.exportBackupJson(baseline)
    }

    suspend fun importBackupJson(json: String): Result<Int> {
        return preferencesRepo.importBackupJson(json)
    }

    fun selectCategory(category: OptimizationCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun selectStatusFilter(filter: StatusFilter) {
        _uiState.update { it.copy(statusFilter = filter) }
    }

    fun selectVisualFilter(filter: VisualFilter) {
        _uiState.update { it.copy(visualFilter = filter) }
    }

    fun toggleExpandedItem(id: String) {
        _uiState.update { state ->
            state.copy(expandedItemId = if (state.expandedItemId == id) null else id)
        }
    }

    fun buildDiagnosticReport(): String {
        val state = _uiState.value
        val t = state.telemetry
        val unit = state.preferences.temperatureUnit
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            .format(Date(if (t.timestampMillis > 0L) t.timestampMillis else System.currentTimeMillis()))

        val ramUsedGb = t.memory.usedBytes / (1024f * 1024f * 1024f)
        val ramTotalGb = t.memory.totalBytes / (1024f * 1024f * 1024f)
        val storageAvailGb = t.storage.availableBytes / (1024f * 1024f * 1024f)
        val storageTotalGb = t.storage.totalBytes / (1024f * 1024f * 1024f)

        return buildString {
            appendLine("Tensor Tune — Pixel 8a Diagnostic Report")
            appendLine("Timestamp: $dateStr")
            appendLine("Optimization Score: ${state.scoreBreakdown.totalScore}/100 (${state.scoreBreakdown.statusLabel})")
            appendLine("Active Profile: ${state.preferences.activeProfile.title}")
            appendLine()
            appendLine("[Device]")
            appendLine("Model: ${t.identity.manufacturer} ${t.identity.model} (${t.identity.deviceCode})")
            appendLine("Android: ${t.identity.androidVersion} (API ${t.identity.sdkInt}) • Patch ${t.identity.securityPatch}")
            appendLine("SoC / Hardware: ${t.cpu.socModel} • ${t.cpu.coreCount} cores (${t.cpu.primaryAbi})")
            appendLine()
            appendLine("[Battery & Thermal]")
            appendLine("Level: ${t.battery.levelPercent}% (${t.battery.plugSource})")
            appendLine("Temperature: ${unit.format(t.battery.temperatureCelsius)}")
            appendLine("Thermal Status: ${t.thermalLevel.label}")
            appendLine("Voltage: ${t.battery.voltageMv} mV • Health: ${t.battery.healthLabel}")
            t.battery.currentNowMa?.let { appendLine("Current: $it mA") }
            appendLine("Power Saver: ${if (t.isPowerSaveMode) "Active" else "Off"}")
            appendLine()
            appendLine("[Memory & Storage]")
            appendLine(String.format(Locale.US, "RAM Used: %.1f / %.1f GB (LowMem: %s)", ramUsedGb, ramTotalGb, t.memory.isLowMemory))
            appendLine(String.format(Locale.US, "Storage Free: %.1f / %.1f GB (%d%%)", storageAvailGb, storageTotalGb, t.storage.freePercent))
            appendLine()
            appendLine("[Display & Network]")
            appendLine("Refresh Rate: ${t.display.currentRefreshRateHz.roundToInt()} Hz (Supported: ${t.display.supportedRefreshRatesHz.joinToString { "${it.roundToInt()}Hz" }})")
            appendLine("Resolution: ${t.display.widthPx}×${t.display.heightPx} • ${t.display.densityDpi} dpi")
            appendLine("Dark Theme: ${if (t.display.isDarkModeEnabled) "On" else "Off"} • HDR: ${if (t.display.isHdrSupported) "Yes" else "No"}")
            appendLine("Network: ${t.network.transportLabel} (${if (t.network.isMetered) "Metered" else "Unmetered"})")
            appendLine()
            appendLine("[Checklist]")
            appendLine("Verified: ${state.completedCount}/${state.allItems.size} optimizations")
            if (state.changedItems.isNotEmpty()) {
                appendLine("Changed items:")
                state.changedItems.forEach { item ->
                    appendLine("  - ${item.title} [${item.visualImpact.shortLabel}]")
                }
            }
        }
    }

    private fun computeScore(telemetry: DeviceTelemetry, completedIds: Set<String>): ScoreBreakdown {
        val completedWeight = OptimizationCatalog.items
            .filter { it.id in completedIds }
            .sumOf { it.impact.weight }
        val checklistRatio = if (OptimizationCatalog.totalWeight > 0) {
            completedWeight.toFloat() / OptimizationCatalog.totalWeight.toFloat()
        } else {
            0f
        }
        val checklistScore = (checklistRatio * 50f).roundToInt().coerceIn(0, 50)

        val tempC = telemetry.battery.temperatureCelsius
        val thermalScore = when {
            telemetry.thermalLevel.severity >= 3 -> 4
            telemetry.thermalLevel == ThermalLevel.MODERATE || tempC >= 40f -> 10
            telemetry.thermalLevel == ThermalLevel.LIGHT || tempC >= 36f -> 15
            else -> 20
        }

        val freePct = telemetry.storage.freePercent
        val storageScore = when {
            telemetry.storage.totalBytes == 0L -> 15
            freePct >= 20 -> 15
            freePct >= 15 -> 12
            freePct >= 10 -> 8
            freePct >= 5 -> 4
            else -> 1
        }

        val usedRamPct = telemetry.memory.usedFraction
        val memoryScore = when {
            telemetry.memory.totalBytes == 0L -> 15
            telemetry.memory.isLowMemory -> 2
            usedRamPct <= 0.72f -> 15
            usedRamPct <= 0.85f -> 11
            usedRamPct <= 0.92f -> 7
            else -> 4
        }

        val total = (checklistScore + thermalScore + storageScore + memoryScore).coerceIn(0, 100)
        val statusLabel = when {
            total >= 85 -> "Peak Efficiency"
            total >= 68 -> "Well Tuned"
            total >= 50 -> "Room to Tune"
            else -> "Action Needed"
        }

        return ScoreBreakdown(
            totalScore = total,
            checklistScore = checklistScore,
            thermalScore = thermalScore,
            storageScore = storageScore,
            memoryScore = memoryScore,
            statusLabel = statusLabel,
        )
    }

    companion object {
        private const val MAX_HISTORY_SAMPLES = 24
    }
}
