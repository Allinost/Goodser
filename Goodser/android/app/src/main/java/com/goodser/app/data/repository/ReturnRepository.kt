package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.CreateReturnReq
import com.goodser.app.data.model.ReturnOrder

class ReturnRepository {
    suspend fun load(inventoryId: String, outboundOrderId: String? = null): Result<List<ReturnOrder>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listReturns(inventoryId, outboundOrderId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载退货单失败")
    }

    suspend fun create(
        inventoryId: String,
        outboundOrderId: String,
        req: CreateReturnReq
    ): Result<ReturnOrder> = runCatching {
        val resp = RetrofitClient.callWithFailover {
            it.createReturn(inventoryId, outboundOrderId, req)
        }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建退货单失败")
    }

    suspend fun confirm(inventoryId: String, returnId: String): Result<ReturnOrder> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.confirmReturn(inventoryId, returnId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "确认退货失败")
    }

    suspend fun cancel(inventoryId: String, returnId: String): Result<ReturnOrder> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.cancelReturn(inventoryId, returnId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "取消退货失败")
    }
}
