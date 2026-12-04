package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.ExportJob
import com.goodser.app.data.model.ExportPreview
import com.goodser.app.data.model.ExportRequest

open class ExportRepository {
    open suspend fun preview(inventoryId: String, req: ExportRequest): Result<ExportPreview> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.previewExport(inventoryId, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "导出预览失败")
    }

    open suspend fun create(inventoryId: String, req: ExportRequest): Result<ExportJob> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.createExport(inventoryId, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建导出任务失败")
    }

    open suspend fun get(jobId: String): Result<ExportJob> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getExport(jobId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "查询导出任务失败")
    }

    open suspend fun history(inventoryId: String, limit: Int = 50): Result<List<ExportJob>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listExports(inventoryId, limit) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载导出历史失败")
    }
}
