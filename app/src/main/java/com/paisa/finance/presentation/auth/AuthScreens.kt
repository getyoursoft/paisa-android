package com.paisa.finance.presentation.auth

import android.content.Context
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassDialog
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.components.PaisaBackdrop
import com.paisa.finance.core.ui.components.PaisaBrandMark
import com.paisa.finance.core.ui.components.ResponsiveBox
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.presentation.AuthUiState

@Composable
fun SplashScreen() {
    val colors = PaisaTheme.colors
    PaisaBackdrop {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PaisaBrandMark(size = 86.dp)
                Spacer(modifier = Modifier.height(18.dp))
                Text("PAISA", style = MaterialTheme.typography.displayMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Your Money. Your Control.", style = MaterialTheme.typography.bodyMedium, color = colors.emeraldAccent)
                Spacer(modifier = Modifier.height(28.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                    color = colors.emeraldAccent
                )
            }
        }
    }
}

/**
 * Clean, responsive Glassmorphism Login screen containing strictly:
 * Google Sign-In, Email & Password, and Terms & Privacy Policy underneath.
 */
@Composable
fun LoginScreen(
    uiState: AuthUiState,
    onLogin: (String, String) -> Unit,
    onGoogleSignIn: (Context) -> Unit,
    onNavigateRegister: () -> Unit,
    onNavigateForgot: () -> Unit
) {
    val colors = PaisaTheme.colors
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }

    PaisaBackdrop {
        ResponsiveBox(
            maxContentWidth = 440.dp,
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) { info ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = info.horizontalPadding + 4.dp, vertical = if (info.isNarrowPhone) 14.dp else 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PaisaBrandMark(size = if (info.isNarrowPhone) 58.dp else 72.dp)
                Spacer(modifier = Modifier.height(if (info.isNarrowPhone) 10.dp else 14.dp))
                Text(
                    text = "Welcome to PAISA",
                    style = if (info.isNarrowPhone) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your Money. Your Control.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.emeraldAccent,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(if (info.isNarrowPhone) 16.dp else 24.dp))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(if (info.isNarrowPhone) 16.dp else 22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email",
                            placeholder = "you@example.com",
                            leadingIcon = Icons.Rounded.Email,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        GlassTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "Password",
                            leadingIcon = Icons.Rounded.Lock,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingContent = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = colors.textSecondary
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text(
                                text = "Forgot Password?",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.emeraldAccent,
                                modifier = Modifier.clickable(onClick = onNavigateForgot)
                            )
                        }

                        uiState.error?.let {
                            Text(it, color = colors.expense, style = MaterialTheme.typography.bodySmall)
                        }
                        uiState.message?.let {
                            Text(it, color = colors.income, style = MaterialTheme.typography.bodySmall)
                        }

                        GlassButton(
                            text = "Sign In",
                            loading = uiState.loading,
                            onClick = { onLogin(email, password) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = colors.glassBorderTop.copy(alpha = 0.35f))
                            Text("  OR  ", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            HorizontalDivider(modifier = Modifier.weight(1f), color = colors.glassBorderTop.copy(alpha = 0.35f))
                        }

                        GlassButton(
                            text = "Continue with Google",
                            leadingIcon = Icons.Rounded.AccountCircle,
                            isPrimary = false,
                            enabled = !uiState.loading,
                            onClick = { onGoogleSignIn(context) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                TermsAndPrivacyLine(onClick = { showLegalDialog = true })

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("New to PAISA?", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    TextButton(onClick = onNavigateRegister) {
                        Text("Sign Up", color = colors.emeraldAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showLegalDialog) {
        TermsPrivacyDialog(onDismiss = { showLegalDialog = false })
    }
}

/**
 * Clean, responsive Glassmorphism Sign Up screen containing strictly:
 * Google Sign-In, Email & Password, and Terms & Privacy Policy underneath.
 */
@Composable
fun RegisterScreen(
    uiState: AuthUiState,
    onRegister: (String, String, String) -> Unit,
    onGoogleSignIn: (Context) -> Unit,
    onBack: () -> Unit
) {
    val colors = PaisaTheme.colors
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }

    PaisaBackdrop {
        ResponsiveBox(
            maxContentWidth = 440.dp,
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) { info ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = info.horizontalPadding + 4.dp, vertical = if (info.isNarrowPhone) 14.dp else 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                }
                PaisaBrandMark(size = if (info.isNarrowPhone) 54.dp else 66.dp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Create Account",
                    style = if (info.isNarrowPhone) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your Money. Your Control.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.emeraldAccent,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(if (info.isNarrowPhone) 16.dp else 22.dp))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(if (info.isNarrowPhone) 16.dp else 22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email",
                            placeholder = "you@example.com",
                            leadingIcon = Icons.Rounded.Email,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        GlassTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "Password (min 8 characters)",
                            leadingIcon = Icons.Rounded.Lock,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingContent = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = colors.textSecondary
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )

                        uiState.error?.let {
                            Text(it, color = colors.expense, style = MaterialTheme.typography.bodySmall)
                        }
                        uiState.message?.let {
                            Text(it, color = colors.income, style = MaterialTheme.typography.bodySmall)
                        }

                        GlassButton(
                            text = "Sign Up",
                            loading = uiState.loading,
                            onClick = { onRegister("", email, password) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = colors.glassBorderTop.copy(alpha = 0.35f))
                            Text("  OR  ", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            HorizontalDivider(modifier = Modifier.weight(1f), color = colors.glassBorderTop.copy(alpha = 0.35f))
                        }

                        GlassButton(
                            text = "Continue with Google",
                            leadingIcon = Icons.Rounded.AccountCircle,
                            isPrimary = false,
                            enabled = !uiState.loading,
                            onClick = { onGoogleSignIn(context) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                TermsAndPrivacyLine(onClick = { showLegalDialog = true })

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Already have an account?", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    TextButton(onClick = onBack) {
                        Text("Sign In", color = colors.emeraldAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showLegalDialog) {
        TermsPrivacyDialog(onDismiss = { showLegalDialog = false })
    }
}

@Composable
private fun TermsAndPrivacyLine(onClick: () -> Unit) {
    val colors = PaisaTheme.colors
    val annotated = buildAnnotatedString {
        append("By continuing, you agree to our ")
        withStyle(
            SpanStyle(
                color = colors.emeraldAccent,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline
            )
        ) {
            append("Terms")
        }
        append(" and ")
        withStyle(
            SpanStyle(
                color = colors.emeraldAccent,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline
            )
        ) {
            append("Privacy Policy")
        }
        append(".")
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodySmall,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun TermsPrivacyDialog(onDismiss: () -> Unit) {
    val colors = PaisaTheme.colors
    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Terms & Privacy Policy",
        confirmText = "Got it",
        dismissText = "Close",
        onConfirm = onDismiss,
        bodyContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Terms of Service", style = MaterialTheme.typography.titleSmall, color = colors.emeraldAccent)
                Text(
                    "PAISA is a personal finance tracking tool. You remain responsible for verifying your financial records. ANSH — Powered by Groq provides informational summaries only and is not a SEBI-registered financial advisor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("Privacy Policy", style = MaterialTheme.typography.titleSmall, color = colors.emeraldAccent)
                Text(
                    "• Financial records are stored securely in your private Room database.\n• PAISA never reads your SMS, contacts, or bank credentials.\n• Firebase Authentication & Cloud Sync are strictly isolated per user account.\n• AI financial summaries are sent to Groq only after your explicit consent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    )
}

@Composable
fun ForgotPasswordScreen(
    uiState: AuthUiState,
    onSendReset: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = PaisaTheme.colors
    var email by remember { mutableStateOf("") }

    PaisaBackdrop {
        ResponsiveBox(
            maxContentWidth = 440.dp,
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) { info ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = info.horizontalPadding + 4.dp, vertical = 16.dp)
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Spacer(modifier = Modifier.height(22.dp))
                Text("Reset Password", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Enter your registered email and Firebase Auth will send a reset link.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(20.dp))

                GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassTextField(
                            email, { email = it }, label = "Email Address", leadingIcon = Icons.Rounded.Email,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        uiState.error?.let { Text(it, color = colors.expense, style = MaterialTheme.typography.bodySmall) }
                        uiState.message?.let { Text(it, color = colors.income, style = MaterialTheme.typography.bodySmall) }
                        GlassButton(
                            text = "Send Reset Email",
                            loading = uiState.loading,
                            onClick = { onSendReset(email) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VerifyEmailScreen(
    email: String,
    uiState: AuthUiState,
    onResend: () -> Unit,
    onCheckVerified: () -> Unit,
    onContinue: () -> Unit
) {
    val colors = PaisaTheme.colors
    PaisaBackdrop {
        ResponsiveBox(
            maxContentWidth = 440.dp,
            contentAlignment = Alignment.Center,
            modifier = Modifier.statusBarsPadding().navigationBarsPadding()
        ) { info ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = info.horizontalPadding + 4.dp),
                shape = RoundedCornerShape(28.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Verify your email", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "We sent a verification link to $email. Verify to protect account recovery and cloud sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    uiState.error?.let { Text(it, color = colors.expense, style = MaterialTheme.typography.bodySmall) }
                    uiState.message?.let { Text(it, color = colors.income, style = MaterialTheme.typography.bodySmall) }
                    Spacer(modifier = Modifier.height(18.dp))
                    GlassButton("I've Verified My Email", loading = uiState.loading, onClick = onCheckVerified, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassButton("Resend Verification Link", isPrimary = false, onClick = onResend, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onContinue) {
                        Text("Continue to Setup", color = colors.emeraldAccent)
                    }
                }
            }
        }
    }
}
