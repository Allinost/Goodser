package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.BundlePool
import com.goodser.app.data.model.CreateBundlePoolReq
import com.goodser.app.data.model.UpdateBundlePoolReq

class BundlePoolRepository {
    suspend fun list(inventoryId: String, status: String? = null): Result<List<BundlePool>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listBundlePools(inventoryId, status) }
        if (resp.code == 0 && resp.data != null) resp.data.items
        else throw Exception(resp.message ?: "加载捆池失败")
    }

    suspend fun get(id: String): Result<BundlePool> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getBundlePool(id) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载捆池失败")
    }

    suspend fun create(req: CreateBundlePoolReq): Result<BundlePool> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.createBundlePool(req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建捆池失败")
    }

    suspend fun update(req: UpdateBundlePoolReq): Result<BundlePool> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.updateBundlePool(req.id, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "更新捆池失败")
    }

    suspend fun delete(id: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteBundlePool(id) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除捆池失败")
    }
}
