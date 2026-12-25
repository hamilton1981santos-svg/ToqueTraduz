package com.toquetraduz.app.parser

import com.toquetraduz.app.data.PageContent
import com.toquetraduz.app.data.WordBox
import com.toquetraduz.app.data.WordToken
import java.text.BreakIterator
import java.util.Locale

object Tokenizer {

    private val sentenceTerminators = setOf('.', '!', '?', '。', '！', '？', '…', '؟')

    fun isCjkChar(c: Char): Boolean {
        val block = Character.UnicodeBlock.of(c) ?: return false
        return block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
            block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS ||
            block == Character.UnicodeBlock.HIRAGANA ||
            block == Character.UnicodeBlock.KATAKANA ||
            block == Character.UnicodeBlock.KATAKANA_PHONETIC_EXTENSIONS ||
            block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS ||
            block == Character.UnicodeBlock.BOPOMOFO
    }

    fun containsCjk(text: String): Boolean = text.any { isCjkChar(it) }

    fun cleanWord(raw: String): String {
        return raw.trim { c ->
            !c.isLetterOrDigit() && c != '\'' && c != '’' && c != '-'
        }.trim('-', '\'', '’')
    }

    fun buildPageContent(
        pageNumber: Int,
        rawText: String,
        title: String? = null,
        wordBoxes: List<WordBox> = emptyList(),
        isScannedOcr: Boolean = false
    ): PageContent {
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[ \t\u00A0]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        if (normalized.isEmpty()) {
            return PageContent(
                pageNumber = pageNumber,
                title = title,
                text = "",
                tokens = emptyList(),
                sentences = emptyList(),
                wordBoxes = wordBoxes,
                isScannedOcr = isScannedOcr
            )
        }

        val sentences = mutableListOf<String>()
        val sentenceRanges = mutableListOf<IntRange>()

        // Split into sentences preserving paragraph breaks
        val sb = StringBuilder()
        var sentenceStart = 0
        var i = 0
        while (i < normalized.length) {
            val c = normalized[i]
            sb.append(c)
            val isParaBreak = c == '\n' && i + 1 < normalized.length && normalized[i + 1] == '\n'
            val isTerm = c in sentenceTerminators && (
                c == '。' || c == '！' || c == '？' ||
                    i + 1 >= normalized.length ||
                    normalized[i + 1].isWhitespace() ||
                    normalized[i + 1] == '"' ||
                    normalized[i + 1] == '”' ||
                    normalized[i + 1] == '»' ||
                    normalized[i + 1] == ')'
                )
            if (isTerm || isParaBreak) {
                // Consume trailing closing quotes after terminator
                if (isTerm && i + 1 < normalized.length && normalized[i + 1] in setOf('"', '”', '’', ')', '»')) {
                    i++
                    sb.append(normalized[i])
                }
                val s = sb.toString().trim()
                if (s.isNotEmpty()) {
                    // Avoid splitting on very common abbreviations like "Mr.", "Dr.", "p."
                    val looksLikeAbbrev = c == '.' && s.length <= 4 && s.none { it.isWhitespace() } && sentences.isNotEmpty()
                    if (looksLikeAbbrev && !isParaBreak) {
                        val lastIdx = sentences.lastIndex
                        sentences[lastIdx] = "${sentences[lastIdx]} $s"
                        val prevRange = sentenceRanges[lastIdx]
                        sentenceRanges[lastIdx] = prevRange.first..i
                    } else {
                        sentences.add(s)
                        sentenceRanges.add(sentenceStart..i)
                    }
                }
                sb.clear()
                sentenceStart = i + 1
            }
            i++
        }
        val tail = sb.toString().trim()
        if (tail.isNotEmpty()) {
            sentences.add(tail)
            sentenceRanges.add(sentenceStart..normalized.lastIndex)
        }

        fun findSentenceIndex(offset: Int): Int {
            for (idx in sentenceRanges.indices) {
                if (offset in sentenceRanges[idx]) return idx
            }
            return (sentenceRanges.size - 1).coerceAtLeast(0)
        }

        val tokens = mutableListOf<WordToken>()
        var tokenIndex = 0

        if (containsCjk(normalized)) {
            val breaker = BreakIterator.getWordInstance(Locale.JAPANESE)
            breaker.setText(normalized)
            var start = breaker.first()
            var end = breaker.next()
            while (end != BreakIterator.DONE) {
                val segment = normalized.substring(start, end)
                if (segment.isNotEmpty()) {
                    val cleaned = cleanWord(segment)
                    val isWord = cleaned.any { it.isLetterOrDigit() }
                    tokens.add(
                        WordToken(
                            index = tokenIndex++,
                            text = segment,
                            cleanText = if (isWord) cleaned else "",
                            sentenceIndex = findSentenceIndex(start),
                            isWord = isWord,
                            startOffset = start,
                            endOffset = end
                        )
                    )
                }
                start = end
                end = breaker.next()
            }
        } else {
            val regex = Regex("""([\p{L}\p{M}\p{N}]+(?:['’\-][\p{L}\p{M}\p{N}]+)*)|(\s+)|([^\p{L}\p{M}\p{N}\s]+)""")
            for (match in regex.findAll(normalized)) {
                val segment = match.value
                val isWord = match.groups[1] != null
                val cleaned = if (isWord) cleanWord(segment) else ""
                tokens.add(
                    WordToken(
                        index = tokenIndex++,
                        text = segment,
                        cleanText = cleaned,
                        sentenceIndex = findSentenceIndex(match.range.first),
                        isWord = isWord && cleaned.isNotEmpty(),
                        startOffset = match.range.first,
                        endOffset = match.range.last + 1
                    )
                )
            }
        }

        return PageContent(
            pageNumber = pageNumber,
            title = title,
            text = normalized,
            tokens = tokens,
            sentences = sentences,
            wordBoxes = wordBoxes,
            isScannedOcr = isScannedOcr
        )
    }

    /** Finds the best matching sentence in a page for a tapped word box (used in visual PDF / OCR mode). */
    fun findSentenceContaining(page: PageContent, word: String): String? {
        val target = word.trim()
        if (target.isEmpty()) return null
        val lower = target.lowercase()
        return page.sentences.firstOrNull { sentence ->
            val sl = sentence.lowercase()
            val idx = sl.indexOf(lower)
            if (idx < 0) false
            else if (containsCjk(target)) true
            else {
                val beforeOk = idx == 0 || !sl[idx - 1].isLetterOrDigit()
                val afterIdx = idx + lower.length
                val afterOk = afterIdx >= sl.length || !sl[afterIdx].isLetterOrDigit()
                beforeOk && afterOk
            }
        } ?: page.sentences.firstOrNull { it.contains(target, ignoreCase = true) }
    }
}
