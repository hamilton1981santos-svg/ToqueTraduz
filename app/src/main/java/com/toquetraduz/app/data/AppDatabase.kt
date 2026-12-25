package com.toquetraduz.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class AppDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE translation_cache (
                cache_key TEXT PRIMARY KEY,
                original_text TEXT NOT NULL,
                translated_text TEXT NOT NULL,
                source_lang TEXT NOT NULL,
                target_lang TEXT NOT NULL,
                phonetic TEXT,
                dictionary_json TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE saved_words (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                original_word TEXT NOT NULL,
                translated_word TEXT NOT NULL,
                source_lang TEXT NOT NULL,
                target_lang TEXT NOT NULL,
                phonetic TEXT,
                context_sentence TEXT,
                document_title TEXT,
                created_at INTEGER NOT NULL,
                UNIQUE(original_word, source_lang, target_lang) ON CONFLICT REPLACE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE recent_docs (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                format TEXT NOT NULL,
                uri_string TEXT,
                local_file_path TEXT,
                page_count INTEGER NOT NULL,
                last_page INTEGER NOT NULL,
                detected_lang TEXT,
                last_opened_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future schema migrations
    }

    private fun buildCacheKey(text: String, sourceLang: String, targetLang: String): String {
        return "${sourceLang.lowercase()}|${targetLang.lowercase()}|${text.trim().lowercase()}"
    }

    fun getCachedTranslation(text: String, sourceLang: String, targetLang: String): TranslationResult? {
        val db = readableDatabase
        val key = buildCacheKey(text, sourceLang, targetLang)
        db.rawQuery(
            "SELECT original_text, translated_text, source_lang, target_lang, phonetic, dictionary_json FROM translation_cache WHERE cache_key = ?",
            arrayOf(key)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val dictJson = cursor.getString(5)
                return TranslationResult(
                    originalText = cursor.getString(0),
                    translatedText = cursor.getString(1),
                    sourceLang = cursor.getString(2),
                    targetLang = cursor.getString(3),
                    phonetic = cursor.getString(4),
                    dictionary = parseDictionaryJson(dictJson),
                    engine = "Cache offline"
                )
            }
        }
        return null
    }

    fun putCachedTranslation(requestedSource: String, result: TranslationResult) {
        if (result.isError || result.translatedText.isBlank()) return
        val db = writableDatabase
        val dictJson = serializeDictionary(result.dictionary)
        val now = System.currentTimeMillis()
        val keys = setOf(
            buildCacheKey(result.originalText, requestedSource, result.targetLang),
            buildCacheKey(result.originalText, result.sourceLang, result.targetLang)
        )
        for (key in keys) {
            val cv = ContentValues().apply {
                put("cache_key", key)
                put("original_text", result.originalText)
                put("translated_text", result.translatedText)
                put("source_lang", result.sourceLang)
                put("target_lang", result.targetLang)
                put("phonetic", result.phonetic)
                put("dictionary_json", dictJson)
                put("created_at", now)
            }
            db.insertWithOnConflict("translation_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun clearTranslationCache(): Int {
        return writableDatabase.delete("translation_cache", null, null)
    }

    fun getCacheCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM translation_cache", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun saveWord(word: SavedWord): Long {
        val cv = ContentValues().apply {
            put("original_word", word.originalWord.trim())
            put("translated_word", word.translatedWord.trim())
            put("source_lang", word.sourceLang)
            put("target_lang", word.targetLang)
            put("phonetic", word.phonetic)
            put("context_sentence", word.contextSentence)
            put("document_title", word.documentTitle)
            put("created_at", word.createdAt)
        }
        return writableDatabase.insertWithOnConflict("saved_words", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteSavedWord(id: Long) {
        writableDatabase.delete("saved_words", "id = ?", arrayOf(id.toString()))
    }

    fun isWordSaved(originalWord: String, targetLang: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM saved_words WHERE LOWER(original_word) = LOWER(?) AND target_lang = ? LIMIT 1",
            arrayOf(originalWord.trim(), targetLang)
        ).use { return it.moveToFirst() }
    }

    fun getSavedWords(): List<SavedWord> {
        val list = mutableListOf<SavedWord>()
        readableDatabase.rawQuery(
            "SELECT id, original_word, translated_word, source_lang, target_lang, phonetic, context_sentence, document_title, created_at FROM saved_words ORDER BY created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SavedWord(
                        id = c.getLong(0),
                        originalWord = c.getString(1),
                        translatedWord = c.getString(2),
                        sourceLang = c.getString(3),
                        targetLang = c.getString(4),
                        phonetic = c.getString(5),
                        contextSentence = c.getString(6),
                        documentTitle = c.getString(7),
                        createdAt = c.getLong(8)
                    )
                )
            }
        }
        return list
    }

    fun upsertRecentDoc(doc: RecentDocRecord) {
        val cv = ContentValues().apply {
            put("id", doc.id)
            put("title", doc.title)
            put("format", doc.format.name)
            put("uri_string", doc.uriString)
            put("local_file_path", doc.localFilePath)
            put("page_count", doc.pageCount)
            put("last_page", doc.lastPage)
            put("detected_lang", doc.detectedLang)
            put("last_opened_at", doc.lastOpenedAt)
        }
        writableDatabase.insertWithOnConflict("recent_docs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateRecentDocProgress(id: String, lastPage: Int, detectedLang: String?) {
        val cv = ContentValues().apply {
            put("last_page", lastPage)
            if (!detectedLang.isNullOrBlank()) put("detected_lang", detectedLang)
            put("last_opened_at", System.currentTimeMillis())
        }
        writableDatabase.update("recent_docs", cv, "id = ?", arrayOf(id))
    }

    fun deleteRecentDoc(id: String) {
        writableDatabase.delete("recent_docs", "id = ?", arrayOf(id))
    }

    fun getRecentDocs(limit: Int = 15): List<RecentDocRecord> {
        val list = mutableListOf<RecentDocRecord>()
        readableDatabase.rawQuery(
            "SELECT id, title, format, uri_string, local_file_path, page_count, last_page, detected_lang, last_opened_at FROM recent_docs ORDER BY last_opened_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val format = runCatching { DocumentFormat.valueOf(c.getString(2)) }
                    .getOrDefault(DocumentFormat.TEXT)
                list.add(
                    RecentDocRecord(
                        id = c.getString(0),
                        title = c.getString(1),
                        format = format,
                        uriString = c.getString(3),
                        localFilePath = c.getString(4),
                        pageCount = c.getInt(5),
                        lastPage = c.getInt(6),
                        detectedLang = c.getString(7),
                        lastOpenedAt = c.getLong(8)
                    )
                )
            }
        }
        return list
    }

    private fun serializeDictionary(entries: List<DictionaryEntry>): String? {
        if (entries.isEmpty()) return null
        val arr = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
            obj.put("pos", entry.partOfSpeech)
            obj.put("terms", JSONArray(entry.terms))
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseDictionaryJson(json: String?): List<DictionaryEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val result = mutableListOf<DictionaryEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val pos = obj.optString("pos")
                val termsArr = obj.optJSONArray("terms") ?: continue
                val terms = mutableListOf<String>()
                for (j in 0 until termsArr.length()) {
                    terms.add(termsArr.getString(j))
                }
                if (terms.isNotEmpty()) {
                    result.add(DictionaryEntry(pos, terms))
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val DB_NAME = "toquetraduz.db"
        private const val DB_VERSION = 1
    }
}
