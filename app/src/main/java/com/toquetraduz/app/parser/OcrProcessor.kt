package com.toquetraduz.app.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.toquetraduz.app.data.PageContent
import com.toquetraduz.app.data.WordBox
import kotlinx.coroutines.tasks.await
import java.io.File

object OcrProcessor {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognizeBitmap(bitmap: Bitmap, pageNumber: Int, title: String? = null): PageContent {
        val width = bitmap.width.toFloat().coerceAtLeast(1f)
        val height = bitmap.height.toFloat().coerceAtLeast(1f)
        val image = InputImage.fromBitmap(bitmap, 0)
        val visionText = recognizer.process(image).await()

        val sb = StringBuilder()
        val boxes = mutableListOf<WordBox>()
        var idx = 0

        for (block in visionText.textBlocks) {
            if (sb.isNotEmpty()) sb.append("\n\n")
            for ((lineIndex, line) in block.lines.withIndex()) {
                if (lineIndex > 0) sb.append(' ')
                sb.append(line.text)
                for (element in line.elements) {
                    val rect = element.boundingBox ?: continue
                    val cleaned = Tokenizer.cleanWord(element.text)
                    if (cleaned.any { it.isLetterOrDigit() }) {
                        boxes.add(
                            WordBox(
                                wordIndex = idx++,
                                text = element.text,
                                cleanText = cleaned,
                                left = (rect.left / width).coerceIn(0f, 1f),
                                top = (rect.top / height).coerceIn(0f, 1f),
                                right = (rect.right / width).coerceIn(0f, 1f),
                                bottom = (rect.bottom / height).coerceIn(0f, 1f)
                            )
                        )
                    }
                }
            }
        }

        return Tokenizer.buildPageContent(
            pageNumber = pageNumber,
            rawText = sb.toString().trim(),
            title = title ?: "Página $pageNumber (OCR)",
            wordBoxes = boxes,
            isScannedOcr = true
        )
    }

    suspend fun recognizeImageUri(context: Context, uri: Uri): PageContent {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Não foi possível abrir a imagem.")
        val bitmap = input.use { stream ->
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: throw IllegalStateException("Imagem inválida ou não suportada.")

        return recognizeBitmap(scaleDownIfNeeded(bitmap, 2000), 1, "Texto da Imagem (OCR)")
    }

    suspend fun recognizePdfPage(pdfFile: File, pageIndex: Int): PageContent {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                renderer.openPage(safeIndex).use { page ->
                    val scale = (1800f / page.width.coerceAtLeast(1)).coerceIn(1.5f, 3.0f)
                    val w = (page.width * scale).toInt().coerceAtLeast(1)
                    val h = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return recognizeBitmap(bitmap, safeIndex + 1, "Página ${safeIndex + 1} (OCR)")
                }
            }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
