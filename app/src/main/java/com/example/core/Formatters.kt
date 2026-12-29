package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val ptBr = Locale.forLanguageTag("pt-BR")

    fun formatBrlFromCents(cents: Long, showSymbol: Boolean = true): String {
        val formatter = NumberFormat.getCurrencyInstance(ptBr)
        val value = cents / 100.0
        val formatted = formatter.format(value)
        return if (showSymbol) formatted else formatted.replace("R$", "").trim()
    }

    fun formatPercent(basisPoints: Int): String {
        val pct = basisPoints / 100.0
        return String.format(ptBr, "%.2f%%", pct)
    }

    fun formatDateTime(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", ptBr)
        return fmt.format(Date(epochMillis))
    }

    fun formatShortDateTime(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd/MM · HH:mm", ptBr)
        return fmt.format(Date(epochMillis))
    }

    fun formatTime(epochMillis: Long): String {
        val fmt = SimpleDateFormat("HH:mm", ptBr)
        return fmt.format(Date(epochMillis))
    }

    fun formatDayHeader(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd 'de' MMMM", ptBr)
        return fmt.format(Date(epochMillis))
    }

    fun computeNetCents(grossCents: Long, feeBps: Int): Long {
        if (feeBps <= 0) return grossCents
        val fee = Math.round(grossCents * (feeBps / 10_000.0))
        return (grossCents - fee).coerceAtLeast(0L)
    }

    fun computeFeeCents(grossCents: Long, feeBps: Int): Long {
        return abs(grossCents - computeNetCents(grossCents, feeBps))
    }

    fun parsePercentToBps(input: String): Int? {
        val normalized = input.trim().replace(",", ".").replace("%", "")
        val value = normalized.toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 50.0) return null
        return Math.round(value * 100.0).toInt()
    }

    fun isSameDay(a: Long, b: Long): Boolean {
        val fmt = SimpleDateFormat("yyyyMMdd", ptBr)
        return fmt.format(Date(a)) == fmt.format(Date(b))
    }
}
