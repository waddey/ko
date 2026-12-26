package com.ef50.ko

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import com.ef50.ko.ui.ConsoleStore
import java.util.Locale

/**
 * Runtime CPU, GPU, OpenGL ES, RAM, and peripheral capability detector.
 * Pure `evaluate(spec)` keeps decision logic JVM-unit-testable with zero Android deps.
 */
internal object HardwareCapabilities {

    data class DeviceSpec(
        val socName: String,
        val cpuCores: Int,
        val supportedAbis: List<String>,
        val totalRamMb: Long,
        val glesVersionHex: Int,
        val gpuRenderer: String,
        val gpuVendor: String,
        val hasVibrator: Boolean,
        val hasBluetooth: Boolean,
        val hasWifi: Boolean,
    )

    data class HardwareReport(
        val spec: DeviceSpec,
        val gpuFamily: String,
        val glesLabel: String,
        val supportsArm64: Boolean,
        val supportsGles3: Boolean,
        val isSoftwareGpu: Boolean,
    ) {
        fun formatSummary(): String {
            val ram = if (spec.totalRamMb > 0) "${(spec.totalRamMb + 511) / 1024} GB RAM" else "RAM ?"
            return "$gpuFamily · $glesLabel · $ram"
        }

        fun formatFullReport(): String {
            val sb = StringBuilder()
            val gpuLine = listOf(spec.gpuVendor, spec.gpuRenderer)
                .filter { it.isNotBlank() }
                .joinToString(" — ")
                .ifBlank { gpuFamily }
            sb.appendLine("PROCESSOR & GRAPHICS")
            sb.appendLine("• SoC / Board: ${spec.socName.ifBlank { "Unknown" }}")
            sb.appendLine("• CPU Cores: ${spec.cpuCores} | ABIs: ${spec.supportedAbis.joinToString(", ")}")
            sb.appendLine("• Memory: ${if (spec.totalRamMb > 0) "${spec.totalRamMb} MiB" else "Unknown"}")
            sb.appendLine("• GPU: $gpuLine")
            sb.appendLine("• OpenGL ES: $glesLabel${if (isSoftwareGpu) " (Software!)" else ""}")
            sb.appendLine()
            sb.appendLine("FEATURE COMPATIBILITY")
            sb.appendLine("• Bundled Cores: ${if (supportsArm64) "Supported" else "Missing arm64-v8a"}")
            sb.appendLine("• Shaders / ES3: ${if (supportsGles3) "OpenGL ES 3.x Ready" else "OpenGL ES 2.0 Fallback"}")
            sb.appendLine("• Haptics / Rumble: ${if (spec.hasVibrator) "Available" else "Not available (no vibrator)"}")
            sb.appendLine("• Wi-Fi: ${if (spec.hasWifi) "Available" else "Not detected"}")
            sb.appendLine("• Bluetooth: ${if (spec.hasBluetooth) "Available" else "Not detected"}")
            sb.appendLine()
            sb.append("SUPPORTED GPU FAMILIES: Adreno, Mali, Immortalis, Xclipse, PowerVR, Tegra (GLES 3.x primary, GLES 2.0 automatic fallback).")
            return sb.toString()
        }
    }

    fun evaluate(spec: DeviceSpec): HardwareReport {
        val major = (spec.glesVersionHex ushr 16) and 0xFFFF
        val minor = spec.glesVersionHex and 0xFFFF
        val glesLabel = if (major > 0) "OpenGL ES $major.$minor" else "Unknown"
        val supportsArm64 = spec.supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }
        val supportsGles3 = spec.glesVersionHex >= 0x30000

        val r = (spec.gpuRenderer + " " + spec.gpuVendor).lowercase(Locale.ROOT)
        val isSoftware = r.contains("swiftshader") || r.contains("llvmpipe") || r.contains("softpipe") || r.contains("subzero")
        val gpuFamily = when {
            isSoftware -> "Software Renderer"
            r.contains("adreno") -> "Qualcomm Adreno"
            r.contains("immortalis") -> "ARM Immortalis"
            r.contains("mali") -> "ARM Mali"
            r.contains("xclipse") -> "Samsung Xclipse"
            r.contains("powervr") || r.contains("rogue") || r.contains("img") -> "PowerVR"
            r.contains("tegra") || r.contains("nvidia") -> "NVIDIA Tegra"
            r.contains("intel") -> "Intel GPU"
            spec.gpuRenderer.isNotBlank() -> spec.gpuRenderer.take(28)
            else -> "Generic GPU"
        }

        return HardwareReport(
            spec = spec,
            gpuFamily = gpuFamily,
            glesLabel = glesLabel,
            supportsArm64 = supportsArm64,
            supportsGles3 = supportsGles3,
            isSoftwareGpu = isSoftware,
        )
    }

    fun detect(context: Context): HardwareReport {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val glesHex = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x20000
        val (ramMb, _) = ConsoleStore.ramSummary()
        val soc = runCatching {
            if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.takeIf { !it.isNullOrBlank() && it != "unknown" }
            else null
        }.getOrNull() ?: Build.HARDWARE.ifBlank { Build.BOARD }

        val hasVibrator = runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator?.hasVibrator() == true
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.hasVibrator() == true
            }
        }.getOrDefault(false)

        val hasBt = runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter != null
        }.getOrDefault(false)

        val hasWifi = runCatching {
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager != null
        }.getOrDefault(false)

        val spec = DeviceSpec(
            socName = soc,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            totalRamMb = ramMb,
            glesVersionHex = glesHex,
            gpuRenderer = ConsoleStore.cachedGpuRenderer(context),
            gpuVendor = ConsoleStore.cachedGpuVendor(context),
            hasVibrator = hasVibrator,
            hasBluetooth = hasBt,
            hasWifi = hasWifi,
        )
        return evaluate(spec)
    }
}
