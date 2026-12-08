package com.goodser.app.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.goodser.app.data.model.ServerEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "goodser_prefs")

class TokenManager(private val context: Context) {
    companion object {
        private val ACCESS_TOKEN = stringPreferencesKey("access_token")
        private val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        private val USERNAME = stringPreferencesKey("username")
        private val PASSWORD = stringPreferencesKey("password")
        private val SERVER_URL = stringPreferencesKey("server_url")
        private val SERVER_LIST = stringPreferencesKey("server_list")
        private val CURRENT_SERVER_URL = stringPreferencesKey("current_server_url")
        private val REMEMBER_ME = booleanPreferencesKey("remember_me")
        private val LAST_SYNC_TIME = stringPreferencesKey("last_sync_time")
        private val LAST_SYNC_DETAIL = stringPreferencesKey("last_sync_detail")
    }

    val accessTokenFlow: Flow<String?> = context.dataStore.data.map { it[ACCESS_TOKEN] }
    val refreshTokenFlow: Flow<String?> = context.dataStore.data.map { it[REFRESH_TOKEN] }
    val usernameFlow: Flow<String?> = context.dataStore.data.map { it[USERNAME] }

    suspend fun saveTokens(accessToken: String, refreshToken: String) {
        context.dataStore.edit { it[ACCESS_TOKEN] = accessToken; it[REFRESH_TOKEN] = refreshToken }
    }

    suspend fun getAccessToken(): String? = context.dataStore.data.first()[ACCESS_TOKEN]

    suspend fun getRefreshToken(): String? = context.dataStore.data.first()[REFRESH_TOKEN]

    suspend fun saveUsername(username: String) {
        context.dataStore.edit { it[USERNAME] = username }
    }

    suspend fun getUsername(): String? = context.dataStore.data.first()[USERNAME]

    suspend fun savePassword(password: String) {
        context.dataStore.edit { it[PASSWORD] = password }
    }

    suspend fun getPassword(): String? = context.dataStore.data.first()[PASSWORD]

    suspend fun saveRememberMe(remember: Boolean) {
        context.dataStore.edit { it[REMEMBER_ME] = remember }
    }

    suspend fun getRememberMe(): Boolean = context.dataStore.data.first()[REMEMBER_ME] ?: false

    val lastSyncTimeFlow: Flow<String?> = context.dataStore.data.map { it[LAST_SYNC_TIME] }
    val lastSyncDetailFlow: Flow<String?> = context.dataStore.data.map { it[LAST_SYNC_DETAIL] }

    suspend fun getLastSyncTime(): String? = context.dataStore.data.first()[LAST_SYNC_TIME]
    suspend fun saveLastSyncTime(time: String) { context.dataStore.edit { it[LAST_SYNC_TIME] = time } }
    suspend fun getLastSyncDetail(): String? = context.dataStore.data.first()[LAST_SYNC_DETAIL]
    suspend fun saveLastSyncDetail(detail: String) { context.dataStore.edit { it[LAST_SYNC_DETAIL] = detail } }

    suspend fun getServerList(): List<ServerEntry> {
        val raw = context.dataStore.data.first()[SERVER_LIST]
        if (raw != null) return parseServerList(raw)
        val legacy = context.dataStore.data.first()[SERVER_URL]
        if (legacy != null) {
            val entry = ServerEntry(url = legacy, active = true, order = 0)
            saveServerList(listOf(entry))
            return listOf(entry)
        }
        return emptyList()
    }

    suspend fun getActiveServerUrl(): String? {
        return getActiveServerUrls().firstOrNull()
    }

    suspend fun getActiveServerUrls(): List<String> {
        return getServerList().filter { it.active }.sortedBy { it.order }.map { it.url }
    }

    /** 最近一次成功连接并生效的服务器地址，用于本地记忆和登录页预填。 */
    suspend fun getSavedCurrentServerUrl(): String? {
        return context.dataStore.data.first()[CURRENT_SERVER_URL]
    }

    suspend fun saveCurrentServerUrl(url: String) {
        context.dataStore.edit { it[CURRENT_SERVER_URL] = url }
    }

    suspend fun saveServerList(list: List<ServerEntry>) {
        val json = JSONArray()
        list.sortedBy { it.order }.forEach { entry ->
            json.put(JSONObject().apply {
                put("id", entry.id)
                put("url", entry.url)
                put("active", entry.active)
                put("order", entry.order)
            })
        }
        context.dataStore.edit { it[SERVER_LIST] = json.toString() }
    }

    /**
     * 添加或更新服务器。
     * @param prioritize 为 true 时放到列表最前面（登录页保存地址时使用）。
     */
    suspend fun addServer(url: String, prioritize: Boolean = false) {
        val normalized = ServerUrlUtils.normalizeInput(url)
        if (normalized.isEmpty() || normalized.endsWith("://")) return
        val list = getServerList().sortedBy { it.order }.toMutableList()
        val existingIndex = list.indexOfFirst { ServerUrlUtils.same(it.url, normalized) }
        if (existingIndex >= 0) {
            if (prioritize) {
                val entry = list.removeAt(existingIndex).copy(url = normalized, active = true)
                list.add(0, entry)
            } else {
                list[existingIndex] = list[existingIndex].copy(url = normalized, active = true)
            }
        } else if (prioritize) {
            list.add(0, ServerEntry(url = normalized, active = true))
        } else {
            list.add(ServerEntry(url = normalized, active = true))
        }
        list.forEachIndexed { i, entry -> list[i] = entry.copy(order = i) }
        saveServerList(list)
    }

    suspend fun removeServer(id: String) {
        val list = getServerList().toMutableList()
        list.removeAll { it.id == id }
        if (list.none { it.active } && list.isNotEmpty()) {
            list[0] = list[0].copy(active = true)
        }
        saveServerList(list)
    }

    suspend fun toggleServer(id: String) {
        val list = getServerList().toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx == -1) return
        // 至少保留一个启用中的服务器
        if (list[idx].active && list.count { it.active } <= 1) return
        list[idx] = list[idx].copy(active = !list[idx].active)
        saveServerList(list)
    }

    suspend fun reorderServer(id: String, up: Boolean) {
        val list = getServerList().toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx == -1) return
        val target = if (up) idx - 1 else idx + 1
        if (target < 0 || target >= list.size) return
        val temp = list[idx]
        list[idx] = list[target]
        list[target] = temp
        list.forEachIndexed { i, e -> list[i] = e.copy(order = i) }
        saveServerList(list)
    }

    private fun parseServerList(raw: String): List<ServerEntry> {
        val result = mutableListOf<ServerEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(ServerEntry(
                    id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                    url = obj.optString("url", ""),
                    active = obj.optBoolean("active", true),
                    order = obj.optInt("order", i)
                ))
            }
        } catch (e: Exception) {
            android.util.Log.e("TokenManager", "解析服务器列表失败", e)
        }
        return result.sortedBy { it.order }
    }

    /** 只清除登录令牌，保留服务器列表、记住的账号密码和本地配置。 */
    suspend fun clearTokens() {
        context.dataStore.edit {
            it.remove(ACCESS_TOKEN)
            it.remove(REFRESH_TOKEN)
        }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}