package com.silentbreath.app.util

import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

object Formatters {

    fun formatInt(value: Int): String =
        NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

    fun formatDecimal(value: Double, maxFractionDigits: Int = 1): String {
        val fmt = NumberFormat.getNumberInstance(Locale.getDefault())
        fmt.minimumFractionDigits = maxFractionDigits
        fmt.maximumFractionDigits = maxFractionDigits
        return fmt.format(value)
    }

    fun formatDurationTenths(tenths: Int): String {
        val safe = tenths.coerceAtLeast(0)
        return if (safe % 10 == 0) {
            formatInt(safe / 10)
        } else {
            formatDecimal(safe / 10.0, 1)
        }
    }

    fun formatDate(epochMillis: Long): String =
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(epochMillis))

    fun formatTimerMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.getDefault(), "%d:%02d", mins, secs)
    }
}
