package com.toquetraduz.app.parser

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.toquetraduz.app.data.PageContent
import com.toquetraduz.app.data.WordBox
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

object PdfWordExtractor {

    fun extractAllPages(pdfFile: File, maxPages: Int = 250): List<PageContent> {
        PDDocument.load(pdfFile).use { document ->
            val total = document.numberOfPages.coerceAtMost(maxPages)
            val result = ArrayList<PageContent>(total)
            for (pageIndex in 0 until total) {
                val pageNumber = pageIndex + 1
                val pdPage = document.getPage(pageIndex)
                val stripper = WordBoxStripper(pdPage)
                stripper.sortByPosition = true
                stripper.startPage = pageNumber
                stripper.endPage = pageNumber

                val baos = ByteArrayOutputStream()
                OutputStreamWriter(baos, StandardCharsets.UTF_8).use { writer ->
                    stripper.writeText(document, writer)
                }
                val rawText = baos.toString(StandardCharsets.UTF_8.name())
                val cleanedText = mergeBrokenPdfLines(rawText)
                result.add(
                    Tokenizer.buildPageContent(
                        pageNumber = pageNumber,
                        rawText = cleanedText,
                        title = "Página $pageNumber",
                        wordBoxes = stripper.wordBoxes
                    )
                )
            }
            return result
        }
    }

    /**
     * PDF lines are often hard-wrapped at the right margin. Rejoin soft-wrapped lines into
     * readable paragraphs while preserving blank lines, headings, and hyphenated words.
     */
    private fun mergeBrokenPdfLines(raw: String): String {
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val out = StringBuilder()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) {
                if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                    out.append("\n\n")
                }
                i++
                continue
            }
            if (out.isNotEmpty() && !out.endsWith("\n")) {
                val lastChar = out.last()
                val endsSentence = lastChar in setOf('.', '!', '?', ':', ';', '。', '！', '？')
                if (lastChar == '-' && line.first().isLowerCase()) {
                    // Join hyphenated word split across lines
                    out.deleteCharAt(out.length - 1)
                } else if (endsSentence && line.length < 40 && line.first().isUpperCase()) {
                    out.append("\n\n")
                } else {
                    out.append(' ')
                }
            }
            out.append(line)
            if (line.endsWith('.') || line.endsWith('!') || line.endsWith('?')) {
                val nextLine = lines.getOrNull(i + 1)?.trim()
                if (nextLine.isNullOrEmpty() || (line.length < 55 && nextLine.firstOrNull()?.isUpperCase() == true)) {
                    out.append("\n\n")
                }
            }
            i++
        }
        return out.toString().trim()
    }

    private class WordBoxStripper(pdPage: PDPage) : PDFTextStripper() {
        val wordBoxes = mutableListOf<WordBox>()
        private val pageWidth: Float
        private val pageHeight: Float
        private var boxCounter = 0

        init {
            val crop = pdPage.cropBox ?: pdPage.mediaBox
            val rotation = ((pdPage.rotation % 360) + 360) % 360
            if (rotation == 90 || rotation == 270) {
                pageWidth = crop.height.coerceAtLeast(1f)
                pageHeight = crop.width.coerceAtLeast(1f)
            } else {
                pageWidth = crop.width.coerceAtLeast(1f)
                pageHeight = crop.height.coerceAtLeast(1f)
            }
        }

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            if (!textPositions.isNullOrEmpty()) {
                val buf = StringBuilder()
                var minX = Float.MAX_VALUE
                var minY = Float.MAX_VALUE
                var maxX = -Float.MAX_VALUE
                var maxY = -Float.MAX_VALUE

                fun flushWord() {
                    if (buf.isEmpty()) return
                    val wordText = buf.toString()
                    val cleaned = Tokenizer.cleanWord(wordText)
                    if (cleaned.any { it.isLetterOrDigit() } && minX < maxX && minY < maxY) {
                        val normLeft = (minX / pageWidth).coerceIn(0f, 1f)
                        val normTop = (minY / pageHeight).coerceIn(0f, 1f)
                        val normRight = (maxX / pageWidth).coerceIn(0f, 1f)
                        val normBottom = (maxY / pageHeight).coerceIn(0f, 1f)
                        if (normRight > normLeft && normBottom > normTop) {
                            wordBoxes.add(
                                WordBox(
                                    wordIndex = boxCounter++,
                                    text = wordText,
                                    cleanText = cleaned,
                                    left = normLeft,
                                    top = normTop,
                                    right = normRight,
                                    bottom = normBottom
                                )
                            )
                        }
                    }
                    buf.clear()
                    minX = Float.MAX_VALUE
                    minY = Float.MAX_VALUE
                    maxX = -Float.MAX_VALUE
                    maxY = -Float.MAX_VALUE
                }

                for (pos in textPositions) {
                    val ch = pos.unicode ?: continue
                    if (ch.isBlank()) {
                        flushWord()
                        continue
                    }
                    // For single CJK characters, emit each character box or flush cleanly on punctuation
                    val isBreakPunct = ch.length == 1 && ch[0] in setOf('。', '、', '！', '？', '，', '；', '：')
                    if (isBreakPunct) {
                        flushWord()
                        continue
                    }
                    val x = pos.xDirAdj
                    val w = pos.widthDirAdj.coerceAtLeast(1f)
                    val h = pos.heightDir.coerceAtLeast(4f)
                    val yBottom = pos.yDirAdj
                    val yTop = yBottom - h * 1.15f

                    buf.append(ch)
                    if (x < minX) minX = x
                    if (yTop < minY) minY = yTop
                    if (x + w > maxX) maxX = x + w
                    if (yBottom + h * 0.2f > maxY) maxY = yBottom + h * 0.2f
                }
                flushWord()
            }
            super.writeString(text, textPositions)
        }
    }
}
