package com.paisa.finance.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Safely checks whether real Firebase configuration (google-services.json) is active.
 * Never fakes auth or cloud responses when unconfigured.
 */
@Singleton
class FirebaseServiceProvider @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val isConfigured: Boolean
        get() = runCatching {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)

    val auth: FirebaseAuth?
        get() = if (isConfigured) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    val firestore: FirebaseFirestore?
        get() = if (isConfigured) {
            runCatching {
                FirebaseFirestore.getInstance().apply {
                    firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        .build()
                }
            }.getOrNull()
        } else null
}
