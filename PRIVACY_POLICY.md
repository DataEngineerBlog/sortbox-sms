# Privacy Policy — SortBox SMS

**Effective Date:** December 20, 2026  
**Public URL:** https://dataengineerblog.github.io/sortbox-sms/privacy-policy.html  
**Terms of Service:** https://dataengineerblog.github.io/sortbox-sms/terms.html

SortBox SMS (`com.sortbox.sms`) is built with a strict privacy-first architecture. This policy explains how the App handles information on your device.

## 1. 100% On-Device Processing
SortBox SMS does **not** request or hold the Android `INTERNET` permission. All SMS reading, categorization (Personal, Transactions, Promotions), OTP detection, bill/travel reminder extraction, finance summaries, and search run exclusively on your device.

## 2. Information We Collect or Share
We collect **no** personal information, **no** SMS content, **no** contacts, **no** location data, **no** analytics, and **no** advertising identifiers. No data is transmitted to our servers or any third party.

## 3. Permissions Used
- **Default SMS Permissions (`READ_SMS`, `SEND_SMS`, `RECEIVE_SMS`, `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`):** Used solely to operate as your chosen Default SMS app. When SortBox SMS is not the Default SMS app, it immediately stops reading SMS data.
- **Contacts (`READ_CONTACTS`, optional):** Used locally to display contact names and numbers when viewing or composing SMS.
- **Phone State (`READ_PHONE_STATE`, optional):** Used locally to list active SIM cards for Dual-SIM SMS sending.
- **Notifications (`POST_NOTIFICATIONS`, optional):** Used locally to display incoming SMS notifications, quick OTP copy actions, direct replies, and bill/travel reminders.

## 4. Backup & User Control
Automatic cloud backup is disabled (`android:allowBackup="false"`). You may optionally export or import your rules, blocked list, reminders, and thread preferences via Android's Storage Access Framework to a location you choose. You can clear all cached local app data at any time inside **Settings → Reset local cache**.

## 5. Children's Privacy
The App does not knowingly collect data from anyone, including children under 13.

## 6. Contact
For questions about this Privacy Policy or Play Store Data Safety declarations, open an issue at:  
https://github.com/DataEngineerBlog/sortbox-sms/issues
