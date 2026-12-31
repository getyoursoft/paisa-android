package com.paisa.finance.presentation.navigation

object PaisaRoute {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot_password"
    const val VERIFY_EMAIL = "verify_email"
    const val ONBOARDING = "onboarding"

    // Primary 5 bottom-nav destinations
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val REPORTS = "reports"
    const val BUDGETS = "budgets"
    const val SETTINGS = "settings"

    // Secondary destinations
    const val ADD_TRANSACTION = "add_transaction"
    const val EDIT_TRANSACTION = "edit_transaction/{txId}"
    const val TRANSACTION_DETAIL = "transaction_detail/{txId}"
    const val ANSH = "ansh"
    const val ACCOUNTS = "accounts"
    const val CATEGORIES = "categories"
    const val SAVINGS = "savings"
    const val UDHAAR = "udhaar"
    const val RECURRING = "recurring"
    const val REMINDERS = "reminders"
    const val FAMILY = "family"
    const val PROFILE = "profile"
    const val BACKUP_SYNC = "backup"
    const val SECURITY = "security"
    const val ANSH_CONFIG = "ansh_config"
    const val NOTIFICATIONS_SETTINGS = "notifications_settings"
    const val ABOUT_PRIVACY = "about_privacy"

    fun editTransaction(txId: String) = "edit_transaction/$txId"
    fun transactionDetail(txId: String) = "transaction_detail/$txId"

    val bottomNavRoutes = setOf(HOME, ACTIVITY, REPORTS, BUDGETS, SETTINGS)
}
