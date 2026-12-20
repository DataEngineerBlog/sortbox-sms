# Google Play Store Compliance & Publishing Guide — SortBox SMS

This app is engineered specifically to comply with Google Play's **2026 policies** for Default SMS Handler apps, target API levels, privacy, and IP safety.

---

## 1. Key Technical Compliance Already Built In

| Requirement | Implementation |
|---|---|
| **Target API Level (Aug 31, 2026 mandate)** | `targetSdk = 36` (Android 16), `compileSdk = 36.1`, `minSdk = 26` |
| **16 KB Page Size Alignment** | Pure Kotlin/AndroidX stack + `packaging.jniLibs.useLegacyPackaging = false` |
| **Edge-to-Edge & Predictive Back** | `enableEdgeToEdge()` in `MainActivity` + `android:enableOnBackInvokedCallback="true"` |
| **Default SMS Handler Components** | `SMS_DELIVER` receiver, `WAP_PUSH_DELIVER` receiver, `RESPOND_VIA_MESSAGE` service, `sms:/smsto:/mms:/mmsto:` intent filters |
| **Prominent Disclosure Before Role/Permissions** | Shown on the very first onboarding screen *before* triggering `RoleManager.ROLE_SMS` |
| **Zero SMS Access While Non-Default** | `PermissionManager.canAccessSmsProvider()` blocks all `content://sms` queries whenever app is not the active Default SMS Handler |
| **No Prohibited Permissions** | Zero `INTERNET`, zero `READ_CALL_LOG`, zero `MANAGE_EXTERNAL_STORAGE`, zero `USE_EXACT_ALARM`, zero `QUERY_ALL_PACKAGES` |
| **Backup & Data Extraction Safety** | `android:allowBackup="false"`, `data_extraction_rules.xml` & `backup_rules.xml` exclude local SMS DB; user-controlled SAF JSON export/import |
| **Original Brand & IP Safety** | Original name (`SortBox SMS`), package (`com.sortbox.sms`), and vector icon. Zero Microsoft trademarks or copyrighted assets |
| **Release Shrinking & Obfuscation** | `isMinifyEnabled = true`, `isShrinkResources = true`, ProGuard rules for Room, Serialization, and WorkManager |

---

## 2. Play Console — Permissions Declaration Form (Exact Answers)

When uploading the `.aab` in Google Play Console → **App content → SMS and Call Log permissions**:

- **Core functionality:** Check **Default SMS handler**
- **Explanation of SMS permissions (`READ_SMS`, `SEND_SMS`, `RECEIVE_SMS`, `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`):**
  > SortBox SMS is a full-featured Default SMS Handler application. It requires these permissions exclusively to send, receive, display, search, organize (Personal, Transactions, Promotions), extract OTP/bill/travel reminders, and auto-delete expired OTPs/promotions on-device. The app does not declare the INTERNET permission, and all SMS processing occurs strictly on the user's device. If the user revokes the Default SMS role, the app immediately stops reading SMS data.
- **Video Demonstration (Required by Play Review!):** Record a short 30–60 second screen capture showing:
  1. First launch → Prominent Disclosure screen → clicking "Agree & Continue".
  2. System "Set as Default SMS app" dialog → selecting SortBox SMS.
  3. Inbox sorted into Personal / Transactions / Promotions / Reminders.
  4. Opening a conversation and sending an SMS.
  5. Revoking Default SMS role → showing the paused banner.

---

## 3. Play Console — Data Safety Section Answers

- **Does your app collect or share any required user data types?** → **No**
- **Why?** The app has NO `INTERNET` permission, no analytics SDK, no ad SDK, no crash reporter, and no backend server. All processing happens 100% locally on the device.
- **Note:** Before uploading, update `AppBrandConfig.kt` with your real Privacy Policy URL (host `PRIVACY_POLICY.md` on GitHub Pages / your domain) and real support email.

---

## 4. Before Publishing to Play Store (Checklist)

1. Live HTTPS legal pages are already configured in `app/src/main/java/com/sortbox/sms/core/brand/AppBrandConfig.kt` and served from `docs/` via GitHub Pages:
   - Privacy Policy: `https://dataengineerblog.github.io/sortbox-sms/privacy-policy.html`
   - Terms of Service: `https://dataengineerblog.github.io/sortbox-sms/terms.html`
   Paste the Privacy Policy URL into Play Console → App content → Privacy policy.
2. Change `applicationId` in `app/build.gradle.kts` to your own unique reverse-domain package ID if desired.
3. Optional: Update `SUPPORT_EMAIL` in `AppBrandConfig.kt` if you want to display a dedicated support email address on the Play Store listing.
4. Generate a release upload keystore (do NOT commit it to Git):
   ```bash
   keytool -genkey -v -keystore sortbox-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
5. Build a signed Release App Bundle (`.aab`):
   ```bash
   ./gradlew bundleRelease
   ```
6. Complete Play Console Content Rating (IARC), Target Audience (13+), Ads declaration ("No"), App Access ("All functionality available without login"), and SMS Permissions Declaration Form.
7. Run **Internal Testing** track first on a physical Android phone to verify SMS send/receive, dual-SIM picker, OTP notifications, and auto-delete rules across OEM battery savers.
