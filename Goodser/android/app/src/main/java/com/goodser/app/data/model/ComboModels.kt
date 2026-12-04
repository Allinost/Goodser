package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class ComboItemReq(
    @SerializedName("item_type") val itemType: String,
    @SerializedName("product_id") val productId: String = "",
    @SerializedName("bundle_id") val bundleId: String = "",
    @SerializedName("quantity") val quantity: Int = 1
)

data class CreateComboReq(
    @SerializedName("inventory_id") val inventoryId: String,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("price") val price: Double = 0.0,
    @SerializedName("status") val status: String = "active",
    @SerializedName("items") val items: List<ComboItemReq>
)

data class UpdateComboReq(
    @SerializedName("id") val id: String,
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("price") val price: Double? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("items") val items: List<ComboItemReq>? = null
)
