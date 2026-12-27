package com.example.data

enum class TemperatureUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F");

    fun format(tempCelsius: Float): String {
        val value = if (this == CELSIUS) tempCelsius else tempCelsius * 9f / 5f + 32f
        return String.format("%.1f%s", value, symbol)
    }

    fun convert(tempCelsius: Float): Float {
        return if (this == CELSIUS) tempCelsius else tempCelsius * 9f / 5f + 32f
    }
}

enum class RefreshInterval(val label: String, val millis: Long?) {
    FAST("2s", 2_000L),
    NORMAL("5s", 5_000L),
    MANUAL("Manual", null),
}

enum class TuningProfile(
    val id: String,
    val title: String,
    val tagline: String,
    val refreshTarget: String,
    val radioTarget: String,
    val aodTarget: String,
    val animationTarget: String,
    val chargeTarget: String,
) {
    BALANCED(
        id = "balanced",
        title = "Balanced Daily",
        tagline = "Smooth 120Hz fluidity with smart background and thermal control.",
        refreshTarget = "Smooth 120Hz",
        radioTarget = "Adaptive 5G",
        aodTarget = "Tap to wake",
        animationTarget = "0.5x snappy",
        chargeTarget = "Adaptive Charging",
    ),
    ENDURANCE(
        id = "endurance",
        title = "Max Endurance",
        tagline = "Stretch the 4,492 mAh cell through multi-day travel and light use.",
        refreshTarget = "60Hz locked",
        radioTarget = "LTE preferred",
        aodTarget = "Off + Dark UI",
        animationTarget = "0.5x / Off",
        chargeTarget = "80% Limit / Slow",
    ),
    SMOOTH(
        id = "smooth",
        title = "120Hz Smooth",
        tagline = "Instant responsiveness for scrolling, multitasking, and photography.",
        refreshTarget = "120Hz Smooth",
        radioTarget = "5G Enabled",
        aodTarget = "Always On",
        animationTarget = "0.5x crisp",
        chargeTarget = "Adaptive Charging",
    ),
    THERMAL(
        id = "thermal",
        title = "Cool Gaming",
        tagline = "Keep Tensor G3 sustained clocks cooler during long sessions.",
        refreshTarget = "60–120Hz Auto",
        radioTarget = "Wi-Fi 6E",
        aodTarget = "Off",
        animationTarget = "0.5x / Reduced",
        chargeTarget = "Unplugged / Bypass",
    );

    companion object {
        fun fromId(id: String?): TuningProfile = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class ThermalLevel(val label: String, val severity: Int) {
    NONE("Nominal", 0),
    LIGHT("Light Warmth", 1),
    MODERATE("Moderate Load", 2),
    SEVERE("Throttling", 3),
    CRITICAL("Critical Heat", 4),
    EMERGENCY("Emergency", 5),
    SHUTDOWN("Shutdown Risk", 6),
    UNKNOWN("Unavailable", -1),
}

data class BatteryTelemetry(
    val levelPercent: Int = 0,
    val temperatureCelsius: Float = 0f,
    val voltageMv: Int = 0,
    val currentNowMa: Int? = null,
    val isCharging: Boolean = false,
    val plugSource: String = "Battery",
    val healthLabel: String = "Unknown",
    val technology: String = "Li-ion",
    val chargeCounterMah: Int? = null,
) {
    val powerWatts: Float?
        get() = currentNowMa?.let { ma ->
            if (voltageMv > 0) kotlin.math.abs(ma.toFloat() * voltageMv.toFloat()) / 1_000_000f else null
        }
}

data class MemoryTelemetry(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val thresholdBytes: Long = 0L,
    val isLowMemory: Boolean = false,
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class StorageTelemetry(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val freePercent: Int
        get() = if (totalBytes > 0L) ((availableBytes * 100L) / totalBytes).toInt() else 0
}

data class DisplayTelemetry(
    val currentRefreshRateHz: Float = 60f,
    val supportedRefreshRatesHz: List<Float> = emptyList(),
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val densityDpi: Int = 0,
    val isHdrSupported: Boolean = false,
    val brightnessPercent: Int? = null,
    val screenTimeoutSeconds: Int? = null,
    val isDarkModeEnabled: Boolean = false,
)

data class NetworkTelemetry(
    val transportLabel: String = "Offline",
    val isConnected: Boolean = false,
    val isMetered: Boolean = false,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
)

data class CpuTelemetry(
    val coreCount: Int = 0,
    val socModel: String = "Unknown",
    val primaryAbi: String = "arm64-v8a",
    val sampleFrequenciesMhz: List<Int> = emptyList(),
)

data class DeviceIdentity(
    val manufacturer: String = "",
    val model: String = "",
    val deviceCode: String = "",
    val hardware: String = "",
    val androidVersion: String = "",
    val sdkInt: Int = 0,
    val securityPatch: String = "",
) {
    val isPixel8a: Boolean
        get() = deviceCode.equals("akita", ignoreCase = true) ||
            model.contains("Pixel 8a", ignoreCase = true)
}

data class DeviceTelemetry(
    val identity: DeviceIdentity = DeviceIdentity(),
    val battery: BatteryTelemetry = BatteryTelemetry(),
    val thermalLevel: ThermalLevel = ThermalLevel.UNKNOWN,
    val isPowerSaveMode: Boolean = false,
    val isDeviceIdleMode: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val memory: MemoryTelemetry = MemoryTelemetry(),
    val storage: StorageTelemetry = StorageTelemetry(),
    val display: DisplayTelemetry = DisplayTelemetry(),
    val network: NetworkTelemetry = NetworkTelemetry(),
    val cpu: CpuTelemetry = CpuTelemetry(),
    val timestampMillis: Long = 0L,
)

data class ThermalSample(
    val timestampMillis: Long,
    val tempCelsius: Float,
    val batteryPercent: Int,
)

enum class OptimizationCategory(val label: String) {
    BATTERY("Battery"),
    THERMAL("Thermal"),
    DISPLAY("Display"),
    NETWORK("Network"),
    STORAGE("Storage"),
    PERFORMANCE("Performance"),
    CAMERA("Camera"),
    PRIVACY("Privacy"),
}

enum class ImpactLevel(val label: String, val weight: Int) {
    HIGH("High Impact", 3),
    MEDIUM("Medium", 2),
    LOW("Fine-tune", 1),
}

enum class VisualImpact(
    val badgeLabel: String,
    val shortLabel: String,
) {
    NONE(
        badgeLabel = "No Visual Change",
        shortLabel = "Invisible",
    ),
    SUBTLE(
        badgeLabel = "Subtle Visual Change",
        shortLabel = "Subtle",
    ),
    HIGH(
        badgeLabel = "Changes Appearance",
        shortLabel = "Visual Change",
    ),
}

enum class VisualFilter(val label: String) {
    ALL("Any Visual"),
    NO_VISUAL_CHANGE("No Visual Change"),
    VISUAL_ONLY("Changes Look"),
}

data class OptimizationItem(
    val id: String,
    val title: String,
    val summary: String,
    val pixel8aRationale: String,
    val menuPath: String,
    val category: OptimizationCategory,
    val impact: ImpactLevel,
    val visualImpact: VisualImpact,
    val visualImpactNote: String,
    val stockDefault: String,
    val revertSteps: String,
    val recommendedFor: Set<TuningProfile>,
    val settingsAction: String,
    val fallbackAction: String? = null,
)

data class TuningSnapshot(
    val id: String,
    val name: String,
    val timestampMillis: Long,
    val activeProfileId: String,
    val completedIds: Set<String>,
    val temperatureUnitName: String,
    val refreshIntervalName: String,
    val themeModeName: String,
    val isSafetyUndo: Boolean = false,
)
