package com.paisa.finance.presentation.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.PaisaBackdrop
import com.paisa.finance.core.ui.components.PaisaBrandMark
import com.paisa.finance.core.ui.theme.PaisaTheme

@Composable
fun AppLockScreen(
    errorMessage: String?,
    onUnlockClick: () -> Unit
) {
    val colors = PaisaTheme.colors
    PaisaBackdrop {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            PaisaBrandMark(size = 76.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text("PAISA is Locked", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Verify with biometrics or device credentials to access your financial vault.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            errorMessage?.let {
                Spacer(modifier = Modifier.height(10.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense, textAlign = TextAlign.Center)
            }
            Spacer(modifier = Modifier.height(28.dp))
            GlassButton(
                text = "Unlock PAISA",
                leadingIcon = Icons.Rounded.Fingerprint,
                onClick = onUnlockClick
            )
            Spacer(modifier = Modifier.height(12.dp))
            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = colors.emeraldAccent.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
        }
    }
}
