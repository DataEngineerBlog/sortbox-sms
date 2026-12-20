package com.sortbox.sms

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.sortbox.sms.core.compliance.DefaultSmsManager
import com.sortbox.sms.core.compliance.PermissionManager
import com.sortbox.sms.core.preferences.UserSettings
import com.sortbox.sms.data.notification.NotificationHelper
import com.sortbox.sms.ui.navigation.SortBoxNavHost
import com.sortbox.sms.ui.theme.SortBoxTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var app: SortBoxApplication

    private var isDefaultSms by mutableStateOf(false)
    private var isInitialSyncing by mutableStateOf(false)
    private var syncProgress by mutableFloatStateOf(0f)

    private var pendingThreadId by mutableStateOf<Long?>(null)
    private var pendingOpenTab by mutableStateOf<Int?>(null)
    private var pendingComposeAddress by mutableStateOf<String?>(null)
    private var pendingComposeBody by mutableStateOf<String?>(null)
    private var isSettingsLoaded by mutableStateOf(false)

    private val optionalPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        startInitialSyncAndFinishOnboarding()
    }

    private val defaultSmsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultSms = DefaultSmsManager.isDefaultSmsApp(this)
        if (isDefaultSms) {
            optionalPermissionsLauncher.launch(PermissionManager.optionalPermissions())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !isSettingsLoaded }
        enableEdgeToEdge()

        app = application as SortBoxApplication
        isDefaultSms = DefaultSmsManager.isDefaultSmsApp(this)
        handleIncomingIntent(intent)

        setContent {
            val loadedSettings by app.userPreferences.settingsFlow.collectAsState(initial = null)
            if (loadedSettings != null && !isSettingsLoaded) {
                isSettingsLoaded = true
            }
            val settings = loadedSettings ?: return@setContent
            val showOnboarding = !settings.onboardingCompleted || !settings.prominentDisclosureAccepted

            SortBoxTheme(
                themeMode = settings.themeMode,
                useDynamicColors = settings.useDynamicColors,
                fontScale = settings.fontScale
            ) {
                SortBoxNavHost(
                    app = app,
                    startInOnboarding = showOnboarding,
                    disclosureAccepted = settings.prominentDisclosureAccepted,
                    isDefaultSms = isDefaultSms,
                    isInitialSyncing = isInitialSyncing,
                    syncProgress = syncProgress,
                    pendingThreadId = pendingThreadId,
                    pendingOpenTab = pendingOpenTab,
                    pendingComposeAddress = pendingComposeAddress,
                    pendingComposeBody = pendingComposeBody,
                    onConsumePendingIntent = {
                        pendingThreadId = null
                        pendingOpenTab = null
                        pendingComposeAddress = null
                        pendingComposeBody = null
                    },
                    onAcceptDisclosure = {
                        lifecycleScope.launch {
                            app.userPreferences.setDisclosureAccepted(true)
                            if (DefaultSmsManager.isDefaultSmsApp(this@MainActivity)) {
                                optionalPermissionsLauncher.launch(PermissionManager.optionalPermissions())
                            }
                        }
                    },
                    onRequestDefaultSms = {
                        requestDefaultSmsRole()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val nowDefault = DefaultSmsManager.isDefaultSmsApp(this)
        val becameDefault = !isDefaultSms && nowDefault
        isDefaultSms = nowDefault
        if (becameDefault) {
            lifecycleScope.launch { app.repository.syncInbox() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun requestDefaultSmsRole() {
        runCatching {
            defaultSmsLauncher.launch(DefaultSmsManager.createRequestDefaultSmsIntent(this))
        }
    }

    private fun startInitialSyncAndFinishOnboarding() {
        if (isInitialSyncing) return
        lifecycleScope.launch {
            isInitialSyncing = true
            syncProgress = 0.05f
            try {
                app.repository.syncInbox { p -> syncProgress = p }
            } finally {
                isInitialSyncing = false
                app.userPreferences.setOnboardingCompleted(true)
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val threadId = intent.getLongExtra(NotificationHelper.EXTRA_OPEN_THREAD_ID, -1L)
        if (threadId > 0L) {
            pendingThreadId = threadId
            return
        }
        val tab = intent.getIntExtra(NotificationHelper.EXTRA_OPEN_TAB, -1)
        if (tab in 0..3) {
            pendingOpenTab = tab
            return
        }
        when (intent.action) {
            Intent.ACTION_SENDTO, Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                if (uri.scheme in listOf("sms", "smsto", "mms", "mmsto")) {
                    val ssp = uri.schemeSpecificPart ?: ""
                    val rawAddr = ssp.substringBefore('?').trim()
                    val queryBody = if (ssp.contains("body=")) {
                        android.net.Uri.decode(ssp.substringAfter("body=").substringBefore('&'))
                    } else null
                    pendingComposeAddress = rawAddr
                    pendingComposeBody = intent.getStringExtra("sms_body")
                        ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?: queryBody
                }
            }
            Intent.ACTION_SEND -> {
                pendingComposeBody = intent.getStringExtra(Intent.EXTRA_TEXT)
                pendingComposeAddress = intent.getStringExtra("address")
            }
        }
    }
}
