package com.sortbox.sms.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sortbox.sms.core.model.AppThemeMode
import com.sortbox.sms.core.model.AutoDeleteWindow
import com.sortbox.sms.core.model.FontScaleOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sortBoxDataStore: DataStore<Preferences> by preferencesDataStore(name = "sortbox_settings")

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val prominentDisclosureAccepted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicColors: Boolean = false,
    val fontScale: FontScaleOption = FontScaleOption.STANDARD,
    val autoDeleteOtp: AutoDeleteWindow = AutoDeleteWindow.SEVEN_DAYS,
    val autoDeletePromo: AutoDeleteWindow = AutoDeleteWindow.THIRTY_DAYS,
    val protectStarredFromAutoDelete: Boolean = true,
    val mutePromotionsNotifications: Boolean = true,
    val hideContentOnLockScreen: Boolean = true,
    val enableSmartReplies: Boolean = true,
    val enableSignature: Boolean = false,
    val signatureText: String = "",
    val lastSyncTimestamp: Long = 0L,
    val lastAutoDeleteTimestamp: Long = 0L
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISCLOSURE_ACCEPTED = booleanPreferencesKey("disclosure_accepted")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val AUTO_DELETE_OTP = stringPreferencesKey("auto_delete_otp")
        val AUTO_DELETE_PROMO = stringPreferencesKey("auto_delete_promo")
        val PROTECT_STARRED = booleanPreferencesKey("protect_starred")
        val MUTE_PROMO_NOTIF = booleanPreferencesKey("mute_promo_notif")
        val HIDE_LOCK_SCREEN = booleanPreferencesKey("hide_lock_screen")
        val SMART_REPLIES = booleanPreferencesKey("smart_replies")
        val ENABLE_SIGNATURE = booleanPreferencesKey("enable_signature")
        val SIGNATURE_TEXT = stringPreferencesKey("signature_text")
        val LAST_SYNC = longPreferencesKey("last_sync")
        val LAST_AUTO_DELETE = longPreferencesKey("last_auto_delete")
    }

    val settingsFlow: Flow<UserSettings> = context.sortBoxDataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            prominentDisclosureAccepted = prefs[Keys.DISCLOSURE_ACCEPTED] ?: false,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.SYSTEM,
            useDynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: false,
            fontScale = prefs[Keys.FONT_SCALE]?.let { runCatching { FontScaleOption.valueOf(it) }.getOrNull() }
                ?: FontScaleOption.STANDARD,
            autoDeleteOtp = prefs[Keys.AUTO_DELETE_OTP]?.let { runCatching { AutoDeleteWindow.valueOf(it) }.getOrNull() }
                ?: AutoDeleteWindow.SEVEN_DAYS,
            autoDeletePromo = prefs[Keys.AUTO_DELETE_PROMO]?.let { runCatching { AutoDeleteWindow.valueOf(it) }.getOrNull() }
                ?: AutoDeleteWindow.THIRTY_DAYS,
            protectStarredFromAutoDelete = prefs[Keys.PROTECT_STARRED] ?: true,
            mutePromotionsNotifications = prefs[Keys.MUTE_PROMO_NOTIF] ?: true,
            hideContentOnLockScreen = prefs[Keys.HIDE_LOCK_SCREEN] ?: true,
            enableSmartReplies = prefs[Keys.SMART_REPLIES] ?: true,
            enableSignature = prefs[Keys.ENABLE_SIGNATURE] ?: false,
            signatureText = prefs[Keys.SIGNATURE_TEXT] ?: "",
            lastSyncTimestamp = prefs[Keys.LAST_SYNC] ?: 0L,
            lastAutoDeleteTimestamp = prefs[Keys.LAST_AUTO_DELETE] ?: 0L
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.sortBoxDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setDisclosureAccepted(accepted: Boolean) {
        context.sortBoxDataStore.edit { it[Keys.DISCLOSURE_ACCEPTED] = accepted }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.sortBoxDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        context.sortBoxDataStore.edit { it[Keys.DYNAMIC_COLORS] = enabled }
    }

    suspend fun setFontScale(option: FontScaleOption) {
        context.sortBoxDataStore.edit { it[Keys.FONT_SCALE] = option.name }
    }

    suspend fun setAutoDeleteOtp(window: AutoDeleteWindow) {
        context.sortBoxDataStore.edit { it[Keys.AUTO_DELETE_OTP] = window.name }
    }

    suspend fun setAutoDeletePromo(window: AutoDeleteWindow) {
        context.sortBoxDataStore.edit { it[Keys.AUTO_DELETE_PROMO] = window.name }
    }

    suspend fun setProtectStarred(enabled: Boolean) {
        context.sortBoxDataStore.edit { it[Keys.PROTECT_STARRED] = enabled }
    }

    suspend fun setMutePromotionsNotifications(muted: Boolean) {
        context.sortBoxDataStore.edit { it[Keys.MUTE_PROMO_NOTIF] = muted }
    }

    suspend fun setHideContentOnLockScreen(hide: Boolean) {
        context.sortBoxDataStore.edit { it[Keys.HIDE_LOCK_SCREEN] = hide }
    }

    suspend fun setEnableSmartReplies(enabled: Boolean) {
        context.sortBoxDataStore.edit { it[Keys.SMART_REPLIES] = enabled }
    }

    suspend fun setSignature(enabled: Boolean, text: String) {
        context.sortBoxDataStore.edit {
            it[Keys.ENABLE_SIGNATURE] = enabled
            it[Keys.SIGNATURE_TEXT] = text
        }
    }

    suspend fun setLastSyncTimestamp(timestamp: Long) {
        context.sortBoxDataStore.edit { it[Keys.LAST_SYNC] = timestamp }
    }

    suspend fun setLastAutoDeleteTimestamp(timestamp: Long) {
        context.sortBoxDataStore.edit { it[Keys.LAST_AUTO_DELETE] = timestamp }
    }
}
