package com.paisa.finance.core.export

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import java.io.File

/**
 * Pure Kotlin RFC-4180 CSV exporter + native Android PdfDocument report exporter.
 * Requires zero third-party PDF dependencies.
 */
object ReportExporter {

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else escaped
    }

    fun exportTransactionsCsv(
        context: Context,
        transactions: List<TransactionEntity>,
        accountsById: Map<String, AccountEntity>,
        categoriesById: Map<String, CategoryEntity>,
        currencyCode: String
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "paisa_transactions_${System.currentTimeMillis()}.csv")
        file.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.appendLine("ID,Date,Type,Category,Account,ToAccount,Amount(${currencyCode}),AmountPaise,Description,Notes")
            transactions.forEach { tx ->
                val catName = categoriesById[tx.categoryId]?.name ?: tx.categoryId
                val accName = accountsById[tx.accountId]?.name ?: tx.accountId
                val toAccName = tx.transferToAccountId?.let { accountsById[it]?.name ?: it }.orEmpty()
                val amountPlain = CurrencyFormatter.paiseToEditableString(tx.amountPaise)
                val row = listOf(
                    tx.id,
                    DateUtils.formatFullDate(tx.dateMillis),
                    tx.type.name,
                    catName,
                    accName,
                    toAccName,
                    amountPlain,
                    tx.amountPaise.toString(),
                    tx.description,
                    tx.notes.orEmpty()
                ).joinToString(",") { escapeCsv(it) }
                writer.appendLine(row)
            }
        }
        return file
    }

    fun exportFinancialPdf(
        context: Context,
        title: String,
        periodLabel: String,
        totalIncomePaise: Long,
        totalExpensePaise: Long,
        categoryTotals: List<Pair<String, Long>>,
        transactions: List<TransactionEntity>,
        accountsById: Map<String, AccountEntity>,
        categoriesById: Map<String, CategoryEntity>,
        currencyCode: String
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint().apply { textSize = 20f; isFakeBoldText = true; color = 0xFF0F5A3E.toInt() }
        val headingPaint = Paint().apply { textSize = 13f; isFakeBoldText = true; color = 0xFF102019.toInt() }
        val bodyPaint = Paint().apply { textSize = 10.5f; color = 0xFF2B3A33.toInt() }
        val mutedPaint = Paint().apply { textSize = 9.5f; color = 0xFF6B7C74.toInt() }
        val linePaint = Paint().apply { color = 0xFFD2E0D8.toInt(); strokeWidth = 1f }

        var y = 48f
        canvas.drawText("PAISA — $title", 40f, y, titlePaint)
        y += 18f
        canvas.drawText("Period: $periodLabel  |  Generated: ${DateUtils.formatFullDate(System.currentTimeMillis())}", 40f, y, mutedPaint)
        y += 14f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 24f

        canvas.drawText("Summary", 40f, y, headingPaint)
        y += 18f
        canvas.drawText("Total Income:   ${CurrencyFormatter.format(totalIncomePaise, currencyCode)}", 40f, y, bodyPaint)
        y += 15f
        canvas.drawText("Total Expenses: ${CurrencyFormatter.format(totalExpensePaise, currencyCode)}", 40f, y, bodyPaint)
        y += 15f
        canvas.drawText("Net Cashflow:   ${CurrencyFormatter.format(totalIncomePaise - totalExpensePaise, currencyCode, includeSign = true)}", 40f, y, bodyPaint)
        y += 26f

        if (categoryTotals.isNotEmpty()) {
            canvas.drawText("Expense Distribution", 40f, y, headingPaint)
            y += 16f
            categoryTotals.take(12).forEach { (cat, amt) ->
                canvas.drawText(cat.take(28), 48f, y, bodyPaint)
                canvas.drawText(CurrencyFormatter.format(amt, currencyCode), 380f, y, bodyPaint)
                y += 14f
            }
            y += 16f
        }

        canvas.drawText("Transactions (${transactions.size})", 40f, y, headingPaint)
        y += 16f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 14f

        transactions.forEach { tx ->
            if (y > pageHeight - 54f) {
                doc.finishPage(page)
                pageNum += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            val dateStr = DateUtils.formatShortDate(tx.dateMillis)
            val cat = categoriesById[tx.categoryId]?.name ?: "-"
            val acc = accountsById[tx.accountId]?.name ?: "-"
            val label = "${tx.description.ifBlank { cat }.take(26)} ($acc)"
            val amt = CurrencyFormatter.format(tx.amountPaise, currencyCode)
            canvas.drawText(dateStr, 40f, y, mutedPaint)
            canvas.drawText(label, 96f, y, bodyPaint)
            canvas.drawText(tx.type.name, 360f, y, mutedPaint)
            canvas.drawText(amt, 435f, y, bodyPaint)
            y += 14f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "paisa_report_${System.currentTimeMillis()}.pdf")
        outFile.outputStream().use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}
