package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

private val Context.tensorTuneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tensor_tune_prefs"
)

data class UserPreferences(
    val completedOptimizationIds: Set<String> = emptySet(),
    val activeProfile: TuningProfile = TuningProfile.BALANCED,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val refreshInterval: RefreshInterval = RefreshInterval.FAST,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val savedSnapshots: List<TuningSnapshot> = emptyList(),
    val lastUndoSnapshot: TuningSnapshot? = null,
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val COMPLETED_IDS = stringSetPreferencesKey("completed_optimization_ids")
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile")
        val TEMP_UNIT = stringPreferencesKey("temperature_unit")
        val REFRESH_INTERVAL = stringPreferencesKey("refresh_interval")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SAVED_SNAPSHOTS_JSON = stringPreferencesKey("saved_snapshots_json")
        val LAST_UNDO_SNAPSHOT_JSON = stringPreferencesKey("last_undo_snapshot_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.tensorTuneDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                completedOptimizationIds = prefs[Keys.COMPLETED_IDS] ?: emptySet(),
                activeProfile = TuningProfile.fromId(prefs[Keys.ACTIVE_PROFILE]),
                temperatureUnit = prefs[Keys.TEMP_UNIT]?.let { name ->
                    TemperatureUnit.entries.firstOrNull { it.name == name }
                } ?: TemperatureUnit.CELSIUS,
                refreshInterval = prefs[Keys.REFRESH_INTERVAL]?.let { name ->
                    RefreshInterval.entries.firstOrNull { it.name == name }
                } ?: RefreshInterval.FAST,
                themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                    ThemeMode.entries.firstOrNull { it.name == name }
                } ?: ThemeMode.DARK,
                savedSnapshots = parseSnapshotsList(prefs[Keys.SAVED_SNAPSHOTS_JSON]),
                lastUndoSnapshot = prefs[Keys.LAST_UNDO_SNAPSHOT_JSON]?.let { parseSnapshot(it) },
            )
        }

    suspend fun toggleOptimization(id: String) {
        context.tensorTuneDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_IDS] ?: emptySet()
            prefs[Keys.COMPLETED_IDS] = if (id in current) current - id else current + id
        }
    }

    suspend fun setActiveProfile(profile: TuningProfile) {
        context.tensorTuneDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE] = profile.id
        }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.tensorTuneDataStore.edit { prefs ->
            prefs[Keys.TEMP_UNIT] = unit.name
        }
    }

    suspend fun setRefreshInterval(interval: RefreshInterval) {
        context.tensorTuneDataStore.edit { prefs ->
            prefs[Keys.REFRESH_INTERVAL] = interval.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.tensorTuneDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun saveSnapshot(name: String): TuningSnapshot {
        var created: TuningSnapshot? = null
        context.tensorTuneDataStore.edit { prefs ->
            val snapshot = snapshotFromPrefs(
                prefs = prefs,
                id = UUID.randomUUID().toString(),
                name = name.trim().ifBlank { "Saved Backup" },
                isSafetyUndo = false,
            )
            created = snapshot
            val existing = parseSnapshotsList(prefs[Keys.SAVED_SNAPSHOTS_JSON])
            val updated = (listOf(snapshot) + existing).take(MAX_SAVED_SNAPSHOTS)
            prefs[Keys.SAVED_SNAPSHOTS_JSON] = encodeSnapshotsList(updated)
        }
        return created!!
    }

    suspend fun restoreSnapshot(snapshot: TuningSnapshot) {
        context.tensorTuneDataStore.edit { prefs ->
            // Save safety undo slot before overwriting current settings
            val safetyUndo = snapshotFromPrefs(
                prefs = prefs,
                id = "undo_slot",
                name = "Before restoring \"${snapshot.name}\"",
                isSafetyUndo = true,
            )
            prefs[Keys.LAST_UNDO_SNAPSHOT_JSON] = encodeSnapshot(safetyUndo).toString()

            applySnapshotToPrefs(prefs, snapshot)
        }
    }

    suspend fun deleteSnapshot(snapshotId: String) {
        context.tensorTuneDataStore.edit { prefs ->
            val existing = parseSnapshotsList(prefs[Keys.SAVED_SNAPSHOTS_JSON])
            val updated = existing.filterNot { it.id == snapshotId }
            prefs[Keys.SAVED_SNAPSHOTS_JSON] = encodeSnapshotsList(updated)
        }
    }

    suspend fun undoLastChange(): Boolean {
        var restored = false
        context.tensorTuneDataStore.edit { prefs ->
            val undo = prefs[Keys.LAST_UNDO_SNAPSHOT_JSON]?.let { parseSnapshot(it) } ?: return@edit
            applySnapshotToPrefs(prefs, undo)
            prefs.remove(Keys.LAST_UNDO_SNAPSHOT_JSON)
            restored = true
        }
        return restored
    }

    suspend fun resetChecklist() {
        context.tensorTuneDataStore.edit { prefs ->
            val safetyUndo = snapshotFromPrefs(
                prefs = prefs,
                id = "undo_slot",
                name = "Before resetting checklist",
                isSafetyUndo = true,
            )
            prefs[Keys.LAST_UNDO_SNAPSHOT_JSON] = encodeSnapshot(safetyUndo).toString()
            prefs[Keys.COMPLETED_IDS] = emptySet()
        }
    }

    suspend fun exportBackupJson(telemetrySummary: JSONObject? = null): String {
        var result = ""
        context.tensorTuneDataStore.edit { prefs ->
            val root = JSONObject()
            root.put("format", "tensor_tune_backup")
            root.put("version", 2)
            root.put("exportedAtMillis", System.currentTimeMillis())

            val currentSnapshot = snapshotFromPrefs(
                prefs = prefs,
                id = UUID.randomUUID().toString(),
                name = "Exported Backup",
                isSafetyUndo = false,
            )
            root.put("currentState", encodeSnapshot(currentSnapshot))

            val savedList = parseSnapshotsList(prefs[Keys.SAVED_SNAPSHOTS_JSON])
            val savedArray = JSONArray()
            savedList.forEach { savedArray.put(encodeSnapshot(it)) }
            root.put("savedSnapshots", savedArray)

            if (telemetrySummary != null) {
                root.put("deviceBaseline", telemetrySummary)
            }
            result = root.toString(2)
        }
        return result
    }

    suspend fun importBackupJson(jsonString: String): Result<Int> {
        return runCatching {
            val root = JSONObject(jsonString)
            val format = root.optString("format")
            require(format == "tensor_tune_backup") { "Not a valid Tensor Tune backup file." }

            val currentObj = root.optJSONObject("currentState")
                ?: throw IllegalArgumentException("Backup file is missing saved state.")
            val importedState = parseSnapshotObj(currentObj)
                ?: throw IllegalArgumentException("Could not read saved tuning state.")

            val validIds = OptimizationCatalog.items.map { it.id }.toSet()
            val cleanCompleted = importedState.completedIds.intersect(validIds)

            val importedSnapshots = mutableListOf<TuningSnapshot>()
            val savedArr = root.optJSONArray("savedSnapshots")
            if (savedArr != null) {
                for (i in 0 until savedArr.length()) {
                    savedArr.optJSONObject(i)?.let { obj ->
                        parseSnapshotObj(obj)?.let { snap ->
                            importedSnapshots.add(snap.copy(completedIds = snap.completedIds.intersect(validIds)))
                        }
                    }
                }
            }

            context.tensorTuneDataStore.edit { prefs ->
                val safetyUndo = snapshotFromPrefs(
                    prefs = prefs,
                    id = "undo_slot",
                    name = "Before importing backup file",
                    isSafetyUndo = true,
                )
                prefs[Keys.LAST_UNDO_SNAPSHOT_JSON] = encodeSnapshot(safetyUndo).toString()

                applySnapshotToPrefs(prefs, importedState.copy(completedIds = cleanCompleted))

                if (importedSnapshots.isNotEmpty()) {
                    val existing = parseSnapshotsList(prefs[Keys.SAVED_SNAPSHOTS_JSON])
                    val merged = (importedSnapshots + existing)
                        .distinctBy { it.id }
                        .take(MAX_SAVED_SNAPSHOTS)
                    prefs[Keys.SAVED_SNAPSHOTS_JSON] = encodeSnapshotsList(merged)
                }
            }
            cleanCompleted.size
        }
    }

    private fun snapshotFromPrefs(
        prefs: Preferences,
        id: String,
        name: String,
        isSafetyUndo: Boolean,
    ): TuningSnapshot = TuningSnapshot(
        id = id,
        name = name,
        timestampMillis = System.currentTimeMillis(),
        activeProfileId = prefs[Keys.ACTIVE_PROFILE] ?: TuningProfile.BALANCED.id,
        completedIds = prefs[Keys.COMPLETED_IDS] ?: emptySet(),
        temperatureUnitName = prefs[Keys.TEMP_UNIT] ?: TemperatureUnit.CELSIUS.name,
        refreshIntervalName = prefs[Keys.REFRESH_INTERVAL] ?: RefreshInterval.FAST.name,
        themeModeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name,
        isSafetyUndo = isSafetyUndo,
    )

    private fun applySnapshotToPrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        snapshot: TuningSnapshot,
    ) {
        val validIds = OptimizationCatalog.items.map { it.id }.toSet()
        prefs[Keys.COMPLETED_IDS] = snapshot.completedIds.intersect(validIds)
        prefs[Keys.ACTIVE_PROFILE] = TuningProfile.fromId(snapshot.activeProfileId).id
        prefs[Keys.TEMP_UNIT] = TemperatureUnit.entries
            .firstOrNull { it.name == snapshot.temperatureUnitName }?.name
            ?: TemperatureUnit.CELSIUS.name
        prefs[Keys.REFRESH_INTERVAL] = RefreshInterval.entries
            .firstOrNull { it.name == snapshot.refreshIntervalName }?.name
            ?: RefreshInterval.FAST.name
        prefs[Keys.THEME_MODE] = ThemeMode.entries
            .firstOrNull { it.name == snapshot.themeModeName }?.name
            ?: ThemeMode.DARK.name
    }

    private fun encodeSnapshot(snapshot: TuningSnapshot): JSONObject {
        val idsArray = JSONArray()
        snapshot.completedIds.sorted().forEach { idsArray.put(it) }
        return JSONObject().apply {
            put("id", snapshot.id)
            put("name", snapshot.name)
            put("timestampMillis", snapshot.timestampMillis)
            put("activeProfileId", snapshot.activeProfileId)
            put("completedIds", idsArray)
            put("temperatureUnitName", snapshot.temperatureUnitName)
            put("refreshIntervalName", snapshot.refreshIntervalName)
            put("themeModeName", snapshot.themeModeName)
            put("isSafetyUndo", snapshot.isSafetyUndo)
        }
    }

    private fun encodeSnapshotsList(list: List<TuningSnapshot>): String {
        val arr = JSONArray()
        list.forEach { arr.put(encodeSnapshot(it)) }
        return arr.toString()
    }

    private fun parseSnapshot(json: String): TuningSnapshot? = runCatching {
        parseSnapshotObj(JSONObject(json))
    }.getOrNull()

    private fun parseSnapshotObj(obj: JSONObject): TuningSnapshot? = runCatching {
        val ids = mutableSetOf<String>()
        val idsArr = obj.optJSONArray("completedIds")
        if (idsArr != null) {
            for (i in 0 until idsArr.length()) {
                val id = idsArr.optString(i)
                if (id.isNotBlank()) ids.add(id)
            }
        }
        TuningSnapshot(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = obj.optString("name").ifBlank { "Saved Backup" },
            timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
            activeProfileId = obj.optString("activeProfileId", TuningProfile.BALANCED.id),
            completedIds = ids,
            temperatureUnitName = obj.optString("temperatureUnitName", TemperatureUnit.CELSIUS.name),
            refreshIntervalName = obj.optString("refreshIntervalName", RefreshInterval.FAST.name),
            themeModeName = obj.optString("themeModeName", ThemeMode.DARK.name),
            isSafetyUndo = obj.optBoolean("isSafetyUndo", false),
        )
    }.getOrNull()

    private fun parseSnapshotsList(json: String?): List<TuningSnapshot> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { obj ->
                        parseSnapshotObj(obj)?.let { add(it) }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val MAX_SAVED_SNAPSHOTS = 12
    }
}
