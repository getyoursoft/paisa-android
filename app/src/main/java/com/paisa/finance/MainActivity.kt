package com.paisa.finance

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.ui.components.GlassDialog
import com.paisa.finance.core.ui.components.GlassProgressBar
import com.paisa.finance.core.ui.theme.PaisaAppTheme
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.presentation.AppViewModel
import com.paisa.finance.presentation.lock.AppLockScreen
import com.paisa.finance.presentation.navigation.PaisaAppNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val appViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val deepLinkRoute = intent?.data?.lastPathSegment

        setContent {
            val prefs by appViewModel.preferences.collectAsStateWithLifecycle()
            val session by appViewModel.sessionState.collectAsStateWithLifecycle()
            val authUi by appViewModel.authUi.collectAsStateWithLifecycle()
            val isLocked by appViewModel.isAppLocked.collectAsStateWithLifecycle()
            val updateUi by appViewModel.updateUi.collectAsStateWithLifecycle()
            var lockError by remember { mutableStateOf<String?>(null) }

            PaisaAppTheme(themePreference = prefs.themePreference) {
                if (isLocked && prefs.biometricLockEnabled) {
                    LaunchedEffect(Unit) {
                        appViewModel.biometricAuthManager.promptBiometric(
                            activity = this@MainActivity,
                            onSuccess = { lockError = null },
                            onError = { lockError = it }
                        )
                    }
                    AppLockScreen(
                        errorMessage = lockError,
                        onUnlockClick = {
                            appViewModel.biometricAuthManager.promptBiometric(
                                activity = this@MainActivity,
                                onSuccess = { lockError = null },
                                onError = { lockError = it }
                            )
                        }
                    )
                } else {
                    PaisaAppNavHost(
                        appViewModel = appViewModel,
                        sessionState = session,
                        authUi = authUi,
                        onboardingCompleted = prefs.onboardingCompleted,
                        language = prefs.preferredLanguage,
                        initialDeepLinkRoute = deepLinkRoute
                    )
                    updateUi.available?.let { info ->
                        val colors = PaisaTheme.colors
                        GlassDialog(
                            onDismissRequest = { if (!updateUi.isDownloading) appViewModel.dismissUpdateDialog() },
                            title = "PAISA ${info.versionName} Available",
                            message = info.releaseNotes.take(360),
                            confirmText = if (updateUi.isDownloading) "Downloading..." else "Update Now",
                            dismissText = "Later",
                            onConfirm = { if (!updateUi.isDownloading) appViewModel.downloadAndInstallUpdate() },
                            bodyContent = {
                                if (updateUi.isDownloading) {
                                    GlassProgressBar(progress = updateUi.progress, color = colors.emeraldAccent)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("${(updateUi.progress * 100).toInt()}% downloaded", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                updateUi.error?.let {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        appViewModel.biometricAuthManager.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        val prefs = appViewModel.preferences.value
        if (prefs.biometricLockEnabled) {
            appViewModel.biometricAuthManager.evaluateLockOnForeground(true, prefs.lockTimeoutSeconds)
        }
    }
}
