package com.goodser.app.data.api

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** 登录状态相关事件。 */
object SessionEvents {
    private val _expired = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val expired: SharedFlow<String> = _expired.asSharedFlow()

    fun notifyExpired(message: String = "登录状态已失效，请重新登录") {
        _expired.tryEmit(message)
    }
}
