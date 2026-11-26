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
    @SerializedName("catalog_item_id") val catalogItemId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("code") val code: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("score") val score: Double = 0.0
)

data class RecognitionItem(
    @SerializedName("id") val id: Long? = null,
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
    @SerializedName("item_indexes") val itemIndexes: List<Int>? = null
)

data class RecognitionResult(
    @SerializedName("items") val items: List<RecognitionItem>? = null,
    @SerializedName("groups") val groups: List<RecognitionGroup>? = null
)

data class RecognitionJob(
    @SerializedName("_id") val id: String? = null,
    @SerializedName("id") val idAlt: String? = null,
    @SerializedName("inventory_id") val inventoryId: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("mode") val mode: String = "multi",
    @SerializedName("status") val status: String = "pending",
    @SerializedName("result") val result: RecognitionResult? = null,
    @SerializedName("error") val error: String? = null
) {
    val jobId: String get() = id ?: idAlt ?: ""
}
