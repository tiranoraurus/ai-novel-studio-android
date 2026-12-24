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
data class NovelChapter(val id: Long, val projectId: Long, val chapterNo: Int, val title: String, val content: String, val updatedAt: Long)
data class ManuscriptVersion(val id: Long, val projectId: Long, val chapterNo: Int, val title: String, val content: String, val createdAt: Long)
data class ProjectDocument(val id: Long, val projectId: Long, val category: String, val title: String, val content: String, val approved: Boolean, val updatedAt: Long)

internal class NovelDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    private val appContext = context.applicationContext

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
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
        createExtendedTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createExtendedTables(db)
    }

    private fun createExtendedTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS versions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            projectId INTEGER NOT NULL,
            chapterNo INTEGER NOT NULL,
            title TEXT NOT NULL,
            content TEXT NOT NULL,
            createdAt INTEGER NOT NULL,
            FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
        )""".trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_versions_lookup ON versions(projectId, chapterNo, createdAt DESC)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS project_documents (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            projectId INTEGER NOT NULL,
            category TEXT NOT NULL,
            title TEXT NOT NULL,
            content TEXT NOT NULL DEFAULT '',
            approved INTEGER NOT NULL DEFAULT 0,
            updatedAt INTEGER NOT NULL,
            FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE
        )""".trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_project ON project_documents(projectId, category, updatedAt DESC)")
    }

    @Synchronized
    fun loadChapters(projectId: Long): List<NovelChapter> {
        val result = mutableListOf<NovelChapter>()
        readableDatabase.rawQuery(
            "SELECT id, projectId, chapterNo, title, content, updatedAt FROM chapters WHERE projectId = ? ORDER BY chapterNo",
            arrayOf(projectId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += NovelChapter(
                cursor.getLong(0), cursor.getLong(1), cursor.getInt(2),
                cursor.getString(3) ?: "", cursor.getString(4) ?: "", cursor.getLong(5)
            )
        }
        return result
    }

    @Synchronized
    fun saveChapter(chapter: NovelChapter) {
        val values = ContentValues().apply {
            put("projectId", chapter.projectId); put("chapterNo", chapter.chapterNo)
            put("title", chapter.title); put("content", chapter.content)
            put("updatedAt", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("chapters", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun deleteChapter(projectId: Long, chapterNo: Int) {
        writableDatabase.delete("chapters", "projectId = ? AND chapterNo = ?",
            arrayOf(projectId.toString(), chapterNo.toString()))
    }

    @Synchronized
    fun createVersion(projectId: Long, chapterNo: Int, title: String, content: String) {
        val values = ContentValues().apply {
            put("projectId", projectId); put("chapterNo", chapterNo)
            put("title", title); put("content", content); put("createdAt", System.currentTimeMillis())
        }
        writableDatabase.insert("versions", null, values)
    }

    @Synchronized
    fun loadVersions(projectId: Long, chapterNo: Int): List<ManuscriptVersion> {
        val result = mutableListOf<ManuscriptVersion>()
        readableDatabase.rawQuery(
            "SELECT id, projectId, chapterNo, title, content, createdAt FROM versions WHERE projectId = ? AND chapterNo = ? ORDER BY createdAt DESC",
            arrayOf(projectId.toString(), chapterNo.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) result += ManuscriptVersion(
                cursor.getLong(0), cursor.getLong(1), cursor.getInt(2),
                cursor.getString(3) ?: "", cursor.getString(4) ?: "", cursor.getLong(5)
            )
        }
        return result
    }

    @Synchronized
    fun saveProjectDocument(projectId: Long, category: String, title: String, content: String, approved: Boolean = false) {
        val db = writableDatabase
        val existingId = db.rawQuery(
            "SELECT id FROM project_documents WHERE projectId = ? AND category = ? AND title = ? LIMIT 1",
            arrayOf(projectId.toString(), category, title)
        ).use { if (it.moveToFirst()) it.getLong(0) else null }
        val values = ContentValues().apply {
            put("projectId", projectId); put("category", category); put("title", title)
            put("content", content); put("approved", if (approved) 1 else 0)
            put("updatedAt", System.currentTimeMillis())
        }
        if (existingId == null) db.insert("project_documents", null, values)
        else db.update("project_documents", values, "id = ?", arrayOf(existingId.toString()))
    }

    @Synchronized
    fun loadProjectDocuments(projectId: Long, category: String? = null): List<ProjectDocument> {
        val result = mutableListOf<ProjectDocument>()
        val sql = if (category == null)
            "SELECT id, projectId, category, title, content, approved, updatedAt FROM project_documents WHERE projectId = ? ORDER BY category, updatedAt DESC"
        else
            "SELECT id, projectId, category, title, content, approved, updatedAt FROM project_documents WHERE projectId = ? AND category = ? ORDER BY updatedAt DESC"
        val args = if (category == null) arrayOf(projectId.toString()) else arrayOf(projectId.toString(), category)
        readableDatabase.rawQuery(sql, args).use { cursor ->
            while (cursor.moveToNext()) result += ProjectDocument(
                cursor.getLong(0), cursor.getLong(1), cursor.getString(2) ?: "",
                cursor.getString(3) ?: "", cursor.getString(4) ?: "",
                cursor.getInt(5) == 1, cursor.getLong(6)
            )
        }
        return result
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
                val inserted = db.insertWithOnConflict("projects", null, projectValues, SQLiteDatabase.CONFLICT_IGNORE)
                if (inserted == -1L) db.update("projects", projectValues, "id = ?", arrayOf(novel.id.toString()))

                val chapterValues = ContentValues().apply {
                    put("projectId", novel.id)
                    put("chapterNo", 1)
                    put("title", "Naskah Utama")
                    put("content", novel.manuscript)
                    put("updatedAt", novel.updatedAt)
                }
                val chapterExists = db.rawQuery(
                    "SELECT id FROM chapters WHERE projectId = ? AND chapterNo = 1",
                    arrayOf(novel.id.toString())
                ).use { it.moveToFirst() }
                if (!chapterExists) db.insert("chapters", null, chapterValues)
                else db.update("chapters", chapterValues, "projectId = ? AND chapterNo = 1", arrayOf(novel.id.toString()))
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
        private const val DATABASE_VERSION = 2
        private const val LEGACY_MIGRATION_KEY = "shared_preferences_migration_v1"
        private const val BACKUP_PREFS = "novel_studio_migration_backup"
        private const val LEGACY_BACKUP_KEY = "legacy_novels_json"
    }
}
