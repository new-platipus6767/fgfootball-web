package com.example.ui.components

import com.example.data.model.MatchEvent
import com.example.data.model.MatchState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val esLocale = Locale("es", "ES")

    private val topLabelFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, d MMM, HH:mm", esLocale)
    }
    private val fullDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEEE d 'de' MMMM · HH:mm", esLocale)
    }
    private val ymdParseFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
    }
    private val shortDayFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE d MMM", esLocale)
    }
    private val relDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM yyyy", esLocale)
    }

    fun formatMatchTopLabel(ev: MatchEvent): String {
        if (ev.state == MatchState.LIVE) {
            return if (ev.clock.isNotBlank()) "EN DIRECTO · ${ev.clock}" else "EN DIRECTO"
        }
        if (ev.epochMs <= 0L) return ev.statusDetail.uppercase(esLocale)
        return topLabelFmt.get()!!.format(Date(ev.epochMs)).uppercase(esLocale).replace(".", "")
    }

    fun formatFullDate(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return fullDateFmt.get()!!.format(Date(epochMs)).replaceFirstChar { it.uppercase(esLocale) }
    }

    fun formatShortDay(ymd: String): String {
        val parsed = runCatching { ymdParseFmt.get()!!.parse(ymd) }.getOrNull() ?: return ymd
        return shortDayFmt.get()!!.format(parsed).replace(".", "")
    }

    fun formatRelativeDate(iso: String): String {
        if (iso.isBlank()) return ""
        val epoch = com.example.data.remote.EspnService.parseEpoch(iso)
        if (epoch <= 0L) return iso.take(10)
        return relDateFmt.get()!!.format(Date(epoch))
    }

    fun formatNumber(value: Number?): String = value?.toString() ?: "—"

    fun formatDecimal(value: Double?): String =
        if (value == null) "—" else String.format(esLocale, "%.2f", value)
}
