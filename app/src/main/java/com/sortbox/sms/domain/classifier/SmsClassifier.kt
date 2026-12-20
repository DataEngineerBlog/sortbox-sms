package com.sortbox.sms.domain.classifier

import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.core.util.Formatters
import java.util.Locale

/**
 * 100% on-device SMS classifier replicating smart inbox categorization:
 * Personal, Transactions (including OTPs, bank alerts, bills, bookings), and Promotions.
 */
object SmsClassifier {

    private val transactionalSenderHints = setOf(
        "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "PNB", "BOB", "YESBNK", "INDUS", "IDFC",
        "CANBNK", "UNION", "FEDERL", "HSBC", "CITI", "SCBL", "AMEX", "PAYTM", "PHONEP",
        "GPAY", "BHIM", "CRED", "SLICE", "ONECARD", "LAZYPAY", "SIMPL", "RAZOR", "STRIPE",
        "PAYPAL", "CHASE", "WELLS", "BOFA", "CAPITAL", "IRCTC", "INDIGO", "AIRIND", "SPICE",
        "VISTARA", "AKASA", "REDBUS", "MAKEMY", "MMT", "BOOKMY", "BESCOM", "MSEDCL", "TATA",
        "AIRTEL", "JIO", "VIL", "BSNL", "ACTFBR", "EPFO", "UIDAI", "GOVT", "ITDEPT", "NSDL",
        "CDSL", "ZERODH", "GROWW", "UPSTX", "ANGELS", "AMZN", "FLPKRT", "SWIGGY", "ZOMATO",
        "UBER", "OLA", "BLUEDART", "DELHVY", "DTDC", "ECOM", "SHIPRK"
    )

    private val promoSenderHints = setOf(
        "MYNTRA", "AJIO", "NYKAA", "MEESHO", "DOMINO", "PIZZA", "KFC", "MCD", "LENSKR",
        "CROMA", "RELIANC", "BIGBKT", "BLINK", "ZEPTO", "DECATH", "HNM", "ZARA", "PUMA",
        "ADIDAS", "NIKE", "PHARME", "1MG", "NETMED", "CULTFIT", "PEPPER", "URBAN", "POLICY"
    )

    private val otpRegex = Regex(
        """\b(otp|one[- ]time[- ]password|verification code|security code|login code|auth(?:entication)? code|passcode|2fa code|pin is|code to verify)\b""",
        RegexOption.IGNORE_CASE
    )

    private val strongTxnRegex = Regex(
        """\b(debited|credited|withdrawn|deposited|spent|charged|txn|transaction|upi|neft|rtgs|imps|avl\.?\s*bal|available balance|a/c|acct|account\s*(?:no|num|ending|xx|\*)|card\s*(?:ending|xx|\*)|emi|bill\s*(?:generated|due|amount)|payment\s*(?:received|successful|failed|due)|refund|salary|pnr|booking\s*(?:confirmed|id)|e-?ticket|flight|train\s*no|seat\s*no|delivered|out for delivery|dispatched|shipped|order\s*(?:confirmed|placed|#))\b""",
        RegexOption.IGNORE_CASE
    )

    private val currencyAmountRegex = Regex(
        """(?:rs\.?|inr|₹|\$|usd|eur|€|gbp|£|aed|sgd)\s*[\d,]+(?:\.\d{1,2})?""",
        RegexOption.IGNORE_CASE
    )

    private val promoRegex = Regex(
        """\b(off\b|discount|cashback|coupon|promo\s*code|use\s*code|flat\s*(?:rs|inr|₹|\d+%)|up\s*to\s*\d+%|sale|mega\s*sale|flash\s*sale|limited\s*(?:time|period)|hurry|shop\s*now|order\s*now|buy\s*\d+\s*get|free\s*delivery|exclusive\s*offer|special\s*offer|voucher|redeem|deal\s*of|save\s*(?:rs|inr|₹|\$|up)|t&c\s*apply|terms\s*apply|unsubscribe|reply\s*stop|opt[- ]?out|win\s*(?:a|rs|upto)|congratulations!?\s*you|pre-?approved\s*loan|instant\s*loan|apply\s*now|refer\s*(?:&|and)\s*earn|bonus\s*points|reward\s*points|expire[sd]?\s*tonight|today\s*only|valid\s*till)\b""",
        RegexOption.IGNORE_CASE
    )

    private val shortUrlRegex = Regex(
        """(bit\.ly|tinyurl|goo\.gl|t\.co|rb\.gy|cutt\.ly|amzn\.to|fkrt\.it|s\.id|shorturl|onelink\.me|mz\.cm)/""",
        RegexOption.IGNORE_CASE
    )

    fun classify(
        address: String,
        body: String,
        isSavedContact: Boolean,
        userRuleCategory: SmsCategory? = null
    ): SmsCategory {
        // 1. User's explicit rule always wins
        if (userRuleCategory != null) return userRuleCategory

        val trimmedAddress = address.trim()
        val isAlphanumeric = trimmedAddress.any { it.isLetter() }
        val normalizedCore = Formatters.stripDltPrefixSuffix(trimmedAddress)
        val dltSuffix = Formatters.extractDltSuffix(trimmedAddress)
        val lowerBody = body.lowercase(Locale.US)

        val otpHits = otpRegex.findAll(body).count()
        val txnHits = strongTxnRegex.findAll(body).count()
        val hasCurrency = currencyAmountRegex.containsMatchIn(body)
        val promoHits = promoRegex.findAll(body).count()
        val hasShortUrl = shortUrlRegex.containsMatchIn(body)

        // 2. Saved personal contact with no automated OTP / strong banking pattern -> Personal
        if (isSavedContact && !isAlphanumeric) {
            return if (otpHits == 0 && txnHits < 2) SmsCategory.PERSONAL else SmsCategory.TRANSACTIONS
        }

        // 3. Explicit OTP or strong bank/booking signals override promotional wording
        if (otpHits > 0 && hasDigitsCode(body)) {
            return SmsCategory.TRANSACTIONS
        }

        var txnScore = txnHits * 2.2
        var promoScore = promoHits * 1.8

        if (hasCurrency) txnScore += 1.4
        if (hasShortUrl) promoScore += 1.2
        if (dltSuffix == 'P') promoScore += 3.5
        if (dltSuffix == 'T' || dltSuffix == 'S' || dltSuffix == 'G') txnScore += 2.0

        // Check known sender core hints
        if (transactionalSenderHints.any { normalizedCore.contains(it) }) {
            txnScore += 1.8
        }
        if (promoSenderHints.any { normalizedCore.contains(it) }) {
            promoScore += 1.6
        }

        // Strong promotional marketing cues
        if (lowerBody.contains("unsubscribe") || lowerBody.contains("t&c apply") ||
            lowerBody.contains("use code") || lowerBody.contains("promo code") ||
            lowerBody.contains("flat ") && lowerBody.contains("off") ||
            lowerBody.contains("up to ") && lowerBody.contains("% off") ||
            lowerBody.contains("shop now") || lowerBody.contains("apply now")
        ) {
            promoScore += 2.5
        }

        // Strong bank debit/credit/balance/PNR overrides mild promo mentions (like "earn cashback on this txn")
        val isCoreBankAlert = (lowerBody.contains("debited") || lowerBody.contains("credited") ||
            lowerBody.contains("withdrawn") || lowerBody.contains("avl bal") ||
            lowerBody.contains("available balance") || lowerBody.contains("pnr") ||
            lowerBody.contains("bill due") || lowerBody.contains("emi due") ||
            lowerBody.contains("out for delivery") || lowerBody.contains("order confirmed")) &&
            (hasCurrency || lowerBody.contains("a/c") || lowerBody.contains("card") ||
                lowerBody.contains("upi") || lowerBody.contains("pnr") || lowerBody.contains("order"))

        if (isCoreBankAlert) {
            return SmsCategory.TRANSACTIONS
        }

        // Non-alphanumeric numeric sender (10-13 digits) without business signals -> Personal
        if (!isAlphanumeric) {
            return when {
                promoScore >= 4.0 -> SmsCategory.PROMOTIONS
                txnScore >= 4.2 && hasCurrency -> SmsCategory.TRANSACTIONS
                else -> SmsCategory.PERSONAL
            }
        }

        // Alphanumeric / short-code senders
        return when {
            promoScore >= 2.2 && promoScore >= txnScore -> SmsCategory.PROMOTIONS
            txnScore >= 2.0 -> SmsCategory.TRANSACTIONS
            dltSuffix == 'P' -> SmsCategory.PROMOTIONS
            // Unrecognized alphanumeric marketing blasts default to Promotions if link-heavy, else Transactions
            hasShortUrl || body.contains("http", ignoreCase = true) -> SmsCategory.PROMOTIONS
            else -> SmsCategory.TRANSACTIONS
        }
    }

    private fun hasDigitsCode(body: String): Boolean =
        Regex("""\b\d{4,8}\b""").containsMatchIn(body)
}
