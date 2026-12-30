package com.js.nowakelock.xposedhook

import java.lang.reflect.Executable

/** A process-local registry keyed by the actual method and its declaring ClassLoader. */
object HookInstallRegistry {
    enum class State { INSTALLING, INSTALLED, FAILED }
    data class Result(val state: State, val error: String? = null)
    private val results = linkedMapOf<Executable, Result>()

    @Synchronized
    fun install(method: Executable, action: () -> Unit): Boolean {
        if (results[method]?.state in listOf(State.INSTALLED, State.INSTALLING)) return false
        results[method] = Result(State.INSTALLING)
        try {
            action()
            results[method] = Result(State.INSTALLED)
            return true
        } catch (e: Throwable) {
            results[method] = Result(State.FAILED, e.message ?: e.javaClass.simpleName)
            throw e
        }
    }

    @Synchronized fun summary(): String = results.entries.joinToString("\n") {
        "${it.key.declaringClass.simpleName}.${it.key.name}${it.key.parameterTypes.joinToString(prefix = "(", postfix = ")") { p -> p.simpleName }}: ${it.value.state}${it.value.error?.let { e -> " ($e)" } ?: ""}"
    }
    /** Installation evidence, distinct from an observed event. Inspect only on diagnostics. */
    @Synchronized fun domainStatus(type: com.js.nowakelock.data.db.Type): String {
        val groups: List<(Executable) -> Boolean> = when (type) {
            com.js.nowakelock.data.db.Type.Wakelock -> listOf(
                { it.declaringClass.name == "com.android.server.power.PowerManagerService" && it.name.contains("acquireWakeLockInternal") },
                { it.declaringClass.name == "com.android.server.power.PowerManagerService" && it.name.contains("releaseWakeLockInternal") }
            )
            com.js.nowakelock.data.db.Type.Alarm -> listOf(
                { it.declaringClass.name in listOf("com.android.server.alarm.AlarmManagerService", "com.android.server.AlarmManagerService") && it.name == "triggerAlarmsLocked" }
            )
            com.js.nowakelock.data.db.Type.Service -> listOf(
                { it.declaringClass.name == "com.android.server.am.ActiveServices" && it.name == "startServiceLocked" },
                { it.declaringClass.name == "com.android.server.am.ActiveServices" && it.name == "bindServiceLocked" }
            )
            else -> return "unknown"
        }
        val matches = groups.map { matchesMethod -> results.filterKeys(matchesMethod).values }
        if (matches.flatten().none { it.state == State.INSTALLED }) return "missing"
        return if (matches.all { methods -> methods.isNotEmpty() && methods.all { it.state == State.INSTALLED } })
            "installed" else "partial"
    }
    @Synchronized internal fun clearForTest() = results.clear()
}
