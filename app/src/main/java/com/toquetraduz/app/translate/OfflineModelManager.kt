package com.toquetraduz.app.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.toquetraduz.app.data.Languages
import kotlinx.coroutines.tasks.await

object OfflineModelManager {

    private val modelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }
    private val languageIdentifier by lazy { LanguageIdentification.getClient() }

    suspend fun detectLanguage(text: String): String? {
        val sample = text.trim().take(600)
        if (sample.length < 2) return null
        return runCatching {
            val code = languageIdentifier.identifyLanguage(sample).await()
            if (code == "und" || code.isBlank()) null else Languages.normalizeForTranslate(code)
        }.getOrNull()
    }

    suspend fun getDownloadedLanguageCodes(): Set<String> {
        return runCatching {
            val models = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            models.map { it.language }.toSet()
        }.getOrDefault(emptySet())
    }

    suspend fun downloadModel(langCode: String): Result<Unit> = runCatching {
        val mlCode = Languages.normalizeForMlKit(langCode)
            ?: throw IllegalArgumentException("Idioma sem suporte offline no ML Kit.")
        val translateLang = TranslateLanguage.fromLanguageTag(mlCode)
            ?: throw IllegalArgumentException("Código offline inválido: $langCode")
        val model = TranslateRemoteModel.Builder(translateLang).build()
        val conditions = DownloadConditions.Builder().build()
        modelManager.download(model, conditions).await()
    }

    suspend fun deleteModel(langCode: String): Result<Unit> = runCatching {
        val mlCode = Languages.normalizeForMlKit(langCode) ?: return@runCatching
        val translateLang = TranslateLanguage.fromLanguageTag(mlCode) ?: return@runCatching
        val model = TranslateRemoteModel.Builder(translateLang).build()
        modelManager.deleteDownloadedModel(model).await()
    }

    suspend fun translateIfDownloaded(
        text: String,
        sourceLang: String,
        targetLang: String
    ): String? {
        val srcMl = Languages.normalizeForMlKit(sourceLang) ?: return null
        val tgtMl = Languages.normalizeForMlKit(targetLang) ?: return null
        val srcTag = TranslateLanguage.fromLanguageTag(srcMl) ?: return null
        val tgtTag = TranslateLanguage.fromLanguageTag(tgtMl) ?: return null
        if (srcTag == tgtTag) return text

        val downloaded = getDownloadedLanguageCodes()
        if (srcTag !in downloaded || tgtTag !in downloaded) return null

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(srcTag)
            .setTargetLanguage(tgtTag)
            .build()
        val translator = Translation.getClient(options)
        return try {
            translator.translate(text).await()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { translator.close() }
        }
    }
}
