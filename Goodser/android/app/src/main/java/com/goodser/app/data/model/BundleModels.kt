package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class BundleSubItemReq(
    @SerializedName("product_id") val productId: String,
    @SerializedName("default_quantity") val defaultQuantity: Int = 1
)

data class BundleOrderSubItem(
    @SerializedName("product_id") val productId: String,
    @SerializedName("quantity") val quantity: Int
)

data class BundleOrderSelection(
    @SerializedName("bundle_id") val bundleId: String,
    @SerializedName("main_product_id") val mainProductId: String,
    @SerializedName("main_quantity") val mainQuantity: Int = 1,
    @SerializedName("quantity") val quantity: Int = 1,
    @SerializedName("sub_items") val subItems: List<BundleOrderSubItem> = emptyList()
)

data class ComboBundleSelection(
    @SerializedName("bundle_id") val bundleId: String,
    @SerializedName("main_product_id") val mainProductId: String,
    @SerializedName("main_quantity") val mainQuantity: Int = 1,
    @SerializedName("sub_items") val subItems: List<BundleOrderSubItem> = emptyList()
)

data class BundlePreviewReq(
    @SerializedName("main_product_id") val mainProductId: String,
    @SerializedName("main_quantity") val mainQuantity: Int = 1,
    @SerializedName("quantity") val quantity: Int = 1,
    @SerializedName("sub_items") val subItems: List<BundleOrderSubItem> = emptyList()
)

data class BundleSelectedSubItem(
    @SerializedName("product_id") val productId: String = "",
    @SerializedName("product_name") val productName: String = "",
    @SerializedName("product_code") val productCode: String = "",
    @SerializedName("quantity") val quantity: Int = 0,
    @SerializedName("unit_price") val unitPrice: Double = 0.0,
    @SerializedName("amount") val amount: Double = 0.0,
    @SerializedName("available") val available: Int = 0,
    @SerializedName("image_url") val imageUrl: String? = null
)

data class BundlePreviewResp(
    @SerializedName("bundle_id") val bundleId: String = "",
    @SerializedName("bundle_code") val bundleCode: String = "",
    @SerializedName("bundle_name") val bundleName: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("price_mode") val priceMode: String = "",
    @SerializedName("quantity") val quantity: Int = 0,
    @SerializedName("main_product") val mainProduct: BundleProduct? = null,
    @SerializedName("main_quantity") val mainQuantity: Int = 0,
    @SerializedName("main_amount") val mainAmount: Double = 0.0,
    @SerializedName("sub_items") val subItems: List<BundleSelectedSubItem> = emptyList(),
    @SerializedName("sub_quantity") val subQuantity: Int = 0,
    @SerializedName("sub_amount") val subAmount: Double = 0.0,
    @SerializedName("unit_price") val unitPrice: Double = 0.0,
    @SerializedName("total_price") val totalPrice: Double = 0.0,
    @SerializedName("items") val items: List<OrderItem> = emptyList()
)

data class BundleMainFilter(
    @SerializedName("series_id") val seriesId: String = "",
    @SerializedName("set_type_id") val setTypeId: String = "",
    @SerializedName("product_type_id") val productTypeId: String = "",
    @SerializedName("character_id") val characterId: String = "",
    @SerializedName("status_code") val statusCode: String = "",
    @SerializedName("keyword") val keyword: String = ""
)

data class BundlePoolItem(
    @SerializedName("product_id") val productId: String = "",
    @SerializedName("product_name") val productName: String = "",
    @SerializedName("product_code") val productCode: String = "",
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("default_quantity") val defaultQuantity: Int = 1,
    @SerializedName("expected_price") val expectedPrice: Double = 0.0,
    @SerializedName("available") val available: Int = 0,
    @SerializedName("reserved_quantity") val reservedQuantity: Int = 0,
    @SerializedName("total_quantity") val totalQuantity: Int = 0
)

data class BundlePool(
    @SerializedName("_id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("code") val code: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String = "",
    @SerializedName("min_item_count") val minItemCount: Int = 0,
    @SerializedName("min_amount") val minAmount: Double = 0.0,
    @SerializedName("items") val items: List<BundlePoolItem> = emptyList(),
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class BundlePoolItemReq(
    @SerializedName("product_id") val productId: String,
    @SerializedName("default_quantity") val defaultQuantity: Int = 1
)

data class CreateBundlePoolReq(
    @SerializedName("inventory_id") val inventoryId: String,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String = "active",
    @SerializedName("min_item_count") val minItemCount: Int = 1,
    @SerializedName("min_amount") val minAmount: Double = 0.0,
    @SerializedName("items") val items: List<BundlePoolItemReq>
)

data class UpdateBundlePoolReq(
    @SerializedName("id") val id: String,
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("min_item_count") val minItemCount: Int? = null,
    @SerializedName("min_amount") val minAmount: Double? = null,
    @SerializedName("items") val items: List<BundlePoolItemReq>? = null
)

data class CreateBundleReq(
    @SerializedName("inventory_id") val inventoryId: String,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String = "active",
    @SerializedName("main_product_ids") val mainProductIds: List<String>,
    @SerializedName("main_filter") val mainFilter: BundleMainFilter? = null,
    @SerializedName("pool_id") val poolId: String? = null,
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
    @SerializedName("main_filter") val mainFilter: BundleMainFilter? = null,
    @SerializedName("pool_id") val poolId: String? = null,
    @SerializedName("sub_products") val subProducts: List<BundleSubItemReq>? = null,
    @SerializedName("min_main_quantity") val minMainQuantity: Int? = null,
    @SerializedName("min_sub_quantity") val minSubQuantity: Int? = null,
    @SerializedName("max_sub_quantity") val maxSubQuantity: Int? = null,
    @SerializedName("price_mode") val priceMode: String? = null,
    @SerializedName("fixed_price") val fixedPrice: Double? = null
)
