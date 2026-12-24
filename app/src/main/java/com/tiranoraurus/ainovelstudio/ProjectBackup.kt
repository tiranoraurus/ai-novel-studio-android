package com.tiranoraurus.ainovelstudio

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class ImportedNovelBackup(
    val novel: Novel,
    val chapters: List<NovelChapter>,
    val documents: List<ProjectDocument>,
    val versions: List<ManuscriptVersion>
)

internal object ProjectBackup {
    fun exportJson(novel: Novel, database: NovelDatabase): String {
        val root = JSONObject()
        root.put("format", "ai-novel-studio-backup")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("project", JSONObject().apply {
            put("title", novel.title); put("synopsis", novel.synopsis)
            put("updatedAt", novel.updatedAt)
        })
        val chapters = JSONArray()
        database.loadChapters(novel.id).forEach { chapter ->
            chapters.put(JSONObject().apply {
                put("chapterNo", chapter.chapterNo); put("title", chapter.title)
                put("content", chapter.content); put("updatedAt", chapter.updatedAt)
            })
        }
        if (chapters.length() == 0) chapters.put(JSONObject().apply {
            put("chapterNo", 1); put("title", "Bab 1")
            put("content", novel.manuscript); put("updatedAt", novel.updatedAt)
        })
        root.put("chapters", chapters)
        val documents = JSONArray()
        database.loadProjectDocuments(novel.id).forEach { doc ->
            documents.put(JSONObject().apply {
                put("category", doc.category); put("title", doc.title)
                put("content", doc.content); put("approved", doc.approved)
                put("updatedAt", doc.updatedAt)
            })
        }
        root.put("documents", documents)
        val versions = JSONArray()
        database.loadChapters(novel.id).forEach { chapter ->
            database.loadVersions(novel.id, chapter.chapterNo).forEach { version ->
                versions.put(JSONObject().apply {
                    put("chapterNo", version.chapterNo); put("title", version.title)
                    put("content", version.content); put("createdAt", version.createdAt)
                })
            }
        }
        root.put("versions", versions)
        return root.toString(2)
    }

    fun readImport(context: Context, uri: Uri): ImportedNovelBackup {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("File backup tidak dapat dibaca.")
        val root = JSONObject(raw)
        require(root.optString("format") == "ai-novel-studio-backup") { "Format file bukan backup AI Novel Studio." }
        val project = root.getJSONObject("project")
        val newId = System.currentTimeMillis()
        val chapterArray = root.optJSONArray("chapters") ?: JSONArray()
        val chapters = mutableListOf<NovelChapter>()
        for (i in 0 until chapterArray.length()) {
            val item = chapterArray.getJSONObject(i)
            chapters += NovelChapter(0L, newId, item.optInt("chapterNo", i + 1),
                item.optString("title", "Bab ${i + 1}"), item.optString("content"),
                item.optLong("updatedAt", newId))
        }
        val firstText = chapters.firstOrNull { it.chapterNo == 1 }?.content.orEmpty()
        val novel = Novel(newId, project.optString("title", "Novel Impor"),
            project.optString("synopsis"), firstText, newId)
        val docArray = root.optJSONArray("documents") ?: JSONArray()
        val documents = mutableListOf<ProjectDocument>()
        for (i in 0 until docArray.length()) {
            val item = docArray.getJSONObject(i)
            documents += ProjectDocument(0L, newId, item.optString("category"),
                item.optString("title"), item.optString("content"),
                item.optBoolean("approved", false), item.optLong("updatedAt", newId))
        }
        val versionArray = root.optJSONArray("versions") ?: JSONArray()
        val versions = mutableListOf<ManuscriptVersion>()
        for (i in 0 until versionArray.length()) {
            val item = versionArray.getJSONObject(i)
            versions += ManuscriptVersion(0L, newId, item.optInt("chapterNo", 1),
                item.optString("title"), item.optString("content"), item.optLong("createdAt", newId))
        }
        return ImportedNovelBackup(novel, chapters, documents, versions)
    }
}
