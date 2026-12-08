package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.ExportJob
import com.goodser.app.data.model.ExportPreview
import com.goodser.app.data.model.ExportRequest
import com.goodser.app.data.model.ExportTemplate
import com.goodser.app.data.model.ExportTemplateReq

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

    open suspend fun deleteHistory(jobId: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteExport(jobId) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除导出记录失败")
    }

    open suspend fun templates(inventoryId: String): Result<List<ExportTemplate>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listExportTemplates(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载导出模板失败")
    }

    open suspend fun createTemplate(req: ExportTemplateReq): Result<ExportTemplate> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.createExportTemplate(req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "保存导出模板失败")
    }

    open suspend fun updateTemplate(id: String, req: ExportTemplateReq): Result<ExportTemplate> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.updateExportTemplate(id, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "更新导出模板失败")
    }

    open suspend fun deleteTemplate(id: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteExportTemplate(id) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除导出模板失败")
    }
}
