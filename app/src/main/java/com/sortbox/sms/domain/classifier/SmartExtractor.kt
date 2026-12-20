package com.sortbox.sms.domain.classifier

import com.sortbox.sms.core.model.ParsedOffer
import com.sortbox.sms.core.model.ParsedOtp
import com.sortbox.sms.core.model.ParsedReminder
import com.sortbox.sms.core.model.ParsedTransaction
import com.sortbox.sms.core.model.PaymentInstrument
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.model.SmartExtractionResult
import com.sortbox.sms.core.model.TransactionKind
import com.sortbox.sms.core.util.Formatters
import java.util.Calendar
import java.util.Locale

/**
 * Extracts structured smart insights entirely on-device:
 * OTP codes, Financial Transactions, Bills/Due Dates, Travel PNRs, Events, and Promo Coupons.
 */
object SmartExtractor {

    private val otpContextRegex = Regex(
        """\b(otp|one[- ]time[- ]password|verification code|security code|login code|auth(?:entication)? code|passcode|secret code|2fa|code to verify|verify your)\b""",
        RegexOption.IGNORE_CASE
    )
    private val otpNearCodeRegex = Regex(
        """(?i)(?:otp|code|pin|passcode)\s*(?:is|:|-|for\s+[^0-9]{1,28}\s+is)?\s*[:\-]?\s*(\d{4,8})\b"""
    )
    private val codeBeforeOtpRegex = Regex(
        """(?i)\b(\d{4,8})\s+(?:is\s+your|is\s+the)\s+(?:otp|one[- ]time|verification|security|login|secret|auth)?\s*code"""
    )
    private val genericOtpDigitsRegex = Regex("""\b(\d{4,8})\b""")
    private val expiryHintRegex = Regex(
        """(?i)valid\s+(?:for|till|until)\s+(\d+\s*(?:min(?:ute)?s?|sec(?:ond)?s?|hr?s?|hours?)|\d{1,2}:\d{2}\s*(?:am|pm)?)"""
    )

    private val amountWithCurrencyRegex = Regex(
        """(?i)(rs\.?|inr|₹|usd|\$|eur|€|gbp|£|aed|sgd)\s*([\d,]+(?:\.\d{1,2})?)"""
    )
    private val balanceRegex = Regex(
        """(?i)(?:avl\.?\s*bal|available\s+balance|bal(?:ance)?\s*(?:is|:)?)\s*(?:rs\.?|inr|₹|\$|usd|eur|€|gbp|£|aed|sgd)?\s*([\d,]+(?:\.\d{1,2})?)"""
    )
    private val accountLast4Regex = Regex(
        """(?i)(?:a/c|acct|account|card)\s*(?:no\.?|num\.?|ending(?:\s+with)?|xx+|\*+|-|\s)*(\d{4})\b"""
    )
    private val merchantAtRegex = Regex(
        """(?i)(?:\bat\b|\bto\b|\bfor\b|\bvpa\b|\btowards\b)\s+([A-Za-z0-9@._&'\- ]{2,30}?)(?=\s+(?:on|via|ref|upi|avl|bal|using|from|through|dated)\b|[.,;]|$)"""
    )

    private val pnrRegex = Regex("""(?i)\b(?:pnr|booking\s*(?:id|ref|no\.?)|confirmation\s*(?:no\.?|code))\s*[:\-]?\s*([A-Z0-9]{5,12})\b""")
    private val dueDateKeywordRegex = Regex("""(?i)\b(?:due\s*(?:on|by|date)?|pay\s*by|payable\s*by|before|last\s*date)\s*[:\-]?\s*([^\n.,;]{4,24})""")
    private val numericDateRegex = Regex("""\b(\d{1,2})[/\-](\d{1,2})[/\-](\d{2,4})\b""")
    private val namedDateRegex = Regex("""(?i)\b(\d{1,2})\s*(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*[\s,\-']*(\d{2,4})?\b""")
    private val revNamedDateRegex = Regex("""(?i)\b(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+(\d{1,2})(?:[\s,]+(\d{2,4}))?\b""")

    private val couponRegex = Regex(
        """(?i)(?:use|apply|with|promo|coupon)?\s*code\s*[:\-]?\s*([A-Z0-9]{4,16})\b"""
    )
    private val discountRegex = Regex(
        """(?i)(flat\s*(?:rs\.?|inr|₹|\$)\s*\d+(?:\.\d{1,2})?\s*off|up\s*to\s*\d+%\s*off|\d+%\s*off|(?:rs\.?|inr|₹|\$)\s*\d+\s*cashback|buy\s*\d+\s*get\s*\d+)"""
    )

    fun extract(address: String, body: String, messageTimestamp: Long): SmartExtractionResult {
        val otp = extractOtp(address, body)
        val transaction = if (otp == null) extractTransaction(address, body) else null
        val reminder = if (otp == null) extractReminder(address, body, messageTimestamp) else null
        val offer = if (otp == null && transaction == null) extractOffer(body) else null
        return SmartExtractionResult(
            otp = otp,
            transaction = transaction,
            reminder = reminder,
            offer = offer
        )
    }

    fun extractOtp(address: String, body: String): ParsedOtp? {
        if (!otpContextRegex.containsMatchIn(body)) return null

        val rawCode = codeBeforeOtpRegex.find(body)?.groupValues?.get(1)
            ?: otpNearCodeRegex.find(body)?.groupValues?.get(1)
            ?: genericOtpDigitsRegex.findAll(body)
                .mapNotNull { match ->
                    val candidate = match.groupValues[1]
                    val start = match.range.first
                    val prefix = body.substring((start - 8).coerceAtLeast(0), start)
                    // Skip account/card masks (e.g. XX4512, ****4512) and currency amounts (Rs.1500, $1500)
                    if (Regex("""(?i)(?:xx+|\*+|rs\.?|inr|₹|\$|usd|eur|€|gbp|£)\s*$""").containsMatchIn(prefix)) {
                        return@mapNotNull null
                    }
                    // Skip likely calendar years
                    val asInt = candidate.toIntOrNull()
                    if (candidate.length == 4 && asInt != null && asInt in 2020..2035) {
                        return@mapNotNull null
                    }
                    candidate
                }
                .firstOrNull()
            ?: return null

        val service = Formatters.displaySenderName(address, null)
            .takeIf { it.isNotBlank() } ?: "Verification"
        val expiry = expiryHintRegex.find(body)?.groupValues?.get(1)?.trim()

        return ParsedOtp(code = rawCode, serviceName = service, expiryHint = expiry)
    }

    fun extractTransaction(address: String, body: String): ParsedTransaction? {
        val lower = body.lowercase(Locale.US)
        val isDebit = lower.contains("debited") || lower.contains("spent") ||
            lower.contains("withdrawn") || lower.contains("paid ") ||
            lower.contains("sent ") && lower.contains("upi") ||
            lower.contains("charged") || lower.contains("purchase")
        val isCredit = lower.contains("credited") || lower.contains("deposited") ||
            lower.contains("received") && (lower.contains("a/c") || lower.contains("upi") || lower.contains("account")) ||
            lower.contains("salary")
        val isRefund = lower.contains("refund")
        val isBalanceOnly = !isDebit && !isCredit && !isRefund &&
            (lower.contains("avl bal") || lower.contains("available balance"))

        if (!isDebit && !isCredit && !isRefund && !isBalanceOnly) return null

        val amountMatch = amountWithCurrencyRegex.find(body) ?: return null
        val currency = normalizeCurrency(amountMatch.groupValues[1])
        val amount = amountMatch.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0 || amount > 100_000_000.0) return null

        val kind = when {
            isRefund -> TransactionKind.REFUND
            isDebit && !isCredit -> TransactionKind.DEBIT
            isCredit && !isDebit -> TransactionKind.CREDIT
            isDebit -> TransactionKind.DEBIT
            else -> TransactionKind.BALANCE
        }

        val instrument = when {
            lower.contains("upi") || lower.contains("vpa") -> PaymentInstrument.UPI
            lower.contains("atm") || lower.contains("withdrawn") -> PaymentInstrument.ATM
            lower.contains("credit card") || lower.contains("debit card") || lower.contains("card") -> PaymentInstrument.CARD
            lower.contains("wallet") || lower.contains("paytm") || lower.contains("amazon pay") -> PaymentInstrument.WALLET
            lower.contains("neft") || lower.contains("rtgs") || lower.contains("imps") || lower.contains("a/c") || lower.contains("account") -> PaymentInstrument.BANK
            else -> PaymentInstrument.OTHER
        }

        val last4 = accountLast4Regex.find(body)?.groupValues?.get(1)
        val balanceAfter = balanceRegex.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
        val merchant = merchantAtRegex.find(body)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.length in 2..30 && !it.equals("your", true) && !it.equals("account", true) }
            ?: Formatters.stripDltPrefixSuffix(address).takeIf { it.any(Char::isLetter) }

        val spendCategory = guessSpendCategory(lower, merchant ?: "")

        return ParsedTransaction(
            amount = amount,
            currency = currency,
            kind = kind,
            instrument = instrument,
            accountLast4 = last4,
            merchant = merchant,
            balanceAfter = balanceAfter,
            spendCategory = spendCategory
        )
    }

    fun extractReminder(address: String, body: String, messageTimestamp: Long): ParsedReminder? {
        val lower = body.lowercase(Locale.US)
        val senderLabel = Formatters.displaySenderName(address, null)

        // Skip already-cancelled, refunded, or completed items
        if (lower.contains("cancelled") || lower.contains("canceled") ||
            lower.contains("thank you for paying") || lower.contains("payment received") ||
            lower.contains("paid successfully") || lower.contains("bill paid") ||
            lower.contains("ticket refunded")
        ) {
            return null
        }

        // 1. Travel bookings (Flight / Train / Bus)
        val isTravel = (lower.contains("flight") || lower.contains("train") ||
            lower.contains("pnr") || lower.contains("boarding") ||
            lower.contains("indigo") || lower.contains("irctc") || lower.contains("bus")) &&
            (lower.contains("confirmed") || lower.contains("pnr") || lower.contains("departs") || lower.contains("departure"))
        if (isTravel) {
            val dueAt = parseDateFromText(body, messageTimestamp) ?: (messageTimestamp + 24L * 3600_000L)
            val pnr = pnrRegex.find(body)?.groupValues?.get(1)
            val title = when {
                lower.contains("flight") || lower.contains("indigo") || lower.contains("air") -> "Flight Booking"
                lower.contains("train") || lower.contains("irctc") -> "Train Journey"
                lower.contains("bus") -> "Bus Ticket"
                else -> "Travel Booking"
            }
            val subtitle = buildString {
                append(senderLabel)
                if (pnr != null) append(" · PNR $pnr")
            }
            return ParsedReminder(
                type = ReminderType.TRAVEL,
                title = title,
                subtitle = subtitle,
                dueAtMillis = dueAt,
                referenceCode = pnr
            )
        }

        // 2. Bills & Due Dates (Electricity, Credit Card, Broadband, EMI, Rent, Insurance)
        val isBill = (lower.contains("bill") || lower.contains("emi") ||
            lower.contains("premium") || lower.contains("recharge") || lower.contains("statement")) &&
            (lower.contains("due") || lower.contains("pay by") || lower.contains("last date") || lower.contains("payable")) &&
            !lower.contains("paid successfully") && !lower.contains("thank you for your payment") &&
            !lower.contains("payment received")
        if (isBill) {
            val dueSnippet = dueDateKeywordRegex.find(body)?.groupValues?.get(1) ?: body
            val dueAt = parseDateFromText(dueSnippet, messageTimestamp)
                ?: parseDateFromText(body, messageTimestamp)
                ?: return null
            val amountMatch = amountWithCurrencyRegex.find(body)
            val amount = amountMatch?.groupValues?.get(2)?.replace(",", "")?.toDoubleOrNull()
            val currency = amountMatch?.let { normalizeCurrency(it.groupValues[1]) } ?: "INR"
            val title = when {
                lower.contains("credit card") -> "Credit Card Bill"
                lower.contains("electricity") || lower.contains("power") -> "Electricity Bill"
                lower.contains("broadband") || lower.contains("fiber") || lower.contains("wifi") -> "Broadband Bill"
                lower.contains("emi") -> "EMI Payment Due"
                lower.contains("insurance") || lower.contains("premium") -> "Insurance Premium"
                lower.contains("mobile") || lower.contains("postpaid") -> "Mobile Bill"
                else -> "$senderLabel Bill"
            }
            return ParsedReminder(
                type = ReminderType.BILL,
                title = title,
                subtitle = senderLabel,
                amount = amount,
                currency = currency,
                dueAtMillis = dueAt
            )
        }

        // 3. Events & Appointments
        val isEvent = (lower.contains("movie") || lower.contains("ticket") || lower.contains("appointment") ||
            lower.contains("booking confirmed")) &&
            (lower.contains("show") || lower.contains("confirmed") || lower.contains("booked"))
        if (isEvent) {
            val dueAt = parseDateFromText(body, messageTimestamp) ?: return null
            val code = pnrRegex.find(body)?.groupValues?.get(1)
            val type = if (lower.contains("appointment")) ReminderType.APPOINTMENT else ReminderType.EVENT
            val title = if (type == ReminderType.APPOINTMENT) "Appointment" else "Event Booking"
            return ParsedReminder(
                type = type,
                title = title,
                subtitle = buildString {
                    append(senderLabel)
                    if (code != null) append(" · ID $code")
                },
                dueAtMillis = dueAt,
                referenceCode = code
            )
        }

        return null
    }

    fun extractOffer(body: String): ParsedOffer? {
        val rawCoupon = couponRegex.find(body)?.groupValues?.get(1)
            ?.takeIf { candidate ->
                candidate.uppercase(Locale.US) !in setOf("HERE", "THAT", "WITH", "FROM", "YOUR", "THIS", "INFO", "HELP", "MORE", "STOP", "T&CS") &&
                    candidate.any { it.isLetter() }
            }
        val discount = discountRegex.find(body)?.groupValues?.get(1)?.trim()
        if (rawCoupon == null && discount == null) return null
        return ParsedOffer(couponCode = rawCoupon?.uppercase(Locale.US), discountHighlight = discount)
    }

    fun parseDateFromText(text: String, referenceTimestamp: Long): Long? {
        val refCal = Calendar.getInstance().apply { timeInMillis = referenceTimestamp }
        val lower = text.lowercase(Locale.US)

        if (lower.contains("tomorrow")) {
            return (refCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
            }.timeInMillis
        }

        numericDateRegex.find(text)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val month = (match.groupValues[2].toIntOrNull() ?: return@let) - 1
            var year = match.groupValues[3].toIntOrNull() ?: return@let
            if (year < 100) year += 2000
            if (day in 1..31 && month in 0..11 && year in 2020..2035) {
                strictDateMillis(year, month, day)?.let { return it }
            }
        }

        namedDateRegex.find(text)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val month = monthFromName(match.groupValues[2]) ?: return@let
            val year = match.groupValues[3].toIntOrNull()?.let { if (it < 100) it + 2000 else it }
                ?: inferYear(refCal, month, day)
            if (day in 1..31) {
                strictDateMillis(year, month, day)?.let { return it }
            }
        }

        revNamedDateRegex.find(text)?.let { match ->
            val month = monthFromName(match.groupValues[1]) ?: return@let
            val day = match.groupValues[2].toIntOrNull() ?: return@let
            val year = match.groupValues[3].toIntOrNull()?.let { if (it < 100) it + 2000 else it }
                ?: inferYear(refCal, month, day)
            if (day in 1..31) {
                strictDateMillis(year, month, day)?.let { return it }
            }
        }

        return null
    }

    private fun strictDateMillis(year: Int, month: Int, day: Int): Long? = try {
        Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(year, month, day, 9, 0, 0)
            timeInMillis // validates calendar day (rejects e.g. 31 Feb)
        }.timeInMillis
    } catch (_: Exception) {
        null
    }

    private fun inferYear(refCal: Calendar, month: Int, day: Int): Int {
        val currentYear = refCal.get(Calendar.YEAR)
        val candidate = Calendar.getInstance().apply {
            set(currentYear, month, day, 9, 0, 0)
        }
        // If date is more than 45 days in the past, assume next year (e.g. Jan due date received in Dec)
        return if (candidate.timeInMillis < refCal.timeInMillis - 45L * 24 * 3600_000L) {
            currentYear + 1
        } else {
            currentYear
        }
    }

    private fun monthFromName(name: String): Int? = when (name.take(3).lowercase(Locale.US)) {
        "jan" -> Calendar.JANUARY
        "feb" -> Calendar.FEBRUARY
        "mar" -> Calendar.MARCH
        "apr" -> Calendar.APRIL
        "may" -> Calendar.MAY
        "jun" -> Calendar.JUNE
        "jul" -> Calendar.JULY
        "aug" -> Calendar.AUGUST
        "sep" -> Calendar.SEPTEMBER
        "oct" -> Calendar.OCTOBER
        "nov" -> Calendar.NOVEMBER
        "dec" -> Calendar.DECEMBER
        else -> null
    }

    private fun normalizeCurrency(raw: String): String {
        val clean = raw.trim().uppercase(Locale.US).replace(".", "")
        return when {
            clean == "RS" || clean == "INR" || clean == "₹" -> "INR"
            clean == "$" || clean == "USD" -> "USD"
            clean == "€" || clean == "EUR" -> "EUR"
            clean == "£" || clean == "GBP" -> "GBP"
            clean == "AED" -> "AED"
            clean == "SGD" -> "SGD"
            else -> "INR"
        }
    }

    private fun guessSpendCategory(lowerBody: String, merchant: String): String {
        val combined = "$lowerBody ${merchant.lowercase(Locale.US)}"
        return when {
            listOf("swiggy", "zomato", "domino", "pizza", "cafe", "coffee", "restaurant", "blinkit", "zepto", "bigbasket", "food", "grocery").any(combined::contains) -> "Food & Groceries"
            listOf("uber", "ola", "indigo", "irctc", "flight", "train", "bus", "fuel", "petrol", "metro", "makemytrip", "redbus").any(combined::contains) -> "Travel & Commute"
            listOf("amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "mall", "store", "shopping", "decathlon").any(combined::contains) -> "Shopping"
            listOf("electricity", "broadband", "airtel", "jio", "recharge", "bill", "water", "gas", "wifi", "insurance", "emi", "rent").any(combined::contains) -> "Bills & Utilities"
            listOf("atm", "withdrawn", "cash").any(combined::contains) -> "ATM & Cash"
            listOf("salary", "payroll").any(combined::contains) -> "Salary"
            listOf("refund", "cashback").any(combined::contains) -> "Refunds & Cashback"
            listOf("hospital", "pharmacy", "apollo", "1mg", "clinic", "medical").any(combined::contains) -> "Health"
            listOf("movie", "bookmyshow", "netflix", "spotify", "prime", "youtube").any(combined::contains) -> "Entertainment"
            else -> "Transfers & Other"
        }
    }
}
