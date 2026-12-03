package com.goodser.app.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * 已入库图片的本地副本。
 *
 * 入库时使用内存里的 Bitmap 上传，成功后把同一张图写到 cacheDir/net_images，
 * 并以远程 URL 为键记录映射。之后 Coil 加载这个 URL 时会优先读取本地副本，
 * 避免重复从 RustFS 下载。副本同样计入图片缓存上限，可被 LRU 或无用缓存清理。
 */
object LocalImageStore {
    private const val MAP_FILE = "net_image_map.tsv"
    private lateinit var appContext: Context
    private val map = ConcurrentHashMap<String, String>()

    fun init(context: Context) {
        appContext = context.applicationContext
        loadMap()
    }

    private val mapFile: File
        get() = File(appContext.filesDir, MAP_FILE)

    private fun netDir(context: Context): File =
        File(context.cacheDir, "net_images")

    /** 返回远程 URL 对应的本地文件 Uri；没有本地副本时返回 null。 */
    fun localUri(url: String?): Uri? {
        if (url == null || (!url.startsWith("http://") && !url.startsWith("https://"))) return null
        if (!::appContext.isInitialized) return null
        val name = map[url] ?: return null
        val file = File(netDir(appContext), name)
        if (!file.exists()) {
            map.remove(url)
            persistMap()
            return null
        }
        ImageCacheManager.touch(url)
        return Uri.fromFile(file)
    }

    /** 入库成功后，把内存中的图片保存为远程 URL 的本地副本。 */
    fun cacheBitmap(context: Context, url: String, bitmap: Bitmap) {
        if (url.isBlank()) return
        runCatching {
            val dir = netDir(context.applicationContext)
            dir.mkdirs()
            val file = File(dir, sha256(url) + ".jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            map[url] = file.name
            persistMap()
            ImageCacheManager.touch(url)
        }
    }

    fun remove(url: String): Long {
        if (!::appContext.isInitialized) return 0
        val name = map.remove(url) ?: return 0
        val file = File(netDir(appContext), name)
        val size = if (file.exists()) file.length() else 0L
        file.delete()
        persistMap()
        return size
    }

    fun keys(): Set<String> = map.keys.toSet()

    fun totalSize(context: Context): Long = dirSize(netDir(context))

    fun clear(context: Context) {
        if (!::appContext.isInitialized) return
        netDir(context).deleteRecursively()
        map.clear()
        persistMap()
    }

    /** 删除目录中未登记在映射表里的孤立文件。 */
    fun cleanOrphans(context: Context): Long {
        val dir = netDir(context)
        if (!dir.exists()) return 0
        val valid = map.values.toSet()
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in valid) {
                freed += file.length()
                file.delete()
            }
        }
        return freed
    }

    private fun loadMap() {
        map.clear()
        val file = mapFile
        if (!file.exists()) return
        runCatching {
            file.readLines().forEach { line ->
                val idx = line.indexOf('\t')
                if (idx <= 0) return@forEach
                val url = line.substring(0, idx)
                val name = line.substring(idx + 1)
                if (url.startsWith("http") && name.isNotBlank()) map[url] = name
            }
        }
    }

    private fun persistMap() {
        if (!::appContext.isInitialized) return
        runCatching {
            val content = buildString {
                map.forEach { (url, name) ->
                    append(url).append('\t').append(name).append('\n')
                }
            }
            val file = mapFile
            file.parentFile?.mkdirs()
            file.writeText(content)
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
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
