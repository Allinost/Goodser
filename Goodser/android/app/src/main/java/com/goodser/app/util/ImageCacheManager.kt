package com.goodser.app.util

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 图片磁盘缓存管理。
 *
 * 每种缓存上限使用独立目录（coil_512m / coil_1024m / coil_2048m），
 * 这样切换上限时不必重建同一个磁盘缓存，也不会破坏 Coil 的 journal。
 */
object ImageCacheManager {
    private const val PREFS = "goodser_settings"
    private const val KEY_LIMIT = "image_cache_limit_bytes"
    private const val MB = 1024L * 1024L

    const val DEFAULT_LIMIT_BYTES = 1024L * MB
    val LIMIT_OPTIONS = listOf(512L * MB, 1024L * MB, 2048L * MB)

    private lateinit var appContext: Context
    private val _loader = MutableStateFlow<ImageLoader?>(null)
    val loader: StateFlow<ImageLoader?> = _loader.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        if (_loader.value == null) {
            val limit = limitBytes(appContext)
            migrateLegacyCache(appContext, limit)
            _loader.value = build(appContext, limit)
        }
    }

    private fun migrateLegacyCache(context: Context, limit: Long) {
        val legacy = File(context.cacheDir, "coil")
        val target = cacheDir(context, limit)
        if (!legacy.exists() || target.exists()) return
        if (!legacy.renameTo(target)) {
            runCatching {
                legacy.copyRecursively(target, overwrite = true)
                legacy.deleteRecursively()
            }
        }
    }

    fun currentLoader(context: Context): ImageLoader {
        init(context)
        return _loader.value ?: build(context.applicationContext, limitBytes(context)).also {
            _loader.value = it
        }
    }

    fun limitBytes(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val value = prefs.getLong(KEY_LIMIT, DEFAULT_LIMIT_BYTES)
        return if (value in LIMIT_OPTIONS) value else DEFAULT_LIMIT_BYTES
    }

    fun setLimit(context: Context, bytes: Long) {
        val normalized = if (bytes in LIMIT_OPTIONS) bytes else DEFAULT_LIMIT_BYTES
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(KEY_LIMIT, DEFAULT_LIMIT_BYTES) == normalized && _loader.value != null) return
        prefs.edit().putLong(KEY_LIMIT, normalized).apply()
        val old = _loader.value
        _loader.value = build(context.applicationContext, normalized)
        old?.memoryCache?.clear()
    }

    private fun build(context: Context, limit: Long): ImageLoader {
        return ImageLoader.Builder(context)
            .okHttpClient { httpClient }
            .memoryCache { MemoryCache.Builder(context).maxSizePercent(0.25).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir(context, limit))
                    .maxSizeBytes(limit)
                    .build()
            }
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    fun cacheDir(context: Context, limit: Long = limitBytes(context)): File =
        File(context.cacheDir, "coil_${limit / MB}m")

    fun allCacheDirs(context: Context): List<File> {
        val dirs = mutableListOf<File>()
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.isDirectory && (file.name == "coil" || file.name.startsWith("coil_"))) {
                dirs.add(file)
            }
        }
        return dirs
    }

    fun currentCacheSize(context: Context): Long = dirSize(cacheDir(context))

    fun unusedCacheSize(context: Context): Long {
        val current = cacheDir(context).absolutePath
        return allCacheDirs(context)
            .filter { it.absolutePath != current }
            .sumOf { dirSize(it) }
    }

    fun clearCurrent(context: Context) {
        val imageLoader = currentLoader(context)
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
    }

    fun clearUnused(context: Context) {
        val current = cacheDir(context).absolutePath
        allCacheDirs(context)
            .filter { it.absolutePath != current }
            .forEach { it.deleteRecursively() }
    }

    fun clearAll(context: Context) {
        clearCurrent(context)
        clearUnused(context)
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.CHINA, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.CHINA, "%.1f MB", mb)
        return String.format(Locale.CHINA, "%.2f GB", mb / 1024.0)
    }

    fun label(bytes: Long): String = when (bytes) {
        512L * MB -> "512 MB"
        2048L * MB -> "2 GB"
        else -> "1 GB"
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0
        var total = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) total += file.length()
        }
        return total
    }
}
