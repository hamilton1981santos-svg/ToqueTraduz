package com.toquetraduz.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.toquetraduz.app.data.AppDatabase
import com.toquetraduz.app.data.AppSettings
import com.toquetraduz.app.data.AutoAudioMode
import com.toquetraduz.app.data.LoadedDocument
import com.toquetraduz.app.data.ReadingTheme
import com.toquetraduz.app.data.RecentDocRecord
import com.toquetraduz.app.data.SampleTextItem
import com.toquetraduz.app.data.SavedWord
import com.toquetraduz.app.data.TranslationResult
import com.toquetraduz.app.data.WordBox
import com.toquetraduz.app.data.WordToken
import com.toquetraduz.app.parser.DocumentParser
import com.toquetraduz.app.parser.OcrProcessor
import com.toquetraduz.app.parser.Tokenizer
import com.toquetraduz.app.translate.AudioManager
import com.toquetraduz.app.translate.OfflineModelManager
import com.toquetraduz.app.translate.SpeechItem
import com.toquetraduz.app.translate.TranslationEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab {
    HOME, VOCABULARY, SETTINGS
}

enum class ReaderViewMode {
    INTERACTIVE_TEXT, VISUAL_PDF
}

data class SelectionState(
    val selectedWord: String,
    val selectedTokenIndex: Int? = null,
    val selectedBoxIndex: Int? = null,
    val sentenceIndex: Int? = null,
    val contextSentence: String? = null,
    val wordTranslation: TranslationResult? = null,
    val sentenceTranslation: TranslationResult? = null,
    val isLoadingWord: Boolean = false,
    val isLoadingSentence: Boolean = false,
    val isSaved: Boolean = false
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = appContext.getSharedPreferences("toquetraduz_prefs", Context.MODE_PRIVATE)
    val db = AppDatabase(appContext)
    val translationEngine = TranslationEngine(db)
    val audioManager = AudioManager(appContext)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _activeDocument = MutableStateFlow<LoadedDocument?>(null)
    val activeDocument: StateFlow<LoadedDocument?> = _activeDocument.asStateFlow()

    private val _currentPageIndex = MutableStateFlow(0)
    val currentPageIndex: StateFlow<Int> = _currentPageIndex.asStateFlow()

    private val _readerViewMode = MutableStateFlow(ReaderViewMode.INTERACTIVE_TEXT)
    val readerViewMode: StateFlow<ReaderViewMode> = _readerViewMode.asStateFlow()

    private val _isLoadingDoc = MutableStateFlow(false)
    val isLoadingDoc: StateFlow<Boolean> = _isLoadingDoc.asStateFlow()

    private val _isRunningOcr = MutableStateFlow(false)
    val isRunningOcr: StateFlow<Boolean> = _isRunningOcr.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _selection = MutableStateFlow<SelectionState?>(null)
    val selection: StateFlow<SelectionState?> = _selection.asStateFlow()

    // Phrase selection mode
    private val _isPhraseMode = MutableStateFlow(false)
    val isPhraseMode: StateFlow<Boolean> = _isPhraseMode.asStateFlow()

    private val _phraseStartToken = MutableStateFlow<Int?>(null)
    val phraseStartToken: StateFlow<Int?> = _phraseStartToken.asStateFlow()

    private val _phraseRange = MutableStateFlow<IntRange?>(null)
    val phraseRange: StateFlow<IntRange?> = _phraseRange.asStateFlow()

    // Read-aloud state
    private val _readingSentenceIndex = MutableStateFlow<Int?>(null)
    val readingSentenceIndex: StateFlow<Int?> = _readingSentenceIndex.asStateFlow()

    private val _isFullPageTranslationOpen = MutableStateFlow(false)
    val isFullPageTranslationOpen: StateFlow<Boolean> = _isFullPageTranslationOpen.asStateFlow()

    private val _fullPageTranslation = MutableStateFlow<TranslationResult?>(null)
    val fullPageTranslation: StateFlow<TranslationResult?> = _fullPageTranslation.asStateFlow()

    private val _isTranslatingFullPage = MutableStateFlow(false)
    val isTranslatingFullPage: StateFlow<Boolean> = _isTranslatingFullPage.asStateFlow()

    // Collections
    private val _savedWords = MutableStateFlow<List<SavedWord>>(emptyList())
    val savedWords: StateFlow<List<SavedWord>> = _savedWords.asStateFlow()

    private val _recentDocs = MutableStateFlow<List<RecentDocRecord>>(emptyList())
    val recentDocs: StateFlow<List<RecentDocRecord>> = _recentDocs.asStateFlow()

    private val _cacheCount = MutableStateFlow(0)
    val cacheCount: StateFlow<Int> = _cacheCount.asStateFlow()

    // Offline models
    private val _downloadedModels = MutableStateFlow<Set<String>>(emptySet())
    val downloadedModels: StateFlow<Set<String>> = _downloadedModels.asStateFlow()

    private val _downloadingModels = MutableStateFlow<Set<String>>(emptySet())
    val downloadingModels: StateFlow<Set<String>> = _downloadingModels.asStateFlow()

    val isSpeaking: StateFlow<Boolean> = audioManager.isSpeaking
    val ttsWarning: StateFlow<String?> = audioManager.ttsWarning

    private var translationJob: Job? = null

    init {
        applyAudioSettings(_settings.value)
        refreshCollections()
        refreshDownloadedModels()
    }

    override fun onCleared() {
        audioManager.release()
        super.onCleared()
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun clearError() {
        _errorBanner.value = null
    }

    fun closeReader() {
        audioManager.stop()
        _readingSentenceIndex.value = null
        _selection.value = null
        _isFullPageTranslationOpen.value = false
        _fullPageTranslation.value = null
        _phraseStartToken.value = null
        _phraseRange.value = null
        _activeDocument.value = null
        refreshCollections()
    }

    fun setReaderViewMode(mode: ReaderViewMode) {
        _readerViewMode.value = mode
    }

    fun togglePhraseMode() {
        val next = !_isPhraseMode.value
        _isPhraseMode.value = next
        _phraseStartToken.value = null
        _phraseRange.value = null
        if (!next) _selection.value = null
    }

    fun openUri(uri: Uri) {
        viewModelScope.launch {
            _isLoadingDoc.value = true
            _errorBanner.value = null
            try {
                val doc = DocumentParser.parseUri(appContext, uri)
                val firstText = doc.pages.firstOrNull { it.text.length > 10 }?.text.orEmpty()
                val detected = if (firstText.isNotBlank()) OfflineModelManager.detectLanguage(firstText) else null
                val finalDoc = doc.copy(detectedLanguage = detected)
                activateDocument(finalDoc, startPage = 0)
                db.upsertRecentDoc(
                    RecentDocRecord(
                        id = finalDoc.id,
                        title = finalDoc.title,
                        format = finalDoc.format,
                        uriString = finalDoc.sourceUri,
                        localFilePath = finalDoc.localPdfPath,
                        pageCount = finalDoc.pages.size,
                        lastPage = 0,
                        detectedLang = detected,
                        lastOpenedAt = System.currentTimeMillis()
                    )
                )
                refreshCollections()
            } catch (e: Exception) {
                _errorBanner.value = "Não foi possível abrir o arquivo: ${e.localizedMessage ?: "formato inválido"}"
            } finally {
                _isLoadingDoc.value = false
            }
        }
    }

    fun openRecentDoc(record: RecentDocRecord) {
        viewModelScope.launch {
            _isLoadingDoc.value = true
            _errorBanner.value = null
            try {
                val doc = when {
                    record.localFilePath != null && File(record.localFilePath).exists() -> {
                        DocumentParser.parseLocalPdf(File(record.localFilePath), record.title, record.id)
                            .copy(detectedLanguage = record.detectedLang)
                    }
                    record.uriString != null -> {
                        DocumentParser.parseUri(appContext, Uri.parse(record.uriString))
                            .copy(id = record.id, detectedLanguage = record.detectedLang)
                    }
                    else -> {
                        throw IllegalStateException("Arquivo não está mais acessível.")
                    }
                }
                activateDocument(doc, startPage = record.lastPage.coerceIn(0, (doc.pages.size - 1).coerceAtLeast(0)))
                db.updateRecentDocProgress(doc.id, _currentPageIndex.value, doc.detectedLanguage)
                refreshCollections()
            } catch (e: Exception) {
                _errorBanner.value = "Não foi possível reabrir '${record.title}': ${e.localizedMessage ?: "tente abrir novamente"}."
            } finally {
                _isLoadingDoc.value = false
            }
        }
    }

    fun deleteRecentDoc(id: String) {
        db.deleteRecentDoc(id)
        refreshCollections()
    }

    fun openPastedText(title: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val detected = OfflineModelManager.detectLanguage(text)
            val doc = DocumentParser.fromPlainText(
                title = title.ifBlank { "Texto Colado" },
                text = text,
                detectedLang = detected
            )
            activateDocument(doc, startPage = 0)
        }
    }

    fun openSample(sample: SampleTextItem) {
        val doc = DocumentParser.fromPlainText(
            title = sample.title,
            text = sample.text,
            detectedLang = sample.languageCode
        )
        activateDocument(doc, startPage = 0)
    }

    private fun activateDocument(doc: LoadedDocument, startPage: Int) {
        audioManager.stop()
        _selection.value = null
        _readingSentenceIndex.value = null
        _fullPageTranslation.value = null
        _isFullPageTranslationOpen.value = false
        _phraseStartToken.value = null
        _phraseRange.value = null
        _isPhraseMode.value = false
        _activeDocument.value = doc
        _currentPageIndex.value = startPage.coerceIn(0, (doc.pages.size - 1).coerceAtLeast(0))
        _readerViewMode.value = if (doc.localPdfPath != null && File(doc.localPdfPath).exists()) {
            ReaderViewMode.VISUAL_PDF
        } else {
            ReaderViewMode.INTERACTIVE_TEXT
        }
    }

    fun goToPage(index: Int) {
        val doc = _activeDocument.value ?: return
        val safe = index.coerceIn(0, (doc.pages.size - 1).coerceAtLeast(0))
        if (safe == _currentPageIndex.value) return
        audioManager.stop()
        _readingSentenceIndex.value = null
        _selection.value = null
        _fullPageTranslation.value = null
        _phraseStartToken.value = null
        _phraseRange.value = null
        _currentPageIndex.value = safe
        db.updateRecentDocProgress(doc.id, safe, doc.detectedLanguage)
    }

    fun runOcrOnCurrentPdfPage() {
        val doc = _activeDocument.value ?: return
        val pdfPath = doc.localPdfPath ?: return
        val pageIdx = _currentPageIndex.value
        viewModelScope.launch {
            _isRunningOcr.value = true
            _errorBanner.value = null
            try {
                val ocrPage = OcrProcessor.recognizePdfPage(File(pdfPath), pageIdx)
                val updatedPages = doc.pages.toMutableList()
                updatedPages[pageIdx] = ocrPage
                val detected = if (ocrPage.text.length > 10) OfflineModelManager.detectLanguage(ocrPage.text) else doc.detectedLanguage
                _activeDocument.value = doc.copy(pages = updatedPages, detectedLanguage = detected)
                if (ocrPage.text.isBlank()) {
                    _errorBanner.value = "Nenhum texto legível foi encontrado nesta página."
                }
            } catch (e: Exception) {
                _errorBanner.value = "Falha no OCR: ${e.localizedMessage ?: "tente novamente"}."
            } finally {
                _isRunningOcr.value = false
            }
        }
    }

    fun onTokenTapped(token: WordToken) {
        if (!token.isWord || token.cleanText.isBlank()) return
        val doc = _activeDocument.value ?: return
        val page = doc.pages.getOrNull(_currentPageIndex.value) ?: return

        if (_isPhraseMode.value) {
            handlePhraseTap(token, page.tokens)
            return
        }

        _phraseRange.value = null
        val contextSentence = page.sentences.getOrNull(token.sentenceIndex)
        selectAndTranslate(
            text = token.cleanText,
            tokenIndex = token.index,
            boxIndex = null,
            sentenceIndex = token.sentenceIndex,
            contextSentence = contextSentence
        )
    }

    private fun handlePhraseTap(token: WordToken, tokens: List<WordToken>) {
        val start = _phraseStartToken.value
        if (start == null) {
            _phraseStartToken.value = token.index
            _phraseRange.value = token.index..token.index
            return
        }
        val range = if (token.index >= start) start..token.index else token.index..start
        _phraseRange.value = range
        _phraseStartToken.value = null

        val phrase = tokens
            .filter { it.index in range }
            .joinToString("") { it.text }
            .trim()
        if (phrase.isNotEmpty()) {
            selectAndTranslate(
                text = phrase,
                tokenIndex = range.first,
                boxIndex = null,
                sentenceIndex = token.sentenceIndex,
                contextSentence = null
            )
        }
    }

    fun onPdfWordBoxTapped(box: WordBox) {
        val doc = _activeDocument.value ?: return
        val page = doc.pages.getOrNull(_currentPageIndex.value) ?: return
        val sentence = Tokenizer.findSentenceContaining(page, box.cleanText)
        val sentenceIdx = sentence?.let { s -> page.sentences.indexOf(s).takeIf { it >= 0 } }
        selectAndTranslate(
            text = box.cleanText,
            tokenIndex = null,
            boxIndex = box.wordIndex,
            sentenceIndex = sentenceIdx,
            contextSentence = sentence
        )
    }

    fun selectAdjacentWord(delta: Int) {
        val doc = _activeDocument.value ?: return
        val page = doc.pages.getOrNull(_currentPageIndex.value) ?: return
        val current = _selection.value ?: return

        if (current.selectedBoxIndex != null && page.wordBoxes.isNotEmpty()) {
            val pos = page.wordBoxes.indexOfFirst { it.wordIndex == current.selectedBoxIndex }
            val nextPos = (pos + delta).coerceIn(0, page.wordBoxes.lastIndex)
            if (nextPos != pos) {
                onPdfWordBoxTapped(page.wordBoxes[nextPos])
            }
            return
        }

        val currentIdx = current.selectedTokenIndex ?: return
        var i = currentIdx + delta
        while (i in page.tokens.indices) {
            val t = page.tokens[i]
            if (t.isWord && t.cleanText.isNotBlank()) {
                onTokenTapped(t)
                return
            }
            i += delta
        }
    }

    fun dismissSelection() {
        translationJob?.cancel()
        _selection.value = null
        _phraseRange.value = null
        _phraseStartToken.value = null
    }

    private fun selectAndTranslate(
        text: String,
        tokenIndex: Int?,
        boxIndex: Int?,
        sentenceIndex: Int?,
        contextSentence: String?
    ) {
        translationJob?.cancel()
        val cfg = _settings.value
        val doc = _activeDocument.value
        val effectiveSource = if (cfg.sourceLang == "auto") {
            doc?.detectedLanguage ?: "auto"
        } else {
            cfg.sourceLang
        }

        val showSentence = !contextSentence.isNullOrBlank() &&
            !contextSentence.trim().equals(text.trim(), ignoreCase = true) &&
            contextSentence.length <= 420

        _selection.value = SelectionState(
            selectedWord = text,
            selectedTokenIndex = tokenIndex,
            selectedBoxIndex = boxIndex,
            sentenceIndex = sentenceIndex,
            contextSentence = if (showSentence) contextSentence else null,
            isLoadingWord = true,
            isLoadingSentence = showSentence,
            isSaved = db.isWordSaved(text, cfg.targetLang)
        )

        translationJob = viewModelScope.launch {
            val wordRes = translationEngine.translate(
                rawText = text,
                sourceLang = effectiveSource,
                targetLang = cfg.targetLang,
                preferOffline = cfg.preferOffline,
                includeDictionary = !text.contains(' ')
            )

            // Update document detected language when we learn it with high confidence
            if (doc != null && doc.detectedLanguage.isNullOrBlank() && !wordRes.isError && wordRes.sourceLang != "auto") {
                _activeDocument.value = doc.copy(detectedLanguage = wordRes.sourceLang)
            }

            _selection.value = _selection.value?.copy(
                wordTranslation = wordRes,
                isLoadingWord = false
            )

            // Play audio automatically according to user preference
            if (!wordRes.isError) {
                playAutoAudio(wordRes)
            } else if (cfg.autoAudioMode == AutoAudioMode.ORIGINAL) {
                audioManager.speak(text, effectiveSource.takeIf { it != "auto" } ?: "en")
            }

            // Translate full context sentence in parallel/follow-up
            if (showSentence && contextSentence != null) {
                val sentenceRes = translationEngine.translate(
                    rawText = contextSentence,
                    sourceLang = if (!wordRes.isError) wordRes.sourceLang else effectiveSource,
                    targetLang = cfg.targetLang,
                    preferOffline = cfg.preferOffline,
                    includeDictionary = false
                )
                _selection.value = _selection.value?.copy(
                    sentenceTranslation = sentenceRes,
                    isLoadingSentence = false
                )
            }
            _cacheCount.value = db.getCacheCount()
        }
    }

    private fun playAutoAudio(res: TranslationResult) {
        when (_settings.value.autoAudioMode) {
            AutoAudioMode.BOTH -> {
                val items = listOf(
                    SpeechItem(res.originalText, res.sourceLang, pauseAfterMs = 260L, tag = "orig"),
                    SpeechItem(res.translatedText, res.targetLang, pauseAfterMs = 0L, tag = "trans")
                )
                audioManager.speakSequence(items)
            }
            AutoAudioMode.ORIGINAL -> audioManager.speak(res.originalText, res.sourceLang, tag = "orig")
            AutoAudioMode.TRANSLATION -> audioManager.speak(res.translatedText, res.targetLang, tag = "trans")
            AutoAudioMode.OFF -> Unit
        }
    }

    fun speakOriginalWord() {
        val sel = _selection.value ?: return
        val lang = sel.wordTranslation?.sourceLang
            ?: _activeDocument.value?.detectedLanguage
            ?: _settings.value.sourceLang.takeIf { it != "auto" }
            ?: "en"
        audioManager.speak(sel.selectedWord, lang, tag = "orig")
    }

    fun speakTranslatedWord() {
        val res = _selection.value?.wordTranslation ?: return
        if (res.isError || res.translatedText.isBlank()) return
        audioManager.speak(res.translatedText, res.targetLang, tag = "trans")
    }

    fun speakSentenceOriginal() {
        val sel = _selection.value ?: return
        val sentence = sel.contextSentence ?: return
        val lang = sel.sentenceTranslation?.sourceLang
            ?: sel.wordTranslation?.sourceLang
            ?: _activeDocument.value?.detectedLanguage
            ?: "en"
        audioManager.speak(sentence, lang, tag = "sent_orig")
    }

    fun speakSentenceTranslated() {
        val res = _selection.value?.sentenceTranslation ?: return
        if (res.isError || res.translatedText.isBlank()) return
        audioManager.speak(res.translatedText, res.targetLang, tag = "sent_trans")
    }

    fun speakBothWord() {
        val res = _selection.value?.wordTranslation ?: return
        if (res.isError) return
        audioManager.speakSequence(
            listOf(
                SpeechItem(res.originalText, res.sourceLang, 280L, "orig"),
                SpeechItem(res.translatedText, res.targetLang, 0L, "trans")
            )
        )
    }

    fun toggleReadPageAloud() {
        if (audioManager.isSpeaking.value && _readingSentenceIndex.value != null) {
            audioManager.stop()
            _readingSentenceIndex.value = null
            return
        }
        val doc = _activeDocument.value ?: return
        val page = doc.pages.getOrNull(_currentPageIndex.value) ?: return
        if (page.sentences.isEmpty()) return

        val lang = if (_settings.value.sourceLang != "auto") {
            _settings.value.sourceLang
        } else {
            doc.detectedLanguage ?: "en"
        }

        val items = page.sentences.mapIndexed { idx, s ->
            SpeechItem(text = s, langCode = lang, pauseAfterMs = 240L, tag = "sentence:$idx")
        }
        audioManager.speakSequence(
            items = items,
            onItemStart = { item ->
                val idx = item.tag?.removePrefix("sentence:")?.toIntOrNull()
                _readingSentenceIndex.value = idx
            },
            onComplete = {
                _readingSentenceIndex.value = null
            }
        )
    }

    fun openFullPageTranslation() {
        val doc = _activeDocument.value ?: return
        val page = doc.pages.getOrNull(_currentPageIndex.value) ?: return
        _isFullPageTranslationOpen.value = true
        if (_fullPageTranslation.value != null && _fullPageTranslation.value?.originalText == page.text) {
            return
        }
        val cfg = _settings.value
        val src = if (cfg.sourceLang == "auto") doc.detectedLanguage ?: "auto" else cfg.sourceLang
        viewModelScope.launch {
            _isTranslatingFullPage.value = true
            val res = translationEngine.translate(
                rawText = page.text,
                sourceLang = src,
                targetLang = cfg.targetLang,
                preferOffline = cfg.preferOffline,
                includeDictionary = false
            )
            _fullPageTranslation.value = res
            _isTranslatingFullPage.value = false
        }
    }

    fun closeFullPageTranslation() {
        _isFullPageTranslationOpen.value = false
    }

    fun speakFullPageTranslation() {
        val res = _fullPageTranslation.value ?: return
        if (!res.isError && res.translatedText.isNotBlank()) {
            audioManager.speak(res.translatedText, res.targetLang)
        }
    }

    fun toggleSaveCurrentWord() {
        val sel = _selection.value ?: return
        val res = sel.wordTranslation ?: return
        if (res.isError) return
        if (sel.isSaved) {
            val existing = db.getSavedWords().firstOrNull {
                it.originalWord.equals(sel.selectedWord, ignoreCase = true) && it.targetLang == res.targetLang
            }
            if (existing != null) db.deleteSavedWord(existing.id)
            _selection.value = sel.copy(isSaved = false)
        } else {
            db.saveWord(
                SavedWord(
                    originalWord = sel.selectedWord,
                    translatedWord = res.translatedText,
                    sourceLang = res.sourceLang,
                    targetLang = res.targetLang,
                    phonetic = res.phonetic,
                    contextSentence = sel.contextSentence,
                    documentTitle = _activeDocument.value?.title
                )
            )
            _selection.value = sel.copy(isSaved = true)
        }
        refreshCollections()
    }

    fun deleteSavedWord(id: Long) {
        db.deleteSavedWord(id)
        refreshCollections()
    }

    fun speakAllSavedWords(words: List<SavedWord>) {
        if (audioManager.isSpeaking.value) {
            audioManager.stop()
            return
        }
        val items = mutableListOf<SpeechItem>()
        for (w in words) {
            items.add(SpeechItem(w.originalWord, w.sourceLang, pauseAfterMs = 280L, tag = "vocab:${w.id}"))
            items.add(SpeechItem(w.translatedWord, w.targetLang, pauseAfterMs = 600L, tag = "vocab:${w.id}"))
        }
        audioManager.speakSequence(items)
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        persistSettings(updated)
        applyAudioSettings(updated)
        // Reset cached page translation if target language changed
        _fullPageTranslation.value = null
    }

    fun swapLanguages() {
        val cur = _settings.value
        val docLang = _activeDocument.value?.detectedLanguage
        val newTarget = if (cur.sourceLang != "auto") cur.sourceLang else (docLang ?: "en")
        updateSettings { it.copy(sourceLang = cur.targetLang, targetLang = newTarget) }
    }

    fun clearCache() {
        db.clearTranslationCache()
        _cacheCount.value = 0
    }

    fun refreshDownloadedModels() {
        viewModelScope.launch {
            _downloadedModels.value = OfflineModelManager.getDownloadedLanguageCodes()
        }
    }

    fun downloadOfflineModel(langCode: String) {
        viewModelScope.launch {
            _downloadingModels.value = _downloadingModels.value + langCode
            val result = OfflineModelManager.downloadModel(langCode)
            _downloadingModels.value = _downloadingModels.value - langCode
            if (result.isFailure) {
                _errorBanner.value = "Erro ao baixar pacote offline: ${result.exceptionOrNull()?.localizedMessage}"
            }
            refreshDownloadedModels()
        }
    }

    fun deleteOfflineModel(langCode: String) {
        viewModelScope.launch {
            OfflineModelManager.deleteModel(langCode)
            refreshDownloadedModels()
        }
    }

    private fun refreshCollections() {
        _savedWords.value = db.getSavedWords()
        _recentDocs.value = db.getRecentDocs()
        _cacheCount.value = db.getCacheCount()
    }

    private fun applyAudioSettings(cfg: AppSettings) {
        audioManager.speechRate = cfg.speechRate
        audioManager.speechPitch = cfg.speechPitch
        audioManager.autoFallbackOnlineAudio = cfg.autoFallbackOnlineAudio
    }

    private fun loadSettings(): AppSettings {
        val audioName = prefs.getString("auto_audio", AutoAudioMode.BOTH.name)
        val themeName = prefs.getString("theme", ReadingTheme.LIGHT.name)
        return AppSettings(
            sourceLang = prefs.getString("source_lang", "auto") ?: "auto",
            targetLang = prefs.getString("target_lang", "pt") ?: "pt",
            autoAudioMode = runCatching { AutoAudioMode.valueOf(audioName!!) }.getOrDefault(AutoAudioMode.BOTH),
            speechRate = prefs.getFloat("speech_rate", 0.95f),
            speechPitch = prefs.getFloat("speech_pitch", 1.0f),
            readingTheme = runCatching { ReadingTheme.valueOf(themeName!!) }.getOrDefault(ReadingTheme.LIGHT),
            fontSizeSp = prefs.getFloat("font_size", 19f),
            preferOffline = prefs.getBoolean("prefer_offline", false),
            autoFallbackOnlineAudio = prefs.getBoolean("online_audio_fallback", true)
        )
    }

    private fun persistSettings(cfg: AppSettings) {
        prefs.edit()
            .putString("source_lang", cfg.sourceLang)
            .putString("target_lang", cfg.targetLang)
            .putString("auto_audio", cfg.autoAudioMode.name)
            .putFloat("speech_rate", cfg.speechRate)
            .putFloat("speech_pitch", cfg.speechPitch)
            .putString("theme", cfg.readingTheme.name)
            .putFloat("font_size", cfg.fontSizeSp)
            .putBoolean("prefer_offline", cfg.preferOffline)
            .putBoolean("online_audio_fallback", cfg.autoFallbackOnlineAudio)
            .apply()
    }
}
