package com.sortbox.sms.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sortbox.sms.BuildConfig
import com.sortbox.sms.core.brand.AppBrandConfig
import com.sortbox.sms.core.model.AppThemeMode
import com.sortbox.sms.core.model.AutoDeleteWindow
import com.sortbox.sms.core.model.FontScaleOption
import com.sortbox.sms.core.preferences.UserPreferences
import com.sortbox.sms.core.preferences.UserSettings
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.data.repository.BackupRepository
import com.sortbox.sms.data.repository.SmsRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    repository: SmsRepository,
    onBack: () -> Unit,
    onOpenAutoDelete: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val settings by preferences.settingsFlow.collectAsState(initial = UserSettings())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showThemeDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Settings", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Appearance")
            SettingsNavRow(
                icon = Icons.Outlined.Palette,
                title = "Theme",
                subtitle = settings.themeMode.label,
                onClick = { showThemeDialog = true }
            )
            SettingsSwitchRow(
                title = "Material You dynamic colors",
                subtitle = "Use wallpaper accent colors (Android 12+)",
                checked = settings.useDynamicColors,
                onCheckedChange = { scope.launch { preferences.setDynamicColors(it) } }
            )
            SettingsNavRow(
                icon = Icons.Outlined.Palette,
                title = "Font size",
                subtitle = settings.fontScale.label,
                onClick = { showFontDialog = true }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Smart Organization")
            SettingsNavRow(
                icon = Icons.Outlined.AutoDelete,
                title = "Auto-delete rules",
                subtitle = "OTPs: ${settings.autoDeleteOtp.label} · Promos: ${settings.autoDeletePromo.label}",
                onClick = onOpenAutoDelete
            )
            SettingsNavRow(
                icon = Icons.AutoMirrored.Outlined.Rule,
                title = "Custom sender rules",
                subtitle = "Manage manually categorized senders",
                onClick = onOpenRules
            )
            SettingsNavRow(
                icon = Icons.Outlined.Refresh,
                title = "Re-classify all messages",
                subtitle = "Re-run on-device sorting & bill/OTP extraction",
                onClick = {
                    scope.launch {
                        repository.reclassifyAll()
                        Toast.makeText(context, "Inbox re-classified on-device", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Notifications & Privacy")
            SettingsSwitchRow(
                title = "Mute promotional notifications",
                subtitle = "Keep Promotions silent (recommended)",
                checked = settings.mutePromotionsNotifications,
                onCheckedChange = { scope.launch { preferences.setMutePromotionsNotifications(it) } }
            )
            SettingsSwitchRow(
                title = "Hide SMS content on lock screen",
                subtitle = "Protects OTPs and private messages from lock-screen preview",
                checked = settings.hideContentOnLockScreen,
                onCheckedChange = { scope.launch { preferences.setHideContentOnLockScreen(it) } }
            )
            SettingsSwitchRow(
                title = "Smart reply suggestions",
                subtitle = "100% offline quick reply chips in Personal chats",
                checked = settings.enableSmartReplies,
                onCheckedChange = { scope.launch { preferences.setEnableSmartReplies(it) } }
            )
            SettingsNavRow(
                icon = Icons.Outlined.Lock,
                title = "SMS signature",
                subtitle = if (settings.enableSignature && settings.signatureText.isNotBlank()) settings.signatureText else "Off",
                onClick = { showSignatureDialog = true }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Data & Compliance")
            SettingsNavRow(
                icon = Icons.Outlined.Backup,
                title = "Backup & Restore",
                subtitle = "Export/Import rules, reminders & blocked list via SAF",
                onClick = onOpenBackup
            )
            SettingsNavRow(
                icon = Icons.Outlined.PrivacyTip,
                title = "Privacy Policy & Data Safety",
                subtitle = "Zero internet permission · 100% on-device",
                onClick = onOpenPrivacy
            )
            SettingsNavRow(
                icon = Icons.Outlined.DeleteForever,
                title = "Reset local cache",
                subtitle = "Clears app database cache (does not delete carrier SMS)",
                onClick = { showResetDialog = true }
            )

            Spacer(Modifier.height(16.dp))
            Text(
                "${AppBrandConfig.APP_NAME} v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Choose theme") },
            text = {
                Column {
                    AppThemeMode.entries.forEach { mode ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                scope.launch { preferences.setThemeMode(mode) }
                                showThemeDialog = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.themeMode == mode, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Text(mode.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }

    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            title = { Text("Font size") },
            text = {
                Column {
                    FontScaleOption.entries.forEach { opt ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                scope.launch { preferences.setFontScale(opt) }
                                showFontDialog = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.fontScale == opt, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Text(opt.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFontDialog = false }) { Text("Close") } }
        )
    }

    if (showSignatureDialog) {
        var enabled by remember { mutableStateOf(settings.enableSignature) }
        var text by remember { mutableStateOf(settings.signatureText) }
        AlertDialog(
            onDismissRequest = { showSignatureDialog = false },
            title = { Text("SMS Signature") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Append signature to outgoing SMS")
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Signature text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { preferences.setSignature(enabled, text) }
                    showSignatureDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSignatureDialog = false }) { Text("Cancel") } }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset local app cache?") },
            text = { Text("This clears locally stored sender rules, custom reminders, and cached messages. Your system SMS messages stay safe.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repository.clearLocalCache()
                        Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                    }
                    showResetDialog = false
                }) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoDeleteSettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit
) {
    val settings by preferences.settingsFlow.collectAsState(initial = UserSettings())
    val scope = rememberCoroutineScope()
    var editingOtp by remember { mutableStateOf(false) }
    var editingPromo by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Auto-Delete Rules", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp)) {
                    SettingsNavRow(
                        icon = Icons.Outlined.Shield,
                        title = "Auto-delete OTP messages",
                        subtitle = settings.autoDeleteOtp.label,
                        onClick = { editingOtp = true }
                    )
                    HorizontalDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.AutoDelete,
                        title = "Auto-delete Promotions",
                        subtitle = settings.autoDeletePromo.label,
                        onClick = { editingPromo = true }
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Protect starred messages",
                        subtitle = "Never auto-delete messages you have starred",
                        checked = settings.protectStarredFromAutoDelete,
                        onCheckedChange = { scope.launch { preferences.setProtectStarred(it) } }
                    )
                }
            }
            if (settings.lastAutoDeleteTimestamp > 0) {
                Text(
                    "Last cleanup ran: ${Formatters.formatFullDateTime(settings.lastAutoDeleteTimestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }

    if (editingOtp) {
        WindowPickerDialog(
            title = "Auto-delete OTPs",
            options = listOf(AutoDeleteWindow.NEVER, AutoDeleteWindow.ONE_DAY, AutoDeleteWindow.THREE_DAYS, AutoDeleteWindow.SEVEN_DAYS, AutoDeleteWindow.THIRTY_DAYS),
            selected = settings.autoDeleteOtp,
            onSelect = { scope.launch { preferences.setAutoDeleteOtp(it) }; editingOtp = false },
            onDismiss = { editingOtp = false }
        )
    }
    if (editingPromo) {
        WindowPickerDialog(
            title = "Auto-delete Promotions",
            options = listOf(AutoDeleteWindow.NEVER, AutoDeleteWindow.SEVEN_DAYS, AutoDeleteWindow.FOURTEEN_DAYS, AutoDeleteWindow.THIRTY_DAYS, AutoDeleteWindow.SIXTY_DAYS, AutoDeleteWindow.NINETY_DAYS),
            selected = settings.autoDeletePromo,
            onSelect = { scope.launch { preferences.setAutoDeletePromo(it) }; editingPromo = false },
            onDismiss = { editingPromo = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    backupRepository: BackupRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusText by remember { mutableStateOf("Export your sender rules, blocked list, reminders, archived & pinned chats safely via Android Storage Access Framework.") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val res = backupRepository.exportToUri(uri)
                statusText = res.fold(
                    onSuccess = { count -> "Backup saved successfully ($count items exported)." },
                    onFailure = { err -> "Export failed: ${err.message}" }
                )
                Toast.makeText(context, statusText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = backupRepository.importFromUri(uri)
                statusText = res.fold(
                    onSuccess = { count -> "Restore completed ($count items imported)." },
                    onFailure = { err -> "Import failed: ${err.message}" }
                )
                Toast.makeText(context, statusText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Backup & Restore", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Local Encrypted-Ready Backup", style = MaterialTheme.typography.titleMedium)
                    Text(statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = { exportLauncher.launch("sortbox_sms_backup.json") },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Backup File")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json")) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restore From File")
                    }
                }
            }
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                Column(Modifier.padding(16.dp)) {
                    Text("Privacy Note", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Backups never require MANAGE_EXTERNAL_STORAGE or background cloud uploads. You retain full ownership of where your JSON file is stored.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                title = { Text("Privacy Policy & Data Safety", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("${AppBrandConfig.APP_NAME} — Privacy First", style = MaterialTheme.typography.titleLarge)
            PrivacySection(
                "1. 100% On-Device Processing",
                "${AppBrandConfig.APP_NAME} does NOT declare the INTERNET permission. All SMS classification, OTP extraction, bill/travel reminders, and finance summaries execute strictly offline on your device."
            )
            PrivacySection(
                "2. Data Collection & Sharing",
                "We collect ZERO personal data, ZERO SMS content, ZERO analytics, and ZERO advertising identifiers. Nothing leaves your device unless you manually export a backup file or share a message."
            )
            PrivacySection(
                "3. Permissions Explained",
                "• READ_SMS, SEND_SMS, RECEIVE_SMS, RECEIVE_MMS, RECEIVE_WAP_PUSH: Required solely to function as your Default SMS Handler.\n" +
                    "• READ_CONTACTS (Optional): Used locally to display contact names and photos.\n" +
                    "• READ_PHONE_STATE (Optional): Used locally for Dual-SIM selection.\n" +
                    "• POST_NOTIFICATIONS (Optional): Used locally for incoming message, OTP Copy, and bill reminder alerts.\n\n" +
                    "If you revoke the Default SMS role, the app immediately pauses all SMS provider reads."
            )
            PrivacySection(
                "4. Auto-Delete & Data Control",
                "You can configure automatic cleanup of old OTPs and Promotions, export/restore rules via Android Storage Access Framework, or clear local app cache at any time inside Settings."
            )
            PrivacySection(
                "5. Legal Links & Contact",
                "Privacy Policy: ${AppBrandConfig.PRIVACY_POLICY_URL}\n" +
                    "Terms of Service: ${AppBrandConfig.TERMS_OF_SERVICE_URL}\n" +
                    "Support: ${AppBrandConfig.SUPPORT_URL}"
            )
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
    )
}

@Composable
private fun SettingsNavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun WindowPickerDialog(
    title: String,
    options: List<AutoDeleteWindow>,
    selected: AutoDeleteWindow,
    onSelect: (AutoDeleteWindow) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { opt ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(opt) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == opt, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(opt.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
