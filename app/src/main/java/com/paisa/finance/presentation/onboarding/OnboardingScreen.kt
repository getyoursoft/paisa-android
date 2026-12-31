package com.paisa.finance.presentation.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.components.PaisaBackdrop
import com.paisa.finance.core.ui.components.PaisaBrandMark
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.domain.model.AccountType

/**
 * 10-step premium onboarding flow with skippable optional steps and zero forced permissions.
 */
@Composable
fun OnboardingScreen(
    canUseBiometrics: Boolean,
    onFinish: (
        language: String,
        currencyCode: String,
        monthlyBudgetPaise: Long?,
        accountName: String,
        accountType: AccountType,
        startingBalancePaise: Long,
        enableBiometric: Boolean
    ) -> Unit
) {
    val colors = PaisaTheme.colors
    var step by remember { mutableIntStateOf(0) }
    var language by remember { mutableStateOf("en") }
    var currency by remember { mutableStateOf("INR") }
    var monthlyBudgetText by remember { mutableStateOf("") }
    var startingBalanceText by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("Cash Wallet") }
    var accountType by remember { mutableStateOf(AccountType.CASH) }
    var notificationsEnabled by remember { mutableStateOf(false) }
    var biometricEnabled by remember { mutableStateOf(false) }

    val totalSteps = 10
    val isOptional = step in setOf(4, 5, 7, 8)

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted
    }

    PaisaBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Progress & Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Step ${step + 1} of $totalSteps", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                if (isOptional) {
                    TextButton(onClick = { step++ }) {
                        Text("Skip", color = colors.emeraldAccent)
                    }
                } else {
                    Spacer(modifier = Modifier.height(36.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(totalSteps) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (idx <= step) colors.emeraldAccent else colors.glassSurfaceSubtle)
                    )
                }
            }

            // Center Step Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (step) {
                    0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PaisaBrandMark(size = 92.dp)
                        Spacer(modifier = Modifier.height(22.dp))
                        Text("Welcome to PAISA", style = MaterialTheme.typography.displayMedium, color = colors.textPrimary, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Your Money. Your Control.", style = MaterialTheme.typography.titleMedium, color = colors.emeraldAccent)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "A private, offline-first Indian personal finance command centre built for speed, clarity, and control.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    1 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Why PAISA?", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                        listOf(
                            Triple(Icons.AutoMirrored.Rounded.TrendingUp, "Paise-Accurate Tracking", "Every rupee and paisa tracked with integer math — zero rounding errors."),
                            Triple(Icons.Rounded.Security, "Privacy First", "Offline Room vault, Keystore encryption, no SMS snooping, optional biometric lock."),
                            Triple(Icons.Rounded.AutoAwesome, "ANSH — Powered by Groq", "Ask questions in English, Hindi, or Hinglish with confirmation before saving.")
                        ).forEach { (icon, title, desc) ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(icon, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(26.dp))
                                    Column {
                                        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                        Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }

                    2 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Select Language", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                        Text("You can switch languages anytime in Settings.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        listOf("en" to "English", "hi" to "हिन्दी (Hindi)").forEach { (code, label) ->
                            ChoiceCard(title = label, selected = language == code, onClick = { language = code })
                        }
                    }

                    3 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Select Currency", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                        CurrencyFormatter.supportedCurrencies.forEach { spec ->
                            ChoiceCard(
                                title = "${spec.symbol}  ${spec.code} — ${spec.name}",
                                selected = currency == spec.code,
                                onClick = { currency = spec.code }
                            )
                        }
                    }

                    4 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Monthly Budget (Optional)", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                        Text("Set a spending ceiling so PAISA can alert you at 50%, 75%, 90%, and 100%.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        GlassTextField(
                            value = monthlyBudgetText,
                            onValueChange = { monthlyBudgetText = it },
                            label = "Monthly Budget ($currency)",
                            placeholder = "e.g. 25000",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    5 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Starting Balance (Optional)", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                        Text("Enter how much is currently available in your first account.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        GlassTextField(
                            value = startingBalanceText,
                            onValueChange = { startingBalanceText = it },
                            label = "Opening Balance ($currency)",
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    6 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Create First Account", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                        GlassTextField(
                            value = accountName,
                            onValueChange = { accountName = it },
                            label = "Account Name",
                            placeholder = "Cash Wallet / HDFC / UPI"
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(AccountType.CASH, AccountType.BANK, AccountType.UPI, AccountType.SAVINGS).forEach { type ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (accountType == type) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurface)
                                        .border(1.dp, if (accountType == type) colors.emeraldAccent else colors.glassBorderTop.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                        .clickable { accountType = type }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(type.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                                }
                            }
                        }
                    }

                    7 -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(48.dp))
                            Text("Stay Ahead of Bills (Optional)", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary, textAlign = TextAlign.Center)
                            Text("Get quiet-hours aware alerts for budgets, upcoming bills, and recurring schedules.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
                            GlassButton(
                                text = if (notificationsEnabled) "Notifications Enabled" else "Enable Notifications",
                                isPrimary = !notificationsEnabled,
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        notificationsEnabled = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    8 -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(48.dp))
                            Text("Biometric App Lock (Optional)", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                            Text(
                                if (canUseBiometrics) "Protect PAISA with fingerprint, face, or device PIN whenever you reopen the app."
                                else "No biometric hardware or screen lock detected on this device. You can enable it later in Settings → Security.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Enable App Lock", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Switch(
                                    checked = biometricEnabled,
                                    enabled = canUseBiometrics,
                                    onCheckedChange = { biometricEnabled = it }
                                )
                            }
                        }
                    }

                    9 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(72.dp))
                        Text("You're all set!", style = MaterialTheme.typography.displayMedium, color = colors.textPrimary)
                        Text(
                            "Your PAISA vault is ready. Record your first expense or explore ANSH anytime.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom Navigation Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) {
                    GlassButton(text = "Back", isPrimary = false, onClick = { step-- }, modifier = Modifier.weight(1f))
                }
                GlassButton(
                    text = if (step == totalSteps - 1) "Enter PAISA" else "Continue",
                    onClick = {
                        if (step < totalSteps - 1) {
                            step++
                        } else {
                            onFinish(
                                language,
                                currency,
                                CurrencyFormatter.parseToPaise(monthlyBudgetText),
                                accountName,
                                accountType,
                                CurrencyFormatter.parseToPaise(startingBalanceText) ?: 0L,
                                biometricEnabled
                            )
                        }
                    },
                    modifier = Modifier.weight(if (step > 0) 1.5f else 1f)
                )
            }
        }
    }
}

@Composable
private fun ChoiceCard(title: String, selected: Boolean, onClick: () -> Unit) {
    val colors = PaisaTheme.colors
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentGlow = if (selected) colors.emeraldAccent else null,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.emeraldAccent)
            } else {
                Spacer(modifier = Modifier.width(24.dp))
            }
        }
    }
}
