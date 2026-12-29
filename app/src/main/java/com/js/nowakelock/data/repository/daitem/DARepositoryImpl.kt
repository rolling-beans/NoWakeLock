package com.js.nowakelock.data.repository.daitem

import android.os.Bundle
import com.js.nowakelock.BasicApp
import com.js.nowakelock.base.LogUtil
import com.js.nowakelock.base.getCPResult
import com.js.nowakelock.data.config.ConfigPublisher
import com.js.nowakelock.data.db.Type
import com.js.nowakelock.data.db.dao.DADao
import com.js.nowakelock.data.db.dao.InfoEventDao
import com.js.nowakelock.data.db.entity.Info
import com.js.nowakelock.data.db.entity.InfoEvent
import com.js.nowakelock.data.db.entity.InfoWithSt
import com.js.nowakelock.data.db.entity.St
import com.js.nowakelock.data.model.DAItem
import com.js.nowakelock.data.provider.ProviderMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

open class DARepositoryImpl(
    private val daDao: DADao,
    private val infoEventDao: InfoEventDao,
    private val configPublisher: ConfigPublisher? = null
) : DARepository {
    open val type: Type = Type.UnKnow
    private val daNameComparator =
        compareBy<DAItem>({ it.name.lowercase() }, { it.packageName }, { it.userId })
    private val daCountComparator =
        compareByDescending<DAItem> { it.count }
            .then(daNameComparator)
    private val daTimeComparator =
        compareByDescending<DAItem> { it.countTime }
            .then(daNameComparator)
    
    // Simple in-memory cache for frequently accessed data
    // Cache structure: [cacheKey -> Pair(data, timestamp)]
    private val cache = mutableMapOf<String, Pair<List<DAItem>, Long>>()
    
    // Cache expiration time - 30 seconds
    private val CACHE_EXPIRATION_MS = 30 * 1000L
    
    /**
     * Generates a cache key based on query parameters
     */
    private fun generateCacheKey(packageName: String, userId: Int, sortBy: String): String {
        return "${type.value}_${packageName}_${userId}_${sortBy}"
    }
    
    /**
     * Checks if cached data exists and is valid
     */
    private fun getCachedData(cacheKey: String): List<DAItem>? {
        val cachedEntry = cache[cacheKey] ?: return null
        val (data, timestamp) = cachedEntry
        
        // Check if cache is expired
        return if (System.currentTimeMillis() - timestamp <= CACHE_EXPIRATION_MS) {
            LogUtil.d("DARepositoryImpl", "Cache hit for $cacheKey")
            data
        } else {
            // Cache expired, remove it
            cache.remove(cacheKey)
            null
        }
    }
    
    /**
     * Updates the cache with new data
     */
    private fun updateCache(cacheKey: String, data: List<DAItem>) {
        cache[cacheKey] = Pair(data, System.currentTimeMillis())
        
        // Simple cache size management - if too many entries, remove oldest
        if (cache.size > 20) {
            val oldestKey = cache.entries.minByOrNull { it.value.second }?.key
            oldestKey?.let { cache.remove(it) }
        }
    }
    
    /**
     * Clears cache for a specific type
     */
    private fun clearCacheForType() {
        val keysToRemove = cache.keys.filter { it.startsWith(type.value) }
        keysToRemove.forEach { cache.remove(it) }
    }

    /**
     * Maps the database entities to DAItem domain model
     */
    private fun mapToDAItems(infoWithSts: List<InfoWithSt>): List<DAItem> {
        return infoWithSts.map {
            DAItem.fromEntities(it.info, it.st)
        }
    }

    override suspend fun getDAItemsSortedByName(
        packageName: String, userId: Int
    ): Flow<List<DAItem>> = withContext(Dispatchers.IO) {
        // Generate cache key
        val cacheKey = generateCacheKey(packageName, userId, "NAME")
        
        if (packageName != "" && userId != -1) {
            return@withContext daDao.loadISs(packageName, type, userId)
                .map { infoToStMap ->
                    val sortedItems = mapToDAItems(infoToStMap).sortedWith(daNameComparator)
                    // Update cache with fresh data
                    updateCache(cacheKey, sortedItems)
                    sortedItems
                }
        }

        return@withContext daDao.loadISs(type)
            .map { infoToStMap ->
                val sortedItems = mapToDAItems(infoToStMap).sortedWith(daNameComparator)
                // Update cache with fresh data
                updateCache(cacheKey, sortedItems)
                sortedItems
            }
    }

    override suspend fun getDAItemsSortedByCount(
        packageName: String,
        userId: Int
    ): Flow<List<DAItem>> =
        withContext(Dispatchers.IO) {
            // Generate cache key
            val cacheKey = generateCacheKey(packageName, userId, "COUNT")
            
            if (packageName != "" && userId != -1) {
                return@withContext daDao.loadISs(packageName, type, userId)
                    .map { infoToStMap ->
                        val sortedItems = mapToDAItems(infoToStMap).sortedWith(daCountComparator)
                        // Update cache with fresh data
                        updateCache(cacheKey, sortedItems)
                        sortedItems
                    }
            }

            return@withContext daDao.loadISs(type)
                .map { infoToStMap ->
                    val sortedItems = mapToDAItems(infoToStMap).sortedWith(daCountComparator)
                    // Update cache with fresh data
                    updateCache(cacheKey, sortedItems)
                    sortedItems
                }
        }

    override suspend fun getDAItemsSortedByTime(
        packageName: String,
        userId: Int
    ): Flow<List<DAItem>> =
        withContext(Dispatchers.IO) {
            // Generate cache key
            val cacheKey = generateCacheKey(packageName, userId, "TIME")
            
            if (packageName != "" && userId != -1) {
                return@withContext daDao.loadISs(packageName, type, userId)
                    .map { infoToStMap ->
                        val sortedItems = mapToDAItems(infoToStMap).sortedWith(daTimeComparator)
                        // Update cache with fresh data
                        updateCache(cacheKey, sortedItems)
                        sortedItems
                    }
            }

            return@withContext daDao.loadISs(type)
                .map { infoToStMap ->
                    val sortedItems = mapToDAItems(infoToStMap).sortedWith(daTimeComparator)
                    // Update cache with fresh data
                    updateCache(cacheKey, sortedItems)
                    sortedItems
                }
        }

    override suspend fun updateDAItemSettings(setting: St) = withContext(Dispatchers.IO) {
        daDao.insert(setting)
        configPublisher?.publishSt(setting)
        // Clear cache since data has changed
        clearCacheForType()
    }

    override fun getSTs(type: Type): Flow<List<St>> {
        return daDao.loadSts(type)
    }

    override suspend fun syncDB(packageName: String, userId: Int) = withContext(Dispatchers.IO) {
        val args = Bundle().apply {
            putString("type", type.value)
            if (packageName.isNotEmpty()) putString("packageName", packageName)
            if (userId != -1) putInt("userId", userId)
        }
        try {
            com.js.nowakelock.data.db.UiStatisticsStore.getInstance(BasicApp.context).syncInfos(args)
            clearCacheForType()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { LogUtil.e("DARepositoryImpl", "RAM sync failed: ${e.message}") }
    }

    override suspend fun syncEvents(packageName: String, userId: Int, startTime: Long, endTime: Long) =
        withContext(Dispatchers.IO) {
            val args = Bundle().apply {
                putString("type", type.value)
                if (packageName.isNotBlank()) putString("packageName", packageName)
                if (userId != -1) putInt("userId", userId)
                if (startTime > 0) putLong("startTime", startTime)
                if (endTime > 0) putLong("endTime", endTime)
            }
            try {
                com.js.nowakelock.data.db.UiStatisticsStore.getInstance(BasicApp.context).syncEvents(args)
                clearCacheForType()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { LogUtil.e("DARepositoryImpl", "RAM sync failed: ${e.message}") }
        }
}
