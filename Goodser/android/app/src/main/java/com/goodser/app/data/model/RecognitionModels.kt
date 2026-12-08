package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class RecognitionBox(
    @SerializedName("x") val x: Int = 0,
    @SerializedName("y") val y: Int = 0,
    @SerializedName("w") val w: Int = 0,
    @SerializedName("h") val h: Int = 0,
    @SerializedName("score") val score: Double = 0.0
)

data class RecognitionCandidate(
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("source_type") val sourceType: String? = null,
    @SerializedName("source_id") val sourceId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("code") val code: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("score") val score: Double = 0.0
) {
    val displayName: String get() = name ?: code ?: productId?.take(8) ?: "未知商品"
}

data class RecognitionItem(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("job_id") val jobId: String? = null,
    @SerializedName("box") val box: RecognitionBox? = null,
    @SerializedName("crop_url") val cropUrl: String? = null,
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("catalog_item_id") val catalogItemId: String? = null,
    @SerializedName("quantity") val quantity: Int = 1,
    @SerializedName("confidence") val confidence: Double = 0.0,
    @SerializedName("matched_by") val matchedBy: String? = null,
    @SerializedName("alternatives") val alternatives: List<RecognitionCandidate>? = null,
    @SerializedName("confirmed") val confirmed: Boolean = false
)

data class RecognitionGroup(
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("code") val code: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("quantity") val quantity: Int = 1,
    @SerializedName("score") val score: Double = 0.0,
    @SerializedName("item_ids") val itemIds: List<Long>? = null
) {
    val displayName: String get() = name ?: code ?: productId?.take(8) ?: "未匹配"
}

data class RecognitionResult(
    @SerializedName("items") val items: List<RecognitionItem>? = null,
    @SerializedName("groups") val groups: List<RecognitionGroup>? = null
)

data class RecognitionJob(
    @SerializedName("id") val id: String? = null,
    @SerializedName("_id") val idAlt: String? = null,
    @SerializedName("inventory_id") val inventoryId: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("mode") val mode: String = "multi",
    @SerializedName("status") val status: String = "pending",
    @SerializedName("result") val result: RecognitionResult? = null,
    @SerializedName("error") val error: String? = null,
    @SerializedName("items") val items: List<RecognitionItem>? = null,
    @SerializedName("groups") val groups: List<RecognitionGroup>? = null
) {
    val jobId: String get() = id ?: idAlt ?: ""
    val isRunning: Boolean get() = status == "pending" || status == "processing"
    val isFinished: Boolean get() = status == "succeeded" || status == "failed" || status == "applied"
}

/** 人工确认/修改单个识别项。 */
data class RecognitionConfirmReq(
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("quantity") val quantity: Int? = null,
    @SerializedName("confirmed") val confirmed: Boolean? = null
)

/** 提交复核结果，后端返回入库草稿（不直接改库存）。 */
data class RecognitionApplyReq(
    @SerializedName("items") val items: List<RecognitionApplyItem>
)

data class RecognitionApplyItem(
    @SerializedName("item_id") val itemId: Long,
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("quantity") val quantity: Int? = null,
    @SerializedName("confirmed") val confirmed: Boolean? = null
)

data class RecognitionCleanupResult(
    @SerializedName("deleted_objects") val deletedObjects: Int = 0,
    @SerializedName("deleted_jobs") val deletedJobs: Long = 0,
    @SerializedName("failed_objects") val failedObjects: Int = 0,
    @SerializedName("failed_paths") val failedPaths: List<String> = emptyList()
)

data class EmbeddingStats(
    @SerializedName("products") val products: Int = 0,
    @SerializedName("products_with_image") val productsWithImage: Int = 0,
    @SerializedName("embeddings") val embeddings: Int = 0,
    @SerializedName("models") val models: Map<String, Int> = emptyMap()
)

data class EmbeddingRebuildResult(
    @SerializedName("total") val total: Int = 0,
    @SerializedName("indexed") val indexed: Int = 0,
    @SerializedName("failed") val failed: Int = 0,
    @SerializedName("model") val model: String? = null,
    @SerializedName("dim") val dim: Int = 0
)
