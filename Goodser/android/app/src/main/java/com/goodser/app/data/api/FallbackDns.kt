package com.goodser.app.data.api

import java.net.InetAddress
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps

/**
 * 优先使用系统 DNS；系统解析失败时回退到阿里 DoH。
 * 生产域名在当前移动网络下系统 DNS 无法解析，但 DoH 可以。
 */
object FallbackDns : Dns {
    private val doh: Dns by lazy {
        val bootstrap = OkHttpClient.Builder().build()
        DnsOverHttps.Builder()
            .client(bootstrap)
            .url("https://223.5.5.5/dns-query".toHttpUrl())
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        return try {
            Dns.SYSTEM.lookup(hostname)
        } catch (_: UnknownHostException) {
            doh.lookup(hostname)
        }
    }
}
