package com.js.nowakelock.data.db

import android.content.Context
import android.os.Bundle
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.js.nowakelock.BuildConfig
import com.js.nowakelock.base.getCPResult
import com.js.nowakelock.data.counter.RamCapturePolicy
import com.js.nowakelock.data.db.entity.Info
import com.js.nowakelock.data.db.entity.InfoEvent
import com.js.nowakelock.data.provider.ProviderMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Sole app-side live statistics store. Rule DAOs continue to use persistent AppDatabase. */
class UiStatisticsStore private constructor(private val context: Context) {
    val db: AppDatabase by lazy {
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .addCallback(RamDatabaseGuard)
            .build()
    }
    private val lock = Mutex()
    private var viewId: String? = null
    private val changes = MutableStateFlow(0L)
    val revision = changes.asStateFlow()

    private fun verified(result: Bundle?): Bundle {
        requireNotNull(result) { "RAM statistics runtime unavailable" }
        check(result.getInt("ramProtocol") == 2 &&
            result.getString("ramBuildId") == BuildConfig.HOOK_BUILD_ID) { "RAM statistics runtime does not match APK" }
        check(!result.getBoolean("ramStale")) { "RAM snapshot changed; refresh again" }
        check(!result.getString("ramViewId").isNullOrEmpty())
        return result
    }

    private suspend fun changeView(id: String) {
        if (viewId == id) return
        db.withTransaction {
            db.infoDao().clearAll()
            db.infoEventDao().clearAll()
        }
        viewId = id
        changes.value++
    }

    /** Serialize commands with imports to prevent an old response repopulating a fresh session. */
    suspend fun command(method: ProviderMethod): Bundle = withContext(Dispatchers.IO) {
        lock.withLock {
            if (method != ProviderMethod.RamStatus)
                verified(getCPResult(context, ProviderMethod.RamStatus.value, Bundle()))
            val result = verified(getCPResult(context, method.value, Bundle()))
            changeView(requireNotNull(result.getString("ramViewId")))
            result
        }
    }

    private inline fun <reified T : java.io.Serializable> collect(
        method: ProviderMethod, args: Bundle, key: String
    ): Pair<String, List<T>> {
        verified(getCPResult(context, ProviderMethod.RamStatus.value, Bundle()))
        val result = ArrayList<T>()
        var offset = 0
        var token: String? = null
        repeat(256) {
            val response = verified(getCPResult(context, method.value, Bundle(args).apply {
                putInt("ramOffset", offset)
                token?.let { putString("ramViewId", it) }
            }))
            val id = requireNotNull(response.getString("ramViewId"))
            check(token == null || token == id) { "RAM snapshot changed" }
            token = id
            @Suppress("DEPRECATION")
            val rows = response.getSerializable(key) as? Array<*>
                ?: error("Missing RAM statistics page")
            check(rows.size <= 32)
            rows.forEach { result.add(it as T) }
            check(result.size <= RamCapturePolicy.CALLBACK_LIMIT)
            val next = response.getInt("ramNext", -1)
            if (next == -1) return id to result
            check(next > offset)
            offset = next
        }
        error("RAM statistics transfer exceeds page budget")
    }

    suspend fun syncInfos(args: Bundle) = withContext(Dispatchers.IO) {
        lock.withLock {
            val (id, rows) = collect<Info>(ProviderMethod.LoadInfos, args, "infos")
            changeView(id)
            db.withTransaction { db.infoDao().insert(rows) }
            changes.value++
        }
    }

    suspend fun syncEvents(args: Bundle) = withContext(Dispatchers.IO) {
        lock.withLock {
            val (id, rows) = collect<InfoEvent>(ProviderMethod.LoadEvents, args, "events")
            changeView(id)
            db.withTransaction { db.infoEventDao().insert(rows) }
            changes.value++
        }
    }

    companion object {
        @Volatile private var instance: UiStatisticsStore? = null
        fun getInstance(context: Context): UiStatisticsStore = instance ?: synchronized(this) {
            instance ?: UiStatisticsStore(context.applicationContext).also { instance = it }
        }
    }
}
