package com.paisa.finance.presentation.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.paisa.finance.core.common.PaisaCopy
import com.paisa.finance.core.ui.components.GlassNavigationBar
import com.paisa.finance.core.ui.components.NavBarItem
import com.paisa.finance.core.ui.components.PaisaBackdrop
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.presentation.AppViewModel
import com.paisa.finance.presentation.accounts.AccountsScreen
import com.paisa.finance.presentation.accounts.CategoriesScreen
import com.paisa.finance.presentation.ansh.AnshScreen
import com.paisa.finance.presentation.auth.ForgotPasswordScreen
import com.paisa.finance.presentation.auth.LoginScreen
import com.paisa.finance.presentation.auth.RegisterScreen
import com.paisa.finance.presentation.auth.SplashScreen
import com.paisa.finance.presentation.auth.VerifyEmailScreen
import com.paisa.finance.presentation.budgets.BudgetsScreen
import com.paisa.finance.presentation.dashboard.DashboardScreen
import com.paisa.finance.presentation.family.FamilyScreen
import com.paisa.finance.presentation.onboarding.OnboardingScreen
import com.paisa.finance.presentation.planning.RecurringScreen
import com.paisa.finance.presentation.planning.RemindersScreen
import com.paisa.finance.presentation.planning.SavingsScreen
import com.paisa.finance.presentation.planning.UdhaarScreen
import com.paisa.finance.presentation.reports.ReportsScreen
import com.paisa.finance.presentation.settings.AboutPrivacyScreen
import com.paisa.finance.presentation.settings.AnshConfigScreen
import com.paisa.finance.presentation.settings.BackupSyncScreen
import com.paisa.finance.presentation.settings.NotificationsSettingsScreen
import com.paisa.finance.presentation.settings.ProfileScreen
import com.paisa.finance.presentation.settings.SecuritySettingsScreen
import com.paisa.finance.presentation.settings.SettingsScreen
import com.paisa.finance.presentation.transactions.ActivityScreen
import com.paisa.finance.presentation.transactions.AddEditTransactionScreen
import com.paisa.finance.presentation.transactions.TransactionDetailScreen

@Composable
fun PaisaAppNavHost(
    appViewModel: AppViewModel,
    sessionState: AuthSessionState,
    authUi: com.paisa.finance.presentation.AuthUiState,
    onboardingCompleted: Boolean,
    language: String,
    initialDeepLinkRoute: String?
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: PaisaRoute.SPLASH

    fun navigateSingleTop(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateBottomTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(sessionState, onboardingCompleted) {
        when (sessionState) {
            AuthSessionState.Loading -> Unit
            AuthSessionState.Unauthenticated -> {
                if (currentRoute !in setOf(PaisaRoute.LOGIN, PaisaRoute.REGISTER, PaisaRoute.FORGOT_PASSWORD)) {
                    navController.navigate(PaisaRoute.LOGIN) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            is AuthSessionState.Authenticated -> {
                if (!onboardingCompleted) {
                    if (currentRoute !in setOf(PaisaRoute.ONBOARDING, PaisaRoute.VERIFY_EMAIL)) {
                        navController.navigate(PaisaRoute.ONBOARDING) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                } else if (currentRoute in setOf(PaisaRoute.SPLASH, PaisaRoute.LOGIN, PaisaRoute.REGISTER, PaisaRoute.ONBOARDING)) {
                    val dest = initialDeepLinkRoute?.takeIf { it.isNotBlank() } ?: PaisaRoute.HOME
                    navController.navigate(dest) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    val navItems = listOf(
        NavBarItem(PaisaRoute.HOME, PaisaCopy.pick(language, "Home", "होम"), Icons.Rounded.Home),
        NavBarItem(PaisaRoute.ACTIVITY, PaisaCopy.pick(language, "Activity", "लेन-देन"), Icons.AutoMirrored.Rounded.ReceiptLong),
        NavBarItem(PaisaRoute.REPORTS, PaisaCopy.pick(language, "Reports", "रिपोर्ट"), Icons.Rounded.Assessment),
        NavBarItem(PaisaRoute.BUDGETS, PaisaCopy.pick(language, "Budgets", "बजट"), Icons.Rounded.PieChart),
        NavBarItem(PaisaRoute.SETTINGS, PaisaCopy.pick(language, "Settings", "सेटिंग्स"), Icons.Rounded.Settings)
    )

    PaisaBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = PaisaRoute.SPLASH,
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() }
            ) {
                composable(PaisaRoute.SPLASH) { SplashScreen() }

                composable(PaisaRoute.LOGIN) {
                    LoginScreen(
                        uiState = authUi,
                        isFirebaseConfigured = appViewModel.isFirebaseConfigured,
                        onLogin = appViewModel::signInEmail,
                        onGoogleSignIn = appViewModel::signInGoogle,
                        onOfflineContinue = appViewModel::continueOfflineLocal,
                        onNavigateRegister = { appViewModel.clearAuthFeedback(); navigateSingleTop(PaisaRoute.REGISTER) },
                        onNavigateForgot = { appViewModel.clearAuthFeedback(); navigateSingleTop(PaisaRoute.FORGOT_PASSWORD) }
                    )
                }

                composable(PaisaRoute.REGISTER) {
                    RegisterScreen(
                        uiState = authUi,
                        onRegister = { name, email, pass ->
                            appViewModel.registerEmail(name, email, pass) {
                                navigateSingleTop(PaisaRoute.VERIFY_EMAIL)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(PaisaRoute.FORGOT_PASSWORD) {
                    ForgotPasswordScreen(
                        uiState = authUi,
                        onSendReset = appViewModel::sendPasswordReset,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(PaisaRoute.VERIFY_EMAIL) {
                    val email = (sessionState as? AuthSessionState.Authenticated)?.profile?.email.orEmpty()
                    VerifyEmailScreen(
                        email = email,
                        uiState = authUi,
                        onResend = appViewModel::resendVerificationEmail,
                        onCheckVerified = {
                            appViewModel.checkEmailVerified { navigateSingleTop(PaisaRoute.ONBOARDING) }
                        },
                        onContinue = { navigateSingleTop(PaisaRoute.ONBOARDING) }
                    )
                }

                composable(PaisaRoute.ONBOARDING) {
                    OnboardingScreen(
                        canUseBiometrics = appViewModel.biometricAuthManager.canAuthenticate(),
                        onFinish = { lang, curr, budget, accName, accType, startBal, bio ->
                            appViewModel.completeOnboarding(lang, curr, budget, accName, accType, startBal, bio) {
                                navController.navigate(PaisaRoute.HOME) {
                                    popUpTo(0) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    )
                }

                composable(PaisaRoute.HOME) {
                    DashboardScreen(
                        onNavigate = { route ->
                            if (route in PaisaRoute.bottomNavRoutes) navigateBottomTab(route)
                            else navigateSingleTop(route)
                        },
                        onEditTransaction = { id -> navigateSingleTop(PaisaRoute.editTransaction(id)) },
                        onViewTransaction = { id -> navigateSingleTop(PaisaRoute.transactionDetail(id)) }
                    )
                }

                composable(PaisaRoute.ACTIVITY) {
                    ActivityScreen(
                        onAddTransaction = { navigateSingleTop(PaisaRoute.ADD_TRANSACTION) },
                        onEditTransaction = { id -> navigateSingleTop(PaisaRoute.editTransaction(id)) },
                        onViewTransaction = { id -> navigateSingleTop(PaisaRoute.transactionDetail(id)) }
                    )
                }

                composable(PaisaRoute.REPORTS) { ReportsScreen() }
                composable(PaisaRoute.BUDGETS) { BudgetsScreen() }
                composable(PaisaRoute.SETTINGS) { SettingsScreen(onNavigate = ::navigateSingleTop) }

                composable(PaisaRoute.ADD_TRANSACTION) {
                    AddEditTransactionScreen(editTxId = null, onDone = { navController.popBackStack() })
                }

                composable(
                    route = PaisaRoute.EDIT_TRANSACTION,
                    arguments = listOf(navArgument("txId") { type = NavType.StringType })
                ) { entry ->
                    AddEditTransactionScreen(
                        editTxId = entry.arguments?.getString("txId"),
                        onDone = { navController.popBackStack() }
                    )
                }

                composable(
                    route = PaisaRoute.TRANSACTION_DETAIL,
                    arguments = listOf(navArgument("txId") { type = NavType.StringType })
                ) { entry ->
                    val txId = entry.arguments?.getString("txId").orEmpty()
                    TransactionDetailScreen(
                        txId = txId,
                        onBack = { navController.popBackStack() },
                        onEdit = { navigateSingleTop(PaisaRoute.editTransaction(txId)) }
                    )
                }

                composable(PaisaRoute.ANSH) {
                    AnshScreen(
                        onBack = { navController.popBackStack() },
                        onOpenConfig = { navigateSingleTop(PaisaRoute.ANSH_CONFIG) }
                    )
                }

                composable(PaisaRoute.ACCOUNTS) { AccountsScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.CATEGORIES) { CategoriesScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.SAVINGS) { SavingsScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.UDHAAR) { UdhaarScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.RECURRING) { RecurringScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.REMINDERS) { RemindersScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.FAMILY) { FamilyScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.PROFILE) { ProfileScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.BACKUP_SYNC) { BackupSyncScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.SECURITY) { SecuritySettingsScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.ANSH_CONFIG) { AnshConfigScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.NOTIFICATIONS_SETTINGS) { NotificationsSettingsScreen(onBack = { navController.popBackStack() }) }
                composable(PaisaRoute.ABOUT_PRIVACY) { AboutPrivacyScreen(onBack = { navController.popBackStack() }) }
            }

            if (currentRoute in PaisaRoute.bottomNavRoutes) {
                GlassNavigationBar(
                    items = navItems,
                    currentRoute = currentRoute,
                    onSelect = ::navigateBottomTab,
                    onQuickAdd = { navigateSingleTop(PaisaRoute.ADD_TRANSACTION) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}
