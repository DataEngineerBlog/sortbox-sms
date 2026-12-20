package com.sortbox.sms

import com.google.common.truth.Truth.assertThat
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.domain.classifier.SmsClassifier
import org.junit.Test

class SmsClassifierTest {

    @Test
    fun savedContactCasualChat_isPersonal() {
        val cat = SmsClassifier.classify(
            address = "+919876543210",
            body = "Hey, are we still meeting for coffee at 5pm?",
            isSavedContact = true
        )
        assertThat(cat).isEqualTo(SmsCategory.PERSONAL)
    }

    @Test
    fun unknownNumericCasualChat_isPersonal() {
        val cat = SmsClassifier.classify(
            address = "9876543210",
            body = "Reached home safely, call me tomorrow!",
            isSavedContact = false
        )
        assertThat(cat).isEqualTo(SmsCategory.PERSONAL)
    }

    @Test
    fun otpMessage_isTransactions() {
        val cat = SmsClassifier.classify(
            address = "VK-HDFCBK",
            body = "482910 is your OTP for login to NetBanking. Valid for 10 mins. Do not share.",
            isSavedContact = false
        )
        assertThat(cat).isEqualTo(SmsCategory.TRANSACTIONS)
    }

    @Test
    fun bankDebitAlert_isTransactions() {
        val cat = SmsClassifier.classify(
            address = "AX-ICICIB-T",
            body = "Rs.1,250.00 debited from A/c XX4512 on 19-Dec-26 via UPI to SWIGGY. Avl Bal: Rs.24,500.50.",
            isSavedContact = false
        )
        assertThat(cat).isEqualTo(SmsCategory.TRANSACTIONS)
    }

    @Test
    fun bankDebitWithCashbackMention_remainsTransactions() {
        val cat = SmsClassifier.classify(
            address = "VK-AXISBK",
            body = "INR 2,999 debited from Credit Card XX8821 at AMAZON. Earn cashback on this txn.",
            isSavedContact = false
        )
        assertThat(cat).isEqualTo(SmsCategory.TRANSACTIONS)
    }

    @Test
    fun dltPromotionalOffer_isPromotions() {
        val cat = SmsClassifier.classify(
            address = "AD-MYNTRA-P",
            body = "Mega Sale! Flat 50% OFF on winter fashion. Use code WINTER50. Shop now: https://bit.ly/demo T&C apply.",
            isSavedContact = false
        )
        assertThat(cat).isEqualTo(SmsCategory.PROMOTIONS)
    }

    @Test
    fun promotionalLoanSpam_isPromotions() {
        val cat = SmsClassifier.classify(
            address = "JM-FINAPP",
            body = "Congratulations! You are eligible for a pre-approved instant loan. Apply now! Reply STOP to unsubscribe.",
            isSavedContact = false
        )
        assertThat(cat).isEqualTo(SmsCategory.PROMOTIONS)
    }

    @Test
    fun userSenderRule_overridesHeuristic() {
        val cat = SmsClassifier.classify(
            address = "AD-MYNTRA-P",
            body = "Flat 60% off today only! T&C apply.",
            isSavedContact = false,
            userRuleCategory = SmsCategory.PERSONAL
        )
        assertThat(cat).isEqualTo(SmsCategory.PERSONAL)
    }
}
