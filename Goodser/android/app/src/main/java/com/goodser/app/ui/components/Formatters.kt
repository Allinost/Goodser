package com.goodser.app.ui.components

/** 将后端 ISO 时间转换为便于阅读的本地展示格式，兼容带毫秒/时区的字符串。 */
fun formatDateTime(raw: String, withSeconds: Boolean = false): String {
    if (raw.isBlank()) return ""
    val normalized = raw.replace('T', ' ').substringBefore('.').trim()
    return if (withSeconds) normalized.take(19) else normalized.take(16)
}
