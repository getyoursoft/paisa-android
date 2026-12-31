package com.paisa.finance.data.repository

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.paisa.finance.BuildConfig
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.data.local.SeedData
import com.paisa.finance.data.local.dao.CategoryDao
import com.paisa.finance.data.local.dao.UserProfileDao
import com.paisa.finance.data.local.entity.UserProfileEntity
import com.paisa.finance.data.remote.FirebaseServiceProvider
import com.paisa.finance.domain.model.UserProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class Authenticated(val profile: UserProfile) : AuthSessionState
}

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebase: FirebaseServiceProvider,
    private val userProfileDao: UserProfileDao,
    private val categoryDao: CategoryDao,
    private val preferencesStore: UserPreferencesStore
) {
    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Loading)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    val isFirebaseConfigured: Boolean
        get() = firebase.isConfigured

    val currentUid: String?
        get() = (_sessionState.value as? AuthSessionState.Authenticated)?.profile?.uid

    suspend fun restoreSession() {
        val fbAuth = firebase.auth
        val fbUser = fbAuth?.currentUser
        if (fbUser != null) {
            val profile = ensureLocalProfileAndSeed(fbUser)
            _sessionState.value = AuthSessionState.Authenticated(profile)
            return
        }
        val prefs = preferencesStore.current()
        if (!prefs.offlineLocalUid.isNullOrBlank()) {
            val local = userProfileDao.getProfile(prefs.offlineLocalUid)
            if (local != null) {
                seedDefaultsIfMissing(local.uid)
                _sessionState.value = AuthSessionState.Authenticated(local.toDomain())
                return
            }
        }
        _sessionState.value = AuthSessionState.Unauthenticated
    }

    suspend fun signInWithEmail(email: String, password: String): AppResult<UserProfile> {
        val fbAuth = firebase.auth
            ?: return AppResult.Error("Firebase is not configured yet. Add app/google-services.json or use Offline Local Vault mode.")
        if (email.isBlank() || password.length < 6) {
            return AppResult.Error("Enter a valid email address and a password of at least 6 characters.")
        }
        return try {
            val result = fbAuth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return AppResult.Error("Sign-in succeeded without a user session.")
            preferencesStore.setOfflineLocalUid(null)
            val profile = ensureLocalProfileAndSeed(user)
            _sessionState.value = AuthSessionState.Authenticated(profile)
            AppResult.Success(profile)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Failed to sign in. Please verify your credentials.", e)
        }
    }

    suspend fun registerWithEmail(fullName: String, email: String, password: String): AppResult<UserProfile> {
        val fbAuth = firebase.auth
            ?: return AppResult.Error("Firebase is not configured yet. Add app/google-services.json or use Offline Local Vault mode.")
        if (fullName.trim().length < 2) {
            return AppResult.Error("Enter your full name.")
        }
        if (email.isBlank() || !email.contains("@")) {
            return AppResult.Error("Enter a valid email address.")
        }
        if (password.length < 8) {
            return AppResult.Error("Password must be at least 8 characters long.")
        }
        return try {
            val result = fbAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return AppResult.Error("Account creation failed.")
            user.updateProfile(
                UserProfileChangeRequest.Builder().setDisplayName(fullName.trim()).build()
            ).await()
            runCatching { user.sendEmailVerification().await() }
            preferencesStore.setOfflineLocalUid(null)
            val profile = ensureLocalProfileAndSeed(user, overrideName = fullName.trim())
            _sessionState.value = AuthSessionState.Authenticated(profile)
            AppResult.Success(profile)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Unable to create account.", e)
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): AppResult<UserProfile> {
        val fbAuth = firebase.auth
            ?: return AppResult.Error("Firebase is not configured yet. Add app/google-services.json to enable Google Sign-In.")
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (webClientId.isBlank()) {
            return AppResult.Error("Google Sign-In requires PAISA_GOOGLE_WEB_CLIENT_ID to be set in Gradle properties.")
        }
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = credentialManager.getCredential(activityContext, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
                val authCred = GoogleAuthProvider.getCredential(googleToken.idToken, null)
                val result = fbAuth.signInWithCredential(authCred).await()
                val user = result.user ?: return AppResult.Error("Google sign-in returned no user.")
                preferencesStore.setOfflineLocalUid(null)
                val profile = ensureLocalProfileAndSeed(user)
                _sessionState.value = AuthSessionState.Authenticated(profile)
                AppResult.Success(profile)
            } else {
                AppResult.Error("Unsupported credential type returned.")
            }
        } catch (e: GetCredentialException) {
            AppResult.Error(e.localizedMessage ?: "Google Sign-In cancelled or failed.", e)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Google Sign-In failed.", e)
        }
    }

    suspend fun sendPasswordReset(email: String): AppResult<Unit> {
        val fbAuth = firebase.auth
            ?: return AppResult.Error("Firebase is not configured yet. Add app/google-services.json to reset passwords.")
        if (email.isBlank() || !email.contains("@")) {
            return AppResult.Error("Enter a valid email address.")
        }
        return try {
            fbAuth.sendPasswordResetEmail(email.trim()).await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Could not send password reset email.", e)
        }
    }

    suspend fun sendEmailVerification(): AppResult<Unit> {
        val user = firebase.auth?.currentUser
            ?: return AppResult.Error("Sign in with Firebase first to verify your email.")
        return try {
            user.sendEmailVerification().await()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Unable to send verification email.", e)
        }
    }

    suspend fun refreshEmailVerificationStatus(): AppResult<Boolean> {
        val user = firebase.auth?.currentUser ?: return AppResult.Error("Not signed in to Firebase.")
        return try {
            user.reload().await()
            val verified = user.isEmailVerified
            val existing = userProfileDao.getProfile(user.uid)
            if (existing != null) {
                val updated = existing.copy(emailVerified = verified, updatedAt = System.currentTimeMillis())
                userProfileDao.upsert(updated)
                _sessionState.value = AuthSessionState.Authenticated(updated.toDomain())
            }
            AppResult.Success(verified)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Failed to refresh verification status.", e)
        }
    }

    /**
     * Explicit offline local-vault entry point so users can operate the complete personal finance
     * app without internet or before configuring a Firebase project. Clearly flagged as isOfflineLocal=true.
     */
    suspend fun continueOfflineLocalVault(displayName: String = "PAISA User"): AppResult<UserProfile> {
        val existingUid = preferencesStore.current().offlineLocalUid
        val uid = existingUid ?: "local_${UUID.randomUUID().toString().take(12)}"
        val existing = userProfileDao.getProfile(uid)
        val entity = existing ?: UserProfileEntity(
            uid = uid,
            fullName = displayName.trim().ifBlank { "PAISA User" },
            email = "offline@local.vault",
            preferredLanguage = preferencesStore.current().preferredLanguage,
            currencyCode = preferencesStore.current().currencyCode,
            themePreference = preferencesStore.current().themePreference.name,
            isOfflineLocal = true,
            emailVerified = false,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        userProfileDao.upsert(entity)
        seedDefaultsIfMissing(uid)
        preferencesStore.setOfflineLocalUid(uid)
        _sessionState.value = AuthSessionState.Authenticated(entity.toDomain())
        return AppResult.Success(entity.toDomain())
    }

    suspend fun updateProfile(
        fullName: String,
        preferredLanguage: String,
        currencyCode: String,
        themePreference: String
    ): AppResult<UserProfile> {
        val uid = currentUid ?: return AppResult.Error("No active session.")
        val existing = userProfileDao.getProfile(uid) ?: return AppResult.Error("Profile not found.")
        val updated = existing.copy(
            fullName = fullName.trim().ifBlank { existing.fullName },
            preferredLanguage = preferredLanguage,
            currencyCode = currencyCode,
            themePreference = themePreference,
            updatedAt = System.currentTimeMillis()
        )
        userProfileDao.upsert(updated)
        firebase.auth?.currentUser?.let { fbUser ->
            runCatching {
                fbUser.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(updated.fullName).build()
                ).await()
            }
        }
        preferencesStore.setLanguage(preferredLanguage)
        preferencesStore.setCurrency(currencyCode)
        _sessionState.value = AuthSessionState.Authenticated(updated.toDomain())
        return AppResult.Success(updated.toDomain())
    }

    suspend fun getFirebaseIdToken(): String? {
        val user = firebase.auth?.currentUser ?: return null
        return runCatching { user.getIdToken(false).await().token }.getOrNull()
    }

    suspend fun signOut() {
        runCatching { firebase.auth?.signOut() }
        preferencesStore.setOfflineLocalUid(null)
        _sessionState.value = AuthSessionState.Unauthenticated
    }

    suspend fun deleteAccount(): AppResult<Unit> {
        val uid = currentUid ?: return AppResult.Error("No active session.")
        val fbUser = firebase.auth?.currentUser
        if (fbUser != null) {
            try {
                // Attempt cloud document cleanup before auth deletion
                firebase.firestore?.collection("users")?.document(uid)?.delete()?.let {
                    runCatching { it.await() }
                }
                fbUser.delete().await()
            } catch (e: Exception) {
                return AppResult.Error(
                    e.localizedMessage ?: "Recent sign-in required to delete your Firebase account. Sign out, sign back in, and retry.",
                    e
                )
            }
        }
        userProfileDao.deleteByUid(uid)
        preferencesStore.clearAll()
        _sessionState.value = AuthSessionState.Unauthenticated
        return AppResult.Success(Unit)
    }

    private suspend fun ensureLocalProfileAndSeed(
        fbUser: FirebaseUser,
        overrideName: String? = null
    ): UserProfile {
        val existing = userProfileDao.getProfile(fbUser.uid)
        val prefs = preferencesStore.current()
        val entity = UserProfileEntity(
            uid = fbUser.uid,
            fullName = overrideName
                ?: fbUser.displayName?.takeIf { it.isNotBlank() }
                ?: existing?.fullName
                ?: fbUser.email?.substringBefore("@")
                ?: "PAISA User",
            email = fbUser.email ?: existing?.email.orEmpty(),
            photoUrl = fbUser.photoUrl?.toString() ?: existing?.photoUrl,
            preferredLanguage = existing?.preferredLanguage ?: prefs.preferredLanguage,
            currencyCode = existing?.currencyCode ?: prefs.currencyCode,
            themePreference = existing?.themePreference ?: prefs.themePreference.name,
            isOfflineLocal = false,
            emailVerified = fbUser.isEmailVerified,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        userProfileDao.upsert(entity)
        seedDefaultsIfMissing(fbUser.uid)
        return entity.toDomain()
    }

    private suspend fun seedDefaultsIfMissing(uid: String) {
        if (categoryDao.countForUser(uid) == 0) {
            categoryDao.insertAllIgnore(SeedData.defaultCategoriesForUser(uid))
        }
    }

    private fun UserProfileEntity.toDomain() = UserProfile(
        uid = uid,
        fullName = fullName,
        email = email,
        photoUrl = photoUrl,
        preferredLanguage = preferredLanguage,
        currencyCode = currencyCode,
        themePreference = themePreference,
        isOfflineLocal = isOfflineLocal,
        emailVerified = emailVerified,
        createdAt = createdAt
    )
}
