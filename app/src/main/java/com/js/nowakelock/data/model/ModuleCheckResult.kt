package com.js.nowakelock.data.model

import com.js.nowakelock.data.db.Type
import com.js.nowakelock.data.config.ConfigBackendStatus

/**
 * Represents the result of a module check operation
 */
data class ModuleCheckResult(
    val moduleActive: Boolean,
    val moduleVersion: String?,
    val hookStatus: Map<Type, Boolean?>, // Observed event evidence; null = query unavailable
    val configPathValid: Boolean,
    val configBackendStatus: ConfigBackendStatus,
    val overallStatus: CheckStatus,
    val installation: Map<Type, HookInstallation> = emptyMap()
) {
    companion object {
        /**
         * Creates an empty/initial result with all checks failed
         */
        fun createEmpty(): ModuleCheckResult {
            val emptyHookStatus = mapOf(
                Type.Wakelock to false,
                Type.Alarm to false,
                Type.Service to false
            )
            return ModuleCheckResult(
                moduleActive = false,
                moduleVersion = null,
                hookStatus = emptyHookStatus,
                configPathValid = false,
                configBackendStatus = ConfigBackendStatus(),
                overallStatus = CheckStatus.ERROR
            )
        }

        fun determineOverallStatus(
            moduleActive: Boolean,
            hookStatus: Map<Type, Boolean?>,
            configBackendStatus: ConfigBackendStatus,
            installation: Map<Type, HookInstallation> = emptyMap()
        ): CheckStatus {
            return when {
                !moduleActive || !configBackendStatus.backendAvailable -> CheckStatus.ERROR
                configBackendStatus.remoteReadable && !configBackendStatus.synchronizationConfirmed -> CheckStatus.WARNING
                listOf(Type.Wakelock, Type.Alarm, Type.Service).any { type ->
                    when (installation[type] ?: HookInstallation.UNKNOWN) {
                        HookInstallation.INSTALLED -> false
                        HookInstallation.PARTIAL, HookInstallation.MISSING -> true
                        HookInstallation.UNKNOWN -> hookStatus[type] != true
                    }
                } -> CheckStatus.WARNING
                else -> CheckStatus.NORMAL
            }
        }
    }
}

/**
 * Represents the overall status of module checks
 */
enum class HookInstallation {
    UNKNOWN, INSTALLED, PARTIAL, MISSING;
    companion object {
        fun fromWire(value: String?): HookInstallation = entries.firstOrNull {
            it.name.equals(value, ignoreCase = true)
        } ?: UNKNOWN
    }
}

enum class CheckStatus {
    NORMAL,   // All checks passed
    WARNING,  // Installation/configuration incomplete or unverified
    ERROR     // Module not active or config path invalid
}
