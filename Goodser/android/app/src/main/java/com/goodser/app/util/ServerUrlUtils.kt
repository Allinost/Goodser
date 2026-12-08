package com.goodser.app.util

/**
 * 服务器地址处理工具，保证服务器列表、健康检查和 Retrofit 使用的地址规则一致。
 */
object ServerUrlUtils {
    /** 规范化用户输入的地址：补协议、去掉末尾斜杠。 */
    fun normalizeInput(raw: String): String {
        var url = raw.trim()
        if (url.isEmpty()) return url
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            url = "http://$url"
        }
        // 只输入了 "http://" 时不要继续裁剪，交给上层校验
        if (url.endsWith("://")) return url
        return url.trimEnd('/')
    }

    /** Retrofit 的 baseUrl：统一到 /api/v1/ 结尾。 */
    fun apiBase(url: String): String {
        val normalized = if (url.endsWith("/")) url else "$url/"
        if (normalized.contains("/api/v1/")) return normalized
        if (normalized.trimEnd('/').endsWith("/api")) return "${normalized}v1/"
        return "${normalized}api/v1/"
    }

    /** 健康检查地址，用于启动探测和“测试连接”。 */
    fun pingUrl(url: String): String = "${apiBase(url)}health/ping"

    fun same(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        return normalizeInput(a).equals(normalizeInput(b), ignoreCase = true)
    }
}
