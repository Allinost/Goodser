package com.goodser.app.data.api

import android.util.Log
import com.goodser.app.util.ServerUrlUtils
import com.goodser.app.util.TokenManager
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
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
