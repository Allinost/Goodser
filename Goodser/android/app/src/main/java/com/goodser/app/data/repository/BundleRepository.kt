package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.Bundle
import com.goodser.app.data.model.CreateBundleReq
import com.goodser.app.data.model.UpdateBundleReq

class BundleRepository {
    suspend fun get(id: String): Result<Bundle> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getBundle(id) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载捆失败")
    }

    suspend fun create(inventoryId: String, req: CreateBundleReq): Result<Bundle> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.createBundle(inventoryId, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建捆失败")
    }

    suspend fun update(req: UpdateBundleReq): Result<Bundle> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.updateBundle(req.id, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "更新捆失败")
    }

    suspend fun delete(id: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteBundle(id) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除捆失败")
    }
}
