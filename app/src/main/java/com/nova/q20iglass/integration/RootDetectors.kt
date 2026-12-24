package com.nova.q20iglass.integration

import android.content.Context
import java.io.File

data class IntegrationStatus(
    val rootAvailable: Boolean,
    val lsposedDetected: Boolean,
    val vectorDetected: Boolean,
    val details: String
)

/**
 * Detection-only helpers. These objects never request or execute root commands
 * and never modify Magisk, LSPosed, Vector or headset firmware.
 */
object RootIntegration {
    private val suPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/data/adb/magisk"
    )

    fun isRootAvailable(): Boolean = suPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }
}

object LsposedIntegration {
    private val managerPackages = listOf("org.lsposed.manager", "io.github.lsposed.manager")

    fun isDetected(context: Context): Boolean {
        val installed = managerPackages.any { pkg ->
            runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
        }
        return installed || runCatching { File("/data/adb/lspd").exists() }.getOrDefault(false)
    }
}

object VectorIntegration {
    fun detect(): Pair<Boolean, String> {
        val modulesDir = File("/data/adb/modules")
        if (!modulesDir.exists()) return false to "Modules dir unavailable"
        val match = runCatching {
            modulesDir.listFiles()?.firstOrNull {
                it.name.contains("vector", ignoreCase = true) ||
                    it.name.contains("q20i", ignoreCase = true)
            }
        }.getOrNull()
        return if (match != null) {
            true to "Detected module folder: ${match.name}"
        } else {
            false to "No Vector module folder detected"
        }
    }
}

object IntegrationDetector {
    /** Safe, read-only diagnostic snapshot used by the hidden Advanced tab. */
    fun collect(context: Context): IntegrationStatus {
        val root = RootIntegration.isRootAvailable()
        val lsposed = LsposedIntegration.isDetected(context)
        val (vector, vectorDetail) = VectorIntegration.detect()
        val threads = Thread.getAllStackTraces().keys.count { it.name.contains("Magisk", ignoreCase = true) }
        val details = buildString {
            append("Root/Magisk paths: ").append(if (root) "present" else "not accessible")
            append(" · LSPosed: ").append(if (lsposed) "present" else "not accessible")
            append(" · Vector: ").append(vectorDetail)
            if (threads > 0) append(" · Magisk threads: $threads")
        }
        return IntegrationStatus(
            rootAvailable = root,
            lsposedDetected = lsposed,
            vectorDetected = vector,
            details = details
        )
    }
}
