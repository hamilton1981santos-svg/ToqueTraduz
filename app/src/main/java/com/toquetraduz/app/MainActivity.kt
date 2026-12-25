package com.toquetraduz.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toquetraduz.app.data.Languages
import com.toquetraduz.app.data.ReadingTheme
import com.toquetraduz.app.ui.AppTab
import com.toquetraduz.app.ui.AppViewModel
import com.toquetraduz.app.ui.components.LanguagePickerSheet
import com.toquetraduz.app.ui.screens.HomeScreen
import com.toquetraduz.app.ui.screens.ReaderScreen
import com.toquetraduz.app.ui.screens.SettingsScreen
import com.toquetraduz.app.ui.screens.VocabularyScreen
import com.toquetraduz.app.ui.theme.ToqueTraduzTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            ToqueTraduzTheme(darkTheme = settings.readingTheme == ReadingTheme.DARK) {
                ToqueTraduzRoot(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri -> viewModel.openUri(uri) }
            }
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    viewModel.openUri(streamUri)
                } else {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!sharedText.isNullOrBlank()) {
                        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT) ?: "Texto Compartilhado"
                        viewModel.openPastedText(subject, sharedText)
                    }
                }
            }
        }
    }
}

private enum class LangPickerTarget { SOURCE, TARGET }

@Composable
private fun ToqueTraduzRoot(viewModel: AppViewModel) {
    val settings by viewModel.settings.collectAsState()
    val currentTab by viewModel.currentTab.collectAsState()
    val activeDoc by viewModel.activeDocument.collectAsState()
    val pageIndex by viewModel.currentPageIndex.collectAsState()
    val viewMode by viewModel.readerViewMode.collectAsState()
    val isLoadingDoc by viewModel.isLoadingDoc.collectAsState()
    val isRunningOcr by viewModel.isRunningOcr.collectAsState()
    val selection by viewModel.selection.collectAsState()
    val isPhraseMode by viewModel.isPhraseMode.collectAsState()
    val phraseRange by viewModel.phraseRange.collectAsState()
    val readingSentenceIndex by viewModel.readingSentenceIndex.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val ttsWarning by viewModel.ttsWarning.collectAsState()
    val errorBanner by viewModel.errorBanner.collectAsState()
    val isFullPageOpen by viewModel.isFullPageTranslationOpen.collectAsState()
    val fullPageTranslation by viewModel.fullPageTranslation.collectAsState()
    val isTranslatingFullPage by viewModel.isTranslatingFullPage.collectAsState()
    val savedWords by viewModel.savedWords.collectAsState()
    val recentDocs by viewModel.recentDocs.collectAsState()
    val cacheCount by viewModel.cacheCount.collectAsState()
    val downloadedModels by viewModel.downloadedModels.collectAsState()
    val downloadingModels by viewModel.downloadingModels.collectAsState()

    var langPickerTarget by remember { mutableStateOf<LangPickerTarget?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val context = androidx.compose.ui.platform.LocalContext.current

    // File pickers
    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.openUri(uri)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.openUri(uri)
        }
    }

    LaunchedEffect(errorBanner) {
        errorBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    LaunchedEffect(ttsWarning) {
        ttsWarning?.let { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (activeDoc != null) {
        BackHandler {
            if (selection != null) viewModel.dismissSelection()
            else viewModel.closeReader()
        }

        Box(modifier = Modifier.fillMaxSize()) {
            ReaderScreen(
                document = activeDoc!!,
                pageIndex = pageIndex,
                viewMode = viewMode,
                settings = settings,
                selection = selection,
                isPhraseMode = isPhraseMode,
                phraseRange = phraseRange,
                readingSentenceIndex = readingSentenceIndex,
                isSpeaking = isSpeaking,
                isRunningOcr = isRunningOcr,
                isFullPageTranslationOpen = isFullPageOpen,
                fullPageTranslation = fullPageTranslation,
                isTranslatingFullPage = isTranslatingFullPage,
                onBack = { viewModel.closeReader() },
                onSetViewMode = { viewModel.setReaderViewMode(it) },
                onGoToPage = { viewModel.goToPage(it) },
                onTokenTapped = { viewModel.onTokenTapped(it) },
                onPdfWordBoxTapped = { viewModel.onPdfWordBoxTapped(it) },
                onRunOcr = { viewModel.runOcrOnCurrentPdfPage() },
                onTogglePhraseMode = { viewModel.togglePhraseMode() },
                onToggleReadAloud = { viewModel.toggleReadPageAloud() },
                onOpenFullPageTranslation = { viewModel.openFullPageTranslation() },
                onCloseFullPageTranslation = { viewModel.closeFullPageTranslation() },
                onSpeakFullPageTranslation = { viewModel.speakFullPageTranslation() },
                onCycleFontSize = {
                    viewModel.updateSettings {
                        val next = when {
                            it.fontSizeSp < 18f -> 19f
                            it.fontSizeSp < 22f -> 22f
                            it.fontSizeSp < 25f -> 25f
                            else -> 16f
                        }
                        it.copy(fontSizeSp = next)
                    }
                },
                onCycleTheme = {
                    viewModel.updateSettings {
                        val next = when (it.readingTheme) {
                            ReadingTheme.LIGHT -> ReadingTheme.SEPIA
                            ReadingTheme.SEPIA -> ReadingTheme.DARK
                            ReadingTheme.DARK -> ReadingTheme.LIGHT
                        }
                        it.copy(readingTheme = next)
                    }
                },
                onPickTargetLang = { langPickerTarget = LangPickerTarget.TARGET },
                onSpeakOriginal = { viewModel.speakOriginalWord() },
                onSpeakTranslation = { viewModel.speakTranslatedWord() },
                onSpeakBoth = { viewModel.speakBothWord() },
                onSpeakSentenceOriginal = { viewModel.speakSentenceOriginal() },
                onSpeakSentenceTranslation = { viewModel.speakSentenceTranslated() },
                onToggleSaveWord = { viewModel.toggleSaveCurrentWord() },
                onPrevWord = { viewModel.selectAdjacentWord(-1) },
                onNextWord = { viewModel.selectAdjacentWord(+1) },
                onCycleSpeed = {
                    viewModel.updateSettings {
                        val next = when {
                            it.speechRate < 0.7f -> 0.85f
                            it.speechRate < 0.95f -> 1.0f
                            it.speechRate < 1.15f -> 1.25f
                            else -> 0.65f
                        }
                        it.copy(speechRate = next)
                    }
                },
                onDismissSelection = { viewModel.dismissSelection() }
            )

            Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 80.dp)) {
                SnackbarHost(snackbarHostState)
            }
        }
    } else {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentTab == AppTab.HOME,
                        onClick = { viewModel.selectTab(AppTab.HOME) },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                        label = { Text("Início") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.VOCABULARY,
                        onClick = { viewModel.selectTab(AppTab.VOCABULARY) },
                        icon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                        label = { Text("Vocabulário") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.SETTINGS,
                        onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        label = { Text("Ajustes") }
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (currentTab) {
                    AppTab.HOME -> HomeScreen(
                        settings = settings,
                        recentDocs = recentDocs,
                        onPickDocument = {
                            docPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/*",
                                    "application/epub+zip",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.oasis.opendocument.text",
                                    "application/rtf",
                                    "image/*"
                                )
                            )
                        },
                        onPickImageOcr = { imagePicker.launch("image/*") },
                        onPasteText = { title, text -> viewModel.openPastedText(title, text) },
                        onOpenSample = { viewModel.openSample(it) },
                        onOpenRecent = { viewModel.openRecentDoc(it) },
                        onDeleteRecent = { viewModel.deleteRecentDoc(it) },
                        onPickSourceLang = { langPickerTarget = LangPickerTarget.SOURCE },
                        onPickTargetLang = { langPickerTarget = LangPickerTarget.TARGET },
                        onSwapLangs = { viewModel.swapLanguages() }
                    )

                    AppTab.VOCABULARY -> VocabularyScreen(
                        words = savedWords,
                        isSpeaking = isSpeaking,
                        onSpeakWord = { text, lang -> viewModel.audioManager.speak(text, lang) },
                        onSpeakAll = { viewModel.speakAllSavedWords(it) },
                        onDeleteWord = { viewModel.deleteSavedWord(it) }
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        cacheCount = cacheCount,
                        downloadedModels = downloadedModels,
                        downloadingModels = downloadingModels,
                        onPickSourceLang = { langPickerTarget = LangPickerTarget.SOURCE },
                        onPickTargetLang = { langPickerTarget = LangPickerTarget.TARGET },
                        onUpdateSettings = { viewModel.updateSettings(it) },
                        onTestVoice = {
                            val lang = Languages.findByCode(settings.targetLang)
                            viewModel.audioManager.speak(
                                "Olá! Esta é a voz do ToqueTraduz em ${lang.namePt}.",
                                "pt"
                            )
                        },
                        onClearCache = { viewModel.clearCache() },
                        onDownloadModel = { viewModel.downloadOfflineModel(it) },
                        onDeleteModel = { viewModel.deleteOfflineModel(it) }
                    )
                }
            }
        }
    }

    // Loading overlay when parsing PDF / DOCX / EPUB / OCR
    if (isLoadingDoc) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Abrindo documento...", fontWeight = FontWeight.Bold)
                        Text(
                            "Preparando palavras interativas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Language picker sheet
    langPickerTarget?.let { target ->
        LanguagePickerSheet(
            title = if (target == LangPickerTarget.SOURCE) "Idioma do texto" else "Traduzir para",
            selectedCode = if (target == LangPickerTarget.SOURCE) settings.sourceLang else settings.targetLang,
            includeAuto = target == LangPickerTarget.SOURCE,
            onSelect = { chosen ->
                if (target == LangPickerTarget.SOURCE) {
                    viewModel.updateSettings { it.copy(sourceLang = chosen.code) }
                } else {
                    viewModel.updateSettings { it.copy(targetLang = chosen.code) }
                }
            },
            onDismiss = { langPickerTarget = null }
        )
    }
}
