package com.tiranoraurus.ainovelstudio

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-first project store.
 *
 * Legacy SharedPreferences are intentionally retained. Migration is transactional,
 * creates a readable backup, and records completion only after every row is inserted.
 */
internal class NovelDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    private val appContext = context.applicationContext

    override fun onConfigure(db: SQLiteDatabase) {\n        super.onConfigure(db)\n        db.setForeignKeyConstraintsEnabled(true)\n    }\n\n    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE projects (
                id INTEGER PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                synopsis TEXT NOT NULL DEFAULT '',
                updatedAt INTEGER NOT NULL
            )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE chapters (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                projectId INTEGER NOT NULL,
                chapterNo INTEGER NOT NULL,
                title TEXT NOT NULL,
                content TEXT NOT NULL DEFAULT '',
                updatedAt INTEGER NOT NULL,
                UNIQUE(projectId, chapterNo),
                FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX index_chapters_project ON chapters(projectId, chapterNo)")
        db.execSQL("CREATE TABLE metadata (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future schema changes must use explicit, non-destructive migrations.
    }

    @Synchronized
    fun loadNovels(): List<Novel> {
        migrateLegacyIfNeeded()
        val result = mutableListOf<Novel>()
        readableDatabase.rawQuery(
            """SELECT p.id, p.title, p.synopsis, p.updatedAt,
                      COALESCE(c.content, '') AS manuscript
               FROM projects p
               LEFT JOIN chapters c ON c.projectId = p.id AND c.chapterNo = 1
               ORDER BY p.updatedAt DESC""".trimIndent(), null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += Novel(
                    id = cursor.getLong(0),
                    title = cursor.getString(1) ?: "",
                    synopsis = cursor.getString(2) ?: "",
                    manuscript = cursor.getString(4) ?: "",
                    updatedAt = cursor.getLong(3)
                )
            }
        }
        return result
    }

    @Synchronized
    fun saveNovels(novels: List<Novel>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val keepIds = novels.map { it.id }.toSet()
            val existing = mutableListOf<Long>()
            db.rawQuery("SELECT id FROM projects", null).use { cursor ->
                while (cursor.moveToNext()) existing += cursor.getLong(0)
            }
            existing.filterNot { it in keepIds }.forEach { id ->
                db.delete("projects", "id = ?", arrayOf(id.toString()))
            }

            novels.forEach { novel ->
                val projectValues = ContentValues().apply {
                    put("id", novel.id)
                    put("title", novel.title)
                    put("synopsis", novel.synopsis)
                    put("updatedAt", novel.updatedAt)
                }
                db.insertWithOnConflict("projects", null, projectValues, SQLiteDatabase.CONFLICT_REPLACE)

                val chapterValues = ContentValues().apply {
                    put("projectId", novel.id)
                    put("chapterNo", 1)
                    put("title", "Naskah Utama")
                    put("content", novel.manuscript)
                    put("updatedAt", novel.updatedAt)
                }
                db.insertWithOnConflict("chapters", null, chapterValues, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun migrateLegacyIfNeeded() {
        val db = writableDatabase
        val migrated = db.rawQuery(
            "SELECT value FROM metadata WHERE key = ?",
            arrayOf(LEGACY_MIGRATION_KEY)
        ).use { it.moveToFirst() && it.getString(0) == "complete" }
        if (migrated) return

        val prefs = appContext.getSharedPreferences("novel_studio", Context.MODE_PRIVATE)
        val raw = prefs.getString("novels", "[]") ?: "[]"

        // Keep an independent copy before touching the new database.
        val backupPrefs = appContext.getSharedPreferences(BACKUP_PREFS, Context.MODE_PRIVATE)
        if (!backupPrefs.contains(LEGACY_BACKUP_KEY)) {
            check(backupPrefs.edit().putString(LEGACY_BACKUP_KEY, raw).commit()) {
                "Legacy backup could not be written"
            }
        }

        val legacy = JSONArray(raw) // Invalid legacy JSON aborts migration; it is never marked complete.
        db.beginTransaction()
        try {
            for (index in 0 until legacy.length()) {
                val item: JSONObject = legacy.getJSONObject(index)
                val id = item.optLong("id")
                if (id == 0L) continue
                val updatedAt = item.optLong("updatedAt", System.currentTimeMillis())

                val project = ContentValues().apply {
                    put("id", id)
                    put("title", item.optString("title"))
                    put("synopsis", item.optString("synopsis"))
                    put("updatedAt", updatedAt)
                }
                db.insertWithOnConflict("projects", null, project, SQLiteDatabase.CONFLICT_IGNORE)

                val chapter = ContentValues().apply {
                    put("projectId", id)
                    put("chapterNo", 1)
                    put("title", "Naskah Utama")
                    put("content", item.optString("manuscript"))
                    put("updatedAt", updatedAt)
                }
                db.insertWithOnConflict("chapters", null, chapter, SQLiteDatabase.CONFLICT_IGNORE)
            }

            val marker = ContentValues().apply {
                put("key", LEGACY_MIGRATION_KEY)
                put("value", "complete")
            }
            db.insertWithOnConflict("metadata", null, marker, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        // The original SharedPreferences value is deliberately not deleted.
    }

    companion object {
        private const val DATABASE_NAME = "ai_novel_studio.db"
        private const val DATABASE_VERSION = 1
        private const val LEGACY_MIGRATION_KEY = "shared_preferences_migration_v1"
        private const val BACKUP_PREFS = "novel_studio_migration_backup"
        private const val LEGACY_BACKUP_KEY = "legacy_novels_json"
    }
}
