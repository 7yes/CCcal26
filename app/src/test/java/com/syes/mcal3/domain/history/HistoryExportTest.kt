package com.syes.mcal3.domain.history

import com.syes.mcal3.domain.calc.NumberStyle
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale

class HistoryExportTest {
    private val utc = ZoneOffset.UTC
    private val t = LocalDateTime.of(2026, 12, 2, 13, 5, 9).toInstant(utc).toEpochMilli()

    private val entries = listOf(
        HistoryEntry(1, 0, "1234.5×2", "2469", t, pinned = true, note = "Rent, \"March\""),
        HistoryEntry(2, 0, "−5+1", "-4", t - 60_000),
    )

    @Test fun csvIsMachineReadableAndQuoted() {
        val csv = HistoryExport.csv(entries, utc)
        assertEquals(
            "timestamp,expression,result,pinned,note\r\n" +
                "2026-12-02T13:05:09,1234.5×2,2469,true,\"Rent, \"\"March\"\"\"\r\n" +
                "2026-12-02T13:04:09,−5+1,-4,false,\r\n",
            csv,
        )
    }

    @Test fun csvNeutralisesSpreadsheetFormulas() {
        val csv = HistoryExport.csv(listOf(HistoryEntry(1, 0, "1+1", "2", t, note = "=HYPERLINK(\"x\")")), utc)
        assertEquals(true, csv.contains(",\"'=HYPERLINK(\"\"x\"\")\"\r\n"))
    }

    @Test fun textUsesDisplayStyle() {
        val text = HistoryExport.text("Groceries", entries, NumberStyle(',', '.'), utc, Locale.US)
        assertEquals(
            "Groceries\n\n" +
                "1234,5×2 = 2.469\n2026-12-02 13:05 ★ · Rent, \"March\"\n\n" +
                "−5+1 = −4\n2026-12-02 13:04",
            text,
        )
    }
}
