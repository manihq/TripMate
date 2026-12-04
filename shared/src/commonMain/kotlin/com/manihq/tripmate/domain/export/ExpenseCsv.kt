package com.manihq.tripmate.domain.export

import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.Trip

/** A CSV document ready to be written to a file and shared by the platform. */
data class CsvExport(val fileName: String, val mimeType: String, val content: String)

/**
 * Builds an RFC 4180 CSV of a trip's expenses. Amounts are plain decimals (no symbols or grouping) so the
 * file opens correctly in Excel, Numbers and Google Sheets.
 */
object ExpenseCsvBuilder {
    private val header = listOf("Date", "Title", "Category", "Amount", "Currency", "Paid by", "Split between", "Notes")

    fun build(trip: Trip, expenses: List<Expense>): CsvExport {
        val rows = expenses.sortedWith(compareBy({ it.date }, { it.createdAt })).map { expense ->
            listOf(
                expense.date.toString(),
                expense.title,
                expense.category.label,
                plainAmount(expense.amount.minor, expense.amount.currency.decimals),
                expense.currency.code,
                expense.paidBy,
                expense.splitBetween.ifEmpty { trip.travelers }.joinToString("; "),
                expense.notes,
            )
        }
        val content = (listOf(header) + rows).joinToString(separator = "\r\n", postfix = "\r\n") { row -> row.joinToString(",") { escape(it) } }
        return CsvExport(fileName = "${slug(trip.title)}-expenses.csv", mimeType = "text/csv", content = content)
    }

    /** Quotes a field if it contains a comma, quote or line break; doubles embedded quotes. */
    fun escape(field: String): String {
        // Neutralise spreadsheet formula injection for fields that start with =, +, - or @.
        val safe = if (field.firstOrNull() in setOf('=', '+', '-', '@')) "'$field" else field
        val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private fun plainAmount(minor: Long, decimals: Int): String {
        if (decimals == 0) return minor.toString()
        var divisor = 1L
        repeat(decimals) { divisor *= 10 }
        val sign = if (minor < 0) "-" else ""
        val absolute = kotlin.math.abs(minor)
        return "$sign${absolute / divisor}.${(absolute % divisor).toString().padStart(decimals, '0')}"
    }

    private fun slug(title: String): String =
        title.lowercase().map { if (it.isLetterOrDigit()) it else '-' }.joinToString("").split('-').filter { it.isNotEmpty() }.joinToString("-").ifEmpty { "trip" }
}
