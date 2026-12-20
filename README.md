# SortBox SMS — Smart On-Device SMS Organizer for Android

A modern, privacy-first, Google Play–compliant Android SMS Organizer built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **WorkManager**, and **DataStore**. Designed with zero cloud transmission (**no `INTERNET` permission**) and targeting **Android 16 (API 36)**.

## Features Implemented
- **Smart Auto-Categorization**: Automatically sorts SMS into **Personal**, **Transactions**, and **Promotions** using an on-device multi-signal engine (DLT headers, banking/UPI/OTP/promo heuristics, saved contacts, and persistent user rules).
- **1-Tap OTP Copy**: Detects 4–8 digit verification codes with expiry hints and adds Copy OTP buttons to the inbox list, conversation sticky banner, and incoming notifications.
- **Reminders Hub**: Auto-extracts **Bills & Due Dates** (electricity, credit card, EMI, broadband, insurance), **Flight/Train/Bus PNRs**, **Appointments & Events**, plus manual custom reminders with Done, Snooze (+1 day), and WorkManager notifications.
- **Finance Insights**: Monthly debit vs. credit summary, spend category breakdown donut chart & progress bars, detected bank/card account cards with latest balance, and filterable transaction ledger.
- **Offers & Coupons Hub**: Surfaces promotional discount highlights and coupon codes with 1-tap copy.
- **Full Default SMS Experience**: Multi-part & Dual-SIM SMS sending, sent/delivered status with retry, scheduled messages via WorkManager, draft auto-save, offline smart quick-replies, swipe-to-archive (with Undo) & swipe-to-read/unread, multi-select actions, pin, star, mute, block, archive, and instant offline search.
- **Auto-Delete Rules**: Scheduled daily cleanup for old OTPs and Promotions with starred-message protection.
- **Backup & Restore (SAF)**: Export/Import rules, blocked senders, reminders, and thread preferences as JSON with zero broad storage permissions.
- **Appearance & Privacy**: Light, Dark, Pure Black (AMOLED), Material You dynamic color toggle, font size options, hide SMS content on lock screen, and built-in Privacy Policy screen.

## Build & Test Commands
```bash
# Run unit tests (Classifier, Smart Extractor, Backup serialization)
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build Play Store release bundle (requires release keystore signing config)
./gradlew bundleRelease
```

See [PLAY_STORE_COMPLIANCE.md](PLAY_STORE_COMPLIANCE.md) for the full Google Play Store submission checklist and Permissions Declaration Form responses.

## Legal Pages (GitHub Pages)
- **Privacy Policy:** https://dataengineerblog.github.io/sortbox-sms/privacy-policy.html
- **Terms of Service:** https://dataengineerblog.github.io/sortbox-sms/terms.html
