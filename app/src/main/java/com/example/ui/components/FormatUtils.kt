package com.example.ui.components

import com.example.data.model.MatchEvent
import com.example.data.model.MatchState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val esLocale = Locale("es", "ES")

    fun formatMatchTopLabel(ev: MatchEvent): String {
        if (ev.state == MatchState.LIVE) {
            return if (ev.clock.isNotBlank()) "EN DIRECTO · ${ev.clock}" else "EN DIRECTO"
        }
        if (ev.epochMs <= 0L) return ev.statusDetail.uppercase(esLocale)
        val sdf = SimpleDateFormat("EEE, d MMM, HH:mm", esLocale)
        return sdf.format(Date(ev.epochMs)).uppercase(esLocale).replace(".", "")
    }

    fun formatFullDate(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val sdf = SimpleDateFormat("EEEE d 'de' MMMM · HH:mm", esLocale)
        return sdf.format(Date(epochMs)).replaceFirstChar { it.uppercase(esLocale) }
    }

    fun formatShortDay(ymd: String): String {
        val parsed = runCatching { SimpleDateFormat("yyyyMMdd", Locale.US).parse(ymd) }.getOrNull() ?: return ymd
        return SimpleDateFormat("EEE d MMM", esLocale).format(parsed).replace(".", "")
    }

    fun formatRelativeDate(iso: String): String {
        if (iso.isBlank()) return ""
        val epoch = com.example.data.remote.EspnService.parseEpoch(iso)
        if (epoch <= 0L) return iso.take(10)
        return SimpleDateFormat("d MMM yyyy", esLocale).format(Date(epoch))
    }

    fun formatNumber(value: Number?): String = value?.toString() ?: "—"

    fun formatDecimal(value: Double?): String =
        if (value == null) "—" else String.format(esLocale, "%.2f", value)
}
