package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class BundleSubItemReq(
    @SerializedName("product_id") val productId: String,
    @SerializedName("default_quantity") val defaultQuantity: Int = 1
)

data class CreateBundleReq(
    @SerializedName("inventory_id") val inventoryId: String,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String = "active",
    @SerializedName("main_product_ids") val mainProductIds: List<String>,
    @SerializedName("sub_products") val subProducts: List<BundleSubItemReq>,
    @SerializedName("min_main_quantity") val minMainQuantity: Int = 1,
    @SerializedName("min_sub_quantity") val minSubQuantity: Int = 0,
    @SerializedName("max_sub_quantity") val maxSubQuantity: Int = 0,
    @SerializedName("price_mode") val priceMode: String = "fixed",
    @SerializedName("fixed_price") val fixedPrice: Double = 0.0
)

data class UpdateBundleReq(
    @SerializedName("id") val id: String,
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("main_product_ids") val mainProductIds: List<String>? = null,
    @SerializedName("sub_products") val subProducts: List<BundleSubItemReq>? = null,
    @SerializedName("min_main_quantity") val minMainQuantity: Int? = null,
    @SerializedName("min_sub_quantity") val minSubQuantity: Int? = null,
    @SerializedName("max_sub_quantity") val maxSubQuantity: Int? = null,
    @SerializedName("price_mode") val priceMode: String? = null,
    @SerializedName("fixed_price") val fixedPrice: Double? = null
)
