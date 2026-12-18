package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.FinancialTransaction
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "StatementPreprocessor"
private const val MAX_INLINE_BYTES = 18 * 1024 * 1024 // Safely below 20MB Gemini inline limit
private const val MAX_SINGLE_PAGE_NATIVE_PDF_BYTES = 4 * 1024 * 1024
private const val MAX_TEXT_BYTES = 5 * 1024 * 1024
private const val MAX_IMAGE_DIMENSION_PX = 1536
private const val PDF_PAGE_MAX_DIMENSION_PX = 1500
private const val JPEG_QUALITY = 82
private const val MAX_PDF_PAGES_TO_RENDER = 15
private const val TEXT_BATCH_SIZE = 20

private val NOISE_LINE_PATTERNS = listOf(
    "saldo anterior",
    "saldo final",
    "saldo disponivel",
    "saldo do dia",
    "saldo bloqueado",
    "saldo atual",
    "saldo em conta",
    "s a l d o",
    "total de entradas",
    "total de saidas",
    "limite disponivel",
    "limite total",
)

object StatementFilePreprocessor {

    fun prepareFromUri(
        context: Context,
        uri: Uri,
        forceImage: Boolean = false,
    ): StatementInputPayload {
        val resolver = context.contentResolver
        val fileName = resolveDisplayName(context, uri)
        val mimeType = resolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
        val lowerName = fileName.lowercase(Locale.ROOT)

        val isImage = forceImage ||
            mimeType.startsWith("image/") ||
            lowerName.endsWith(".png") ||
            lowerName.endsWith(".jpg") ||
            lowerName.endsWith(".jpeg") ||
            lowerName.endsWith(".webp")

        if (isImage) {
            val jpegBytes = decodeCompressedJpeg(context, uri)
                ?: throw IllegalArgumentException(
                    "Não foi possível abrir a imagem selecionada. Tente outro print ou formato."
                )
            return StatementInputPayload.ImageDocument(
                fileName = fileName,
                jpegBytes = jpegBytes,
            )
        }

        val isPdf = mimeType == "application/pdf" || lowerName.endsWith(".pdf")
        if (isPdf) {
            val bytes = readBytesLimited(context, uri, MAX_INLINE_BYTES)
            if (bytes.isEmpty()) {
                throw IllegalArgumentException("O arquivo PDF selecionado está vazio.")
            }
            return preparePdfPayload(context, fileName, bytes)
        }

        val isOfx = lowerName.endsWith(".ofx") ||
            lowerName.endsWith(".qfx") ||
            mimeType.contains("ofx")

        val isCsvOrText = lowerName.endsWith(".csv") ||
            lowerName.endsWith(".txt") ||
            mimeType.contains("csv") ||
            mimeType.startsWith("text/")

        val rawBytes = readBytesLimited(context, uri, MAX_TEXT_BYTES)
        if (rawBytes.isEmpty()) {
            throw IllegalArgumentException("O arquivo selecionado está vazio.")
        }

        // Check PDF magic bytes even when MIME/extension was generic (e.g. from cloud drives)
        if (isPdfMagicHeader(rawBytes)) {
            return preparePdfPayload(context, fileName, rawBytes)
        }

        val decodedText = decodeBrazilianText(rawBytes)
        val looksLikeOfx = isOfx ||
            decodedText.contains("<OFX>", ignoreCase = true) ||
            decodedText.contains("<STMTTRN>", ignoreCase = true)

        if (looksLikeOfx) {
            val (headerPrefix, batches) = parseOfxIntoBatches(decodedText)
            if (batches.isEmpty()) {
                throw IllegalArgumentException(
                    "Não encontramos movimentações no arquivo OFX selecionado."
                )
            }
            return StatementInputPayload.TextBatches(
                fileName = fileName,
                formatLabel = "OFX",
                batches = batches,
                headerPrefix = headerPrefix,
            )
        }

        if (isCsvOrText || looksLikeDelimitedText(decodedText)) {
            val (headerPrefix, batches) = splitCsvIntoBatches(decodedText)
            if (batches.isEmpty()) {
                throw IllegalArgumentException(
                    "O arquivo CSV não contém linhas de movimentações válidas."
                )
            }
            return StatementInputPayload.TextBatches(
                fileName = fileName,
                formatLabel = "CSV",
                batches = batches,
                headerPrefix = headerPrefix,
            )
        }

        throw IllegalArgumentException(
            "Formato não reconhecido ($fileName). Envie um extrato em PDF, CSV, OFX ou print (imagem)."
        )
    }

    private fun isPdfMagicHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

    /**
     * Uses Android's built-in PdfRenderer to inspect page count and fail fast on password-protected PDFs.
     * - Single-page small PDFs stay as native PDF bytes (zero OCR loss, super fast).
     * - Multi-page PDFs are split page-by-page into compact crisp JPEGs so each AI call only
     *   extracts one page (~15-30 items), avoiding 60s timeouts and MAX_TOKENS truncation.
     */
    private fun preparePdfPayload(
        context: Context,
        fileName: String,
        pdfBytes: ByteArray,
    ): StatementInputPayload {
        val tempFile = File.createTempFile("stmt_", ".pdf", context.cacheDir)
        try {
            tempFile.writeBytes(pdfBytes)
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pageCount = renderer.pageCount
                    if (pageCount <= 0) {
                        throw IllegalArgumentException("O arquivo PDF não contém páginas legíveis.")
                    }

                    // Single-page small PDF: send native PDF directly for crispest vector text reading
                    if (pageCount == 1 && pdfBytes.size <= MAX_SINGLE_PAGE_NATIVE_PDF_BYTES) {
                        return StatementInputPayload.PdfDocument(
                            fileName = fileName,
                            bytes = pdfBytes,
                        )
                    }

                    val pagesToProcess = min(pageCount, MAX_PDF_PAGES_TO_RENDER)
                    val renderedPages = ArrayList<ByteArray>(pagesToProcess)

                    for (pageIndex in 0 until pagesToProcess) {
                        renderer.openPage(pageIndex).use { page ->
                            val jpeg = renderPdfPageToJpeg(page)
                            if (jpeg != null) {
                                renderedPages += jpeg
                            }
                        }
                    }

                    if (renderedPages.isEmpty()) {
                        return StatementInputPayload.PdfDocument(fileName = fileName, bytes = pdfBytes)
                    }

                    return StatementInputPayload.PageImageBatches(
                        fileName = fileName,
                        formatLabel = "PDF",
                        pagesJpegBytes = renderedPages,
                        totalOriginalPages = pageCount,
                    )
                }
            }
        } catch (e: SecurityException) {
            throw IllegalArgumentException(
                "Este PDF está protegido por senha. Remova a senha do arquivo ou exporte o extrato em CSV, OFX ou print.",
                e,
            )
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            // If Android PdfRenderer cannot open an unusual PDF variant, fall back to sending raw PDF inline
            Log.w(TAG, "PdfRenderer inspection failed; falling back to direct PDF upload", e)
            return StatementInputPayload.PdfDocument(
                fileName = fileName,
                bytes = pdfBytes,
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun renderPdfPageToJpeg(page: PdfRenderer.Page): ByteArray? {
        val origW = page.width.coerceAtLeast(1)
        val origH = page.height.coerceAtLeast(1)
        val scale = min(
            PDF_PAGE_MAX_DIMENSION_PX.toFloat() / max(origW, origH).toFloat(),
            2.4f,
        ).coerceAtLeast(0.5f)

        val targetW = (origW * scale).roundToInt().coerceIn(320, PDF_PAGE_MAX_DIMENSION_PX)
        val targetH = (origH * scale).roundToInt().coerceIn(320, PDF_PAGE_MAX_DIMENSION_PX)

        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            compressBitmapToJpeg(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "extrato"
    }

    private fun readBytesLimited(context: Context, uri: Uri, maxBytes: Int): ByteArray {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Não foi possível ler o arquivo selecionado.")
        return stream.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    val maxMb = maxBytes / (1024 * 1024)
                    throw IllegalArgumentException(
                        "O arquivo ultrapassa o limite de ${maxMb} MB. Tente exportar um período menor ou em formato CSV/OFX."
                    )
                }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    private fun decodeCompressedJpeg(context: Context, uri: Uri): ByteArray? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (max(origW / sampleSize, origH / sampleSize) > MAX_IMAGE_DIMENSION_PX) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: return null

        return try {
            val maxSide = max(decoded.width, decoded.height)
            if (maxSide > MAX_IMAGE_DIMENSION_PX) {
                val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / maxSide.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).roundToInt().coerceAtLeast(1),
                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                    true,
                )
                try {
                    compressBitmapToJpeg(scaled)
                } finally {
                    if (scaled !== decoded) scaled.recycle()
                }
            } else {
                compressBitmapToJpeg(decoded)
            }
        } finally {
            decoded.recycle()
        }
    }

    private fun compressBitmapToJpeg(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        return out.toByteArray()
    }

    private fun decodeBrazilianText(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
        val replacementCount = utf8.count { it == '\uFFFD' }
        return if (replacementCount > 0 || utf8.contains("CHARSET:1252", ignoreCase = true)) {
            val cp1252 = runCatching { Charset.forName("windows-1252") }
                .getOrElse { Charsets.ISO_8859_1 }
            String(bytes, cp1252).removePrefix("\uFEFF")
        } else {
            utf8
        }
    }

    private fun looksLikeDelimitedText(text: String): Boolean {
        val nonEmptyLines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.take(15).toList()
        if (nonEmptyLines.size < 2) return false
        return nonEmptyLines.any { it.contains(',') || it.contains(';') || it.contains('\t') }
    }

    internal fun parseOfxIntoBatches(ofxContent: String): Pair<String, List<String>> {
        val bankOrg = extractOfxTag(ofxContent, "ORG")
            ?: extractOfxTag(ofxContent, "BANKID")
            ?: ""

        val blockRegex = Regex("<STMTTRN>(.*?)</STMTTRN>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val blocks = blockRegex.findAll(ofxContent).map { it.groupValues[1] }.toList()

        val normalizedLines = if (blocks.isNotEmpty()) {
            blocks.mapNotNull { block ->
                val trnType = extractOfxTag(block, "TRNTYPE").orEmpty()
                val rawDate = extractOfxTag(block, "DTPOSTED").orEmpty()
                val amount = extractOfxTag(block, "TRNAMT").orEmpty()
                val name = extractOfxTag(block, "NAME").orEmpty()
                val memo = extractOfxTag(block, "MEMO").orEmpty()
                val description = listOf(name, memo)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString(" - ")
                if (amount.isBlank() && description.isBlank()) {
                    null
                } else {
                    val formattedDate = formatOfxDate(rawDate)
                    "$formattedDate | $amount | $trnType | $description"
                }
            }
        } else {
            // SGML OFX without closing </STMTTRN> tags
            val splitParts = ofxContent.split(Regex("(?i)<STMTTRN>")).drop(1)
            splitParts.mapNotNull { part ->
                val trnType = extractOfxTag(part, "TRNTYPE").orEmpty()
                val rawDate = extractOfxTag(part, "DTPOSTED").orEmpty()
                val amount = extractOfxTag(part, "TRNAMT").orEmpty()
                val name = extractOfxTag(part, "NAME").orEmpty()
                val memo = extractOfxTag(part, "MEMO").orEmpty()
                val description = listOf(name, memo)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString(" - ")
                if (amount.isBlank() && description.isBlank()) null
                else "${formatOfxDate(rawDate)} | $amount | $trnType | $description"
            }
        }

        if (normalizedLines.isEmpty()) {
            return splitCsvIntoBatches(ofxContent)
        }

        val header = buildString {
            appendLine("FORMATO: OFX (DATA | VALOR_SINALIZADO | TIPO_OFX | DESCRICAO)")
            if (bankOrg.isNotBlank()) appendLine("BANCO_OFX: $bankOrg")
        }.trim()

        val batches = normalizedLines.chunked(TEXT_BATCH_SIZE).map { chunk ->
            "$header\n${chunk.joinToString("\n")}"
        }
        return header to batches
    }

    private fun extractOfxTag(block: String, tag: String): String? {
        val regex = Regex("<$tag>\\s*([^<\\r\\n]+)", RegexOption.IGNORE_CASE)
        return regex.find(block)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun formatOfxDate(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 8) {
            val y = digits.substring(0, 4)
            val m = digits.substring(4, 6)
            val d = digits.substring(6, 8)
            "$d/$m/$y"
        } else {
            raw
        }
    }

    internal fun splitCsvIntoBatches(csvContent: String): Pair<String, List<String>> {
        val rawLines = csvContent
            .lineSequence()
            .map { it.trim().replace(Regex("\\s{2,}"), " ") }
            .filter { line ->
                line.isNotEmpty() &&
                    !isSeparatorOnlyLine(line) &&
                    !isPureNoiseBalanceLine(line)
            }
            .toList()

        if (rawLines.isEmpty()) return "" to emptyList()
        if (rawLines.size <= TEXT_BATCH_SIZE + 2) {
            return "" to listOf(rawLines.joinToString("\n"))
        }

        val headerIdx = rawLines.indexOfFirst { looksLikeColumnHeader(it) }
        val headerPrefix = when {
            headerIdx in 0..8 -> rawLines[headerIdx]
            else -> rawLines.first()
        }
        val dataLines = if (headerIdx in 0..8) {
            rawLines.drop(headerIdx + 1)
        } else {
            rawLines.drop(1)
        }.ifEmpty { rawLines }

        val batches = dataLines.chunked(TEXT_BATCH_SIZE).map { chunk ->
            "$headerPrefix\n${chunk.joinToString("\n")}"
        }
        return headerPrefix to batches
    }

    private fun isSeparatorOnlyLine(line: String): Boolean =
        line.all { it == ';' || it == ',' || it == '-' || it == '=' || it == '_' || it == '"' || it.isWhitespace() }

    private fun isPureNoiseBalanceLine(line: String): Boolean {
        val normalized = normalizeAscii(line)
        return NOISE_LINE_PATTERNS.any { pattern -> normalized.contains(pattern) }
    }

    private fun looksLikeColumnHeader(line: String): Boolean {
        val normalized = normalizeAscii(line)
        val hasDate = normalized.contains("data") || normalized.contains("date")
        val hasAmountOrDesc = normalized.contains("valor") ||
            normalized.contains("amount") ||
            normalized.contains("descric") ||
            normalized.contains("lancament") ||
            normalized.contains("historic")
        return hasDate && hasAmountOrDesc
    }

    private fun normalizeAscii(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}

object DuplicateTransactionDetector {

    fun markPotentialDuplicates(
        drafts: List<ImportedTransactionDraft>,
        existingTransactions: List<FinancialTransaction>,
    ): List<ImportedTransactionDraft> {
        if (existingTransactions.isEmpty()) return drafts

        return drafts.map { draft ->
            val isDuplicate = existingTransactions.any { existing ->
                isLikelyMatch(draft, existing)
            }
            if (isDuplicate) {
                draft.copy(
                    isPotentialDuplicate = true,
                    isSelected = false,
                )
            } else {
                draft
            }
        }
    }

    private fun isLikelyMatch(
        draft: ImportedTransactionDraft,
        existing: FinancialTransaction,
    ): Boolean {
        if (draft.yearMonth != existing.yearMonth) return false
        if (draft.type != existing.parsedType) return false
        if (abs(draft.amount - existing.amount) >= 0.015) return false

        val dayDiff = abs(draft.dayOfMonth - existing.dayOfMonth)
        if (dayDiff > 1) return false

        val normDraftTitle = normalize(draft.title)
        val normDraftRaw = normalize(draft.rawDescription)
        val normExistingTitle = normalize(existing.title)
        val normExistingNote = normalize(existing.note.orEmpty())

        if (normDraftTitle.isNotEmpty() && normExistingTitle.isNotEmpty()) {
            if (normDraftTitle == normExistingTitle ||
                normDraftTitle.contains(normExistingTitle) ||
                normExistingTitle.contains(normDraftTitle)
            ) {
                return true
            }
            if (tokenOverlapRatio(normDraftTitle, normExistingTitle) >= 0.5) {
                return true
            }
        }

        if (normDraftRaw.isNotEmpty() && normExistingNote.isNotEmpty() &&
            (normDraftRaw.contains(normExistingNote) || normExistingNote.contains(normDraftRaw))
        ) {
            return true
        }

        // Exact same date, type, and exact centavo value is very likely a re-import duplicate
        return dayDiff == 0
    }

    private fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tokenOverlapRatio(a: String, b: String): Double {
        val tokensA = a.split(" ").filter { it.length >= 2 }.toSet()
        val tokensB = b.split(" ").filter { it.length >= 2 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        val common = tokensA.intersect(tokensB).size
        return common.toDouble() / minOf(tokensA.size, tokensB.size).toDouble()
    }
}
