package com.t20mcq.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.t20mcq.app.data.remote.dto.UserDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "t20mcq_v3_session")

data class SessionState(
    val token: String? = null,
    val user: UserDto? = null,
    val lastSyncedAt: String? = null,
    val isDemoMode: Boolean = true
) {
    val isLoggedIn: Boolean get() = !token.isNullOrBlank() && user != null
}

class SessionStore(private val context: Context) {
    private val gson = Gson()

    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val USER_JSON = stringPreferencesKey("user_json")
        val LAST_SYNCED = stringPreferencesKey("last_synced_at")
        val IS_DEMO = booleanPreferencesKey("is_demo_mode")
    }

    val sessionFlow: Flow<SessionState> = context.sessionDataStore.data.map { prefs ->
        val token = prefs[Keys.TOKEN]
        val userJson = prefs[Keys.USER_JSON]
        val user = if (!userJson.isNullOrBlank()) {
            runCatching { gson.fromJson(userJson, UserDto::class.java) }.getOrNull()
        } else null
        SessionState(
            token = token,
            user = user,
            lastSyncedAt = prefs[Keys.LAST_SYNCED],
            isDemoMode = prefs[Keys.IS_DEMO] ?: true
        )
    }

    suspend fun getTokenSync(): String? = context.sessionDataStore.data.first()[Keys.TOKEN]

    suspend fun isDemoModeSync(): Boolean = context.sessionDataStore.data.first()[Keys.IS_DEMO] ?: true

    suspend fun saveSession(token: String, user: UserDto) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.USER_JSON] = gson.toJson(user)
        }
    }

    suspend fun updateUser(user: UserDto) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.USER_JSON] = gson.toJson(user)
        }
    }

    suspend fun setDemoMode(isDemo: Boolean) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.IS_DEMO] = isDemo
        }
    }

    suspend fun updateLastSynced(isoTime: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED] = isoTime
        }
    }

    suspend fun clearSession() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.USER_JSON)
        }
    }
}
