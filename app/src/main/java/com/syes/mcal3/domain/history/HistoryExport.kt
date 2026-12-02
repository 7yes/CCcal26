package com.syes.mcal3.domain.history

import com.syes.mcal3.domain.calc.NumberFormatter
import com.syes.mcal3.domain.calc.NumberStyle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Turns history into text for sharing or a CSV file for spreadsheets. */
object HistoryExport {
    private val CSV_TIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    fun text(
        title: String,
        entries: List<HistoryEntry>,
        style: NumberStyle,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", locale)
        return buildString {
            append(title)
            entries.forEach { e ->
                append("\n\n")
                append(NumberFormatter.displayExpression(e.expression, style))
                append(" = ")
                append(NumberFormatter.displayRaw(e.result, style))
                append("\n")
                append(time.format(Instant.ofEpochMilli(e.timestamp).atZone(zone)))
                if (e.pinned) append(" ★")
                if (e.note.isNotBlank()) append(" · ").append(e.note.trim())
            }
        }
    }

    /** RFC 4180 CSV with machine-readable numbers ("." decimal point, no grouping). */
    fun csv(entries: List<HistoryEntry>, zone: ZoneId = ZoneId.systemDefault()): String = buildString {
        append("timestamp,expression,result,pinned,note\r\n")
        entries.forEach { e ->
            append(CSV_TIME.format(Instant.ofEpochMilli(e.timestamp).atZone(zone).withNano(0).toLocalDateTime()))
            append(',').append(field(e.expression))
            append(',').append(e.result) // always a plain number such as -12.5
            append(',').append(e.pinned)
            append(',').append(field(e.note))
            append("\r\n")
        }
    }

    private fun field(value: String): String {
        // Leading "=", "+", "-", "@" would be run as formulas by spreadsheet apps.
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }
}
