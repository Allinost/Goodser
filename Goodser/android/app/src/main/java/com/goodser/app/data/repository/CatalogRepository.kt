package com.goodser.app.data.repository

import android.content.Context
import android.net.Uri
import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.Catalog
import com.goodser.app.data.model.CatalogImage
import com.goodser.app.data.model.CatalogItem
import com.goodser.app.data.model.CreateCatalogItemReq
import com.goodser.app.data.model.CreateCatalogReq
import com.goodser.app.data.model.SegmentResult
import com.goodser.app.data.model.UpdateCatalogItemReq
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class CatalogRepository {
    suspend fun create(inventoryId: String, title: String, remark: String): Result<Catalog> = runCatching {
        val resp = RetrofitClient.callWithFailover {
            it.createCatalog(CreateCatalogReq(inventoryId, title, remark))
        }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建图鉴失败")
    }

    suspend fun delete(catalogId: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteCatalog(catalogId) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除图鉴失败")
    }

    suspend fun uploadImage(context: Context, catalogId: String, uri: Uri): Result<CatalogImage> = runCatching {
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw Exception("无法读取图片")
        }
        val type = context.contentResolver.getType(uri) ?: "image/jpeg"
        val ext = when {
            type.contains("png") -> ".png"
            type.contains("webp") -> ".webp"
            else -> ".jpg"
        }
        val part = MultipartBody.Part.createFormData(
            "image",
            "catalog_${System.currentTimeMillis()}$ext",
            bytes.toRequestBody(type.toMediaTypeOrNull())
        )
        val resp = RetrofitClient.callWithFailover { it.uploadCatalogImage(catalogId, part) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "上传原图失败")
    }

    suspend fun segment(imageId: String): Result<SegmentResult> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.segmentCatalogImage(imageId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "自动切割失败")
    }

    suspend fun createItem(catalogId: String, req: CreateCatalogItemReq): Result<CatalogItem> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.createCatalogItem(catalogId, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "创建柄图失败")
    }

    suspend fun updateItem(itemId: String, req: UpdateCatalogItemReq): Result<CatalogItem> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.updateCatalogItem(itemId, req) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "更新柄图失败")
    }

    suspend fun deleteItem(itemId: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteCatalogItem(itemId) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除柄图失败")
    }

    suspend fun deleteImage(imageId: String): Result<Unit> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.deleteCatalogImage(imageId) }
        if (resp.code != 0) throw Exception(resp.message ?: "删除原图失败")
    }.recoverCatching { e ->
        if (e is retrofit2.HttpException && e.code() == 404) {
            throw Exception("后端暂未部署删除原图接口，请先更新服务端")
        }
        throw e
    }
}
