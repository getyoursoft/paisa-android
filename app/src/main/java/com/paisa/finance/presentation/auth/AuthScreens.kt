package com.paisa.finance.presentation.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.components.PaisaBackdrop
import com.paisa.finance.core.ui.components.PaisaBrandMark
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

@Composable
fun LoginScreen(
    uiState: AuthUiState,
    isFirebaseConfigured: Boolean,
    onLogin: (String, String) -> Unit,
    onGoogleSignIn: (android.content.Context) -> Unit,
    onOfflineContinue: () -> Unit,
    onNavigateRegister: () -> Unit,
    onNavigateForgot: () -> Unit
) {
    val colors = PaisaTheme.colors
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    PaisaBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(18.dp))
            PaisaBrandMark(size = 72.dp)
            Spacer(modifier = Modifier.height(14.dp))
            Text("Welcome to PAISA", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Your Money. Your Control.", style = MaterialTheme.typography.bodyMedium, color = colors.emeraldAccent)
            Spacer(modifier = Modifier.height(22.dp))

            if (!isFirebaseConfigured) {
                GlassCard(accentGlow = colors.warning, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.warning, modifier = Modifier.size(20.dp))
                        Column {
                            Text("Firebase not configured yet", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "Add app/google-services.json and PAISA_GOOGLE_WEB_CLIENT_ID for cloud auth & sync. You can still use the full app offline via Local Vault below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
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

                    GlassButton(
                        text = "Continue Offline (Local Vault)",
                        leadingIcon = Icons.Rounded.OfflineBolt,
                        isPrimary = false,
                        enabled = !uiState.loading,
                        onClick = onOfflineContinue,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("New to PAISA?", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                TextButton(onClick = onNavigateRegister) {
                    Text("Create Account", color = colors.emeraldAccent)
                }
            }
        }
    }
}

@Composable
fun RegisterScreen(
    uiState: AuthUiState,
    onRegister: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    val colors = PaisaTheme.colors
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    PaisaBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp)
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            Spacer(modifier = Modifier.height(18.dp))
            Text("Create Account", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Securely back up and manage your finances with PAISA.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(20.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassTextField(fullName, { fullName = it }, label = "Full Name", leadingIcon = Icons.Rounded.Person)
                    GlassTextField(
                        email, { email = it }, label = "Email", leadingIcon = Icons.Rounded.Email,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    GlassTextField(
                        password, { password = it }, label = "Password (min 8 characters)", leadingIcon = Icons.Rounded.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    GlassTextField(
                        confirmPassword, { confirmPassword = it }, label = "Confirm Password", leadingIcon = Icons.Rounded.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )

                    (localError ?: uiState.error)?.let {
                        Text(it, color = colors.expense, style = MaterialTheme.typography.bodySmall)
                    }

                    GlassButton(
                        text = "Create Account",
                        loading = uiState.loading,
                        onClick = {
                            localError = if (password != confirmPassword) "Passwords do not match." else null
                            if (localError == null) onRegister(fullName, email, password)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp)
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            Spacer(modifier = Modifier.height(22.dp))
            Text("Reset Password", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Enter your registered email and Firebase Auth will send a reset link.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(20.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Verify your email", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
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
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onContinue) {
                Text("Continue to Setup", color = colors.emeraldAccent)
            }
        }
    }
}
