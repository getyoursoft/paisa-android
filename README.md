# PAISA — Your Money. Your Control.

A production-quality, offline-first Indian personal finance Android application built **100% in Kotlin** with **Jetpack Compose**, **Liquid Glass** design, and **ANSH — Powered by Groq** AI assistant.

## Highlights
- **100% Kotlin + Gradle Kotlin DSL**: Zero Java/JS/TS/HTML/WebView/Python/Flutter/Dart/Rust.
- **Liquid Glass Design System**: Deep charcoal obsidian dark theme + warm white & forest-green light theme, specular inner borders, low-overhead Canvas ambient rendering, animated counters, Canvas charts, haptic feedback, and shimmer loading skeletons.
- **Paise-Accurate Accounting (`Long`)**: Zero floating-point financial storage; atomic Room `@Transaction` transfers, edits, deletions, bulk delete, receipt attachments, and custom numeric keypad.
- **Complete Indian Personal Finance Suite**:
  - Multi-account wallets (Cash, Bank, UPI, Savings, Custom)
  - 15 Expense + 7 Income default categories (protected) + custom CRUD, icon/color picker & reordering
  - Budgets (monthly overall, category, custom) with deduplicated 50/75/90/100% alerts
  - 11 Analytics charts/reports + native Android **PDF** & RFC-4180 **CSV** exports
  - Recurring transactions (WorkManager + unique occurrence key deduplication)
  - Bill reminders with quiet hours & Android 13+ permission handling
  - Savings goals (kept separate from normal expenses)
  - Indian-style **Udhaar Tracker** (given/borrowed, partial/full repayments, reminders)
  - Optional **Family Workspace** (Owner/Admin/Member RBAC + Firestore security rules)
- **ANSH — Powered by Groq**: English, Hindi, and Hinglish streaming AI assistant with Backend Proxy Mode (`:backend` pure Kotlin Ktor Server) and Android Keystore encrypted BYOK mode, explicit context consent, and mandatory confirmation cards before any mutation.
- **5 Native Jetpack Glance Widgets**: Balance, Monthly Expense, Quick Add, Budget Progress, Today's Spending (respects hide-balance mode).
- **Security**: Firebase Auth + Credential Manager Google Sign-In, BiometricPrompt + timeout lock, Android Keystore AES-256-GCM, optional passphrase-encrypted JSON backups, NO SMS or Contacts permissions.
- **GitHub Actions CI/CD + In-App Auto-Updater**: Every push to `main` runs tests, builds a versioned APK (`v1.0.<run_number>`), publishes a GitHub Release with SHA-256 checksum, and notifies installed devices to update seamlessly.

## Documentation
See [docs/SETUP.md](docs/SETUP.md) for Firebase setup, Groq backend proxy deployment, GitHub Secrets for signed releases, and physical device installation.
