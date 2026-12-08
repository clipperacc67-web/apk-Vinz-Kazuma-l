package com.example.notifsolver

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tokenDataStore: DataStore<Preferences> by preferencesDataStore(name = "notifsolver_prefs")

enum class AiMode(val key: String) {
  ONLINE("online"),
  OFFLINE("offline");

  companion object {
    fun fromKey(raw: String?): AiMode {
      return entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: ONLINE
    }
  }
}

object TokenStorage {
  private val KEY_PTERO_TOKEN = stringPreferencesKey("ptero_api_token")
  private val KEY_AI_MODE = stringPreferencesKey("ai_mode")
  private val KEY_OFFLINE_MODEL_ID = stringPreferencesKey("offline_model_id")

  fun userTokenFlow(context: Context): Flow<String> {
    return context.applicationContext.tokenDataStore.data.map { prefs ->
      prefs[KEY_PTERO_TOKEN]?.trim().orEmpty()
    }
  }

  fun aiModeFlow(context: Context): Flow<AiMode> {
    return context.applicationContext.tokenDataStore.data.map { prefs ->
      AiMode.fromKey(prefs[KEY_AI_MODE])
    }
  }

  fun selectedOfflineModelIdFlow(context: Context): Flow<String> {
    return context.applicationContext.tokenDataStore.data.map { prefs ->
      prefs[KEY_OFFLINE_MODEL_ID]?.takeIf { it.isNotBlank() }
        ?: OfflineModelCatalog.DEFAULT_MODEL_ID
    }
  }

  suspend fun saveToken(context: Context, token: String) {
    val cleanToken = token.trim()
    context.applicationContext.tokenDataStore.edit { prefs ->
      if (cleanToken.isEmpty()) {
        prefs.remove(KEY_PTERO_TOKEN)
      } else {
        prefs[KEY_PTERO_TOKEN] = cleanToken
      }
    }
  }

  suspend fun clearToken(context: Context) {
    context.applicationContext.tokenDataStore.edit { prefs ->
      prefs.remove(KEY_PTERO_TOKEN)
    }
  }

  suspend fun saveAiMode(context: Context, mode: AiMode) {
    context.applicationContext.tokenDataStore.edit { prefs ->
      prefs[KEY_AI_MODE] = mode.key
    }
  }

  suspend fun saveSelectedOfflineModelId(context: Context, modelId: String) {
    context.applicationContext.tokenDataStore.edit { prefs ->
      prefs[KEY_OFFLINE_MODEL_ID] = modelId
    }
  }

  fun getBuildConfigToken(): String {
    val key = BuildConfig.PTERO_API_KEY.trim()
    return if (key.isNotEmpty() && key != "YOUR_PTERO_API_KEY") key else ""
  }

  suspend fun getEffectiveToken(context: Context): String {
    val saved = userTokenFlow(context).first()
    return saved.ifBlank { getBuildConfigToken() }
  }
}
