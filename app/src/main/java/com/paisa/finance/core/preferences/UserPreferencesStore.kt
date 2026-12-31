package com.paisa.finance.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.paisa.finance.BuildConfig
import com.paisa.finance.core.security.KeystoreCrypto
import com.paisa.finance.core.ui.theme.ThemePreference
import com.paisa.finance.domain.model.AiMode
import com.paisa.finance.domain.model.DashboardSection
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.paisaDataStore: DataStore<Preferences> by preferencesDataStore(name = "paisa_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val offlineLocalUid: String? = null,
    val preferredLanguage: String = "en",
    val currencyCode: String = "INR",
    val themePreference: ThemePreference = ThemePreference.DARK,
    val hideBalances: Boolean = false,
    val hideWidgetBalances: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 30,
    val cloudSyncConsent: Boolean = false,
    val lastCloudSyncAt: Long = 0L,
    val aiConsentGranted: Boolean = false,
    val aiMode: AiMode = AiMode.PROXY,
    val aiProxyUrl: String = BuildConfig.DEFAULT_ANSH_PROXY_URL,
    val aiModelId: String = "llama-3.3-70b-versatile",
    val hasByokKey: Boolean = false,
    val notifyBills: Boolean = true,
    val notifyBudgets: Boolean = true,
    val notifyRecurring: Boolean = true,
    val notifyDailySummary: Boolean = false,
    val notifyWeeklySummary: Boolean = true,
    val notifyMonthlySummary: Boolean = true,
    val notifyGoals: Boolean = true,
    val notifyBackupReminder: Boolean = true,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 7,
    val dailySummaryHour: Int = 20,
    val weeklySummaryDayOfWeek: Int = 7, // Sunday
    val hiddenDashboardSections: Set<String> = emptySet(),
    val autoCheckUpdates: Boolean = true,
    val updateRepoSlug: String = BuildConfig.GITHUB_UPDATE_REPO
)

@Singleton
class UserPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: KeystoreCrypto
) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val OFFLINE_LOCAL_UID = stringPreferencesKey("offline_local_uid")
        val LANGUAGE = stringPreferencesKey("preferred_language")
        val CURRENCY = stringPreferencesKey("currency_code")
        val THEME = stringPreferencesKey("theme_preference")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val HIDE_WIDGET_BALANCES = booleanPreferencesKey("hide_widget_balances")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val LOCK_TIMEOUT = intPreferencesKey("lock_timeout_seconds")
        val CLOUD_SYNC_CONSENT = booleanPreferencesKey("cloud_sync_consent")
        val LAST_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
        val AI_CONSENT = booleanPreferencesKey("ai_consent_granted")
        val AI_MODE = stringPreferencesKey("ai_mode")
        val AI_PROXY_URL = stringPreferencesKey("ai_proxy_url")
        val AI_MODEL_ID = stringPreferencesKey("ai_model_id")
        val AI_ENCRYPTED_BYOK = stringPreferencesKey("ai_encrypted_byok")
        val NOTIFY_BILLS = booleanPreferencesKey("notify_bills")
        val NOTIFY_BUDGETS = booleanPreferencesKey("notify_budgets")
        val NOTIFY_RECURRING = booleanPreferencesKey("notify_recurring")
        val NOTIFY_DAILY = booleanPreferencesKey("notify_daily")
        val NOTIFY_WEEKLY = booleanPreferencesKey("notify_weekly")
        val NOTIFY_MONTHLY = booleanPreferencesKey("notify_monthly")
        val NOTIFY_GOALS = booleanPreferencesKey("notify_goals")
        val NOTIFY_BACKUP = booleanPreferencesKey("notify_backup")
        val QUIET_START = intPreferencesKey("quiet_hours_start")
        val QUIET_END = intPreferencesKey("quiet_hours_end")
        val DAILY_SUMMARY_HOUR = intPreferencesKey("daily_summary_hour")
        val WEEKLY_SUMMARY_DAY = intPreferencesKey("weekly_summary_day")
        val HIDDEN_SECTIONS = stringSetPreferencesKey("hidden_dashboard_sections")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val UPDATE_REPO_SLUG = stringPreferencesKey("update_repo_slug")
    }

    val preferencesFlow: Flow<UserPreferences> = context.paisaDataStore.data.map { p ->
        UserPreferences(
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            offlineLocalUid = p[Keys.OFFLINE_LOCAL_UID],
            preferredLanguage = p[Keys.LANGUAGE] ?: "en",
            currencyCode = p[Keys.CURRENCY] ?: "INR",
            themePreference = runCatching {
                ThemePreference.valueOf(p[Keys.THEME] ?: ThemePreference.DARK.name)
            }.getOrDefault(ThemePreference.DARK),
            hideBalances = p[Keys.HIDE_BALANCES] ?: false,
            hideWidgetBalances = p[Keys.HIDE_WIDGET_BALANCES] ?: false,
            biometricLockEnabled = p[Keys.BIOMETRIC_LOCK] ?: false,
            lockTimeoutSeconds = p[Keys.LOCK_TIMEOUT] ?: 30,
            cloudSyncConsent = p[Keys.CLOUD_SYNC_CONSENT] ?: false,
            lastCloudSyncAt = p[Keys.LAST_SYNC_AT] ?: 0L,
            aiConsentGranted = p[Keys.AI_CONSENT] ?: false,
            aiMode = runCatching {
                AiMode.valueOf(p[Keys.AI_MODE] ?: AiMode.PROXY.name)
            }.getOrDefault(AiMode.PROXY),
            aiProxyUrl = p[Keys.AI_PROXY_URL] ?: BuildConfig.DEFAULT_ANSH_PROXY_URL,
            aiModelId = p[Keys.AI_MODEL_ID] ?: "llama-3.3-70b-versatile",
            hasByokKey = !p[Keys.AI_ENCRYPTED_BYOK].isNullOrBlank(),
            notifyBills = p[Keys.NOTIFY_BILLS] ?: true,
            notifyBudgets = p[Keys.NOTIFY_BUDGETS] ?: true,
            notifyRecurring = p[Keys.NOTIFY_RECURRING] ?: true,
            notifyDailySummary = p[Keys.NOTIFY_DAILY] ?: false,
            notifyWeeklySummary = p[Keys.NOTIFY_WEEKLY] ?: true,
            notifyMonthlySummary = p[Keys.NOTIFY_MONTHLY] ?: true,
            notifyGoals = p[Keys.NOTIFY_GOALS] ?: true,
            notifyBackupReminder = p[Keys.NOTIFY_BACKUP] ?: true,
            quietHoursStartHour = p[Keys.QUIET_START] ?: 22,
            quietHoursEndHour = p[Keys.QUIET_END] ?: 7,
            dailySummaryHour = p[Keys.DAILY_SUMMARY_HOUR] ?: 20,
            weeklySummaryDayOfWeek = p[Keys.WEEKLY_SUMMARY_DAY] ?: 7,
            hiddenDashboardSections = p[Keys.HIDDEN_SECTIONS] ?: emptySet(),
            autoCheckUpdates = p[Keys.AUTO_CHECK_UPDATES] ?: true,
            updateRepoSlug = p[Keys.UPDATE_REPO_SLUG]?.ifBlank { BuildConfig.GITHUB_UPDATE_REPO }
                ?: BuildConfig.GITHUB_UPDATE_REPO
        )
    }

    suspend fun current(): UserPreferences = preferencesFlow.first()

    suspend fun setOnboardingCompleted(done: Boolean) = context.paisaDataStore.edit {
        it[Keys.ONBOARDING_DONE] = done
    }

    suspend fun setOfflineLocalUid(uid: String?) = context.paisaDataStore.edit {
        if (uid == null) it.remove(Keys.OFFLINE_LOCAL_UID) else it[Keys.OFFLINE_LOCAL_UID] = uid
    }

    suspend fun setLanguage(language: String) = context.paisaDataStore.edit {
        it[Keys.LANGUAGE] = language
    }

    suspend fun setCurrency(code: String) = context.paisaDataStore.edit {
        it[Keys.CURRENCY] = code.uppercase()
    }

    suspend fun setTheme(theme: ThemePreference) = context.paisaDataStore.edit {
        it[Keys.THEME] = theme.name
    }

    suspend fun setHideBalances(hide: Boolean) = context.paisaDataStore.edit {
        it[Keys.HIDE_BALANCES] = hide
    }

    suspend fun setHideWidgetBalances(hide: Boolean) = context.paisaDataStore.edit {
        it[Keys.HIDE_WIDGET_BALANCES] = hide
    }

    suspend fun setBiometricLock(enabled: Boolean) = context.paisaDataStore.edit {
        it[Keys.BIOMETRIC_LOCK] = enabled
    }

    suspend fun setLockTimeoutSeconds(seconds: Int) = context.paisaDataStore.edit {
        it[Keys.LOCK_TIMEOUT] = seconds.coerceAtLeast(0)
    }

    suspend fun setCloudSyncConsent(consent: Boolean) = context.paisaDataStore.edit {
        it[Keys.CLOUD_SYNC_CONSENT] = consent
    }

    suspend fun setLastCloudSyncAt(timestamp: Long) = context.paisaDataStore.edit {
        it[Keys.LAST_SYNC_AT] = timestamp
    }

    suspend fun setAiConsent(granted: Boolean) = context.paisaDataStore.edit {
        it[Keys.AI_CONSENT] = granted
    }

    suspend fun setAiMode(mode: AiMode) = context.paisaDataStore.edit {
        it[Keys.AI_MODE] = mode.name
    }

    suspend fun setAiProxyUrl(url: String) = context.paisaDataStore.edit {
        it[Keys.AI_PROXY_URL] = url.trim().trimEnd('/')
    }

    suspend fun setAiModelId(modelId: String) = context.paisaDataStore.edit {
        it[Keys.AI_MODEL_ID] = modelId.trim()
    }

    /**
     * Encrypts and stores the user's BYOK Groq API key via Android Keystore AES-256-GCM.
     * Never logs or stores plaintext credentials.
     */
    suspend fun saveByokApiKey(plaintextKey: String) = context.paisaDataStore.edit {
        if (plaintextKey.isBlank()) {
            it.remove(Keys.AI_ENCRYPTED_BYOK)
        } else {
            it[Keys.AI_ENCRYPTED_BYOK] = crypto.encryptSecret(plaintextKey.trim())
        }
    }

    suspend fun getDecryptedByokApiKey(): String? {
        val encrypted = context.paisaDataStore.data.first()[Keys.AI_ENCRYPTED_BYOK] ?: return null
        return crypto.decryptSecret(encrypted)
    }

    suspend fun updateNotificationPrefs(
        bills: Boolean? = null,
        budgets: Boolean? = null,
        recurring: Boolean? = null,
        dailySummary: Boolean? = null,
        weeklySummary: Boolean? = null,
        monthlySummary: Boolean? = null,
        goals: Boolean? = null,
        backupReminder: Boolean? = null,
        quietStart: Int? = null,
        quietEnd: Int? = null,
        dailyHour: Int? = null,
        weeklyDay: Int? = null
    ) = context.paisaDataStore.edit {
        bills?.let { v -> it[Keys.NOTIFY_BILLS] = v }
        budgets?.let { v -> it[Keys.NOTIFY_BUDGETS] = v }
        recurring?.let { v -> it[Keys.NOTIFY_RECURRING] = v }
        dailySummary?.let { v -> it[Keys.NOTIFY_DAILY] = v }
        weeklySummary?.let { v -> it[Keys.NOTIFY_WEEKLY] = v }
        monthlySummary?.let { v -> it[Keys.NOTIFY_MONTHLY] = v }
        goals?.let { v -> it[Keys.NOTIFY_GOALS] = v }
        backupReminder?.let { v -> it[Keys.NOTIFY_BACKUP] = v }
        quietStart?.let { v -> it[Keys.QUIET_START] = v.coerceIn(0, 23) }
        quietEnd?.let { v -> it[Keys.QUIET_END] = v.coerceIn(0, 23) }
        dailyHour?.let { v -> it[Keys.DAILY_SUMMARY_HOUR] = v.coerceIn(0, 23) }
        weeklyDay?.let { v -> it[Keys.WEEKLY_SUMMARY_DAY] = v.coerceIn(1, 7) }
    }

    suspend fun toggleDashboardSection(section: DashboardSection, visible: Boolean) {
        context.paisaDataStore.edit {
            val current = (it[Keys.HIDDEN_SECTIONS] ?: emptySet()).toMutableSet()
            if (visible) current.remove(section.key) else current.add(section.key)
            it[Keys.HIDDEN_SECTIONS] = current
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) = context.paisaDataStore.edit {
        it[Keys.AUTO_CHECK_UPDATES] = enabled
    }

    suspend fun setUpdateRepoSlug(slug: String) = context.paisaDataStore.edit {
        it[Keys.UPDATE_REPO_SLUG] = slug.trim().trim('/')
    }

    suspend fun clearAll() = context.paisaDataStore.edit { it.clear() }
}
