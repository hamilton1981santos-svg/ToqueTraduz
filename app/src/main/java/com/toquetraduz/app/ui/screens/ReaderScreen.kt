package com.toquetraduz.app.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toquetraduz.app.data.AppSettings
import com.toquetraduz.app.data.Languages
import com.toquetraduz.app.data.LoadedDocument
import com.toquetraduz.app.data.PageContent
import com.toquetraduz.app.data.ReadingTheme
import com.toquetraduz.app.data.TranslationResult
import com.toquetraduz.app.data.WordBox
import com.toquetraduz.app.data.WordToken
import com.toquetraduz.app.ui.ReaderViewMode
import com.toquetraduz.app.ui.SelectionState
import com.toquetraduz.app.ui.components.TranslationCard
import com.toquetraduz.app.ui.theme.AppColors
import com.toquetraduz.app.ui.theme.ReaderPalette
import com.toquetraduz.app.ui.theme.readerPaletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    document: LoadedDocument,
    pageIndex: Int,
    viewMode: ReaderViewMode,
    settings: AppSettings,
    selection: SelectionState?,
    isPhraseMode: Boolean,
    phraseRange: IntRange?,
    readingSentenceIndex: Int?,
    isSpeaking: Boolean,
    isRunningOcr: Boolean,
    isFullPageTranslationOpen: Boolean,
    fullPageTranslation: TranslationResult?,
    isTranslatingFullPage: Boolean,
    onBack: () -> Unit,
    onSetViewMode: (ReaderViewMode) -> Unit,
    onGoToPage: (Int) -> Unit,
    onTokenTapped: (WordToken) -> Unit,
    onPdfWordBoxTapped: (WordBox) -> Unit,
    onRunOcr: () -> Unit,
    onTogglePhraseMode: () -> Unit,
    onToggleReadAloud: () -> Unit,
    onOpenFullPageTranslation: () -> Unit,
    onCloseFullPageTranslation: () -> Unit,
    onSpeakFullPageTranslation: () -> Unit,
    onCycleFontSize: () -> Unit,
    onCycleTheme: () -> Unit,
    onPickTargetLang: () -> Unit,
    onSpeakOriginal: () -> Unit,
    onSpeakTranslation: () -> Unit,
    onSpeakBoth: () -> Unit,
    onSpeakSentenceOriginal: () -> Unit,
    onSpeakSentenceTranslation: () -> Unit,
    onToggleSaveWord: () -> Unit,
    onPrevWord: () -> Unit,
    onNextWord: () -> Unit,
    onCycleSpeed: () -> Unit,
    onDismissSelection: () -> Unit
) {
    val palette = readerPaletteFor(settings.readingTheme)
    val page = document.pages.getOrNull(pageIndex) ?: document.pages.first()
    val hasPdfFile = document.localPdfPath != null && File(document.localPdfPath).exists()
    val targetLang = Languages.findByCode(settings.targetLang)
    val srcLangCode = document.detectedLanguage ?: settings.sourceLang
    val srcLang = Languages.findByCode(srcLangCode)

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.surface,
                    titleContentColor = palette.text,
                    navigationIconContentColor = palette.text,
                    actionIconContentColor = palette.text
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = palette.text
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable(onClick = onPickTargetLang)
                        ) {
                            Text(
                                text = "${srcLang.flag} → ${targetLang.flag} ${targetLang.namePt}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppColors.TealAudio,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (page.isScannedOcr) {
                                Text(
                                    text = " · OCR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (hasPdfFile) {
                        IconButton(
                            onClick = {
                                onSetViewMode(
                                    if (viewMode == ReaderViewMode.VISUAL_PDF) ReaderViewMode.INTERACTIVE_TEXT
                                    else ReaderViewMode.VISUAL_PDF
                                )
                            }
                        ) {
                            Icon(
                                imageVector = if (viewMode == ReaderViewMode.VISUAL_PDF) {
                                    Icons.Rounded.AutoStories
                                } else {
                                    Icons.Rounded.PictureAsPdf
                                },
                                contentDescription = "Alternar modo PDF / Texto",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onOpenFullPageTranslation) {
                        Icon(
                            Icons.Rounded.Translate,
                            contentDescription = "Traduzir página",
                            tint = AppColors.TealAudio
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (selection == null) {
                Surface(
                    color = palette.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        HorizontalDivider(color = palette.divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Page navigation
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onGoToPage(pageIndex - 1) },
                                    enabled = pageIndex > 0,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Página anterior")
                                }
                                Text(
                                    text = "${pageIndex + 1}/${document.pages.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.text
                                )
                                IconButton(
                                    onClick = { onGoToPage(pageIndex + 1) },
                                    enabled = pageIndex < document.pages.lastIndex,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Próxima página")
                                }
                            }

                            // Center Read Aloud button
                            Button(
                                onClick = onToggleReadAloud,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (readingSentenceIndex != null && isSpeaking) {
                                        Color(0xFFDC2626)
                                    } else {
                                        AppColors.TealAudio
                                    }
                                ),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (readingSentenceIndex != null && isSpeaking) {
                                        Icons.Rounded.Stop
                                    } else {
                                        Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (readingSentenceIndex != null && isSpeaking) "Parar" else "Ouvir",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Phrase / Font / Theme controls
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (viewMode == ReaderViewMode.INTERACTIVE_TEXT) {
                                    FilterChip(
                                        selected = isPhraseMode,
                                        onClick = onTogglePhraseMode,
                                        label = { Text("Frase", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.height(32.dp)
                                    )
                                }
                                IconButton(onClick = onCycleFontSize, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.Rounded.TextFields,
                                        contentDescription = "Tamanho do texto",
                                        modifier = Modifier.size(20.dp),
                                        tint = palette.text
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (settings.readingTheme) {
                                                ReadingTheme.LIGHT -> Color(0xFFE2E8F0)
                                                ReadingTheme.SEPIA -> Color(0xFFD6C29F)
                                                ReadingTheme.DARK -> Color(0xFF334155)
                                            }
                                        )
                                        .clickable(onClick = onCycleTheme),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when (settings.readingTheme) {
                                            ReadingTheme.LIGHT -> "C"
                                            ReadingTheme.SEPIA -> "S"
                                            ReadingTheme.DARK -> "E"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.text
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Scanned PDF OCR banner when no words found on PDF page
                if (hasPdfFile && page.wordBoxes.isEmpty() && page.text.isBlank()) {
                    Surface(
                        color = Color(0xFFFEF3C7),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Página em imagem / escaneada",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                                Text(
                                    text = "Use o OCR para reconhecer e tocar nas palavras.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onRunOcr,
                                enabled = !isRunningOcr,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (isRunningOcr) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("OCR", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Phrase mode helper chip
                if (isPhraseMode && viewMode == ReaderViewMode.INTERACTIVE_TEXT) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Modo Frase ativo: toque na primeira e depois na última palavra da frase que deseja traduzir.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Content area
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (viewMode == ReaderViewMode.VISUAL_PDF && hasPdfFile) {
                        PdfInteractivePageView(
                            pdfFile = File(document.localPdfPath!!),
                            pageIndex = pageIndex,
                            wordBoxes = page.wordBoxes,
                            selectedBoxIndex = selection?.selectedBoxIndex,
                            onWordBoxTapped = onPdfWordBoxTapped
                        )
                    } else {
                        InteractiveTextReader(
                            page = page,
                            palette = palette,
                            fontSizeSp = settings.fontSizeSp,
                            selectedTokenIndex = selection?.selectedTokenIndex,
                            activeSentenceIndex = readingSentenceIndex ?: selection?.sentenceIndex,
                            phraseRange = phraseRange,
                            onTokenTapped = onTokenTapped,
                            bottomPadding = if (selection != null) 340.dp else 28.dp
                        )
                    }
                }
            }

            // Floating Translation Card
            AnimatedVisibility(
                visible = selection != null,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                selection?.let { sel ->
                    TranslationCard(
                        selection = sel,
                        speechRate = settings.speechRate,
                        isSpeaking = isSpeaking,
                        onSpeakOriginal = onSpeakOriginal,
                        onSpeakTranslation = onSpeakTranslation,
                        onSpeakBoth = onSpeakBoth,
                        onSpeakSentenceOriginal = onSpeakSentenceOriginal,
                        onSpeakSentenceTranslation = onSpeakSentenceTranslation,
                        onToggleSave = onToggleSaveWord,
                        onPrevWord = onPrevWord,
                        onNextWord = onNextWord,
                        onCycleSpeed = onCycleSpeed,
                        onDismiss = onDismissSelection
                    )
                }
            }
        }
    }

    if (isFullPageTranslationOpen) {
        FullPageTranslationDialog(
            targetLangName = targetLang.namePt,
            isLoading = isTranslatingFullPage,
            result = fullPageTranslation,
            onSpeak = onSpeakFullPageTranslation,
            onDismiss = onCloseFullPageTranslation
        )
    }
}

@Composable
private fun InteractiveTextReader(
    page: PageContent,
    palette: ReaderPalette,
    fontSizeSp: Float,
    selectedTokenIndex: Int?,
    activeSentenceIndex: Int?,
    phraseRange: IntRange?,
    onTokenTapped: (WordToken) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    // Group tokens into paragraphs so LazyColumn scrolls smoothly even on huge pages
    val paragraphs = remember(page.tokens) {
        val result = mutableListOf<List<WordToken>>()
        val current = mutableListOf<WordToken>()
        for (token in page.tokens) {
            if (token.text.contains("\n\n")) {
                if (current.isNotEmpty()) {
                    result.add(current.toList())
                    current.clear()
                }
            } else {
                current.add(token)
            }
        }
        if (current.isNotEmpty()) result.add(current.toList())
        result
    }

    if (paragraphs.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Nenhum texto encontrado nesta página.",
                color = palette.secondaryText,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 16.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!page.title.isNullOrBlank()) {
            item(key = "page_header") {
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = AppColors.TealAudio,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        itemsIndexed(paragraphs, key = { idx, _ -> "para_$idx" }) { _, tokens ->
            ParagraphInteractiveText(
                tokens = tokens,
                palette = palette,
                fontSizeSp = fontSizeSp,
                selectedTokenIndex = selectedTokenIndex,
                activeSentenceIndex = activeSentenceIndex,
                phraseRange = phraseRange,
                onTokenTapped = onTokenTapped
            )
        }
    }
}

@Composable
private fun ParagraphInteractiveText(
    tokens: List<WordToken>,
    palette: ReaderPalette,
    fontSizeSp: Float,
    selectedTokenIndex: Int?,
    activeSentenceIndex: Int?,
    phraseRange: IntRange?,
    onTokenTapped: (WordToken) -> Unit
) {
    // Map character ranges in this paragraph to WordToken for exact O(log n) tap lookup
    val built = remember(tokens, selectedTokenIndex, activeSentenceIndex, phraseRange, palette) {
        val ranges = mutableListOf<Pair<IntRange, WordToken>>()
        val annotated = buildAnnotatedString {
            for (token in tokens) {
                val start = length
                val displayText = if (token.text == "\n") " " else token.text
                append(displayText)
                val end = length
                if (token.isWord) {
                    ranges.add(start until end to token)
                }

                val isSelected = selectedTokenIndex != null && token.index == selectedTokenIndex
                val isInPhrase = phraseRange != null && token.index in phraseRange
                val isInActiveSentence = activeSentenceIndex != null && token.sentenceIndex == activeSentenceIndex

                when {
                    isSelected -> {
                        addStyle(
                            SpanStyle(
                                background = palette.activeWordBg,
                                color = palette.activeWordText,
                                fontWeight = FontWeight.Bold
                            ),
                            start,
                            end
                        )
                    }
                    isInPhrase -> {
                        addStyle(
                            SpanStyle(
                                background = palette.phraseWordBg,
                                color = palette.activeWordText,
                                fontWeight = FontWeight.SemiBold
                            ),
                            start,
                            end
                        )
                    }
                    isInActiveSentence -> {
                        addStyle(
                            SpanStyle(
                                background = palette.activeSentenceBg,
                                color = palette.text
                            ),
                            start,
                            end
                        )
                    }
                }
            }
        }
        annotated to ranges
    }

    val (annotatedString, tokenRanges) = built
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotatedString,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.62f).sp,
        color = palette.text,
        onTextLayout = { textLayoutResult = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(tokenRanges) {
                detectTapGestures { offset ->
                    val layout = textLayoutResult ?: return@detectTapGestures
                    val charOffset = layout.getOffsetForPosition(offset)
                    val matched = tokenRanges.firstOrNull { (range, _) ->
                        charOffset in range
                    }?.second ?: tokenRanges.firstOrNull { (range, _) ->
                        charOffset == range.last + 1
                    }?.second
                    if (matched != null) {
                        onTokenTapped(matched)
                    }
                }
            }
    )
}

@Composable
private fun PdfInteractivePageView(
    pdfFile: File,
    pageIndex: Int,
    wordBoxes: List<WordBox>,
    selectedBoxIndex: Int?,
    onWordBoxTapped: (WordBox) -> Unit
) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(pdfFile.absolutePath, pageIndex) {
        isRendering = true
        scale = 1f
        offset = Offset.Zero
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val safe = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        renderer.openPage(safe).use { page ->
                            val targetW = 1440
                            val ratio = targetW.toFloat() / page.width.coerceAtLeast(1)
                            val targetH = (page.height * ratio).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
        bitmap = rendered
        isRendering = false
    }

    DisposableEffect(Unit) {
        onDispose { bitmap = null }
    }

    if (isRendering) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val bmp = bitmap
    if (bmp == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Erro ao renderizar página do PDF.")
        }
        return
    }

    val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF475569))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    offset = if (newScale <= 1.01f) {
                        Offset.Zero
                    } else {
                        val maxX = (size.width * (newScale - 1f)) / 2f
                        val maxY = (size.height * (newScale - 1f)) / 2f
                        Offset(
                            (offset.x + pan.x).coerceIn(-maxX, maxX),
                            (offset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()
        val fitW: Float
        val fitH: Float
        if (containerW / containerH > aspect) {
            fitH = containerH - 16f
            fitW = fitH * aspect
        } else {
            fitW = containerW - 16f
            fitH = fitW / aspect
        }
        val fitWDp = with(androidx.compose.ui.platform.LocalDensity.current) { fitW.toDp() }
        val fitHDp = with(androidx.compose.ui.platform.LocalDensity.current) { fitH.toDp() }

        Box(
            modifier = Modifier
                .size(fitWDp, fitHDp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White)
                .pointerInput(wordBoxes) {
                    detectTapGestures { tapOffset ->
                        val nx = (tapOffset.x / size.width).coerceIn(0f, 1f)
                        val ny = (tapOffset.y / size.height).coerceIn(0f, 1f)
                        // First check exact hit with tiny tolerance for thumbs
                        val pad = 0.006f
                        val exact = wordBoxes.firstOrNull { b ->
                            nx in (b.left - pad)..(b.right + pad) &&
                                ny in (b.top - pad)..(b.bottom + pad)
                        }
                        if (exact != null) {
                            onWordBoxTapped(exact)
                        } else {
                            // Nearest word box within reasonable distance
                            val nearest = wordBoxes.minByOrNull { b ->
                                val cx = (b.left + b.right) / 2f
                                val cy = (b.top + b.bottom) / 2f
                                val dx = nx - cx
                                val dy = ny - cy
                                dx * dx + dy * dy
                            }
                            if (nearest != null) {
                                val cx = (nearest.left + nearest.right) / 2f
                                val cy = (nearest.top + nearest.bottom) / 2f
                                if ((nx - cx) * (nx - cx) + (ny - cy) * (ny - cy) < 0.0025f) {
                                    onWordBoxTapped(nearest)
                                }
                            }
                        }
                    }
                }
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Página do PDF",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            // Draw highlight overlay on tapped PDF word
            Canvas(modifier = Modifier.fillMaxSize()) {
                val active = wordBoxes.firstOrNull { it.wordIndex == selectedBoxIndex }
                if (active != null) {
                    val left = active.left * size.width - 4f
                    val top = active.top * size.height - 2f
                    val width = (active.right - active.left) * size.width + 8f
                    val height = (active.bottom - active.top) * size.height + 4f
                    drawRoundRect(
                        color = Color(0x88FDE047),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = Color(0xFFEAB308),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 3f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPageTranslationDialog(
    targetLangName: String,
    isLoading: Boolean,
    result: TranslationResult?,
    onSpeak: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tradução da página ($targetLangName)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                }
            }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 420.dp)
            ) {
                when {
                    isLoading -> {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Traduzindo página...")
                        }
                    }
                    result?.isError == true -> {
                        Text(
                            text = result.errorMessage ?: "Erro ao traduzir página.",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    result != null -> {
                        Text(
                            text = result.translatedText,
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (result != null && !result.isError) {
                Button(
                    onClick = onSpeak,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.TealAudio)
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ouvir Tradução")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}
