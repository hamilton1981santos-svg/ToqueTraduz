package com.toquetraduz.app.translate

import com.toquetraduz.app.data.AppDatabase
import com.toquetraduz.app.data.DictionaryEntry
import com.toquetraduz.app.data.Languages
import com.toquetraduz.app.data.TranslationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class TranslationEngine(private val db: AppDatabase) {

    suspend fun translate(
        rawText: String,
        sourceLang: String,
        targetLang: String,
        preferOffline: Boolean = false,
        includeDictionary: Boolean = true
    ): TranslationResult = withContext(Dispatchers.IO) {
        val text = rawText.trim()
        if (text.isEmpty()) {
            return@withContext TranslationResult(
                originalText = rawText,
                translatedText = "",
                sourceLang = sourceLang,
                targetLang = targetLang,
                isError = true,
                errorMessage = "Texto vazio."
            )
        }

        val reqSrc = if (sourceLang.equals("auto", true)) "auto" else Languages.normalizeForTranslate(sourceLang)
        val reqTgt = Languages.normalizeForTranslate(targetLang)

        // 1. Check cache first (instant & works offline)
        db.getCachedTranslation(text, reqSrc, reqTgt)?.let { return@withContext it }

        // Short-circuit if same language
        if (reqSrc != "auto" && reqSrc.equals(reqTgt, true)) {
            return@withContext TranslationResult(
                originalText = text,
                translatedText = text,
                sourceLang = reqSrc,
                targetLang = reqTgt,
                engine = "Mesmo idioma"
            )
        }

        // 2. If user prefers offline, try ML Kit first
        if (preferOffline) {
            tryOffline(text, reqSrc, reqTgt)?.let { offline ->
                db.putCachedTranslation(reqSrc, offline)
                return@withContext offline
            }
        }

        // 3. Primary Online Engine (Google Translate GTX w/ dictionary + phonetics)
        tryGoogleGtx(text, reqSrc, reqTgt, includeDictionary)?.let { gtx ->
            db.putCachedTranslation(reqSrc, gtx)
            return@withContext gtx
        }

        // 4. Secondary Online Fallback (MyMemory API)
        tryMyMemory(text, reqSrc, reqTgt)?.let { mm ->
            db.putCachedTranslation(reqSrc, mm)
            return@withContext mm
        }

        // 5. Offline Fallback (ML Kit if models are downloaded)
        if (!preferOffline) {
            tryOffline(text, reqSrc, reqTgt)?.let { offline ->
                db.putCachedTranslation(reqSrc, offline)
                return@withContext offline
            }
        }

        TranslationResult(
            originalText = text,
            translatedText = "",
            sourceLang = if (reqSrc == "auto") "en" else reqSrc,
            targetLang = reqTgt,
            isError = true,
            errorMessage = "Sem conexão ou idioma offline não baixado. Verifique a internet ou baixe o pacote offline em Configurações."
        )
    }

    private suspend fun tryOffline(
        text: String,
        reqSrc: String,
        reqTgt: String
    ): TranslationResult? {
        val detected = if (reqSrc == "auto") {
            OfflineModelManager.detectLanguage(text) ?: return null
        } else {
            reqSrc
        }
        val translated = OfflineModelManager.translateIfDownloaded(text, detected, reqTgt)
            ?: return null
        return TranslationResult(
            originalText = text,
            translatedText = translated,
            sourceLang = detected,
            targetLang = reqTgt,
            engine = "Offline (ML Kit)"
        )
    }

    private fun tryGoogleGtx(
        text: String,
        reqSrc: String,
        reqTgt: String,
        includeDictionary: Boolean
    ): TranslationResult? {
        // Chunk very long texts so query URLs remain reliable
        if (text.length > 1400) {
            return translateChunkedGtx(text, reqSrc, reqTgt)
        }
        return runCatching {
            val q = URLEncoder.encode(text, "UTF-8")
            val dtParams = if (includeDictionary) "&dt=t&dt=bd&dt=rm" else "&dt=t&dt=rm"
            val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$reqSrc&tl=$reqTgt$dtParams&q=$q"
            val body = httpGet(urlStr) ?: return null
            parseGtxResponse(text, body, reqSrc, reqTgt)
        }.getOrNull()
    }

    private fun translateChunkedGtx(
        text: String,
        reqSrc: String,
        reqTgt: String
    ): TranslationResult? {
        val paragraphs = text.split(Regex("\n{2,}"))
        val out = StringBuilder()
        var detected = reqSrc
        val chunk = StringBuilder()

        fun flushChunk(): Boolean {
            if (chunk.isEmpty()) return true
            val res = tryGoogleGtx(chunk.toString(), detected, reqTgt, includeDictionary = false)
                ?: return false
            if (detected == "auto") detected = res.sourceLang
            if (out.isNotEmpty()) out.append("\n\n")
            out.append(res.translatedText)
            chunk.clear()
            return true
        }

        for (p in paragraphs) {
            if (chunk.isNotEmpty() && chunk.length + p.length + 2 > 1200) {
                if (!flushChunk()) return null
            }
            if (chunk.isNotEmpty()) chunk.append("\n\n")
            chunk.append(p.take(1200))
        }
        if (!flushChunk()) return null
        return TranslationResult(
            originalText = text,
            translatedText = out.toString(),
            sourceLang = if (detected == "auto") "en" else detected,
            targetLang = reqTgt,
            engine = "Online"
        )
    }

    private fun parseGtxResponse(
        originalText: String,
        jsonBody: String,
        reqSrc: String,
        reqTgt: String
    ): TranslationResult? {
        val root = JSONArray(jsonBody)
        val sentencesArr = root.optJSONArray(0) ?: return null
        val translatedSb = StringBuilder()
        var phonetic: String? = null

        for (i in 0 until sentencesArr.length()) {
            val item = sentencesArr.optJSONArray(i) ?: continue
            val translatedSeg = item.optString(0)
            if (translatedSeg.isNotEmpty() && translatedSeg != "null") {
                translatedSb.append(translatedSeg)
            }
            // Phonetic / transliteration row usually sits at index 3 (source) or index 2 (target)
            if (item.length() > 3) {
                val srcTranslit = item.optString(3)
                if (srcTranslit.isNotBlank() && srcTranslit != "null") {
                    phonetic = srcTranslit
                }
            }
        }

        val translated = translatedSb.toString().trim()
        if (translated.isEmpty()) return null

        val detectedLang = root.optString(2).takeIf { it.isNotBlank() && it != "null" }
            ?.let { Languages.normalizeForTranslate(it) }
            ?: if (reqSrc == "auto") "en" else reqSrc

        val dictionary = mutableListOf<DictionaryEntry>()
        val dictArr = root.optJSONArray(1)
        if (dictArr != null) {
            for (i in 0 until dictArr.length()) {
                val entryArr = dictArr.optJSONArray(i) ?: continue
                val posRaw = entryArr.optString(0)
                val posPt = translatePartOfSpeech(posRaw)
                val termsArr = entryArr.optJSONArray(1) ?: continue
                val terms = mutableListOf<String>()
                for (j in 0 until minOf(termsArr.length(), 8)) {
                    val t = termsArr.optString(j)
                    if (t.isNotBlank() && t != "null") terms.add(t)
                }
                if (terms.isNotEmpty()) {
                    dictionary.add(DictionaryEntry(posPt, terms))
                }
            }
        }

        return TranslationResult(
            originalText = originalText,
            translatedText = translated,
            sourceLang = detectedLang,
            targetLang = reqTgt,
            phonetic = phonetic,
            dictionary = dictionary,
            engine = "Online"
        )
    }

    private fun tryMyMemory(
        text: String,
        reqSrc: String,
        reqTgt: String
    ): TranslationResult? {
        if (text.length > 480) return null
        return runCatching {
            val src = if (reqSrc == "auto") "autodetect" else reqSrc
            val q = URLEncoder.encode(text, "UTF-8")
            val pair = URLEncoder.encode("$src|$reqTgt", "UTF-8")
            val urlStr = "https://api.mymemory.translated.net/get?q=$q&langpair=$pair"
            val body = httpGet(urlStr) ?: return null
            val root = JSONObject(body)
            val data = root.optJSONObject("responseData") ?: return null
            val translated = data.optString("translatedText").trim()
            if (translated.isEmpty() || translated.equals("null", true)) return null
            if (translated.contains("PLEASE SELECT TWO DISTINCT LANGUAGES", true)) return null
            val detected = data.optString("detectedLanguage")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { Languages.normalizeForTranslate(it.substringBefore('-')) }
                ?: if (reqSrc == "auto") "en" else reqSrc

            TranslationResult(
                originalText = text,
                translatedText = translated,
                sourceLang = detected,
                targetLang = reqTgt,
                engine = "MyMemory"
            )
        }.getOrNull()
    }

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6500
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) ToqueTraduz/1.0")
        }
        return try {
            val code = conn.responseCode
            if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun translatePartOfSpeech(pos: String): String {
        return when (pos.lowercase()) {
            "noun" -> "Substantivo"
            "verb" -> "Verbo"
            "adjective" -> "Adjetivo"
            "adverb" -> "Advérbio"
            "pronoun" -> "Pronome"
            "preposition" -> "Preposição"
            "conjunction" -> "Conjunção"
            "interjection" -> "Interjeição"
            "article" -> "Artigo"
            "abbreviation" -> "Abreviação"
            "phrase" -> "Expressão"
            "prefix" -> "Prefixo"
            "suffix" -> "Sufixo"
            "numeral" -> "Numeral"
            else -> pos.replaceFirstChar { it.uppercase() }
        }
    }
}
