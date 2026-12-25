package com.toquetraduz.app.parser

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.toquetraduz.app.data.DocumentFormat
import com.toquetraduz.app.data.LoadedDocument
import com.toquetraduz.app.data.PageContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipInputStream

object DocumentParser {

    suspend fun parseUri(context: Context, uri: Uri): LoadedDocument = withContext(Dispatchers.IO) {
        val fileName = queryDisplayName(context, uri) ?: "Documento"
        val mimeType = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val format = detectFormat(fileName, mimeType)

        when (format) {
            DocumentFormat.PDF -> {
                val localFile = copyUriToInternalFile(context, uri, "doc_${System.currentTimeMillis()}.pdf")
                val pages = PdfWordExtractor.extractAllPages(localFile)
                LoadedDocument(
                    title = fileName,
                    format = DocumentFormat.PDF,
                    pages = pages.ifEmpty { listOf(Tokenizer.buildPageContent(1, "")) },
                    localPdfPath = localFile.absolutePath,
                    sourceUri = uri.toString()
                )
            }

            DocumentFormat.IMAGE -> {
                val ocrPage = OcrProcessor.recognizeImageUri(context, uri)
                LoadedDocument(
                    title = fileName,
                    format = DocumentFormat.IMAGE,
                    pages = listOf(ocrPage),
                    sourceUri = uri.toString()
                )
            }

            DocumentFormat.DOCX -> {
                val text = openStream(context, uri).use { parseDocx(it) }
                buildPaginatedDocument(fileName, DocumentFormat.DOCX, text, uri.toString())
            }

            DocumentFormat.ODT -> {
                val text = openStream(context, uri).use { parseOdt(it) }
                buildPaginatedDocument(fileName, DocumentFormat.ODT, text, uri.toString())
            }

            DocumentFormat.EPUB -> {
                val chapters = openStream(context, uri).use { parseEpub(it) }
                LoadedDocument(
                    title = fileName,
                    format = DocumentFormat.EPUB,
                    pages = chapters.ifEmpty { listOf(Tokenizer.buildPageContent(1, "Não foi possível extrair texto deste EPUB.")) },
                    sourceUri = uri.toString()
                )
            }

            DocumentFormat.HTML -> {
                val bytes = openStream(context, uri).use { it.readBytes() }
                val html = decodeBestCharset(bytes)
                val text = extractHtmlText(html)
                buildPaginatedDocument(fileName, DocumentFormat.HTML, text, uri.toString())
            }

            DocumentFormat.RTF -> {
                val bytes = openStream(context, uri).use { it.readBytes() }
                val raw = String(bytes, StandardCharsets.ISO_8859_1)
                val text = stripRtf(raw)
                buildPaginatedDocument(fileName, DocumentFormat.RTF, text, uri.toString())
            }

            DocumentFormat.TXT, DocumentFormat.TEXT -> {
                val bytes = openStream(context, uri).use { it.readBytes() }
                val text = decodeBestCharset(bytes)
                buildPaginatedDocument(fileName, DocumentFormat.TXT, text, uri.toString())
            }
        }
    }

    suspend fun parseLocalPdf(pdfFile: File, title: String, docId: String = UUID.randomUUID().toString()): LoadedDocument =
        withContext(Dispatchers.IO) {
            val pages = PdfWordExtractor.extractAllPages(pdfFile)
            LoadedDocument(
                id = docId,
                title = title,
                format = DocumentFormat.PDF,
                pages = pages.ifEmpty { listOf(Tokenizer.buildPageContent(1, "")) },
                localPdfPath = pdfFile.absolutePath
            )
        }

    fun fromPlainText(title: String, text: String, detectedLang: String? = null): LoadedDocument {
        val pages = splitIntoPages(text).mapIndexed { index, chunk ->
            Tokenizer.buildPageContent(index + 1, chunk)
        }
        return LoadedDocument(
            title = title.ifBlank { "Texto Colado" },
            format = DocumentFormat.TEXT,
            pages = pages.ifEmpty { listOf(Tokenizer.buildPageContent(1, "")) },
            detectedLanguage = detectedLang
        )
    }

    private fun buildPaginatedDocument(
        title: String,
        format: DocumentFormat,
        text: String,
        sourceUri: String
    ): LoadedDocument {
        val chunks = splitIntoPages(text)
        val pages = chunks.mapIndexed { index, chunk ->
            Tokenizer.buildPageContent(
                pageNumber = index + 1,
                rawText = chunk,
                title = if (chunks.size > 1) "Parte ${index + 1}" else null
            )
        }
        return LoadedDocument(
            title = title,
            format = format,
            pages = pages.ifEmpty { listOf(Tokenizer.buildPageContent(1, "")) },
            sourceUri = sourceUri
        )
    }

    private fun splitIntoPages(text: String, targetChars: Int = 2800): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return listOf("")
        if (clean.length <= targetChars) return listOf(clean)

        val paragraphs = clean.split(Regex("\n{2,}"))
        val pages = mutableListOf<String>()
        val current = StringBuilder()

        for (para in paragraphs) {
            if (current.isNotEmpty() && current.length + para.length + 2 > targetChars) {
                pages.add(current.toString().trim())
                current.clear()
            }
            if (current.isNotEmpty()) current.append("\n\n")
            current.append(para.trim())
        }
        if (current.isNotEmpty()) pages.add(current.toString().trim())
        return pages
    }

    private fun detectFormat(fileName: String, mimeType: String): DocumentFormat {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when {
            ext == "pdf" || mimeType == "application/pdf" -> DocumentFormat.PDF
            ext == "docx" || mimeType.contains("wordprocessingml") -> DocumentFormat.DOCX
            ext == "epub" || mimeType.contains("epub") -> DocumentFormat.EPUB
            ext == "odt" || mimeType.contains("opendocument.text") -> DocumentFormat.ODT
            ext == "html" || ext == "htm" || mimeType == "text/html" -> DocumentFormat.HTML
            ext == "rtf" || mimeType.contains("rtf") -> DocumentFormat.RTF
            ext in setOf("jpg", "jpeg", "png", "webp", "bmp") || mimeType.startsWith("image/") -> DocumentFormat.IMAGE
            else -> DocumentFormat.TXT
        }
    }

    private fun openStream(context: Context, uri: Uri): InputStream {
        return context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Não foi possível ler o arquivo selecionado.")
    }

    private fun copyUriToInternalFile(context: Context, uri: Uri, targetName: String): File {
        val dir = File(context.filesDir, "docs").apply { mkdirs() }
        val file = File(dir, targetName)
        openStream(context, uri).use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c ->
                        if (c.moveToFirst()) return c.getString(0)
                    }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun decodeBestCharset(bytes: ByteArray): String {
        // Strip UTF-8 BOM if present
        val hasUtf8Bom = bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        if (hasUtf8Bom) return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)

        val utf8 = String(bytes, StandardCharsets.UTF_8)
        // If many replacement characters appear, fall back to Windows-1252 / Latin-1
        val replacementCount = utf8.count { it == '\uFFFD' }
        return if (replacementCount > 2) {
            String(bytes, Charset.forName("windows-1252"))
        } else {
            utf8
        }
    }

    private fun parseDocx(stream: InputStream): String {
        ZipInputStream(stream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                    val xmlBytes = readZipEntryBytes(zip)
                    return extractWordXml(xmlBytes)
                }
                entry = zip.nextEntry
            }
        }
        return ""
    }

    private fun extractWordXml(xmlBytes: ByteArray): String {
        val sb = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var event = parser.eventType
        var inText = false
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "t", "w:t" -> inText = true
                        "tab", "w:tab" -> sb.append(' ')
                        "br", "w:br" -> sb.append('\n')
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText) sb.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t", "w:t" -> inText = false
                        "p", "w:p" -> {
                            if (sb.isNotEmpty() && !sb.endsWith("\n\n")) sb.append("\n\n")
                        }
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString().trim()
    }

    private fun parseOdt(stream: InputStream): String {
        ZipInputStream(stream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name.equals("content.xml", ignoreCase = true)) {
                    val xmlBytes = readZipEntryBytes(zip)
                    val sb = StringBuilder()
                    val parser = Xml.newPullParser()
                    parser.setInput(xmlBytes.inputStream(), "UTF-8")
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                if (parser.name == "text:s") sb.append(' ')
                                if (parser.name == "text:line-break") sb.append('\n')
                            }
                            XmlPullParser.TEXT -> sb.append(parser.text)
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "text:p" || parser.name == "text:h") {
                                    sb.append("\n\n")
                                }
                            }
                        }
                        event = parser.next()
                    }
                    return sb.toString().trim()
                }
                entry = zip.nextEntry
            }
        }
        return ""
    }

    private fun parseEpub(stream: InputStream): List<PageContent> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(stream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.replace('\\', '/')
                    if (name.endsWith(".xhtml", true) ||
                        name.endsWith(".html", true) ||
                        name.endsWith(".htm", true) ||
                        name.endsWith(".opf", true) ||
                        name.equals("META-INF/container.xml", true)
                    ) {
                        entries[name] = readZipEntryBytes(zip)
                    }
                }
                entry = zip.nextEntry
            }
        }

        // Try reading spine order from container.xml -> .opf
        val orderedHtmlPaths = mutableListOf<String>()
        val containerBytes = entries.entries.firstOrNull {
            it.key.equals("META-INF/container.xml", true)
        }?.value
        if (containerBytes != null) {
            val containerDoc = Jsoup.parse(String(containerBytes, StandardCharsets.UTF_8))
            val opfPath = containerDoc.selectFirst("rootfile")?.attr("full-path")
            val opfBytes = opfPath?.let { path -> entries[path] }
            if (opfBytes != null) {
                val opfDir = opfPath.substringBeforeLast('/', "")
                val opfDoc = Jsoup.parse(String(opfBytes, StandardCharsets.UTF_8))
                val manifest = mutableMapOf<String, String>()
                for (item in opfDoc.select("manifest > item")) {
                    manifest[item.attr("id")] = item.attr("href")
                }
                for (ref in opfDoc.select("spine > itemref")) {
                    val href = manifest[ref.attr("idref")] ?: continue
                    val full = if (opfDir.isEmpty()) href else "$opfDir/$href"
                    orderedHtmlPaths.add(full.substringBefore('#'))
                }
            }
        }

        val candidates = if (orderedHtmlPaths.isNotEmpty()) {
            orderedHtmlPaths.mapNotNull { path -> entries[path]?.let { path to it } }
        } else {
            entries.entries
                .filter { it.key.endsWith(".xhtml", true) || it.key.endsWith(".html", true) || it.key.endsWith(".htm", true) }
                .sortedBy { it.key }
                .map { it.key to it.value }
        }

        val pages = mutableListOf<PageContent>()
        var pageNum = 1
        for ((_, bytes) in candidates) {
            val html = decodeBestCharset(bytes)
            val doc = Jsoup.parse(html)
            val title = doc.selectFirst("h1, h2, title")?.text()?.trim()?.takeIf { it.isNotEmpty() }
            val text = extractHtmlText(html)
            if (text.length < 20) continue
            val chunks = splitIntoPages(text, 3000)
            for ((idx, chunk) in chunks.withIndex()) {
                val label = if (title != null) {
                    if (chunks.size > 1) "$title (${idx + 1})" else title
                } else {
                    "Capítulo $pageNum"
                }
                pages.add(Tokenizer.buildPageContent(pageNum++, chunk, title = label))
            }
        }
        return pages
    }

    private fun extractHtmlText(html: String): String {
        val doc = Jsoup.parse(html)
        doc.select("script, style, nav, noscript, svg, head").remove()
        doc.select("br").append("\n")
        doc.select("p, div, li, h1, h2, h3, h4, h5, h6, blockquote, tr").after("\n\n")
        return doc.body().text()
            .replace(Regex(" *\n *"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun stripRtf(rtf: String): String {
        val out = StringBuilder()
        var i = 0
        val n = rtf.length
        var skipGroup = 0
        var braceDepth = 0
        val ignorableGroups = setOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "header", "footer", "metadata")

        while (i < n) {
            val c = rtf[i]
            when (c) {
                '{' -> {
                    braceDepth++
                    if (skipGroup > 0) skipGroup++
                    i++
                }
                '}' -> {
                    if (skipGroup > 0) skipGroup--
                    braceDepth = (braceDepth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    i++
                    if (i >= n) break
                    val next = rtf[i]
                    when (next) {
                        '\\', '{', '}' -> {
                            if (skipGroup == 0) out.append(next)
                            i++
                        }
                        '\'' -> {
                            if (i + 2 < n) {
                                val hex = rtf.substring(i + 1, i + 3)
                                val code = hex.toIntOrNull(16)
                                if (code != null && skipGroup == 0) {
                                    out.append(code.toChar())
                                }
                                i += 3
                            } else i++
                        }
                        '*' -> {
                            if (skipGroup == 0) skipGroup = 1
                            i++
                        }
                        else -> {
                            val wordStart = i
                            while (i < n && rtf[i].isLetter()) i++
                            val word = rtf.substring(wordStart, i)
                            val numStart = i
                            if (i < n && rtf[i] == '-') i++
                            while (i < n && rtf[i].isDigit()) i++
                            val numStr = rtf.substring(numStart, i)
                            if (i < n && rtf[i] == ' ') i++

                            if (word in ignorableGroups && skipGroup == 0) {
                                skipGroup = 1
                            } else if (skipGroup == 0) {
                                when (word) {
                                    "par", "line" -> out.append("\n\n")
                                    "tab" -> out.append(' ')
                                    "u" -> {
                                        val code = numStr.toIntOrNull()
                                        if (code != null) {
                                            val ch = if (code < 0) (code + 65536).toChar() else code.toChar()
                                            out.append(ch)
                                            // Skip fallback '?' char after \uN
                                            if (i < n && rtf[i] == '?') i++
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (skipGroup == 0) out.append(c)
                    i++
                }
            }
        }
        return out.toString()
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun readZipEntryBytes(zip: ZipInputStream): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val read = zip.read(buf)
            if (read <= 0) break
            baos.write(buf, 0, read)
        }
        return baos.toByteArray()
    }
}
