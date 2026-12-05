package com.lrxstudio.forgeauth.data.cloud

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

// §13-6：独立命名 forge_cloud_prefs，与其余三 store 互不相同
private val Context.cloudStore: DataStore<Preferences> by preferencesDataStore("forge_cloud_prefs")

/** 云键表（源文档 §5.3 末段）。 */
class CloudPrefs(context: Context) {

    private val store = context.applicationContext.cloudStore

    private object K {
        val projectUrl = stringPreferencesKey("projectUrl")
        val anonKey = stringPreferencesKey("anonKey")
        val accessToken = stringPreferencesKey("accessToken")
        val refreshToken = stringPreferencesKey("refreshToken")
        val tokenExp = longPreferencesKey("tokenExp")
        val cloudEnabled = booleanPreferencesKey("cloudEnabled")
        val lastSyncAt = longPreferencesKey("lastSyncAt")
    }

    private fun p(): Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val effectiveUrl: Flow<String> = p().map { it[K.projectUrl]?.takeIf { u -> u.isNotBlank() } ?: SupabaseConfig.baseUrl }
    val effectiveKey: Flow<String> = p().map { it[K.anonKey]?.takeIf { k -> k.isNotBlank() } ?: SupabaseConfig.anonKey }
    val cloudEnabled: Flow<Boolean> = p().map { it[K.cloudEnabled] ?: false }   // 默认关（§1.3）
    val lastSyncAt: Flow<Long> = p().map { it[K.lastSyncAt] ?: 0L }
    val session: Flow<CloudSession?> = p().map { prefs ->
        val at = prefs[K.accessToken] ?: return@map null
        CloudSession(at, prefs[K.refreshToken].orEmpty(), prefs[K.tokenExp] ?: 0L)
    }

    suspend fun setEndpoint(url: String, key: String) {
        val u = url; val k = key
        store.edit { it[K.projectUrl] = u; it[K.anonKey] = k }
    }

    suspend fun setEnabled(v: Boolean) { val x = v; store.edit { it[K.cloudEnabled] = x } }

    suspend fun saveSession(s: CloudSession?) {
        store.edit { p ->
            if (s == null) {
                p.remove(K.accessToken); p.remove(K.refreshToken); p.remove(K.tokenExp)
            } else {
                val a = s.accessToken; val r = s.refreshToken; val e = s.expiresAt
                p[K.accessToken] = a; p[K.refreshToken] = r; p[K.tokenExp] = e
            }
        }
    }

    suspend fun touchSynced(at: Long) { val x = at; store.edit { it[K.lastSyncAt] = x } }
}

data class CloudSession(val accessToken: String, val refreshToken: String, val expiresAt: Long) {
    val expired: Boolean get() = System.currentTimeMillis() / 1000L >= expiresAt - 60
}
