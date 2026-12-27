package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import java.io.File
import kotlin.math.roundToInt

class DeviceTelemetryRepository(private val context: Context) {

    fun snapshot(): DeviceTelemetry {
        val identity = readIdentity()
        val battery = readBattery()
        val powerManager = context.getSystemService(PowerManager::class.java)
        val thermalLevel = readThermalLevel(powerManager)
        val isPowerSave = powerManager?.isPowerSaveMode == true
        val isIdle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            powerManager?.isDeviceIdleMode == true
        } else {
            false
        }
        val isIgnoringBatteryOpt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else {
            false
        }

        return DeviceTelemetry(
            identity = identity,
            battery = battery,
            thermalLevel = thermalLevel,
            isPowerSaveMode = isPowerSave,
            isDeviceIdleMode = isIdle,
            isIgnoringBatteryOptimizations = isIgnoringBatteryOpt,
            memory = readMemory(),
            storage = readStorage(),
            display = readDisplay(),
            network = readNetwork(),
            cpu = readCpu(),
            timestampMillis = System.currentTimeMillis(),
        )
    }

    private fun readIdentity(): DeviceIdentity {
        val patch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH
        } else {
            "N/A"
        }
        return DeviceIdentity(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            deviceCode = Build.DEVICE.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = patch,
        )
    }

    private fun readBattery(): BatteryTelemetry {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val batteryManager = context.getSystemService(BatteryManager::class.java)

        val levelRaw = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPercent = if (levelRaw >= 0 && scale > 0) {
            ((levelRaw * 100f) / scale).roundToInt().coerceIn(0, 100)
        } else {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
        }

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plugSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Power"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
            else -> if (isCharging) "Charging" else "Battery"
        }

        val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val healthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Fault"
            else -> "Nominal"
        }

        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() } ?: "Li-ion"

        val currentMicroAmps = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            ?.takeIf { it != Int.MIN_VALUE && it != 0 }
        val currentNowMa = currentMicroAmps?.let { raw ->
            // Some kernels report mA directly while standard Android reports uA
            if (kotlin.math.abs(raw) > 10_000) raw / 1_000 else raw
        }

        val chargeCounterMicroAh = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            ?.takeIf { it != Int.MIN_VALUE && it > 0 }
        val chargeCounterMah = chargeCounterMicroAh?.let { it / 1_000 }

        return BatteryTelemetry(
            levelPercent = levelPercent,
            temperatureCelsius = tempC,
            voltageMv = voltageMv,
            currentNowMa = currentNowMa,
            isCharging = isCharging,
            plugSource = plugSource,
            healthLabel = healthLabel,
            technology = technology,
            chargeCounterMah = chargeCounterMah,
        )
    }

    private fun readThermalLevel(powerManager: PowerManager?): ThermalLevel {
        if (powerManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return ThermalLevel.UNKNOWN
        }
        return runCatching {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NONE
                PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
                PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
                PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
                PowerManager.THERMAL_STATUS_CRITICAL -> ThermalLevel.CRITICAL
                PowerManager.THERMAL_STATUS_EMERGENCY -> ThermalLevel.EMERGENCY
                PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.SHUTDOWN
                else -> ThermalLevel.UNKNOWN
            }
        }.getOrDefault(ThermalLevel.UNKNOWN)
    }

    private fun readMemory(): MemoryTelemetry {
        val am = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo()
        return runCatching {
            am?.getMemoryInfo(info)
            MemoryTelemetry(
                totalBytes = info.totalMem,
                availableBytes = info.availMem,
                thresholdBytes = info.threshold,
                isLowMemory = info.lowMemory,
            )
        }.getOrDefault(MemoryTelemetry())
    }

    private fun readStorage(): StorageTelemetry {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            StorageTelemetry(
                totalBytes = stat.totalBytes,
                availableBytes = stat.availableBytes,
            )
        }.getOrDefault(StorageTelemetry())
    }

    private fun readDisplay(): DisplayTelemetry {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val windowManager = context.getSystemService(WindowManager::class.java)

        val currentHz = display?.mode?.refreshRate ?: 60f
        val supportedHz = display?.supportedModes
            ?.map { (it.refreshRate * 10f).roundToInt() / 10f }
            ?.distinct()
            ?.sorted()
            ?: listOf(currentHz)

        val (widthPx, heightPx) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && windowManager != null) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            display?.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }

        val densityDpi = context.resources.configuration.densityDpi
        val isHdr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            display?.isHdr == true
        } else {
            false
        }

        val brightnessRaw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrNull()
        val brightnessPercent = brightnessRaw?.let { ((it / 255f) * 100f).roundToInt().coerceIn(0, 100) }

        val timeoutMs = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)
        }.getOrNull()
        val timeoutSeconds = timeoutMs?.let { (it / 1000).coerceAtLeast(1) }

        val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDark = nightMode == Configuration.UI_MODE_NIGHT_YES

        return DisplayTelemetry(
            currentRefreshRateHz = currentHz,
            supportedRefreshRatesHz = supportedHz,
            widthPx = widthPx,
            heightPx = heightPx,
            densityDpi = densityDpi,
            isHdrSupported = isHdr,
            brightnessPercent = brightnessPercent,
            screenTimeoutSeconds = timeoutSeconds,
            isDarkModeEnabled = isDark,
        )
    }

    private fun readNetwork(): NetworkTelemetry {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return NetworkTelemetry()
        return runCatching {
            val activeNetwork = cm.activeNetwork ?: return NetworkTelemetry()
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkTelemetry()
            val transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Connected"
            }
            val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            NetworkTelemetry(
                transportLabel = transport,
                isConnected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                isMetered = metered,
                downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
                upstreamKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0),
            )
        }.getOrDefault(NetworkTelemetry())
    }

    private fun readCpu(): CpuTelemetry {
        val cores = Runtime.getRuntime().availableProcessors()
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE
        } else {
            Build.HARDWARE
        }
        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "arm64-v8a" }

        val freqsMhz = (0 until cores.coerceAtMost(9)).mapNotNull { index ->
            runCatching {
                val file = File("/sys/devices/system/cpu/cpu$index/cpufreq/scaling_cur_freq")
                if (file.canRead()) {
                    file.readText().trim().toLongOrNull()?.div(1000L)?.toInt()
                } else {
                    null
                }
            }.getOrNull()
        }

        return CpuTelemetry(
            coreCount = cores,
            socModel = soc,
            primaryAbi = primaryAbi,
            sampleFrequenciesMhz = freqsMhz,
        )
    }
}
