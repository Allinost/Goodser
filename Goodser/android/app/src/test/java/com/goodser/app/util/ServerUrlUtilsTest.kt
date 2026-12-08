package com.goodser.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerUrlUtilsTest {

    @Test
    fun normalizeInput_addsSchemeAndTrimsTrailingSlash() {
        assertEquals("http://192.168.1.57:29090", ServerUrlUtils.normalizeInput(" 192.168.1.57:29090/ "))
        assertEquals("https://go.hailong.site:8408/api", ServerUrlUtils.normalizeInput("https://go.hailong.site:8408/api/"))
        assertEquals("http://192.168.1.57:29090", ServerUrlUtils.normalizeInput("http://192.168.1.57:29090"))
    }

    @Test
    fun apiBase_appendsApiV1() {
        assertEquals("http://192.168.1.57:29090/api/v1/", ServerUrlUtils.apiBase("http://192.168.1.57:29090"))
        assertEquals("https://go.hailong.site:8408/api/v1/", ServerUrlUtils.apiBase("https://go.hailong.site:8408/api"))
        assertEquals("http://host/api/v1/", ServerUrlUtils.apiBase("http://host/api/v1"))
    }

    @Test
    fun pingUrl_pointsToHealthEndpoint() {
        assertEquals("http://192.168.1.57:29090/api/v1/health/ping", ServerUrlUtils.pingUrl("http://192.168.1.57:29090"))
        assertEquals("https://go.hailong.site:8408/api/v1/health/ping", ServerUrlUtils.pingUrl("https://go.hailong.site:8408/api"))
    }

    @Test
    fun same_ignoresSchemeCaseAndTrailingSlash() {
        assertTrue(ServerUrlUtils.same("http://192.168.1.57:29090", "192.168.1.57:29090/"))
        assertTrue(ServerUrlUtils.same("HTTP://HOST:1", "http://host:1/"))
        assertFalse(ServerUrlUtils.same("http://a", "http://b"))
        assertFalse(ServerUrlUtils.same(null, "http://a"))
    }
}
