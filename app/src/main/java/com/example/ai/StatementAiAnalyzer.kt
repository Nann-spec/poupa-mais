package com.example.ai

import android.util.Log
import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType
import com.example.data.currentDayOfMonth
import com.example.data.currentYearMonth
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

private const val TAG = "StatementAiAnalyzer"
private const val HYDROGEN_MODEL = "gemini-4-hydrogen"
private const val FLASH_LITE_MODEL = "gemini-3.5-flash-lite"

// Split timeout budgets staying strictly <= 60s per chunk while triggering fast failover
private const val MULTIMODAL_PRIMARY_TIMEOUT_MS = 24_000L
private const val MULTIMODAL_FALLBACK_TIMEOUT_MS = 34_000L
private const val TEXT_PRIMARY_TIMEOUT_MS = 20_000L
private const val TEXT_FALLBACK_TIMEOUT_MS = 28_000L
private const val FAST_RETRY_DELAY_MS = 1_200L
private const val MAX_CONCURRENT_CHUNKS = 2
private const val MIN_LINES_TO_BISECT = 8

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val YEAR_MONTH_REGEX = Regex("^[0-9]{4}-(0[1-9]|1[0-2])$")
private val YEAR_MONTH_DAY_REGEX = Regex("^([0-9]{4})-(0[1-9]|1[0-2])-[0-9]{1,2}$")
private val MONTH_YEAR_SLASH_REGEX = Regex("^(0?[1-9]|1[0-2])/([0-9]{4})$")
private val DAY_MONTH_YEAR_SLASH_REGEX = Regex("^[0-9]{1,2}/(0?[1-9]|1[0-2])/([0-9]{4})$")

private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "internal",
    "aborted",
    "connection reset",
    "broken pipe",
    "unexpected end of stream",
    "timed out",
    "timeout",
)

private class TruncatedResponseException(
    val partialJson: String,
    cause: Throwable? = null,
) : Exception("AI response truncated before completing JSON", cause)

private data class ChunkOutcome(
    val index: Int,
    val result: StatementAnalysisResult? = null,
    val error: Exception? = null,
    val wasTruncated: Boolean = false,
)

class StatementAiAnalyzer {

    private val statementResponseSchema: Schema = Schema.obj(
        properties = mapOf(
            "bankDetected" to Schema.string(
                description = "Nome curto do banco (ex: Nubank, Itaú, Inter) ou vazio.",
                nullable = true,
            ),
            "transactions" to Schema.array(
                description = "Lista de movimentações financeiras reais encontradas.",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(
                            description = "Nome limpo do estabelecimento/lançamento em pt-BR (máx 60 chars)."
                        ),
                        "rawDescription" to Schema.string(
                            description = "Descrição original curta do extrato (máx 60 chars)."
                        ),
                        "amount" to Schema.double(
                            description = "Valor positivo em BRL (ex: 45.90)."
                        ),
                        "type" to Schema.enumeration(
                            values = listOf("INCOME", "EXPENSE"),
                            description = "INCOME para entradas; EXPENSE para saídas."
                        ),
                        "category" to Schema.enumeration(
                            values = TransactionCategory.entries.map { it.name },
                            description = "Categoria do PoupaMais."
                        ),
                        "necessity" to Schema.enumeration(
                            values = SpendingNecessity.entries.map { it.name },
                            description = "INCOME se entrada; ESSENTIAL, DESIRE ou FRIVOLOUS se saída."
                        ),
                        "yearMonth" to Schema.string(
                            description = "Formato YYYY-MM (ex: 2026-12)."
                        ),
                        "dayOfMonth" to Schema.integer(
                            description = "Dia do mês (1 a 31)."
                        ),
                        "confidence" to Schema.enumeration(
                            values = listOf("HIGH", "MEDIUM", "LOW"),
                            description = "HIGH claro; MEDIUM razoável; LOW ambíguo (ex: PIX sem motivo)."
                        ),
                        "rationale" to Schema.string(
                            description = "Motivo curto (máx 45 chars)."
                        ),
                    ),
                    optionalProperties = listOf("rawDescription", "rationale"),
                ),
            ),
        ),
        optionalProperties = listOf("bankDetected"),
    )

    private val systemPrompt: Content = content {
        text(
            """
            Você é um especialista em extratos bancários brasileiros (Nubank, Itaú, Inter, Bradesco, Santander, BB, Caixa, C6, Mercado Pago, PicPay, XP, BTG, Sicredi, Sicoob).
            Extraia TODAS as movimentações reais (entradas e saídas) e classifique com precisão para o app PoupaMais.

            REGRAS:
            1. Extraia apenas movimentações reais (compras, PIX, boletos, transferências, salários, assinaturas, tarifas).
            2. IGNORE linhas não-transacionais: "Saldo anterior", "Saldo final", "Saldo disponível", "Limite", cabeçalhos, totais e "Pagamento de fatura" interno duplicado.
            3. Valores: converta formato BR ("1.234,56" -> 1234.56). `amount` é SEMPRE positivo (> 0). Débito/saída/negativo = `EXPENSE`; crédito/entrada/positivo = `INCOME`.
            4. `title`: limpe códigos bancários ("PG *", "COMPRA DEB", "PIX ENV") deixando nome claro (ex: "Google One", "Claudinho Restaurante"). Mantenha `rawDescription` e `rationale` bem curtos (até 45 chars).
            5. Categorias:
               - HOUSING: aluguel, condomínio, luz, água, gás, internet, IPTU.
               - FOOD: supermercado, atacarejo, hortifrúti, açougue, padaria básica.
               - DELIVERY: restaurante, lanchonete, bar, café, iFood, Rappi, Zé Delivery.
               - TRANSPORT: Uber, 99, combustível, pedágio, estacionamento, ônibus/metrô, oficina.
               - HEALTH: farmácia, plano de saúde, consulta, exame, academia essencial.
               - EDUCATION: faculdade, escola, curso, livro didático.
               - SUBSCRIPTIONS: Google, YouTube, Netflix, Spotify, Prime, Apple/iCloud, Globoplay, softwares.
               - SHOPPING: roupas, eletrônicos, Mercado Livre, Shopee, Shein, Amazon, varejo.
               - LEISURE: cinema, ingresso, viagem, hotel, jogos (Steam/PSN/Xbox).
               - SALARY: salário/holerite.
               - FREELANCE: renda extra, serviços, reembolso, PIX de cliente.
               - INVESTMENTS: rendimento CDB/Tesouro/dividendo ou aporte.
               - OTHER: PIX genérico para pessoa física ou sem contexto.
            6. `necessity`:
               - `INCOME` se `type == "INCOME"`.
               - Se `EXPENSE`: `ESSENTIAL` (moradia, contas, mercado, saúde, transporte necessário, educação), `DESIRE` (restaurante/lazer moderado, assinatura útil), `FRIVOLOUS` (impulso, delivery frequente, café caro, Shopee/Shein, jogos, tarifas evitáveis).
            7. `confidence`: `LOW` para PIX/transferência para pessoa física sem descrição; `HIGH` para estabelecimentos claros.
            8. Datas: formato brasileiro dd/MM/yyyy. Se faltar ano/mês, use a referência informada no prompt.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = statementResponseSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val hydrogenModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (never MINIMAL)
        createModel(HYDROGEN_MODEL, ThinkingLevel.LOW)
    }

    private val flashLiteModel: GenerativeModel by lazy {
        createModel(FLASH_LITE_MODEL, ThinkingLevel.MINIMAL)
    }

    suspend fun analyzePayload(
        payload: StatementInputPayload,
        fallbackYearMonth: String = currentYearMonth(),
        onStageUpdate: (stageMessage: String, batchProgress: String?, progressFraction: Float?) -> Unit,
    ): StatementAnalysisResult {
        return when (payload) {
            is StatementInputPayload.TextBatches -> analyzeTextBatches(
                payload = payload,
                fallbackYearMonth = fallbackYearMonth,
                onStageUpdate = onStageUpdate,
            )

            is StatementInputPayload.PageImageBatches -> analyzePageImages(
                payload = payload,
                fallbackYearMonth = fallbackYearMonth,
                onStageUpdate = onStageUpdate,
            )

            is StatementInputPayload.PdfDocument -> {
                onStageUpdate("Lendo PDF e classificando despesas com IA…", null, null)
                val prompt = content {
                    inlineData(payload.bytes, "application/pdf")
                    text(
                        "Extraia e classifique todas as entradas e saídas deste extrato bancário em PDF ('${payload.fileName}'). " +
                            "Referência caso falte ano/mês: $fallbackYearMonth."
                    )
                }
                executeMultimodalAnalysis(prompt, fallbackYearMonth)
            }

            is StatementInputPayload.ImageDocument -> {
                onStageUpdate("Lendo imagem do extrato e classificando despesas…", null, null)
                val prompt = content {
                    inlineData(payload.jpegBytes, "image/jpeg")
                    text(
                        "Extraia e classifique todas as entradas e saídas visíveis neste print/foto de extrato ('${payload.fileName}'). " +
                            "Referência caso falte ano/mês: $fallbackYearMonth."
                    )
                }
                executeMultimodalAnalysis(prompt, fallbackYearMonth)
            }
        }
    }

    private suspend fun analyzeTextBatches(
        payload: StatementInputPayload.TextBatches,
        fallbackYearMonth: String,
        onStageUpdate: (stageMessage: String, batchProgress: String?, progressFraction: Float?) -> Unit,
    ): StatementAnalysisResult = coroutineScope {
        val totalBatches = payload.batches.size
        if (totalBatches == 1) {
            onStageUpdate("Classificando movimentações (${payload.formatLabel}) com IA…", null, null)
            return@coroutineScope analyzeSingleTextBatch(
                batchText = payload.batches.first(),
                formatLabel = payload.formatLabel,
                fileName = payload.fileName,
                headerPrefix = payload.headerPrefix,
                fallbackYearMonth = fallbackYearMonth,
                depth = 0,
            )
        }

        val completed = AtomicInteger(0)
        val semaphore = Semaphore(MAX_CONCURRENT_CHUNKS)
        onStageUpdate(
            "Classificando extrato (${payload.formatLabel}) em partes rápidas…",
            "0 de $totalBatches lotes",
            0.08f,
        )

        val outcomes = payload.batches.mapIndexed { index, batchText ->
            async {
                semaphore.withPermit {
                    currentCoroutineContext().ensureActive()
                    try {
                        val partial = analyzeSingleTextBatch(
                            batchText = batchText,
                            formatLabel = payload.formatLabel,
                            fileName = payload.fileName,
                            headerPrefix = payload.headerPrefix,
                            fallbackYearMonth = fallbackYearMonth,
                            depth = 0,
                        )
                        val done = completed.incrementAndGet()
                        onStageUpdate(
                            "Classificando movimentações (${payload.formatLabel})…",
                            "Lote $done de $totalBatches",
                            (done.toFloat() / totalBatches.toFloat()).coerceIn(0.1f, 0.98f),
                        )
                        ChunkOutcome(index = index, result = partial)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isFatalNonTransientError(e)) throw e
                        Log.w(TAG, "Text batch ${index + 1}/$totalBatches failed after retries", e)
                        val done = completed.incrementAndGet()
                        onStageUpdate(
                            "Classificando movimentações (${payload.formatLabel})…",
                            "Lote $done de $totalBatches",
                            (done.toFloat() / totalBatches.toFloat()).coerceIn(0.1f, 0.98f),
                        )
                        ChunkOutcome(index = index, error = e)
                    }
                }
            }
        }.awaitAll().sortedBy { it.index }

        combineChunkOutcomes(
            outcomes = outcomes,
            unitSingular = "lote",
            unitPlural = "lotes",
            extraWarning = null,
        )
    }

    /**
     * Analyzes a single CSV/OFX batch using fast flash-lite primary + hydrogen fallback.
     * If the response is truncated (MAX_TOKENS) and the batch can be split, automatically bisects
     * into two smaller halves so zero transactions are lost.
     */
    private suspend fun analyzeSingleTextBatch(
        batchText: String,
        formatLabel: String,
        fileName: String,
        headerPrefix: String,
        fallbackYearMonth: String,
        depth: Int,
    ): StatementAnalysisResult {
        val prompt = content {
            text(
                "Analise este trecho de extrato bancário ($formatLabel, arquivo '$fileName'). " +
                    "Referência caso falte ano/mês: $fallbackYearMonth.\n\n" +
                    batchText
            )
        }

        return try {
            // Structured CSV/OFX text is already clean: flash-lite with MINIMAL thinking is 3-5x faster
            // and far less prone to timeouts; hydrogen acts as automatic high-intelligence fallback.
            executeStructuredCall(
                prompt = prompt,
                fallbackYearMonth = fallbackYearMonth,
                primary = flashLiteModel,
                fallback = hydrogenModel,
                primaryTimeoutMs = TEXT_PRIMARY_TIMEOUT_MS,
                fallbackTimeoutMs = TEXT_FALLBACK_TIMEOUT_MS,
                allowSalvageOnTruncate = depth >= 1,
            )
        } catch (e: TruncatedResponseException) {
            val lines = batchText.lines().filter { it.isNotBlank() }
            val bodyLines = if (headerPrefix.isNotBlank() && lines.firstOrNull() == headerPrefix) {
                lines.drop(1)
            } else {
                lines
            }
            if (depth < 2 && bodyLines.size >= MIN_LINES_TO_BISECT) {
                Log.w(TAG, "Text batch truncated (${bodyLines.size} lines); bisecting automatically")
                val mid = bodyLines.size / 2
                val firstHalf = buildBatchText(headerPrefix, bodyLines.subList(0, mid))
                val secondHalf = buildBatchText(headerPrefix, bodyLines.subList(mid, bodyLines.size))
                val r1 = analyzeSingleTextBatch(firstHalf, formatLabel, fileName, headerPrefix, fallbackYearMonth, depth + 1)
                val r2 = analyzeSingleTextBatch(secondHalf, formatLabel, fileName, headerPrefix, fallbackYearMonth, depth + 1)
                return StatementAnalysisResult(
                    bankDetected = r1.bankDetected ?: r2.bankDetected,
                    drafts = r1.drafts + r2.drafts,
                    warningMessage = r1.warningMessage ?: r2.warningMessage,
                )
            }
            // Cannot bisect further — salvage everything complete from the partial stream
            val salvaged = StatementJsonParser.parse(e.partialJson, fallbackYearMonth)
            if (salvaged.drafts.isNotEmpty()) {
                salvaged.copy(
                    warningMessage = "Trecho muito denso foi importado parcialmente (${salvaged.drafts.size} itens recuperados)."
                )
            } else {
                throw IllegalStateException(
                    "Este trecho do extrato excedeu o limite de leitura. Tente exportar um período menor.",
                    e,
                )
            }
        }
    }

    private suspend fun analyzePageImages(
        payload: StatementInputPayload.PageImageBatches,
        fallbackYearMonth: String,
        onStageUpdate: (stageMessage: String, batchProgress: String?, progressFraction: Float?) -> Unit,
    ): StatementAnalysisResult = coroutineScope {
        val totalPages = payload.pagesJpegBytes.size
        val completed = AtomicInteger(0)
        val semaphore = Semaphore(MAX_CONCURRENT_CHUNKS)

        onStageUpdate(
            "Analisando páginas do PDF com IA…",
            "0 de $totalPages páginas",
            0.08f,
        )

        val outcomes = payload.pagesJpegBytes.mapIndexed { pageIndex, jpegBytes ->
            async {
                semaphore.withPermit {
                    currentCoroutineContext().ensureActive()
                    val pageNum = pageIndex + 1
                    val prompt = content {
                        inlineData(jpegBytes, "image/jpeg")
                        text(
                            "Extraia e classifique todas as entradas e saídas visíveis na página $pageNum de $totalPages " +
                                "deste extrato bancário ('${payload.fileName}'). " +
                                "Se a página contiver apenas capa, resumo ou rodapé sem movimentações, retorne transactions vazio []. " +
                                "Referência caso falte ano/mês: $fallbackYearMonth."
                        )
                    }
                    try {
                        val partial = executeMultimodalAnalysis(prompt, fallbackYearMonth)
                        val done = completed.incrementAndGet()
                        onStageUpdate(
                            "Analisando páginas do PDF com IA…",
                            "Página $done de $totalPages",
                            (done.toFloat() / totalPages.toFloat()).coerceIn(0.1f, 0.98f),
                        )
                        ChunkOutcome(
                            index = pageIndex,
                            result = partial,
                            wasTruncated = !partial.warningMessage.isNullOrBlank(),
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isFatalNonTransientError(e)) throw e
                        Log.w(TAG, "PDF page $pageNum/$totalPages failed after retries", e)
                        val done = completed.incrementAndGet()
                        onStageUpdate(
                            "Analisando páginas do PDF com IA…",
                            "Página $done de $totalPages",
                            (done.toFloat() / totalPages.toFloat()).coerceIn(0.1f, 0.98f),
                        )
                        ChunkOutcome(index = pageIndex, error = e)
                    }
                }
            }
        }.awaitAll().sortedBy { it.index }

        val pageCapNotice = if (payload.totalOriginalPages > totalPages) {
            "O PDF possui ${payload.totalOriginalPages} páginas; foram analisadas as primeiras $totalPages páginas para garantir rapidez."
        } else {
            null
        }

        combineChunkOutcomes(
            outcomes = outcomes,
            unitSingular = "página",
            unitPlural = "páginas",
            extraWarning = pageCapNotice,
        )
    }

    private suspend fun executeMultimodalAnalysis(
        prompt: Content,
        fallbackYearMonth: String,
    ): StatementAnalysisResult {
        return try {
            executeStructuredCall(
                prompt = prompt,
                fallbackYearMonth = fallbackYearMonth,
                primary = hydrogenModel,
                fallback = flashLiteModel,
                primaryTimeoutMs = MULTIMODAL_PRIMARY_TIMEOUT_MS,
                fallbackTimeoutMs = MULTIMODAL_FALLBACK_TIMEOUT_MS,
                allowSalvageOnTruncate = true,
            )
        } catch (e: TruncatedResponseException) {
            val salvaged = StatementJsonParser.parse(e.partialJson, fallbackYearMonth)
            if (salvaged.drafts.isNotEmpty()) {
                salvaged.copy(
                    warningMessage = "Extrato muito extenso em uma única página: ${salvaged.drafts.size} lançamentos foram recuperados."
                )
            } else {
                throw IllegalStateException(
                    "O documento contém lançamentos demais em uma única imagem. Tente enviar em CSV, OFX ou prints menores.",
                    e,
                )
            }
        }
    }

    private suspend fun executeStructuredCall(
        prompt: Content,
        fallbackYearMonth: String,
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        allowSalvageOnTruncate: Boolean,
    ): StatementAnalysisResult {
        val rawJson = runWithResilientFailover(
            primary = primary,
            fallback = fallback,
            primaryTimeoutMs = primaryTimeoutMs,
            fallbackTimeoutMs = fallbackTimeoutMs,
            allowSalvageOnTruncate = allowSalvageOnTruncate,
        ) { model ->
            val buffer = StringBuilder()
            try {
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
            } catch (e: ResponseStoppedException) {
                val partial = buffer.toString()
                if (partial.length > 40) {
                    throw TruncatedResponseException(partial, e)
                }
                throw e
            }
            val result = buffer.toString()
            if (result.isBlank()) {
                throw IOException("Empty streamed response from AI model")
            }
            result
        }

        val parsed = StatementJsonParser.parse(rawJson, fallbackYearMonth)
        return parsed
    }

    private suspend fun runWithResilientFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        allowSalvageOnTruncate: Boolean,
        block: suspend (GenerativeModel) -> String,
    ): String {
        var primaryTimedOut = false
        var bestPartialJson: String? = null

        // Attempt 1: Primary model
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            primaryTimedOut = true
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TruncatedResponseException) {
            bestPartialJson = e.partialJson
            if (!allowSalvageOnTruncate) throw e
            Log.w(TAG, "Primary model truncated stream (${e.partialJson.length} chars); trying fallback", e)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error (${e::class.simpleName}); failing over", e)
        }

        // Attempt 2: Fallback model
        try {
            return withTimeout(fallbackTimeoutMs) { block(fallback) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.e(TAG, "Fallback model timed out after ${fallbackTimeoutMs}ms", e)
            bestPartialJson?.let { throw TruncatedResponseException(it, e) }
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: TruncatedResponseException) {
            val chosen = if (e.partialJson.length >= (bestPartialJson?.length ?: 0)) {
                e.partialJson
            } else {
                bestPartialJson!!
            }
            throw TruncatedResponseException(chosen, e)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            // If we did NOT already burn a full primary timeout, do one quick retry on flash-lite
            // after a short pause to absorb momentary 503/network blips.
            if (!primaryTimedOut) {
                Log.w(TAG, "Fallback model hit fast transient error; retrying once after ${FAST_RETRY_DELAY_MS}ms", e)
                delay(FAST_RETRY_DELAY_MS)
                currentCoroutineContext().ensureActive()
                try {
                    return withTimeout(22_000L) { block(flashLiteModel) }
                } catch (retryErr: TruncatedResponseException) {
                    throw retryErr
                } catch (retryErr: CancellationException) {
                    throw retryErr
                } catch (retryErr: Exception) {
                    bestPartialJson?.let { throw TruncatedResponseException(it, retryErr) }
                    throw retryErr
                }
            }
            bestPartialJson?.let { throw TruncatedResponseException(it, e) }
            throw e
        }
    }

    private fun combineChunkOutcomes(
        outcomes: List<ChunkOutcome>,
        unitSingular: String,
        unitPlural: String,
        extraWarning: String?,
    ): StatementAnalysisResult {
        val succeeded = outcomes.mapNotNull { it.result }
        val failed = outcomes.filter { it.error != null }

        if (succeeded.isEmpty()) {
            val firstError = failed.firstOrNull()?.error
                ?: IllegalStateException("Não foi possível extrair lançamentos do extrato.")
            throw firstError
        }

        val bankDetected = succeeded.firstNotNullOfOrNull { it.bankDetected?.takeIf(String::isNotBlank) }
        val allDrafts = succeeded.flatMap { it.drafts }

        val warningParts = mutableListOf<String>()
        if (failed.isNotEmpty()) {
            val unit = if (failed.size == 1) unitSingular else unitPlural
            warningParts += "${failed.size} $unit não pôde ser lida, mas ${allDrafts.size} lançamentos foram extraídos."
        }
        if (!extraWarning.isNullOrBlank()) {
            warningParts += extraWarning
        }
        val childWarning = succeeded.firstNotNullOfOrNull { it.warningMessage?.takeIf(String::isNotBlank) }
        if (!childWarning.isNullOrBlank() && warningParts.isEmpty()) {
            warningParts += childWarning
        }

        return StatementAnalysisResult(
            bankDetected = bankDetected,
            drafts = allDrafts,
            warningMessage = warningParts.takeIf { it.isNotEmpty() }?.joinToString(" "),
        )
    }

    private fun buildBatchText(headerPrefix: String, lines: List<String>): String =
        if (headerPrefix.isNotBlank()) {
            "$headerPrefix\n${lines.joinToString("\n")}"
        } else {
            lines.joinToString("\n")
        }

    private fun isFatalNonTransientError(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
            return true
        }
        return false
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isFatalNonTransientError(e)) return false
        if (e is RequestTimeoutException ||
            e is QuotaExceededException ||
            e is ResponseStoppedException ||
            e is IOException ||
            e is JSONException
        ) {
            return true
        }
        if (e is ServerException || e is FirebaseAIException) {
            val message = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        val cause = e.cause
        if (cause is IOException) return true
        return false
    }
}

internal object StatementJsonParser {

    fun parse(
        rawJson: String,
        fallbackYearMonth: String,
    ): StatementAnalysisResult {
        val cleaned = stripMarkdownFences(rawJson)
        if (cleaned.isBlank()) {
            return StatementAnalysisResult(null, emptyList())
        }

        // Fast path: standard valid JSON
        val directRoot = runCatching { JSONObject(cleaned) }.getOrNull()
        if (directRoot != null) {
            return parseFromRoot(directRoot, fallbackYearMonth)
        }

        // Recovery path: salvage bankDetected and every complete {...} item from truncated JSON
        return salvageTruncatedJson(cleaned, fallbackYearMonth)
    }

    private fun parseFromRoot(
        root: JSONObject,
        fallbackYearMonth: String,
    ): StatementAnalysisResult {
        val bankDetected = root.optString("bankDetected", "").trim().takeIf {
            it.isNotEmpty() && !it.equals("null", ignoreCase = true)
        }
        val array = root.optJSONArray("transactions")
            ?: return StatementAnalysisResult(bankDetected, emptyList())

        val fallbackDay = currentDayOfMonth()
        val drafts = mutableListOf<ImportedTransactionDraft>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parseTransactionObject(obj, fallbackYearMonth, fallbackDay)?.let { drafts += it }
        }
        return StatementAnalysisResult(
            bankDetected = bankDetected,
            drafts = drafts,
        )
    }

    private fun salvageTruncatedJson(
        raw: String,
        fallbackYearMonth: String,
    ): StatementAnalysisResult {
        val bankMatch = Regex("\"bankDetected\"\\s*:\\s*\"([^\"]+)\"").find(raw)
        val bankDetected = bankMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf {
            it.isNotEmpty() && !it.equals("null", ignoreCase = true)
        }

        val txKeyIdx = raw.indexOf("\"transactions\"")
        val arrayStart = if (txKeyIdx >= 0) raw.indexOf('[', txKeyIdx) else raw.indexOf('[')
        if (arrayStart < 0) {
            throw JSONException("Could not locate transactions array in AI JSON response")
        }

        val fallbackDay = currentDayOfMonth()
        val drafts = mutableListOf<ImportedTransactionDraft>()
        var i = arrayStart + 1
        val len = raw.length

        while (i < len) {
            val objStart = raw.indexOf('{', i)
            if (objStart < 0) break
            val objEnd = findMatchingObjectEnd(raw, objStart)
            if (objEnd < 0) break // Incomplete trailing object — stop cleanly

            val snippet = raw.substring(objStart, objEnd + 1)
            val parsedObj = runCatching { JSONObject(snippet) }.getOrNull()
            if (parsedObj != null) {
                parseTransactionObject(parsedObj, fallbackYearMonth, fallbackDay)?.let { drafts += it }
            }
            i = objEnd + 1
        }

        return StatementAnalysisResult(
            bankDetected = bankDetected,
            drafts = drafts,
        )
    }

    private fun findMatchingObjectEnd(text: String, startBrace: Int): Int {
        var depth = 0
        var inString = false
        var escaped = false
        for (idx in startBrace until text.length) {
            val ch = text[idx]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return idx
                    }
                }
            }
        }
        return -1
    }

    private fun parseTransactionObject(
        obj: JSONObject,
        fallbackYearMonth: String,
        fallbackDay: Int,
    ): ImportedTransactionDraft? {
        val signedAmount = parseFlexibleAmount(obj.opt("amount")) ?: return null
        val positiveAmount = abs(signedAmount)
        if (!positiveAmount.isFinite() || positiveAmount <= 0.0) return null

        val rawTitle = obj.optString("title", "").trim()
        val rawDesc = obj.optString("rawDescription", "").trim()
        val cleanTitle = (rawTitle.ifBlank { rawDesc }).take(120)
        if (cleanTitle.isBlank()) return null

        val rawType = obj.optString("type", "").trim()
        val type = when {
            rawType.isNotEmpty() -> TransactionType.fromRaw(rawType)
            signedAmount < 0.0 -> TransactionType.EXPENSE
            else -> TransactionType.EXPENSE
        }

        val category = TransactionCategory.fromRaw(obj.optString("category", "OTHER"))
        val rawNecessity = SpendingNecessity.fromRaw(obj.optString("necessity", "ESSENTIAL"))
        val resolvedNecessity = when {
            type == TransactionType.INCOME -> SpendingNecessity.INCOME
            rawNecessity == SpendingNecessity.INCOME -> category.defaultNecessity.let {
                if (it == SpendingNecessity.INCOME) SpendingNecessity.DESIRE else it
            }
            else -> rawNecessity
        }

        val validYm = normalizeYearMonth(obj.optString("yearMonth", fallbackYearMonth), fallbackYearMonth)
        val validDay = parseFlexibleDay(obj.opt("dayOfMonth"), fallbackDay)
        val confidence = ImportConfidence.fromRaw(obj.optString("confidence", "MEDIUM"))
        val rationale = obj.optString("rationale", "").trim().take(120)

        return ImportedTransactionDraft(
            draftId = "draft_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            title = cleanTitle,
            rawDescription = rawDesc.ifBlank { cleanTitle }.take(220),
            amount = positiveAmount.coerceAtMost(10_000_000.0),
            type = type,
            category = category,
            necessity = resolvedNecessity,
            yearMonth = validYm,
            dayOfMonth = validDay,
            confidence = confidence,
            rationale = rationale.ifBlank { category.labelPt },
            isPotentialDuplicate = false,
            isSelected = true,
        )
    }

    internal fun parseFlexibleAmount(raw: Any?): Double? {
        when (raw) {
            is Number -> return raw.toDouble().takeIf { it.isFinite() }
            is String -> {
                val cleaned = raw
                    .replace("R$", "", ignoreCase = true)
                    .replace("BRL", "", ignoreCase = true)
                    .replace("\u00A0", "")
                    .replace(" ", "")
                    .trim()
                if (cleaned.isEmpty()) return null

                val hasComma = cleaned.contains(',')
                val hasDot = cleaned.contains('.')
                val normalized = when {
                    hasComma && hasDot -> {
                        if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                            cleaned.replace(".", "").replace(",", ".")
                        } else {
                            cleaned.replace(",", "")
                        }
                    }
                    hasComma -> cleaned.replace(",", ".")
                    else -> cleaned
                }
                return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
            }
            else -> return null
        }
    }

    internal fun normalizeYearMonth(raw: String?, fallback: String): String {
        val trimmed = raw.orEmpty().trim()
        if (YEAR_MONTH_REGEX.matches(trimmed)) return trimmed

        YEAR_MONTH_DAY_REGEX.matchEntire(trimmed)?.let { m ->
            return "${m.groupValues[1]}-${m.groupValues[2]}"
        }
        MONTH_YEAR_SLASH_REGEX.matchEntire(trimmed)?.let { m ->
            val month = m.groupValues[1].padStart(2, '0')
            return "${m.groupValues[2]}-$month"
        }
        DAY_MONTH_YEAR_SLASH_REGEX.matchEntire(trimmed)?.let { m ->
            val month = m.groupValues[1].padStart(2, '0')
            return "${m.groupValues[2]}-$month"
        }
        return fallback
    }

    private fun parseFlexibleDay(raw: Any?, fallbackDay: Int): Int {
        val parsed = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }
        return (parsed ?: fallbackDay).coerceIn(1, 31)
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutStart = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutStart.trimEnd().removeSuffix("```").trim()
    }
}
