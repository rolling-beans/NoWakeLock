package com.js.nowakelock.xposedhook.model

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.js.nowakelock.data.counter.BoundedEventQueue
import com.js.nowakelock.data.counter.RamCapturePolicy
import com.js.nowakelock.data.counter.ReloadableEventConsumer
import com.js.nowakelock.data.db.Type
import com.js.nowakelock.data.provider.ProviderMethod
import com.js.nowakelock.data.provider.XProvider
import com.js.nowakelock.data.provider.getURI
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.Semaphore

/** Hooks submit events only. The single worker owns communication and persistence. */
object XpRecord {
    data class Event(val generation: Long, val context: Context, val method: String, val args: Bundle)
    private val capture = RamCapturePolicy.INSTANCE
    private val counters = RuntimeTransfer.get<Array<AtomicLong>>("recordCounters")
    private val generation = counters[0]
    private val sequence = counters[1]
    private val queue = BoundedEventQueue.adopt<Array<Any>>(RuntimeTransfer.get("queue"))
    private val signal = RuntimeTransfer.get<Semaphore>("signal")
    private val submitted = counters[2]
    private val failed = counters[3]
    private val batches = counters[4]
    private val directEvents = counters[5]
    private val providerEvents = counters[6]
    private val lastRuntimeReport = AtomicLong()
    @Volatile private var localProvider: XProvider? = null
    @Volatile private var lastError: String? = null
    private fun decode(value: Array<Any>) = Event(value[0] as Long, value[1] as Context,
        value[2] as String, value[3] as Bundle)
    private val worker = ReloadableEventConsumer(signal) {
            val first = queue.poll()?.let(::decode)
            if (first != null) {
            // Coalesce a short burst without a periodic idle timer.
            LockSupport.parkNanos(25_000_000L)
            val batch = ArrayList<Event>(256)
            batch.add(first)
            while (batch.size < 256) {
                val next = queue.poll() ?: break
                signal.tryAcquire()
                batch.add(decode(next))
            }
            try {
                val provider = localProvider
                if (provider != null && batch.none { it.method == ProviderMethod.ClearData.value }) {
                    provider.recordBatch(batch)
                    directEvents.addAndGet(batch.size.toLong())
                } else if (provider != null) {
                    batch.filter { it.generation == generation.get() }.forEach {
                        provider.getMethod(it.method, it.args)
                        directEvents.incrementAndGet()
                    }
                } // No cross-process recording or fallback: local provider only.
                batches.incrementAndGet()
                // No periodic/statistics-driven status IPC.
            } catch (e: Exception) {
                // Provider fences failures against the session that owned the transaction.
                failed.addAndGet(batch.size.toLong())
                lastError = e.toString()
                Log.e("NoWakeLockRecord", "Statistics batch failed", e)
            }
            }
    }.apply { if (!RuntimeTransfer.reloaded) start() }

    fun stopForReload(): Boolean = worker.stop(1500)
    fun resumeAfterReload() { worker.start(); signal.release() }

    fun attachProvider(provider: XProvider) { localProvider = provider }
    fun currentGeneration(): Long = generation.get()
    fun clearGeneration() { generation.incrementAndGet() }
    fun captureAvailable(): Boolean = RuntimeTransfer.modern && XpNSP.getInstance().api102SystemRuntime &&
        RuntimeTransfer.systemInstalled && RuntimeTransfer.providerInstalled && localProvider != null &&
        !RuntimeTransfer.reloaded && !RuntimeTransfer.retired
    fun captureAccepting(): Boolean = capture.accepting()
    fun clearActiveTraces() {
        RuntimeTransfer.get<java.util.concurrent.ConcurrentHashMap<android.os.IBinder, Array<Any>>>("wakes").clear()
    }
    fun diagnostics(): Bundle = Bundle().apply {
        putLong("recordSubmitted", submitted.get())
        putLong("recordDropped", queue.rejected.get())
        putLong("recordFailed", failed.get())
        putLong("recordBatches", batches.get())
        putLong("recordDirect", directEvents.get())
        putLong("recordProviderCalls", providerEvents.get())
        putInt("recordPending", queue.size)
        putLong("recordGeneration", generation.get())
        putString("recordLastError", lastError)
        val state = capture.status()
        putBoolean("recordingEnabled", state.running())
        putString("recordMode", if (state.running()) "bounded-ram" else "rules-only")
        putString("recordCaptureReason", state.reason)
        putInt("recordCaptureAdmitted", state.admitted)
        putInt("recordCaptureSuppressed", state.suppressed)
        putBoolean("recordIncomplete", state.reason in setOf("limit", "field-limit", "queue-limit", "storage-error") ||
            state.suppressed > 0)
    }

    private fun submit(context: Context, method: String, args: Bundle, epoch: Long): Boolean {
        if (!capture.canPersist(epoch)) return false
        submitted.incrementAndGet()
        if (queue.offer(arrayOf(epoch, context, method, args))) {
            signal.release()
            return true
        }
        capture.stop(epoch, "queue-limit")
        return false
    }
    private fun newEvent(name: String, packageName: String, type: Type, context: Context,
                         userId: Int, startTime: Long, isBlocked: Boolean, instanceId: String): Long {
        val epoch = generation.get()
        if (!capture.accepting() || !RuntimeTransfer.modern ||
            capture.accept(epoch, name, packageName, instanceId) == RamCapturePolicy.REJECTED) return RamCapturePolicy.REJECTED
        val enqueuedAt = SystemClock.elapsedRealtimeNanos()
        val args = Bundle().apply {
            putLong("__recordEnqueuedAt", enqueuedAt)
            putString("name", name); putString("packageName", packageName); putString("type", type.value)
            putInt("userId", userId); putLong("startTime", startTime); putBoolean("isBlocked", isBlocked)
            putString("instanceId", instanceId.ifEmpty { name + "_" + startTime + "_" + sequence.incrementAndGet() })
        }
        return if (submit(context, ProviderMethod.NewEvent.value, args, epoch)) epoch else RamCapturePolicy.REJECTED
    }
    fun recordWakeLock(name: String, packageName: String, context: Context, userId: Int,
                       startTime: Long, instanceId: String): Long =
        newEvent(name, packageName, Type.Wakelock, context, userId, startTime, false, instanceId)
    fun newEvent(name: String, packageName: String, type: Type, context: Context, userId: Int = 0,
                 startTime: Long = System.currentTimeMillis(), instanceId: String = "") {
        newEvent(name, packageName, type, context, userId, startTime, false, instanceId)
    }
    fun blockEvent(name: String, packageName: String, type: Type, context: Context, userId: Int = 0,
                   startTime: Long = System.currentTimeMillis(), instanceId: String = "") {
        newEvent(name, packageName, type, context, userId, startTime, true, instanceId)
    }
    fun endEvent(name: String, packageName: String, type: Type, context: Context, userId: Int = 0,
                 startTime: Long, endTime: Long = System.currentTimeMillis(), instanceId: String = "",
                 capturedEpoch: Long = generation.get()) {
        if (type != Type.Wakelock || instanceId.isEmpty()) return
        val epoch = capturedEpoch
        if (!capture.accepting() || !RuntimeTransfer.modern ||
            capture.accept(epoch, name, packageName, instanceId) == RamCapturePolicy.REJECTED) return
        val enqueuedAt = SystemClock.elapsedRealtimeNanos()
        submit(context, ProviderMethod.EndEvent.value, Bundle().apply {
            putLong("__recordEnqueuedAt", enqueuedAt)
            putString("name", name); putString("packageName", packageName); putString("type", type.value)
            putInt("userId", userId); putLong("startTime", startTime); putLong("endTime", endTime)
            putString("instanceId", instanceId)
        }, epoch)
    }
    fun clearData(context: Context, clearAll: Boolean = false) {
        // Only explicit application commands reset a diagnostic session.
    }
    /** Provider IPC ingress joins the same queue, including old callbacks finishing after retirement. */
    fun receive(context: Context, method: String, args: Bundle): Bundle {
        // R2 supports same-process API102 capture only; never accept external event ingress.
        return Bundle()
    }
    fun checkHookActive(context: Context): Bundle? =
        context.contentResolver.call(getURI(), "NoWakelock", ProviderMethod.CheckHookActive.value, Bundle())

    fun runtimeReportDue(): Boolean = SystemClock.elapsedRealtime() - lastRuntimeReport.get() >= 10_000
    fun reportRuntime(context: Context) {
        val now = SystemClock.elapsedRealtime()
        val last = lastRuntimeReport.get()
        if (now - last < 10_000 || !lastRuntimeReport.compareAndSet(last, now)) return
        try {
            val args = XpNSP.getInstance().backendStatus().toBundle().apply {
                putString("process", "system_server")
                putLong("observedAt", now)
                putString("hooks", com.js.nowakelock.xposedhook.HookInstallRegistry.summary())
                putString("hookBuildId", com.js.nowakelock.BuildConfig.HOOK_BUILD_ID)
                putBoolean("hookCodeObserved", RuntimeTransfer.systemHookObserved)
                putBoolean("hookCodeReady", RuntimeTransfer.systemInstalled && RuntimeTransfer.reloadFailure == null)
                putString("hookReloadFailure", RuntimeTransfer.reloadFailure)
            }
            context.contentResolver.call(getURI(), "NoWakelock", ProviderMethod.ReportRuntime.value, args)
        } catch (e: Exception) { lastError = e.toString() }
    }
}
