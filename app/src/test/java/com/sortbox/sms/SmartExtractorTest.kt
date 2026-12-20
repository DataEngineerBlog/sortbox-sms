package com.sortbox.sms

import com.google.common.truth.Truth.assertThat
import com.sortbox.sms.core.model.PaymentInstrument
import com.sortbox.sms.core.model.ReminderType
import com.sortbox.sms.core.model.TransactionKind
import com.sortbox.sms.domain.classifier.SmartExtractor
import org.junit.Test

class SmartExtractorTest {

    @Test
    fun extractsOtpBeforeContextPhrase() {
        val otp = SmartExtractor.extractOtp(
            "VK-HDFCBK",
            "839201 is your OTP for online payment. Valid for 5 minutes."
        )
        assertThat(otp).isNotNull()
        assertThat(otp?.code).isEqualTo("839201")
        assertThat(otp?.serviceName).isEqualTo("HDFCBK")
        assertThat(otp?.expiryHint).contains("5 minutes")
    }

    @Test
    fun extractsOtpAfterLabel() {
        val otp = SmartExtractor.extractOtp(
            "AX-AMAZON",
            "Your verification code is: 4419. Do not share this code with anyone."
        )
        assertThat(otp?.code).isEqualTo("4419")
    }

    @Test
    fun extractsUpiDebitTransaction() {
        val txn = SmartExtractor.extractTransaction(
            "VK-HDFCBK",
            "Rs.450.50 debited from A/c XX9876 on 18-12-26 via UPI to ZOMATO. Avl Bal: Rs.15,200.00"
        )
        assertThat(txn).isNotNull()
        assertThat(txn?.amount).isWithin(0.01).of(450.50)
        assertThat(txn?.currency).isEqualTo("INR")
        assertThat(txn?.kind).isEqualTo(TransactionKind.DEBIT)
        assertThat(txn?.instrument).isEqualTo(PaymentInstrument.UPI)
        assertThat(txn?.accountLast4).isEqualTo("9876")
        assertThat(txn?.balanceAfter).isWithin(0.01).of(15200.00)
        assertThat(txn?.spendCategory).isEqualTo("Food & Groceries")
    }

    @Test
    fun extractsSalaryCreditTransaction() {
        val txn = SmartExtractor.extractTransaction(
            "ICICIB",
            "Your Account XX1122 is credited with INR 85,000 on 01-Dec-26. Salary deposit. Avl Bal INR 92,100"
        )
        assertThat(txn?.kind).isEqualTo(TransactionKind.CREDIT)
        assertThat(txn?.amount).isWithin(0.01).of(85000.0)
        assertThat(txn?.spendCategory).isEqualTo("Salary")
    }

    @Test
    fun extractsUsdCardSpend() {
        val txn = SmartExtractor.extractTransaction(
            "CHASE",
            "Alert: $49.99 charged on your Credit Card ending 3421 at NETFLIX."
        )
        assertThat(txn?.currency).isEqualTo("USD")
        assertThat(txn?.amount).isWithin(0.01).of(49.99)
        assertThat(txn?.instrument).isEqualTo(PaymentInstrument.CARD)
        assertThat(txn?.accountLast4).isEqualTo("3421")
    }

    @Test
    fun extractsElectricityBillReminder() {
        val rem = SmartExtractor.extractReminder(
            "BP-BESCOM",
            "Your electricity bill of Rs.1,840 is due on 28 Dec 2026. Please pay before due date.",
            messageTimestamp = 1766188800000L
        )
        assertThat(rem).isNotNull()
        assertThat(rem?.type).isEqualTo(ReminderType.BILL)
        assertThat(rem?.title).isEqualTo("Electricity Bill")
        assertThat(rem?.amount).isWithin(0.01).of(1840.0)
    }

    @Test
    fun extractsFlightPnrReminder() {
        val rem = SmartExtractor.extractReminder(
            "AX-INDIGO",
            "Your IndiGo flight 6E-214 is confirmed for 24 Dec 2026. PNR: AB9K2L. Happy journey!",
            messageTimestamp = 1766188800000L
        )
        assertThat(rem).isNotNull()
        assertThat(rem?.type).isEqualTo(ReminderType.TRAVEL)
        assertThat(rem?.referenceCode).isEqualTo("AB9K2L")
    }

    @Test
    fun extractsPromoCouponAndDiscount() {
        val offer = SmartExtractor.extractOffer(
            "Mega Weekend! Flat 40% OFF on shoes. Use code RUN40 at checkout."
        )
        assertThat(offer).isNotNull()
        assertThat(offer?.couponCode).isEqualTo("RUN40")
        assertThat(offer?.discountHighlight).contains("40% OFF")
    }

    @Test
    fun skipsCancelledOrAlreadyPaidReminders() {
        val paid = SmartExtractor.extractReminder(
            "BP-BESCOM",
            "Thank you for paying your electricity bill of Rs.1,840 due on 28 Dec 2026.",
            messageTimestamp = 1766188800000L
        )
        val cancelled = SmartExtractor.extractReminder(
            "AX-INDIGO",
            "Your IndiGo flight 6E-214 PNR AB9K2L for 24 Dec 2026 has been cancelled.",
            messageTimestamp = 1766188800000L
        )
        assertThat(paid).isNull()
        assertThat(cancelled).isNull()
    }

    @Test
    fun doesNotMisclassifyCvvWarningOrMaskedAccountAsOtp() {
        val cvvWarning = SmartExtractor.extractOtp(
            "VK-HDFCBK",
            "Security tip: Never share your card CVV or PIN. Your bill of Rs.4500 is due."
        )
        val maskedAcct = SmartExtractor.extractOtp(
            "VK-ICICIB",
            "Verify your alert settings for A/c XX4512 by visiting our branch."
        )
        assertThat(cvvWarning).isNull()
        assertThat(maskedAcct).isNull()
    }

    @Test
    fun rejectsImpossibleCalendarDate() {
        val parsed = SmartExtractor.parseDateFromText(
            "Your bill is due on 31 Feb 2027.",
            referenceTimestamp = 1766188800000L
        )
        assertThat(parsed).isNull()
    }
}
