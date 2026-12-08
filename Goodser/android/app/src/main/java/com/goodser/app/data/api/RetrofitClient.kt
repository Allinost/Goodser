package com.goodser.app.data.api

import android.util.Log
import com.goodser.app.data.model.TokenPair
import com.goodser.app.util.ServerUrlUtils
import com.goodser.app.util.TokenManager
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private const val PROBE_TIMEOUT_SECONDS = 3L
    private const val EXHAUSTED_MESSAGE = "所有服务器均无法连接，请手动刷新或更新服务器列表"

    private var _initError: String? = null
    private var tokenManager: TokenManager? = null
    private val goodserApiCache = mutableMapOf<String, GoodserApi>()
    private val authApiCache = mutableMapOf<String, AuthApi>()
    private val retrofitCache = mutableMapOf<String, Retrofit>()

    /** 当前生效的服务器，空表示还没有确认可用服务器。 */
    private val _currentServerUrl = MutableStateFlow<String?>(null)
    val currentServerUrl: StateFlow<String?> = _currentServerUrl.asStateFlow()

    /** 是否已经进入“所有服务器都不可用”的状态，此时需要手动刷新或修改列表。 */
    private val _serversExhausted = MutableStateFlow(false)
    val serversExhausted: StateFlow<Boolean> = _serversExhausted.asStateFlow()

    private val selectionMutex = Mutex()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(FallbackDns)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor())
            .addInterceptor(loggingInterceptor)
            .authenticator(tokenAuthenticator)
            .build()
    }

    /** 探测专用客户端，超时短，避免启动时等待过久。 */
    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(FallbackDns)
            .connectTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    /** 刷新令牌和自动重登专用客户端，避免触发 401 重试逻辑造成递归。 */
    private val authClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(FallbackDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val authLock = Any()
    private val sessionExpiredNotified = AtomicBoolean(false)
    private val jsonMediaType = "application/json".toMediaType()

    private val tokenAuthenticator = Authenticator { _, response ->
        val requestUrl = response.request.url
        // 登录相关接口自身返回 401 时不再重试
        if (requestUrl.encodedPath.contains("/auth/")) return@Authenticator null
        // 已经确认登录失效后，其它并发请求直接失败，避免重复尝试自动重登
        if (sessionExpiredNotified.get()) return@Authenticator null
        // 同一请求最多重试两次，避免死循环
        if (responseCount(response) >= 2) return@Authenticator null

        synchronized(authLock) {
            val failedToken = response.request.header("Authorization")
                ?.removePrefix("Bearer ")
                ?.trim()
            val storedToken = runBlocking { tokenManager?.getAccessToken() }
            if (!storedToken.isNullOrBlank() && storedToken != failedToken) {
                // 其它并发请求已经刷新过令牌
                return@synchronized response.request.newBuilder()
                    .header("Authorization", "Bearer $storedToken")
                    .build()
            }
            val newToken = refreshOrRelogin(apiBaseFrom(requestUrl))
            if (newToken != null) {
                sessionExpiredNotified.set(false)
                return@synchronized response.request.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
            }
            notifySessionExpired()
            null
        }
    }

    private fun authInterceptor() = Interceptor { chain ->
        val original = chain.request()
        val token = try {
            tokenManager?.let { runBlocking { it.getAccessToken() } }
        } catch (e: Exception) {
            Log.e("RetrofitClient", "获取Token失败", e); null
        }
        val request = if (token != null) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        chain.proceed(request)
    }

    private fun getRetrofit(baseUrl: String): Retrofit {
        return retrofitCache.getOrPut(baseUrl) {
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
    }

    private fun getGoodserApi(baseUrl: String): GoodserApi {
        return goodserApiCache.getOrPut(baseUrl) {
            getRetrofit(baseUrl).create(GoodserApi::class.java)
        }
    }

    private fun getAuthApi(baseUrl: String): AuthApi {
        return authApiCache.getOrPut(baseUrl) {
            getRetrofit(baseUrl).create(AuthApi::class.java)
        }
    }

    fun init(tokenManager: TokenManager) {
        this.tokenManager = tokenManager
    }

    fun getInitError(): String? = _initError

    /** 测试单个地址是否可用，不会改变当前生效服务器。 */
    suspend fun testConnection(url: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val started = System.currentTimeMillis()
                val pingUrl = ServerUrlUtils.pingUrl(url)
                probeClient.newCall(Request.Builder().url(pingUrl).get().build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        "连接成功（${System.currentTimeMillis() - started}ms）"
                    } else {
                        "服务器响应 ${resp.code}"
                    }
                }
            } catch (e: Exception) {
                "连接失败：${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    /** 按服务器列表顺序探测，第一个可用的成为当前服务器。 */
    suspend fun checkServers(force: Boolean = false): String? = selectionMutex.withLock {
        val manager = tokenManager ?: return@withLock null
        val current = _currentServerUrl.value
        if (!force && current != null) return@withLock current

        val urls = manager.getActiveServerUrls()
        if (urls.isEmpty()) {
            _currentServerUrl.value = null
            _serversExhausted.value = true
            return@withLock null
        }

        for (url in urls) {
            if (probe(url)) {
                _currentServerUrl.value = url
                _serversExhausted.value = false
                manager.saveCurrentServerUrl(url)
                Log.i("RetrofitClient", "当前生效服务器: $url")
                return@withLock url
            }
        }

        _currentServerUrl.value = null
        _serversExhausted.value = true
        Log.w("RetrofitClient", "所有服务器均无法连接")
        return@withLock null
    }

    /** 手动刷新：忽略已有结果，重新按顺序探测。 */
    suspend fun refreshServers(): Result<String> {
        val url = checkServers(force = true)
        return if (url != null) {
            Result.success(url)
        } else {
            Result.failure(IOException(EXHAUSTED_MESSAGE))
        }
    }

    /**
     * 服务器列表发生变化时调用。
     * 当前服务器仍然可用时保持不变；只有当前服务器不在列表或尚未确定时才重新探测。
     */
    suspend fun onServerListChanged() {
        val manager = tokenManager ?: return
        val urls = manager.getActiveServerUrls()
        val current = _currentServerUrl.value
        if (current != null && urls.any { ServerUrlUtils.same(it, current) }) {
            return
        }
        _currentServerUrl.value = null
        _serversExhausted.value = false
        checkServers(force = true)
    }

    private suspend fun probe(url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            probeClient.newCall(
                Request.Builder().url(ServerUrlUtils.pingUrl(url)).get().build()
            ).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            false
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    /** 从任意请求地址推导出服务器 API 根地址。 */
    private fun apiBaseFrom(url: HttpUrl): String {
        val path = url.encodedPath
        val marker = "/api/v1/"
        val idx = path.indexOf(marker)
        val origin = "${url.scheme}://${url.host}:${url.port}"
        return if (idx >= 0) {
            origin + path.substring(0, idx) + marker
        } else {
            ServerUrlUtils.apiBase(origin)
        }
    }

    /** 401 后先尝试 refresh token，再按“记住密码”自动重新登录。 */
    private fun refreshOrRelogin(baseUrl: String): String? {
        val manager = tokenManager ?: return null
        val refreshToken = runBlocking { manager.getRefreshToken() }
        if (!refreshToken.isNullOrBlank()) {
            val body = JSONObject().put("refresh_token", refreshToken).toString()
            val pair = postAuthJson("${baseUrl}auth/refresh", body)
            if (pair != null) {
                runBlocking { manager.saveTokens(pair.accessToken, pair.refreshToken) }
                Log.i("RetrofitClient", "刷新令牌成功")
                return pair.accessToken
            }
            Log.w("RetrofitClient", "刷新令牌失败，尝试自动重登")
        }

        val rememberMe = runBlocking { manager.getRememberMe() }
        val username = runBlocking { manager.getUsername() }
        val password = runBlocking { manager.getPassword() }
        if (rememberMe && !username.isNullOrBlank() && !password.isNullOrBlank()) {
            val body = JSONObject()
                .put("username", username)
                .put("password", password)
                .toString()
            val pair = postAuthJson("${baseUrl}auth/login", body)
            if (pair != null) {
                runBlocking { manager.saveTokens(pair.accessToken, pair.refreshToken) }
                Log.i("RetrofitClient", "自动重新登录成功")
                return pair.accessToken
            }
            Log.w("RetrofitClient", "自动重新登录失败")
        }
        return null
    }

    private fun postAuthJson(url: String, body: String): TokenPair? {
        return try {
            val request = Request.Builder()
                .url(url)
                .post(body.toRequestBody(jsonMediaType))
                .build()
            authClient.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    Log.w("RetrofitClient", "认证接口 $url 返回 HTTP ${resp.code}: $text")
                    return null
                }
                val json = JSONObject(text)
                if (json.optInt("code", -1) != 0) {
                    Log.w(
                        "RetrofitClient",
                        "认证接口 $url 返回 code=${json.optInt("code")} message=${json.optString("message")}"
                    )
                    return null
                }
                val data = json.optJSONObject("data") ?: return null
                val access = data.optString("access_token")
                val refresh = data.optString("refresh_token")
                if (access.isBlank() || refresh.isBlank()) {
                    null
                } else {
                    TokenPair(access, refresh, null, null, null)
                }
            }
        } catch (e: Exception) {
            Log.w("RetrofitClient", "认证接口 $url 请求失败: ${e.message}")
            null
        }
    }

    /** 自动刷新和自动重登都失败时，通知界面回到登录页。 */
    private fun notifySessionExpired() {
        if (!sessionExpiredNotified.compareAndSet(false, true)) return
        Log.w("RetrofitClient", "登录状态失效，自动刷新和自动重登均失败")
        runBlocking { tokenManager?.clearTokens() }
        SessionEvents.notifyExpired()
    }

    /** 手动登录或注册成功后重置失效标记。 */
    fun onAuthenticated() {
        sessionExpiredNotified.set(false)
    }

    private fun isUnreachable(e: Throwable): Boolean {
        return e is IOException || (e is HttpException && e.code() >= 500)
    }

    private suspend fun <T> execute(block: suspend (String) -> T): T {
        val manager = tokenManager ?: throw IllegalStateException("RetrofitClient 未初始化")
        val urls = manager.getActiveServerUrls()
        if (urls.isEmpty()) {
            throw IllegalStateException("没有可用的服务器，请先在设置中添加服务器")
        }
        if (_serversExhausted.value) {
            throw IOException(EXHAUSTED_MESSAGE)
        }

        val current = _currentServerUrl.value
            ?: checkServers(force = false)
            ?: throw IOException(EXHAUSTED_MESSAGE)

        try {
            return block(ServerUrlUtils.apiBase(current))
        } catch (e: Exception) {
            if (!isUnreachable(e)) throw e
            // 当前服务器无法连接，按列表顺序尝试其它服务器
            val errors = mutableListOf("[$current] ${e.message ?: e.javaClass.simpleName}")
            for (url in urls) {
                if (ServerUrlUtils.same(url, current)) continue
                try {
                    val result = block(ServerUrlUtils.apiBase(url))
                    _currentServerUrl.value = url
                    _serversExhausted.value = false
                    manager.saveCurrentServerUrl(url)
                    Log.i("RetrofitClient", "已切换到服务器: $url")
                    return result
                } catch (e2: Exception) {
                    if (!isUnreachable(e2)) throw e2
                    errors.add("[$url] ${e2.message ?: e2.javaClass.simpleName}")
                }
            }
            _currentServerUrl.value = null
            _serversExhausted.value = true
            throw IOException("$EXHAUSTED_MESSAGE ${errors.joinToString("; ")}")
        }
    }

    suspend fun <T> callWithFailover(block: suspend (GoodserApi) -> T): T {
        return execute { baseUrl -> block(getGoodserApi(baseUrl)) }
    }

    suspend fun <T> callAuthWithFailover(block: suspend (AuthApi) -> T): T {
        return execute { baseUrl -> block(getAuthApi(baseUrl)) }
    }
}
