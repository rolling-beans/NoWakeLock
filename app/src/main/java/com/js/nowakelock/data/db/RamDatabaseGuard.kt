package com.js.nowakelock.data.db

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.js.nowakelock.data.counter.RamCapturePolicy

/** The builder must be inMemoryDatabaseBuilder. Fail closed if SQLite cannot enforce the guard. */
object RamDatabaseGuard : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        db.execSQL("PRAGMA temp_store=MEMORY")
        check(db.query("PRAGMA temp_store").use { it.moveToFirst() && it.getInt(0) == 2 })
        val pageSize = db.query("PRAGMA page_size").use { check(it.moveToFirst()); it.getInt(0) }
        val maxPages = RamCapturePolicy.MAX_DB_BYTES / pageSize
        check(maxPages > 0)
        check(db.query("PRAGMA max_page_count=$maxPages").use {
            it.moveToFirst() && it.getLong(0) in 1L..maxPages.toLong()
        })
    }
}
