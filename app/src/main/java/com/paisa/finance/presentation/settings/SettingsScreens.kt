package com.paisa.finance.presentation.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paisa.finance.BuildConfig
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.preferences.UserPreferences
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.security.BiometricAuthManager
import com.paisa.finance.core.update.AppUpdateInfo
import com.paisa.finance.core.update.AppUpdateManager
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassDialog
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.components.ResponsiveBox
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.core.ui.theme.ThemePreference
import com.paisa.finance.data.repository.AnshRepository
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.BackupRepository
import com.paisa.finance.data.repository.CloudSyncAndFamilyRepository
import com.paisa.finance.domain.model.AiMode
import com.paisa.finance.domain.model.UserProfile
import com.paisa.finance.presentation.navigation.PaisaRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SettingsState(
    val prefs: UserPreferences = UserPreferences(),
    val profile: UserProfile? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val availableModels: List<String> = emptyList(),
    val isBusy: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val preferencesStore: UserPreferencesStore,
    private val backupRepository: BackupRepository,
    private val syncRepository: CloudSyncAndFamilyRepository,
    private val anshRepository: AnshRepository,
    val biometricAuthManager: BiometricAuthManager,
    private val appUpdateManager: AppUpdateManager
) : ViewModel() {

    private val _pendingUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val pendingUpdate: StateFlow<AppUpdateInfo?> = _pendingUpdate

    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setAutoCheckUpdates(enabled)
    }

    fun setUpdateRepoSlug(slug: String) = viewModelScope.launch {
        preferencesStore.setUpdateRepoSlug(slug)
        _status.value = "Update source repo saved."
    }

    fun checkForUpdatesNow() = viewModelScope.launch {
        _busy.value = true; clearNotices()
        val slug = preferencesStore.current().updateRepoSlug
        when (val r = appUpdateManager.checkForUpdate(slug)) {
            is AppResult.Success -> {
                _pendingUpdate.value = r.data
                _status.value = if (r.data != null) "Update ${r.data.versionName} available!" else "Already on latest version (${BuildConfig.VERSION_NAME})."
            }
            is AppResult.Error -> _error.value = r.message
        }
        _busy.value = false
    }

    fun installPendingUpdate() = viewModelScope.launch {
        val info = _pendingUpdate.value ?: return@launch
        if (!appUpdateManager.canRequestPackageInstalls()) {
            appUpdateManager.openInstallPermissionSettings()
            _error.value = "Enable 'Install unknown apps' for PAISA, then tap Install Update again."
            return@launch
        }
        _busy.value = true
        when (val dl = appUpdateManager.downloadAndVerifyApk(info) {}) {
            is AppResult.Success -> {
                appUpdateManager.launchApkInstaller(dl.data)
                _status.value = "Installer opened."
            }
            is AppResult.Error -> _error.value = dl.message
        }
        _busy.value = false
    }

    private val _status = MutableStateFlow<String?>(null)
    private val _error = MutableStateFlow<String?>(null)
    private val _models = MutableStateFlow<List<String>>(emptyList())
    private val _busy = MutableStateFlow(false)

    val uiState: StateFlow<SettingsState> = combine(
        preferencesStore.preferencesFlow,
        authRepository.sessionState,
        _status,
        _error,
        combine(_models, _busy) { m, b -> m to b }
    ) { prefs, session, status, err, (models, busy) ->
        SettingsState(
            prefs = prefs,
            profile = (session as? AuthSessionState.Authenticated)?.profile,
            statusMessage = status,
            errorMessage = err,
            availableModels = models,
            isBusy = busy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    fun clearNotices() { _status.value = null; _error.value = null }

    fun setTheme(theme: ThemePreference) = viewModelScope.launch { preferencesStore.setTheme(theme) }
    fun setLanguage(lang: String) = viewModelScope.launch { preferencesStore.setLanguage(lang) }
    fun setCurrency(code: String) = viewModelScope.launch { preferencesStore.setCurrency(code) }
    fun setHideBalances(hide: Boolean) = viewModelScope.launch { preferencesStore.setHideBalances(hide) }
    fun setHideWidgetBalances(hide: Boolean) = viewModelScope.launch { preferencesStore.setHideWidgetBalances(hide) }
    fun setBiometricLock(enabled: Boolean) = viewModelScope.launch { preferencesStore.setBiometricLock(enabled) }
    fun setLockTimeout(sec: Int) = viewModelScope.launch { preferencesStore.setLockTimeoutSeconds(sec) }
    fun setCloudSyncConsent(consent: Boolean) = viewModelScope.launch { preferencesStore.setCloudSyncConsent(consent) }
    fun setAiConsent(consent: Boolean) = viewModelScope.launch { preferencesStore.setAiConsent(consent) }
    fun setAiMode(mode: AiMode) = viewModelScope.launch { preferencesStore.setAiMode(mode) }
    fun setAiProxyUrl(url: String) = viewModelScope.launch { preferencesStore.setAiProxyUrl(url); _status.value = "Proxy URL saved." }
    fun setAiModelId(modelId: String) = viewModelScope.launch { preferencesStore.setAiModelId(modelId); _status.value = "Model updated to $modelId." }

    fun saveByokKey(key: String) = viewModelScope.launch {
        preferencesStore.saveByokApiKey(key)
        _status.value = if (key.isBlank()) "Stored API key removed." else "API key encrypted via Android Keystore and saved."
    }

    fun verifyModels() = viewModelScope.launch {
        _busy.value = true; clearNotices()
        when (val res = anshRepository.fetchAvailableModels()) {
            is AppResult.Success -> { _models.value = res.data; _status.value = "Found ${res.data.size} active Groq model(s)." }
            is AppResult.Error -> _error.value = res.message
        }
        _busy.value = false
    }

    fun updateProfile(name: String, lang: String, currency: String, theme: ThemePreference) = viewModelScope.launch {
        when (val r = authRepository.updateProfile(name, lang, currency, theme.name)) {
            is AppResult.Success -> _status.value = "Profile updated."
            is AppResult.Error -> _error.value = r.message
        }
    }

    fun syncNow() = viewModelScope.launch {
        val uid = authRepository.currentUid ?: return@launch
        _busy.value = true; clearNotices()
        when (val r = syncRepository.syncUserData(uid)) {
            is AppResult.Success -> _status.value = r.data
            is AppResult.Error -> _error.value = r.message
        }
        _busy.value = false
    }

    fun createBackup(passphrase: String?, onReady: (File) -> Unit) = viewModelScope.launch {
        val uid = authRepository.currentUid ?: return@launch
        _busy.value = true; clearNotices()
        when (val r = backupRepository.createJsonBackupFile(uid, passphrase?.ifBlank { null })) {
            is AppResult.Success -> { _status.value = "Backup created: ${r.data.name}"; onReady(r.data) }
            is AppResult.Error -> _error.value = r.message
        }
        _busy.value = false
    }

    fun restoreBackup(raw: String, passphrase: String?) = viewModelScope.launch {
        val uid = authRepository.currentUid ?: return@launch
        _busy.value = true; clearNotices()
        when (val r = backupRepository.restoreFromBackupContent(uid, raw, passphrase?.ifBlank { null })) {
            is AppResult.Success -> _status.value = "Restored ${r.data} transaction(s) safely."
            is AppResult.Error -> _error.value = r.message
        }
        _busy.value = false
    }

    fun exportCsv(onReady: (File) -> Unit) = viewModelScope.launch {
        val uid = authRepository.currentUid ?: return@launch
        when (val r = backupRepository.exportCsv(uid, uiState.value.prefs.currencyCode)) {
            is AppResult.Success -> { _status.value = "CSV exported."; onReady(r.data) }
            is AppResult.Error -> _error.value = r.message
        }
    }

    fun updateNotifPrefs(
        bills: Boolean? = null, budgets: Boolean? = null, recurring: Boolean? = null,
        daily: Boolean? = null, weekly: Boolean? = null, monthly: Boolean? = null,
        goals: Boolean? = null, backup: Boolean? = null, quietStart: Int? = null, quietEnd: Int? = null
    ) = viewModelScope.launch {
        preferencesStore.updateNotificationPrefs(bills, budgets, recurring, daily, weekly, monthly, goals, backup, quietStart, quietEnd)
    }

    fun signOut() = viewModelScope.launch { authRepository.signOut() }

    fun deleteAccount() = viewModelScope.launch {
        when (val r = authRepository.deleteAccount()) {
            is AppResult.Success -> _status.value = "Account deleted."
            is AppResult.Error -> _error.value = r.message
        }
    }
}

@Composable
fun SettingsScreen(
    onNavigate: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var confirmDelete by remember { mutableStateOf(false) }

    ResponsiveBox(maxContentWidth = 760.dp, modifier = Modifier.statusBarsPadding()) { info ->
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = info.horizontalPadding, end = info.horizontalPadding, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
        }

        // Profile Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = colors.emeraldAccent, onClick = { onNavigate(PaisaRoute.PROFILE) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(36.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(state.profile?.fullName ?: "PAISA User", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            if (state.profile?.isOfflineLocal == true) "Offline Local Vault" else state.profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                }
            }
        }

        // Theme & Quick Personalization
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance & Locale", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ThemePreference.entries.forEach { t ->
                            val sel = state.prefs.themePreference == t
                            Box(
                                modifier = Modifier.weight(1f).clip(CircleShape)
                                    .background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                                    .border(1.dp, if (sel) colors.emeraldAccent else Color.Transparent, CircleShape)
                                    .clickable { viewModel.setTheme(t) }.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("en" to "English", "hi" to "हिन्दी").forEach { (code, lbl) ->
                            val sel = state.prefs.preferredLanguage == code
                            Box(
                                modifier = Modifier.weight(1f).clip(CircleShape)
                                    .background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                                    .clickable { viewModel.setLanguage(code) }.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(lbl, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyFormatter.supportedCurrencies.forEach { spec ->
                            val sel = state.prefs.currencyCode == spec.code
                            Box(
                                modifier = Modifier.clip(CircleShape)
                                    .background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                                    .clickable { viewModel.setCurrency(spec.code) }.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("${spec.symbol} ${spec.code}", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary) }
                        }
                    }
                }
            }
        }

        // Modules & Features
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 6.dp, horizontal = 12.dp)) {
                Column {
                    SettingsRow("Accounts & Wallets", Icons.Rounded.AccountBalanceWallet) { onNavigate(PaisaRoute.ACCOUNTS) }
                    SettingsRow("Expense & Income Categories", Icons.Rounded.Category) { onNavigate(PaisaRoute.CATEGORIES) }
                    SettingsRow("Savings Goals", Icons.Rounded.Savings) { onNavigate(PaisaRoute.SAVINGS) }
                    SettingsRow("Udhaar Tracker", Icons.Rounded.Handshake) { onNavigate(PaisaRoute.UDHAAR) }
                    SettingsRow("Recurring Transactions", Icons.Rounded.Repeat) { onNavigate(PaisaRoute.RECURRING) }
                    SettingsRow("Bill Reminders", Icons.Rounded.NotificationsActive) { onNavigate(PaisaRoute.REMINDERS) }
                    SettingsRow("Family Workspace", Icons.Rounded.Groups) { onNavigate(PaisaRoute.FAMILY) }
                }
            }
        }

        // System, AI, Security & Backup
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 6.dp, horizontal = 12.dp)) {
                Column {
                    SettingsRow("ANSH AI Configuration", Icons.Rounded.AutoAwesome) { onNavigate(PaisaRoute.ANSH_CONFIG) }
                    SettingsRow("Notification Preferences", Icons.Rounded.Notifications) { onNavigate(PaisaRoute.NOTIFICATIONS_SETTINGS) }
                    SettingsRow("Security & Biometric Lock", Icons.Rounded.Security) { onNavigate(PaisaRoute.SECURITY) }
                    SettingsRow("Backup, Export & Cloud Sync", Icons.Rounded.Backup) { onNavigate(PaisaRoute.BACKUP_SYNC) }
                    SettingsRow("About, Help & Privacy Policy", Icons.Rounded.Info) { onNavigate(PaisaRoute.ABOUT_PRIVACY) }
                }
            }
        }

        // Sign Out & Account Deletion
        item {
            GlassButton("Sign Out", leadingIcon = Icons.AutoMirrored.Rounded.Logout, isPrimary = false, onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            GlassButton("Delete Account", leadingIcon = Icons.Rounded.DeleteForever, isPrimary = true, accentColor = colors.expense, onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth())
        }
    }
    }

    if (confirmDelete) {
        GlassDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Delete Account?",
            message = "This permanently removes your PAISA profile and clears local preferences. Back up your data first if needed.",
            confirmText = "Delete Forever",
            isDestructive = true,
            onConfirm = { viewModel.deleteAccount(); confirmDelete = false }
        )
    }
}

@Composable
private fun SettingsRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = PaisaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textTertiary)
    }
}

@Composable
fun ProfileScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var name by remember(state.profile) { mutableStateOf(state.profile?.fullName.orEmpty()) }

    SubPageScaffold("Profile", onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassTextField(name, { name = it }, label = "Full Name")
                Text("Email: ${state.profile?.email ?: "-"}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                Text("Mode: ${if (state.profile?.isOfflineLocal == true) "Offline Local Vault" else "Firebase Cloud Account"}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                state.profile?.createdAt?.let {
                    Text("Created: ${DateUtils.formatFullDate(it)}", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                }
                state.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.income) }
                state.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense) }
                GlassButton("Save Profile", onClick = {
                    viewModel.updateProfile(name, state.prefs.preferredLanguage, state.prefs.currencyCode, state.prefs.themePreference)
                }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun SecuritySettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    val canBio = remember { viewModel.biometricAuthManager.canAuthenticate() }

    SubPageScaffold("Security & Privacy", onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ToggleRow("Biometric / PIN App Lock", state.prefs.biometricLockEnabled, enabled = canBio) {
                    viewModel.setBiometricLock(it)
                }
                if (!canBio) {
                    Text("No biometric or device credential lock configured on this device.", style = MaterialTheme.typography.bodySmall, color = colors.warning)
                }
                Text("App Lock Timeout", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Immediate", 30 to "30s", 60 to "1m", 300 to "5m").forEach { (sec, lbl) ->
                        val sel = state.prefs.lockTimeoutSeconds == sec
                        Box(modifier = Modifier.clip(CircleShape).background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle).clickable { viewModel.setLockTimeout(sec) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                        }
                    }
                }
                ToggleRow("Hide Balances in App", state.prefs.hideBalances) { viewModel.setHideBalances(it) }
                ToggleRow("Hide Values on Home Widgets", state.prefs.hideWidgetBalances) { viewModel.setHideWidgetBalances(it) }
            }
        }
    }
}

@Composable
fun BackupSyncScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    val context = LocalContext.current
    var passphrase by remember { mutableStateOf("") }

    fun share(file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = mime; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Export PAISA Backup"))
    }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { raw -> viewModel.restoreBackup(raw, passphrase) }
        }
    }

    SubPageScaffold("Backup & Cloud Sync", onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cloud Synchronization", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                ToggleRow("Explicit Cloud Sync Consent", state.prefs.cloudSyncConsent) { viewModel.setCloudSyncConsent(it) }
                Text(
                    "Last synced: ${if (state.prefs.lastCloudSyncAt == 0L) "Never" else DateUtils.formatFullDate(state.prefs.lastCloudSyncAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                GlassButton("Sync Now", leadingIcon = Icons.Rounded.CloudSync, loading = state.isBusy, onClick = viewModel::syncNow, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Local Backup & Export", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                GlassTextField(
                    passphrase, { passphrase = it }, label = "Optional Encryption Passphrase",
                    visualTransformation = PasswordVisualTransformation()
                )
                GlassButton("Create JSON Backup", leadingIcon = Icons.Rounded.Backup, onClick = { viewModel.createBackup(passphrase) { share(it, "application/octet-stream") } }, modifier = Modifier.fillMaxWidth())
                GlassButton("Restore From Backup File", isPrimary = false, onClick = { restorePicker.launch("*/*") }, modifier = Modifier.fillMaxWidth())
                GlassButton("Export CSV Spreadsheet", leadingIcon = Icons.Rounded.FileDownload, isPrimary = false, onClick = { viewModel.exportCsv { share(it, "text/csv") } }, modifier = Modifier.fillMaxWidth())
            }
        }
        state.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.income) }
        state.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense) }
    }
}

@Composable
fun AnshConfigScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var proxyUrl by remember(state.prefs.aiProxyUrl) { mutableStateOf(state.prefs.aiProxyUrl) }
    var modelId by remember(state.prefs.aiModelId) { mutableStateOf(state.prefs.aiModelId) }
    var byokKey by remember { mutableStateOf("") }

    SubPageScaffold("ANSH AI Configuration", onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = colors.emeraldAccent) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ANSH — Powered by Groq", style = MaterialTheme.typography.titleMedium, color = colors.emeraldAccent)
                ToggleRow("Allow Financial Context Sharing", state.prefs.aiConsentGranted) { viewModel.setAiConsent(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AiMode.entries.forEach { m ->
                        val sel = state.prefs.aiMode == m
                        Box(modifier = Modifier.weight(1f).clip(CircleShape).background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle).clickable { viewModel.setAiMode(m) }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(if (m == AiMode.PROXY) "Backend Proxy" else "BYOK Mode", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        }
                    }
                }
                if (state.prefs.aiMode == AiMode.PROXY) {
                    GlassTextField(proxyUrl, { proxyUrl = it }, label = "HTTPS Proxy URL", placeholder = "https://your-paisa-proxy.run.app")
                    GlassButton("Save Proxy URL", isPrimary = false, onClick = { viewModel.setAiProxyUrl(proxyUrl) }, modifier = Modifier.fillMaxWidth())
                } else {
                    Text(
                        "Security Notice: Your Groq key is encrypted via Android Keystore AES-256-GCM. However, client-side API credentials on a device cannot be completely protected from reverse engineering. Use the Kotlin Ktor backend proxy for production.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.warning
                    )
                    GlassTextField(byokKey, { byokKey = it }, label = if (state.prefs.hasByokKey) "Replace Groq API Key (stored)" else "Groq API Key (gsk_...)", visualTransformation = PasswordVisualTransformation())
                    GlassButton("Encrypt & Save Key", isPrimary = false, onClick = { viewModel.saveByokKey(byokKey); byokKey = "" }, modifier = Modifier.fillMaxWidth())
                }
                GlassTextField(modelId, { modelId = it }, label = "Model ID")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassButton("Save Model", isPrimary = false, onClick = { viewModel.setAiModelId(modelId) }, modifier = Modifier.weight(1f))
                    GlassButton("Verify Models", loading = state.isBusy, onClick = viewModel::verifyModels, modifier = Modifier.weight(1f))
                }
                if (state.availableModels.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.availableModels.take(8).forEach { m ->
                            Box(modifier = Modifier.clip(CircleShape).background(colors.glassSurfaceSubtle).clickable { modelId = m; viewModel.setAiModelId(m) }.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                Text(m, style = MaterialTheme.typography.labelSmall, color = colors.emeraldAccent)
                            }
                        }
                    }
                }
                state.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.income) }
                state.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense) }
            }
        }
    }
}

@Composable
fun NotificationsSettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    SubPageScaffold("Notifications", onBack) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GlassButton("Request Android Notification Permission", isPrimary = false, onClick = {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))
        }
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToggleRow("Upcoming Bills & Udhaar", state.prefs.notifyBills) { viewModel.updateNotifPrefs(bills = it) }
                ToggleRow("Budget Warnings (50/75/90/100%)", state.prefs.notifyBudgets) { viewModel.updateNotifPrefs(budgets = it) }
                ToggleRow("Recurring Transaction Alerts", state.prefs.notifyRecurring) { viewModel.updateNotifPrefs(recurring = it) }
                ToggleRow("Daily Financial Summary", state.prefs.notifyDailySummary) { viewModel.updateNotifPrefs(daily = it) }
                ToggleRow("Weekly Summary", state.prefs.notifyWeeklySummary) { viewModel.updateNotifPrefs(weekly = it) }
                ToggleRow("Monthly Summary", state.prefs.notifyMonthlySummary) { viewModel.updateNotifPrefs(monthly = it) }
                ToggleRow("Savings Goal Milestones", state.prefs.notifyGoals) { viewModel.updateNotifPrefs(goals = it) }
                ToggleRow("Backup Reminders", state.prefs.notifyBackupReminder) { viewModel.updateNotifPrefs(backup = it) }
                Text("Quiet Hours: ${state.prefs.quietHoursStartHour}:00 → ${state.prefs.quietHoursEndHour}:00", style = MaterialTheme.typography.bodySmall, color = PaisaTheme.colors.textSecondary)
                Text("Note: Android battery optimization may delay background WorkManager deliveries.", style = MaterialTheme.typography.labelSmall, color = PaisaTheme.colors.textTertiary)
            }
        }
    }
}

@Composable
fun AboutPrivacyScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingUpdate by viewModel.pendingUpdate.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    val context = LocalContext.current
    var repoSlug by remember(state.prefs.updateRepoSlug) { mutableStateOf(state.prefs.updateRepoSlug) }

    SubPageScaffold("About, Updates & Privacy", onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = colors.emeraldAccent) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PAISA v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Text("Your Money. Your Control.", style = MaterialTheme.typography.bodyMedium, color = colors.emeraldAccent)
                ToggleRow("Auto-check GitHub Releases on launch", state.prefs.autoCheckUpdates) {
                    viewModel.setAutoCheckUpdates(it)
                }
                GlassTextField(repoSlug, { repoSlug = it }, label = "GitHub Repo (owner/repo)", placeholder = "username/paisa-android")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassButton("Save Repo", isPrimary = false, onClick = { viewModel.setUpdateRepoSlug(repoSlug) }, modifier = Modifier.weight(1f))
                    GlassButton("Check Updates", loading = state.isBusy, onClick = viewModel::checkForUpdatesNow, modifier = Modifier.weight(1f))
                }
                if (pendingUpdate != null) {
                    GlassButton("Download & Install ${pendingUpdate!!.versionName}", loading = state.isBusy, onClick = viewModel::installPendingUpdate, modifier = Modifier.fillMaxWidth())
                }
                state.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.income) }
                state.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense) }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = colors.transfer) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("About the Developer", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("Anshu Dubey", style = MaterialTheme.typography.titleSmall, color = colors.emeraldAccent)
                    }
                }
                Text(
                    "Designed and developed by Anshu Dubey — building clean, fast, privacy-first software and modern Android experiences.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                GlassButton(
                    text = "Visit Portfolio • devanshu.page.gd",
                    leadingIcon = Icons.Rounded.Language,
                    isPrimary = false,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://devanshu.page.gd")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Privacy Policy & Disclosures", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    "• PAISA stores all financial records locally in your private Room SQLite database.\n• PAISA NEVER reads financial SMS, contacts, or bank credentials.\n• Cloud synchronization via Firebase Firestore is strictly opt-in and protected by per-user security rules.\n• ANSH — Powered by Groq sends minimal summary context only after explicit consent and never executes unrestricted commands or raw SQL.\n• ANSH is an informational assistant, NOT a SEBI-registered financial advisor.\n• In-app auto-updates download verified APKs strictly from the configured GitHub Releases repository.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, enabled: Boolean = true, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PaisaTheme.colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SubPageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    ResponsiveBox(maxContentWidth = 760.dp, modifier = Modifier.statusBarsPadding().imePadding()) { info ->
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = info.horizontalPadding, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Text(title, style = MaterialTheme.typography.headlineMedium, color = PaisaTheme.colors.textPrimary)
            }
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = info.horizontalPadding, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content()
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
