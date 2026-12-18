package com.example.ai

import com.example.data.SpendingNecessity
import com.example.data.TransactionCategory
import com.example.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StatementAnalyzerResilienceTest {

    @Test
    fun parse_salvagesCompleteTransactionsFromTruncatedJson() {
        val truncatedJson = """
            {
              "bankDetected": "Nubank",
              "transactions": [
                {
                  "title": "Google One",
                  "rawDescription": "PG *GOOGLE STORAGE",
                  "amount": 9.99,
                  "type": "EXPENSE",
                  "category": "SUBSCRIPTIONS",
                  "necessity": "DESIRE",
                  "yearMonth": "2026-12",
                  "dayOfMonth": 5,
                  "confidence": "HIGH",
                  "rationale": "Assinatura de nuvem"
                },
                {
                  "title": "Claudinho Restaurante",
                  "amount": "R$ 68,50",
                  "type": "EXPENSE",
                  "category": "DELIVERY",
                  "necessity": "DESIRE",
                  "yearMonth": "12/2026",
                  "dayOfMonth": "11",
                  "confidence": "HIGH"
                },
                {
                  "title": "Item Cortado No Meio",
                  "amount": 120.0
        """.trimIndent()

        val result = StatementJsonParser.parse(truncatedJson, fallbackYearMonth = "2026-12")

        assertEquals("Nubank", result.bankDetected)
        assertEquals(2, result.drafts.size)

        val first = result.drafts[0]
        assertEquals("Google One", first.title)
        assertEquals(9.99, first.amount, 0.001)
        assertEquals(TransactionCategory.SUBSCRIPTIONS, first.category)
        assertEquals(SpendingNecessity.DESIRE, first.necessity)

        val second = result.drafts[1]
        assertEquals("Claudinho Restaurante", second.title)
        assertEquals(68.50, second.amount, 0.001)
        assertEquals("2026-12", second.yearMonth)
        assertEquals(11, second.dayOfMonth)
        assertEquals(TransactionCategory.DELIVERY, second.category)
    }

    @Test
    fun parse_handlesNegativeAmountsAndMarkdownFences() {
        val fencedJson = """
            ```json
            {
              "bankDetected": "Itaú",
              "transactions": [
                {
                  "title": "Supermercado Assaí",
                  "amount": -342.80,
                  "type": "EXPENSE",
                  "category": "FOOD",
                  "necessity": "ESSENTIAL",
                  "yearMonth": "2026-12-03",
                  "dayOfMonth": 3,
                  "confidence": "HIGH"
                },
                {
                  "title": "Salário Empresa",
                  "amount": "5.200,00",
                  "type": "INCOME",
                  "category": "SALARY",
                  "necessity": "ESSENTIAL",
                  "yearMonth": "01/12/2026",
                  "dayOfMonth": 1,
                  "confidence": "HIGH"
                }
              ]
            }
            ```
        """.trimIndent()

        val result = StatementJsonParser.parse(fencedJson, fallbackYearMonth = "2026-11")

        assertEquals("Itaú", result.bankDetected)
        assertEquals(2, result.drafts.size)
        assertEquals(342.80, result.drafts[0].amount, 0.001)
        assertEquals("2026-12", result.drafts[0].yearMonth)
        assertEquals(TransactionType.EXPENSE, result.drafts[0].type)

        assertEquals(5200.0, result.drafts[1].amount, 0.001)
        assertEquals(TransactionType.INCOME, result.drafts[1].type)
        assertEquals(SpendingNecessity.INCOME, result.drafts[1].necessity)
        assertEquals("2026-12", result.drafts[1].yearMonth)
    }

    @Test
    fun splitCsvIntoBatches_filtersNoiseBalanceLinesAndUsesSmallChunks() {
        val sb = StringBuilder()
        sb.appendLine("Data;Descricao;Valor")
        sb.appendLine("01/12/2026;SALDO ANTERIOR;1500,00")
        sb.appendLine(";;;;")
        for (day in 1..45) {
            sb.appendLine("${(day % 28) + 1}/12/2026;COMPRA LOJA $day;-${10 + day},90")
        }
        sb.appendLine("31/12/2026;SALDO FINAL;800,00")

        val (header, batches) = StatementFilePreprocessor.splitCsvIntoBatches(sb.toString())

        assertEquals("Data;Descricao;Valor", header)
        assertEquals(3, batches.size) // 45 data lines -> 20 + 20 + 5
        batches.forEach { batch ->
            assertFalse(batch.contains("SALDO ANTERIOR"))
            assertFalse(batch.contains("SALDO FINAL"))
            assertTrue(batch.startsWith("Data;Descricao;Valor"))
        }
    }
}
