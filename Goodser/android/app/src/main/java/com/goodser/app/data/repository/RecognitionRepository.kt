package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.RecognitionJob
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class RecognitionRepository {
    suspend fun create(inventoryId: String, file: File): Result<RecognitionJob> = runCatching {
        val part = MultipartBody.Part.createFormData(
            "image",
            file.name,
            file.readBytes().toRequestBody("image/jpeg".toMediaTypeOrNull())
        )
        val mode = "multi".toRequestBody("text/plain".toMediaTypeOrNull())
        val resp = RetrofitClient.callWithFailover { it.createRecognition(inventoryId, part, mode) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建识别任务失败")
    }

    suspend fun get(jobId: String): Result<RecognitionJob> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getRecognition(jobId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "查询识别结果失败")
    }
}
