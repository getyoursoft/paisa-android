package com.paisa.finance.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.preferences.UserPreferences
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.security.BiometricAuthManager
import com.paisa.finance.core.ui.theme.ThemePreference
import com.paisa.finance.core.update.AppUpdateInfo
import com.paisa.finance.core.update.AppUpdateManager
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.BudgetPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

data class UpdateUiState(
    val available: AppUpdateInfo? = null,
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val status: String? = null,
    val error: String? = null
)

@HiltViewModel
class AppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val ledgerRepository: LedgerRepository,
    private val preferencesStore: UserPreferencesStore,
    val biometricAuthManager: BiometricAuthManager,
    val appUpdateManager: AppUpdateManager
) : ViewModel() {

    val sessionState: StateFlow<AuthSessionState> = authRepository.sessionState

    val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isAppLocked: StateFlow<Boolean> = biometricAuthManager.isLocked

    val isFirebaseConfigured: Boolean
        get() = authRepository.isFirebaseConfigured

    private val _authUi = MutableStateFlow(AuthUiState())
    val authUi: StateFlow<AuthUiState> = _authUi.asStateFlow()

    private val _updateUi = MutableStateFlow(UpdateUiState())
    val updateUi: StateFlow<UpdateUiState> = _updateUi.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.restoreSession()
            val prefs = preferencesStore.current()
            if (prefs.biometricLockEnabled) {
                biometricAuthManager.evaluateLockOnForeground(true, prefs.lockTimeoutSeconds)
            }
            if (prefs.autoCheckUpdates && prefs.updateRepoSlug.isNotBlank()) {
                checkForAppUpdate(silent = true)
            }
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        viewModelScope.launch {
            val repo = preferencesStore.current().updateRepoSlug
            if (repo.isBlank()) {
                if (!silent) _updateUi.value = UpdateUiState(error = "Set your GitHub repo (owner/repo) in Settings → App Updates.")
                return@launch
            }
            if (!silent) _updateUi.value = UpdateUiState(status = "Checking GitHub Releases...")
            when (val res = appUpdateManager.checkForUpdate(repo)) {
                is AppResult.Success -> {
                    _updateUi.value = if (res.data != null) {
                        UpdateUiState(available = res.data)
                    } else if (!silent) {
                        UpdateUiState(status = "You're on the latest version!")
                    } else UpdateUiState()
                }
                is AppResult.Error -> {
                    _updateUi.value = if (!silent) UpdateUiState(error = res.message) else UpdateUiState()
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = _updateUi.value.available ?: return
        if (!appUpdateManager.canRequestPackageInstalls()) {
            appUpdateManager.openInstallPermissionSettings()
            _updateUi.value = _updateUi.value.copy(error = "Allow 'Install unknown apps' for PAISA, then tap Update Now again.")
            return
        }
        viewModelScope.launch {
            _updateUi.value = _updateUi.value.copy(isDownloading = true, progress = 0f, error = null, status = "Downloading ${info.versionName}...")
            when (val dl = appUpdateManager.downloadAndVerifyApk(info) { p ->
                _updateUi.value = _updateUi.value.copy(progress = p)
            }) {
                is AppResult.Success -> {
                    _updateUi.value = _updateUi.value.copy(isDownloading = false, progress = 1f, status = "Launching installer...")
                    when (val launch = appUpdateManager.launchApkInstaller(dl.data)) {
                        is AppResult.Success -> _updateUi.value = UpdateUiState()
                        is AppResult.Error -> _updateUi.value = _updateUi.value.copy(error = launch.message)
                    }
                }
                is AppResult.Error -> _updateUi.value = _updateUi.value.copy(isDownloading = false, error = dl.message)
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateUi.value = _updateUi.value.copy(available = null, error = null)
    }

    fun clearAuthFeedback() {
        _authUi.value = AuthUiState()
    }

    fun signInEmail(email: String, password: String) {
        viewModelScope.launch {
            _authUi.value = AuthUiState(loading = true)
            when (val res = authRepository.signInWithEmail(email, password)) {
                is AppResult.Success -> _authUi.value = AuthUiState()
                is AppResult.Error -> _authUi.value = AuthUiState(error = res.message)
            }
        }
    }

    fun registerEmail(fullName: String, email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authUi.value = AuthUiState(loading = true)
            when (val res = authRepository.registerWithEmail(fullName, email, password)) {
                is AppResult.Success -> {
                    _authUi.value = AuthUiState(message = "Account created! Verification email sent if configured.")
                    onSuccess()
                }
                is AppResult.Error -> _authUi.value = AuthUiState(error = res.message)
            }
        }
    }

    fun signInGoogle(activityContext: Context) {
        viewModelScope.launch {
            _authUi.value = AuthUiState(loading = true)
            when (val res = authRepository.signInWithGoogle(activityContext)) {
                is AppResult.Success -> _authUi.value = AuthUiState()
                is AppResult.Error -> _authUi.value = AuthUiState(error = res.message)
            }
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _authUi.value = AuthUiState(loading = true)
            when (val res = authRepository.sendPasswordReset(email)) {
                is AppResult.Success -> _authUi.value = AuthUiState(message = "Password reset link sent to $email.")
                is AppResult.Error -> _authUi.value = AuthUiState(error = res.message)
            }
        }
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            _authUi.value = AuthUiState(loading = true)
            when (val res = authRepository.sendEmailVerification()) {
                is AppResult.Success -> _authUi.value = AuthUiState(message = "Verification email sent.")
                is AppResult.Error -> _authUi.value = AuthUiState(error = res.message)
            }
        }
    }

    fun checkEmailVerified(onVerified: () -> Unit) {
        viewModelScope.launch {
            _authUi.value = AuthUiState(loading = true)
            when (val res = authRepository.refreshEmailVerificationStatus()) {
                is AppResult.Success -> {
                    if (res.data) {
                        _authUi.value = AuthUiState(message = "Email verified!")
                        onVerified()
                    } else {
                        _authUi.value = AuthUiState(error = "Email not verified yet. Please check your inbox.")
                    }
                }
                is AppResult.Error -> _authUi.value = AuthUiState(error = res.message)
            }
        }
    }

    fun continueOfflineLocal() {
        viewModelScope.launch {
            _authUi.value = AuthUiState(loading = true)
            when (val res = authRepository.continueOfflineLocalVault()) {
                is AppResult.Success -> _authUi.value = AuthUiState()
                is AppResult.Error -> _authUi.value = AuthUiState(error = res.message)
            }
        }
    }

    fun completeOnboarding(
        language: String,
        currencyCode: String,
        monthlyBudgetPaise: Long?,
        accountName: String,
        accountType: AccountType,
        startingBalancePaise: Long,
        enableBiometric: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            preferencesStore.setLanguage(language)
            preferencesStore.setCurrency(currencyCode)
            preferencesStore.setBiometricLock(enableBiometric)
            val uid = authRepository.currentUid
            if (uid != null) {
                ledgerRepository.createAccount(
                    uid = uid,
                    name = accountName.ifBlank { "Primary Account" },
                    type = accountType,
                    openingBalancePaise = startingBalancePaise.coerceAtLeast(0L)
                )
                if (monthlyBudgetPaise != null && monthlyBudgetPaise > 0L) {
                    ledgerRepository.saveBudget(
                        uid = uid,
                        name = "Monthly Budget",
                        categoryId = null,
                        limitPaise = monthlyBudgetPaise,
                        period = BudgetPeriod.MONTHLY,
                        yearMonth = YearMonth.now()
                    )
                }
            }
            preferencesStore.setOnboardingCompleted(true)
            onDone()
        }
    }

    fun toggleHideBalances() {
        viewModelScope.launch {
            preferencesStore.setHideBalances(!preferences.value.hideBalances)
        }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferencesStore.setTheme(theme) }
    }

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }
}
