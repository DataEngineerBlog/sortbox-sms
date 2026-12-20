package com.sortbox.sms.core.compliance

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object PermissionManager {

    fun requiredSmsPermissions(): Array<String> = arrayOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.SEND_SMS,
        Manifest.permission.RECEIVE_SMS
    )

    fun optionalPermissions(): Array<String> = buildList {
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    fun hasReadSms(context: Context): Boolean = isGranted(context, Manifest.permission.READ_SMS)
    fun hasSendSms(context: Context): Boolean = isGranted(context, Manifest.permission.SEND_SMS)
    fun hasReceiveSms(context: Context): Boolean = isGranted(context, Manifest.permission.RECEIVE_SMS)
    fun hasReadContacts(context: Context): Boolean = isGranted(context, Manifest.permission.READ_CONTACTS)
    fun hasReadPhoneState(context: Context): Boolean = isGranted(context, Manifest.permission.READ_PHONE_STATE)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }

    /**
     * Policy guard: Returns true ONLY when the app is the active Default SMS Handler
     * AND holds READ_SMS permission.
     */
    fun canAccessSmsProvider(context: Context): Boolean =
        DefaultSmsManager.isDefaultSmsApp(context) && hasReadSms(context)

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
