package com.toquetraduz.app.data

import java.util.UUID

enum class DocumentFormat(val label: String, val badgeColorHex: Long) {
    PDF("PDF", 0xFFDC2626),
    DOCX("DOCX", 0xFF2563EB),
    EPUB("EPUB", 0xFF7C3AED),
    TXT("TXT", 0xFF0D9488),
    HTML("HTML", 0xFFEA580C),
    ODT("ODT", 0xFF0284C7),
    RTF("RTF", 0xFF6366F1),
    IMAGE("OCR", 0xFF059669),
    TEXT("TEXTO", 0xFF475569)
}

enum class AutoAudioMode(val label: String, val description: String) {
    BOTH("Original + Tradução", "Fala a palavra original e logo em seguida a tradução"),
    ORIGINAL("Apenas Original", "Fala a pronúncia da palavra no idioma do texto"),
    TRANSLATION("Apenas Tradução", "Fala diretamente a palavra traduzida"),
    OFF("Silencioso", "Não fala automaticamente (use os botões de áudio)")
}

enum class ReadingTheme(val label: String) {
    LIGHT("Claro"),
    SEPIA("Sépia"),
    DARK("Escuro")
}

data class LanguageOption(
    val code: String,
    val namePt: String,
    val nativeName: String,
    val flag: String,
    val ttsTag: String,
    val mlKitCode: String? = null
)

data class WordBox(
    val wordIndex: Int,
    val text: String,
    val cleanText: String,
    val left: Float,   // Normalized 0..1 relative to page width
    val top: Float,    // Normalized 0..1 relative to page height
    val right: Float,  // Normalized 0..1 relative to page width
    val bottom: Float  // Normalized 0..1 relative to page height
)

data class WordToken(
    val index: Int,
    val text: String,
    val cleanText: String,
    val sentenceIndex: Int,
    val isWord: Boolean,
    val startOffset: Int,
    val endOffset: Int
)

data class PageContent(
    val pageNumber: Int, // 1-based
    val title: String? = null,
    val text: String,
    val tokens: List<WordToken>,
    val sentences: List<String>,
    val wordBoxes: List<WordBox> = emptyList(),
    val isScannedOcr: Boolean = false
)

data class LoadedDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val format: DocumentFormat,
    val pages: List<PageContent>,
    val localPdfPath: String? = null,
    val detectedLanguage: String? = null,
    val sourceUri: String? = null,
    val currentPage: Int = 0
)

data class DictionaryEntry(
    val partOfSpeech: String,
    val terms: List<String>
)

data class TranslationResult(
    val originalText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val phonetic: String? = null,
    val dictionary: List<DictionaryEntry> = emptyList(),
    val engine: String = "Online", // "Online", "MyMemory", "Offline (ML Kit)", "Cache"
    val isError: Boolean = false,
    val errorMessage: String? = null
)

data class SavedWord(
    val id: Long = 0,
    val originalWord: String,
    val translatedWord: String,
    val sourceLang: String,
    val targetLang: String,
    val phonetic: String? = null,
    val contextSentence: String? = null,
    val documentTitle: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class RecentDocRecord(
    val id: String,
    val title: String,
    val format: DocumentFormat,
    val uriString: String?,
    val localFilePath: String?,
    val pageCount: Int,
    val lastPage: Int,
    val detectedLang: String?,
    val lastOpenedAt: Long
)

data class AppSettings(
    val sourceLang: String = "auto",
    val targetLang: String = "pt",
    val autoAudioMode: AutoAudioMode = AutoAudioMode.BOTH,
    val speechRate: Float = 0.95f,
    val speechPitch: Float = 1.0f,
    val readingTheme: ReadingTheme = ReadingTheme.LIGHT,
    val fontSizeSp: Float = 19f,
    val preferOffline: Boolean = false,
    val autoFallbackOnlineAudio: Boolean = true
)
