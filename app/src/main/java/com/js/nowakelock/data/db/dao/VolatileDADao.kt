package com.js.nowakelock.data.db.dao

import com.js.nowakelock.data.db.Type
import com.js.nowakelock.data.db.entity.Info
import com.js.nowakelock.data.db.entity.InfoWithSt
import com.js.nowakelock.data.db.entity.St
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Rules stay authoritative on disk. Statistics never enter the durable DAO. */
class VolatileDADao(private val durable: DADao, private val ram: DADao) : DADao by durable {
    private fun key(info: Info) = Triple(info.name, info.type, info.userId)
    private fun key(st: St) = Triple(st.name, st.type, st.userId)
    private fun info(st: St) = Info(name = st.name, type = st.type, packageName = st.packageName, userId = st.userId)

    private fun joined(rows: Flow<List<InfoWithSt>>, type: Type, pkg: String? = null, user: Int? = null) =
        rows.combine(durable.loadSts(type)) { entries, rules ->
            val matching = rules.filter { (pkg == null || it.packageName == pkg) && (user == null || it.userId == user) }
                .associateBy(::key)
            val found = entries.map { InfoWithSt(it.info, matching[key(it.info)]) }
            val keys = found.map { key(it.info) }.toSet()
            // Configured items remain visible even before the first event.
            found + matching.filterKeys { it !in keys }.values.map { InfoWithSt(info(it), it) }
        }

    override fun loadISs(type: Type) = joined(ram.loadISs(type), type)
    override fun loadISs(packageName: String, type: Type, userId: Int) =
        joined(ram.loadISs(packageName,type,userId),type,packageName,userId)
    override fun loadISsSortedByName(type: Type) = loadISs(type).map { it.sortedBy { row -> row.info.name.lowercase() } }
    override fun loadISsSortedByName(packageName: String, type: Type, userId: Int) =
        loadISs(packageName,type,userId).map { it.sortedBy { row -> row.info.name.lowercase() } }
    override fun loadISsSortedByCount(type: Type) = loadISs(type).map { it.sortedByDescending { row -> row.info.count } }
    override fun loadISsSortedByCount(packageName: String, type: Type, userId: Int) =
        loadISs(packageName,type,userId).map { it.sortedByDescending { row -> row.info.count } }
    override fun loadISsSortedByTime(type: Type) = loadISs(type).map { it.sortedByDescending { row -> row.info.countTime } }
    override fun loadISsSortedByTime(packageName: String, type: Type, userId: Int) =
        loadISs(packageName,type,userId).map { it.sortedByDescending { row -> row.info.countTime } }
    override fun loadInfoOrNull(name: String, type: Type, userId: Int) = ram.loadInfoOrNull(name,type,userId)
    override fun loadInfo(name: String, type: Type, userId: Int) =
        ram.loadInfoOrNull(name,type,userId).combine(durable.loadSt(name,type,userId)) { row, rule ->
            row ?: rule?.let(::info) ?: Info(name=name,type=type,userId=userId)
        }
    override fun insert(infos: List<Info>) = error("Use UiStatisticsStore.syncInfos")
    override suspend fun clearNoActive() { ram.clearNoActive() }
    override suspend fun getInfosByPackageAndType(packageName: String, type: Type, userId: Int) =
        ram.getInfosByPackageAndType(packageName,type,userId)
}
