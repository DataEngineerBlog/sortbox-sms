package com.sortbox.sms.core.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale

object Formatters {

    fun normalizePhoneKey(rawAddress: String): String {
        val trimmed = rawAddress.trim()
        if (trimmed.isEmpty()) return "unknown"
        // Alphanumeric sender IDs (e.g. VK-HDFCBK, AX-AMZNIN-P)
        if (trimmed.any { it.isLetter() }) {
            return stripDltPrefixSuffix(trimmed.uppercase(Locale.US))
        }
        val digits = trimmed.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits.ifEmpty { trimmed }
    }

    fun stripDltPrefixSuffix(senderId: String): String {
        var core = senderId.trim().uppercase(Locale.US)
        // Strip leading 2-letter operator/circle prefix like VK-, AX-, JM-, AD-, BP-
        val prefixMatch = Regex("^[A-Z]{2}[-_](.+)$").find(core)
        if (prefixMatch != null) {
            core = prefixMatch.groupValues[1]
        }
        // Strip trailing DLT category suffix -P, -S, -T, -G
        val suffixMatch = Regex("^(.+)[-_][PSTG]$").find(core)
        if (suffixMatch != null) {
            core = suffixMatch.groupValues[1]
        }
        return core.trim()
    }

    fun extractDltSuffix(senderId: String): Char? {
        val upper = senderId.trim().uppercase(Locale.US)
        return Regex("^[A-Z]{2}[-_][A-Z0-9]{3,12}[-_]([PSTG])$")
            .find(upper)
            ?.groupValues
            ?.getOrNull(1)
            ?.firstOrNull()
    }

    fun displaySenderName(address: String, contactName: String?): String {
        if (!contactName.isNullOrBlank()) return contactName
        val trimmed = address.trim()
        return if (trimmed.any { it.isLetter() }) {
            stripDltPrefixSuffix(trimmed)
        } else {
            trimmed
        }
    }

    fun senderInitials(displayName: String): String {
        val clean = displayName.trim().filter { it.isLetterOrDigit() || it.isWhitespace() }
        if (clean.isEmpty()) return "#"
        val parts = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.first().length >= 2 -> parts.first().take(2).uppercase(Locale.US)
            else -> parts.first().first().uppercaseChar().toString()
        }
    }

    fun formatListTimestamp(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return ""
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }

        return when {
            isSameDay(cal, now) -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMillis))
            isYesterday(cal, now) -> "Yesterday"
            nowMillis - timestampMillis < 6L * 24 * 60 * 60 * 1000 ->
                SimpleDateFormat("EEE", Locale.getDefault()).format(Date(timestampMillis))
            cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
                SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestampMillis))
            else -> SimpleDateFormat("d MMM yy", Locale.getDefault()).format(Date(timestampMillis))
        }
    }

    fun formatTimeOnly(timestampMillis: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMillis))

    fun formatDayHeader(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when {
            isSameDay(cal, now) -> "Today"
            isYesterday(cal, now) -> "Yesterday"
            cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
                SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date(timestampMillis))
            else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(timestampMillis))
        }
    }

    fun formatFullDateTime(timestampMillis: Long): String =
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(timestampMillis))

    fun formatShortDate(timestampMillis: Long): String =
        SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestampMillis))

    fun formatMonthYear(timestampMillis: Long): String =
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(timestampMillis))

    fun formatMonthChipLabel(yearMonth: String): String {
        return try {
            val sdfIn = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = sdfIn.parse(yearMonth) ?: return yearMonth
            SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(date)
        } catch (_: Exception) {
            yearMonth
        }
    }

    fun formatDueCountdown(dueAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val startToday = startOfTodayMillis(nowMillis)
        val startDue = startOfTodayMillis(dueAtMillis)
        val days = ((startDue - startToday) / (24L * 3600_000L)).toInt()
        return when {
            days < 0 -> if (days == -1) "Yesterday" else "${-days}d ago"
            days == 0 -> "Today"
            days == 1 -> "Tomorrow"
            days <= 30 -> "In $days days"
            else -> formatShortDate(dueAtMillis)
        }
    }

    fun formatPhoneDisplay(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.any { it.isLetter() }) return trimmed
        return if (trimmed.startsWith("+91") && trimmed.length == 13 && trimmed.drop(1).all { it.isDigit() }) {
            "+91 ${trimmed.substring(3, 8)} ${trimmed.substring(8)}"
        } else {
            trimmed
        }
    }

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun formatCurrency(amount: Double, currencyCode: String = "INR"): String {
        return try {
            val locale = if (currencyCode.equals("INR", ignoreCase = true)) {
                Locale.Builder().setLanguage("en").setRegion("IN").build()
            } else {
                Locale.getDefault()
            }
            val nf = NumberFormat.getCurrencyInstance(locale)
            nf.currency = Currency.getInstance(currencyCode.uppercase(Locale.US))
            nf.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            nf.format(amount)
        } catch (_: Exception) {
            val symbol = currencySymbol(currencyCode)
            if (amount % 1.0 == 0.0) "$symbol${amount.toLong()}"
            else "$symbol${String.format(Locale.US, "%.2f", amount)}"
        }
    }

    fun currencySymbol(code: String): String = when (code.uppercase(Locale.US)) {
        "INR" -> "₹"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "AED" -> "AED "
        "SGD" -> "S$"
        else -> "$code "
    }

    fun yearMonthKey(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun isYesterday(cal: Calendar, now: Calendar): Boolean {
        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return isSameDay(cal, yesterday)
    }
}
