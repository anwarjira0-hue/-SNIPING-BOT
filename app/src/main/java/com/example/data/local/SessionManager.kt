package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "trading_session_prefs")

class SessionManager(private val context: Context) {
    private val activeEmailKey = stringPreferencesKey("active_user_email")

    val activeUserEmail: Flow<String?> = context.sessionDataStore.data.map { prefs ->
        prefs[activeEmailKey]?.takeIf { it.isNotBlank() }
    }

    suspend fun setActiveUserEmail(email: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[activeEmailKey] = email.trim().lowercase()
        }
    }

    suspend fun clearSession() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(activeEmailKey)
        }
    }
}
