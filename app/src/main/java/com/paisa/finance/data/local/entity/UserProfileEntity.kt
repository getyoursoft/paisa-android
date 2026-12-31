package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val uid: String,
    val fullName: String,
    val email: String,
    val photoUrl: String? = null,
    val preferredLanguage: String = "en",
    val currencyCode: String = "INR",
    val themePreference: String = "DARK",
    val isOfflineLocal: Boolean = false,
    val emailVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
