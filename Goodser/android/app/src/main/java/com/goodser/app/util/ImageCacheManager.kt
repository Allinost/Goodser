package com.goodser.app.util

import android.content.Context
import android.net.Uri
import coil.ImageLoader
import coil.disk.DiskCache
import coil.map.Mapper
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.Options
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 图片缓存统一使用 cacheDir/coil 一个目录。
 *
 * Coil 的磁盘上限固定为允许的最大值（2GB），用户设置的上限由本类通过
 * 最久未使用（LRU）顺序主动裁剪到目标值：
 * - 调大上限：不做任何清理
 * - 调小上限：按最久未使用顺序清理到新上限
 *
 * 通过 Coil EventListener 记录每个 URL 的最后访问时间，裁剪时使用
 * DiskCache.remove(key) 走 Coil 自己的缓存淘汰逻辑。
 */
object ImageCacheManager {
    private const val PREFS = "goodser_settings"
    private const val KEY_LIMIT = "image_cache_limit_bytes"
    private const val MB = 1024L * 1024L
    private const val MAX_DISK_BYTES = 2048L * MB
    private const val MAX_REGISTRY_ENTRIES = 20000

    const val DEFAULT_LIMIT_BYTES = 1024L * MB
    val LIMIT_OPTIONS = listOf(512L * MB, 1024L * MB, 2048L * MB)

    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val trimMutex = Mutex()

    /** URL -> 最后访问时间（毫秒） */
    private val registry = ConcurrentHashMap<String, Long>()
    private var persistJob: Job? = null
    private var trimJob: Job? = null

    private val _loader = MutableStateFlow<ImageLoader?>(null)
    val loader: StateFlow<ImageLoader?> = _loader.asStateFlow()

    private val registryFile: File
        get() = File(appContext.filesDir, "image_cache_index.tsv")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    data class UnusedResult(val removedCount: Int, val freedBytes: Long)

    fun init(context: Context) {
        appContext = context.applicationContext
        if (_loader.value != null) return

        LocalImageStore.init(appContext)
        prepareCache(appContext)
        loadRegistry()
        _loader.value = build(appContext)
        scheduleTrim(500)
    }

    fun currentLoader(context: Context): ImageLoader {
        init(context)
        return _loader.value ?: build(context.applicationContext).also { _loader.value = it }
    }

    fun limitBytes(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val value = prefs.getLong(KEY_LIMIT, DEFAULT_LIMIT_BYTES)
        return if (value in LIMIT_OPTIONS) value else DEFAULT_LIMIT_BYTES
    }

    fun setLimit(context: Context, bytes: Long) {
        val normalized = if (bytes in LIMIT_OPTIONS) bytes else DEFAULT_LIMIT_BYTES
        val old = limitBytes(context)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LIMIT, normalized)
            .apply()
        // 扩容不动；缩容或设置变小则按 LRU 清理到新上限。
        if (normalized <= old) scheduleTrim(0)
    }

    private fun build(context: Context): ImageLoader {
        val diskDir = File(context.cacheDir, "coil")
        return ImageLoader.Builder(context)
            .okHttpClient { httpClient }
            .memoryCache { MemoryCache.Builder(context).maxSizePercent(0.25).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(diskDir)
                    .maxSizeBytes(MAX_DISK_BYTES)
                    .build()
            }
            .components {
                // 已入库图片会保存一份本地副本，后续直接读本地文件，避免再下载。
                add(object : Mapper<String, Any> {
                    override fun map(data: String, options: Options): Any? {
                        if (!data.startsWith("http://") && !data.startsWith("https://")) return data
                        return LocalImageStore.localUri(data) ?: data
                    }
                }, String::class.java)
            }
            .networkCachePolicy(CachePolicy.ENABLED)
            .eventListener(object : coil.EventListener {
                override fun onStart(request: ImageRequest) {
                    val url = request.data as? String ?: return
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        touch(url)
                    }
                }

                override fun onSuccess(request: ImageRequest, result: coil.request.SuccessResult) {
                    scheduleTrim(1200)
                }
            })
            .build()
    }

    /** 记录 URL 访问时间，供 LRU 裁剪和“无用缓存”分析使用。 */
    fun touch(url: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        if (!::appContext.isInitialized) return
        registry[url] = System.currentTimeMillis()
        schedulePersist()
    }

    fun currentCacheSize(context: Context): Long {
        val diskSize = _loader.value?.diskCache?.size ?: dirSize(File(context.cacheDir, "coil"))
        return diskSize + LocalImageStore.totalSize(context)
    }

    /**
     * 按最久未使用顺序清理，直到缓存大小不超过用户设置的上限。
     * 使用 DiskCache.remove(key)，与 Coil 缓存已满时的淘汰行为一致。
     */
    suspend fun trimToLimit(context: Context) {
        trimMutex.withLock {
            if (!::appContext.isInitialized) return
            val limit = limitBytes(context)
            var total = currentCacheSize(context)
            if (total <= limit) return

            val disk = _loader.value?.diskCache
            val candidates = registry.entries.sortedBy { it.value }.map { it.key }
            for (url in candidates) {
                if (total <= limit) break
                var freed = LocalImageStore.remove(url)
                if (disk != null) {
                    val before = disk.size
                    disk.remove(url)
                    val after = disk.size
                    freed += (before - after).coerceAtLeast(0L)
                }
                registry.remove(url)
                total -= freed
            }

            // 如果索引中没有可淘汰的条目（例如旧版本遗留缓存），直接清空。
            if (total > limit && registry.isEmpty()) {
                disk?.clear()
                LocalImageStore.clear(context)
            }
            persistRegistry()
        }
    }

    fun clearCache(context: Context) {
        val imageLoader = _loader.value
        imageLoader?.memoryCache?.clear()
        imageLoader?.diskCache?.clear()
        LocalImageStore.clear(context)
        registry.clear()
        persistRegistry()
    }

    /**
     * 分析并清理无用缓存：缓存索引中不再出现在当前数据库图片集合里的 URL，
     * 以及本地副本中没有索引的孤立文件。
     */
    fun clearUnused(context: Context, validUrls: Set<String>): UnusedResult {
        val disk = _loader.value?.diskCache
        var removed = 0
        var freed = 0L

        val keys = registry.keys.toList()
        for (url in keys) {
            if (url in validUrls) continue
            freed += LocalImageStore.remove(url)
            if (disk != null) {
                val before = disk.size
                disk.remove(url)
                freed += (before - disk.size).coerceAtLeast(0L)
            }
            registry.remove(url)
            removed++
        }

        for (url in LocalImageStore.keys()) {
            if (url in validUrls) continue
            freed += LocalImageStore.remove(url)
            removed++
        }

        freed += LocalImageStore.cleanOrphans(context)
        freed += cleanTempFiles(context)
        persistRegistry()
        return UnusedResult(removed, freed)
    }

    /** 清理旧版本遗留的拍照/编辑/识别临时文件（保留最近 1 小时内可能仍在使用的文件）。 */
    private fun cleanTempFiles(context: Context): Long {
        val cutoff = System.currentTimeMillis() - 60 * 60 * 1000L
        var freed = 0L
        context.cacheDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            val name = file.name
            val temporary = name.startsWith("goodser_camera_") ||
                name.startsWith("goodser_crop_") ||
                name.startsWith("goodser_scan_") ||
                name.startsWith("goodser_recognize_")
            if (temporary && file.lastModified() < cutoff) {
                freed += file.length()
                file.delete()
            }
        }
        return freed
    }

    private fun scheduleTrim(delayMs: Long) {
        if (!::appContext.isInitialized) return
        trimJob?.cancel()
        trimJob = scope.launch {
            if (delayMs > 0) delay(delayMs)
            trimToLimit(appContext)
        }
    }

    private fun schedulePersist() {
        if (!::appContext.isInitialized) return
        if (persistJob?.isActive == true) return
        persistJob = scope.launch {
            delay(2500)
            persistRegistry()
        }
    }

    private fun loadRegistry() {
        registry.clear()
        val file = registryFile
        if (!file.exists()) {
            file.parentFile?.mkdirs()
            file.writeText("")
            return
        }
        runCatching {
            file.readLines().forEach { line ->
                val idx = line.indexOf('\t')
                if (idx <= 0) return@forEach
                val time = line.substring(0, idx).toLongOrNull() ?: return@forEach
                val url = line.substring(idx + 1)
                if (url.startsWith("http")) registry[url] = time
            }
        }
        // 限制索引条目数，保留最近访问的。
        if (registry.size > MAX_REGISTRY_ENTRIES) {
            val keep = registry.entries.sortedByDescending { it.value }.take(MAX_REGISTRY_ENTRIES)
            registry.clear()
            keep.forEach { registry[it.key] = it.value }
        }
    }

    private fun persistRegistry() {
        if (!::appContext.isInitialized) return
        runCatching {
            val content = buildString {
                registry.entries.sortedBy { it.value }.forEach { (url, time) ->
                    append(time).append('\t').append(url).append('\n')
                }
            }
            val file = registryFile
            file.parentFile?.mkdirs()
            file.writeText(content)
        }
    }

    /**
     * 整合旧版本目录：
     * - 如果存在 coil_* 独立目录，合并/迁移到唯一的 coil 目录。
     * - 第一次升级到本版本时清空旧缓存，保证所有缓存条目都有可追踪的 URL 索引。
     */
    private fun prepareCache(context: Context) {
        val root = context.cacheDir
        val target = File(root, "coil")
        val legacyDirs = root.listFiles()?.filter {
            it.isDirectory && it.name.startsWith("coil_")
        } ?: emptyList()

        if (!target.exists() || target.listFiles().isNullOrEmpty()) {
            val chosen = legacyDirs.maxByOrNull { dirSize(it) }
            if (chosen != null) {
                if (target.exists()) target.deleteRecursively()
                chosen.renameTo(target)
            }
        }
        legacyDirs.filter { it.exists() && it.absolutePath != target.absolutePath }
            .forEach { it.deleteRecursively() }

        if (!registryFile.exists()) {
            // 旧缓存没有 URL 索引，无法参与 LRU 和无用缓存分析，首次升级清空。
            target.deleteRecursively()
        }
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
