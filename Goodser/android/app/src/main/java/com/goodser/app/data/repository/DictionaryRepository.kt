package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.CreateDictionaryReq
import com.goodser.app.data.model.Dictionary
import com.goodser.app.data.model.UpdateDictionaryReq

class DictionaryRepository {
    suspend fun load(kind: String? = null, enabled: Boolean? = null): Result<List<Dictionary>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listDictionaries(kind, enabled) }
        if (resp.code == 0 && resp.data != null) resp.data.items
        else throw Exception(resp.message ?: "加载字典失败")
    }

    suspend fun create(req: CreateDictionaryReq): Result<Dictionary> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.createDictionary(req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建字典失败")
    }

    suspend fun update(req: UpdateDictionaryReq): Result<Dictionary> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.updateDictionary(req.id, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "更新字典失败")
    }

    suspend fun delete(id: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteDictionary(id) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除字典失败")
    }
}
