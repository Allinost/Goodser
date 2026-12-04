package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.Combo
import com.goodser.app.data.model.CreateComboReq
import com.goodser.app.data.model.UpdateComboReq

class ComboRepository {
    suspend fun get(id: String): Result<Combo> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getCombo(id) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载组合包失败")
    }

    suspend fun create(inventoryId: String, req: CreateComboReq): Result<Combo> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.createCombo(inventoryId, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建组合包失败")
    }

    suspend fun update(req: UpdateComboReq): Result<Combo> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.updateCombo(req.id, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "更新组合包失败")
    }

    suspend fun delete(id: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteCombo(id) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除组合包失败")
    }
}
