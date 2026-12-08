package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.RecognitionApplyItem
import com.goodser.app.data.model.RecognitionApplyReq
import com.goodser.app.data.model.RecognitionCleanupResult
import com.goodser.app.data.model.RecognitionConfirmReq
import com.goodser.app.data.model.RecognitionJob
import com.goodser.app.data.model.EmbeddingRebuildResult
import com.goodser.app.data.model.EmbeddingStats
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

open class RecognitionRepository {
    open suspend fun create(inventoryId: String, file: File, mode: String = "multi"): Result<RecognitionJob> = runCatching {
        val part = MultipartBody.Part.createFormData(
            "image",
            file.name,
            file.readBytes().toRequestBody("image/jpeg".toMediaTypeOrNull())
        )
        val modeBody = mode.toRequestBody("text/plain".toMediaTypeOrNull())
        val resp = RetrofitClient.callWithFailover { it.createRecognition(inventoryId, part, modeBody) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建识别任务失败")
    }

    open suspend fun get(jobId: String): Result<RecognitionJob> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getRecognition(jobId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "查询识别结果失败")
    }

    open suspend fun confirm(
        jobId: String,
        itemId: Long,
        productId: String? = null,
        quantity: Int? = null,
        confirmed: Boolean? = null
    ): Result<RecognitionJob> = runCatching {
        val req = RecognitionConfirmReq(productId = productId, quantity = quantity, confirmed = confirmed)
        val resp = RetrofitClient.callWithFailover { it.confirmRecognitionItem(jobId, itemId, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "更新识别项失败")
    }

    open suspend fun apply(jobId: String, items: List<RecognitionApplyItem>): Result<RecognitionJob> = runCatching {
        val resp = RetrofitClient.callWithFailover {
            it.applyRecognition(jobId, RecognitionApplyReq(items = items))
        }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "提交识别结果失败")
    }

    open suspend fun purgeHistory(): Result<RecognitionCleanupResult> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.purgeRecognitionHistory() }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "清空识别历史失败")
    }

    open suspend fun embeddingStats(inventoryId: String): Result<EmbeddingStats> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.embeddingStats(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载向量统计失败")
    }

    open suspend fun rebuildEmbeddings(inventoryId: String): Result<EmbeddingRebuildResult> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.rebuildEmbeddings(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "重建向量索引失败")
    }
}
