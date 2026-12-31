package com.paisa.finance.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object CategoryIconRegistry {
    val allIconKeys: List<String> = listOf(
        "food", "groceries", "transport", "fuel", "shopping", "education",
        "entertainment", "healthcare", "bills", "rent", "travel", "recharge",
        "personal", "family", "other", "salary", "freelance", "business",
        "pocket", "gift", "interest", "transfer", "wallet", "bank", "savings"
    )

    fun resolve(key: String): ImageVector = when (key.lowercase()) {
        "food" -> Icons.Rounded.Fastfood
        "groceries" -> Icons.Rounded.LocalGroceryStore
        "transport" -> Icons.Rounded.DirectionsBus
        "fuel" -> Icons.Rounded.LocalGasStation
        "shopping" -> Icons.Rounded.ShoppingBag
        "education" -> Icons.Rounded.School
        "entertainment" -> Icons.Rounded.Movie
        "healthcare" -> Icons.Rounded.LocalHospital
        "bills" -> Icons.Rounded.Bolt
        "rent" -> Icons.Rounded.Home
        "travel" -> Icons.Rounded.Flight
        "recharge" -> Icons.Rounded.PhoneAndroid
        "personal" -> Icons.Rounded.Spa
        "family" -> Icons.Rounded.FamilyRestroom
        "salary" -> Icons.Rounded.Work
        "freelance" -> Icons.Rounded.LaptopMac
        "business" -> Icons.Rounded.Storefront
        "pocket" -> Icons.Rounded.AccountBalanceWallet
        "gift" -> Icons.Rounded.CardGiftcard
        "interest" -> Icons.AutoMirrored.Rounded.TrendingUp
        "transfer" -> Icons.Rounded.SwapHoriz
        "wallet", "cash", "upi" -> Icons.Rounded.AccountBalanceWallet
        "bank" -> Icons.Rounded.AccountBalance
        "savings" -> Icons.Rounded.Savings
        "payments" -> Icons.Rounded.Payments
        "ai" -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.Category
    }
}

@Composable
fun CategoryIcon(
    iconKey: String,
    tintColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tintColor.copy(alpha = 0.16f))
            .border(1.dp, tintColor.copy(alpha = 0.32f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = CategoryIconRegistry.resolve(iconKey),
            contentDescription = null,
            tint = tintColor,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}
