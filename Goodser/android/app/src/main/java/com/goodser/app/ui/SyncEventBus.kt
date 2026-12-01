package com.goodser.app.ui

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object SyncEventBus {
    private val _events = MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 1)
    val events = _events.asSharedFlow()
    fun notifyRefresh() { _events.tryEmit(Unit) }
}