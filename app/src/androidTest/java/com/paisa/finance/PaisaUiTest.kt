package com.paisa.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.paisa.finance.core.ui.theme.PaisaAppTheme
import com.paisa.finance.core.ui.theme.ThemePreference
import com.paisa.finance.presentation.AuthUiState
import com.paisa.finance.presentation.auth.LoginScreen
import org.junit.Rule
import org.junit.Test

class PaisaUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginScreenDisplaysBrandAndOfflineFallbackWhenUnconfigured() {
        composeRule.setContent {
            PaisaAppTheme(themePreference = ThemePreference.DARK) {
                LoginScreen(
                    uiState = AuthUiState(),
                    isFirebaseConfigured = false,
                    onLogin = { _, _ -> },
                    onGoogleSignIn = {},
                    onOfflineContinue = {},
                    onNavigateRegister = {},
                    onNavigateForgot = {}
                )
            }
        }
        composeRule.onNodeWithText("Welcome to PAISA").assertIsDisplayed()
        composeRule.onNodeWithText("Continue Offline (Local Vault)").assertIsDisplayed()
        composeRule.onNodeWithText("Firebase not configured yet").assertIsDisplayed()
    }
}
