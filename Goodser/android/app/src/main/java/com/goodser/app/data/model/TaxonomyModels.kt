package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class ItemsResp<T>(
    @SerializedName("items") val items: List<T> = emptyList()
)

data class SeriesSummary(
    @SerializedName("series_id") val seriesId: String = "",
    @SerializedName("series_name") val seriesName: String = "",
    @SerializedName("product_count") val productCount: Int = 0,
    @SerializedName("total_quantity") val totalQuantity: Int = 0,
    @SerializedName("available") val available: Int = 0
)

data class ComboItem(
    @SerializedName("item_type") val itemType: String = "",
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("product_name") val productName: String? = null,
    @SerializedName("product_code") val productCode: String? = null,
    @SerializedName("bundle_id") val bundleId: String? = null,
    @SerializedName("bundle_name") val bundleName: String? = null,
    @SerializedName("quantity") val quantity: Int = 0,
    @SerializedName("available") val available: Int = 0,
    @SerializedName("image_url") val imageUrl: String? = null
)

data class Combo(
    @SerializedName("_id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("code") val code: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("price") val price: Double = 0.0,
    @SerializedName("status") val status: String = "",
    @SerializedName("items") val items: List<ComboItem> = emptyList(),
    @SerializedName("availability") val availability: Int = 0,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class BundleProduct(
    @SerializedName("product_id") val productId: String = "",
    @SerializedName("product_name") val productName: String = "",
    @SerializedName("product_code") val productCode: String = "",
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("default_quantity") val defaultQuantity: Int = 1,
    @SerializedName("expected_price") val expectedPrice: Double = 0.0,
    @SerializedName("available") val available: Int = 0
)

data class Bundle(
    @SerializedName("_id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("code") val code: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("status") val status: String = "",
    @SerializedName("main_filter") val mainFilter: BundleMainFilter? = null,
    @SerializedName("pool_id") val poolId: String? = null,
    @SerializedName("pool") val pool: BundlePool? = null,
    @SerializedName("main_products") val mainProducts: List<BundleProduct> = emptyList(),
    @SerializedName("sub_products") val subProducts: List<BundleProduct> = emptyList(),
    @SerializedName("availability") val availability: Int = 0,
    @SerializedName("min_main_quantity") val minMainQuantity: Int = 0,
    @SerializedName("min_sub_quantity") val minSubQuantity: Int = 0,
    @SerializedName("max_sub_quantity") val maxSubQuantity: Int = 0,
    @SerializedName("price_mode") val priceMode: String = "",
    @SerializedName("fixed_price") val fixedPrice: Double = 0.0,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class Catalog(
    @SerializedName("_id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("remark") val remark: String = "",
    @SerializedName("cover_url") val coverUrl: String = "",
    @SerializedName("status") val status: String = "",
    @SerializedName("image_count") val imageCount: Int = 0,
    @SerializedName("item_count") val itemCount: Int = 0,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class CatalogImage(
    @SerializedName("_id") val id: String = "",
    @SerializedName("catalog_id") val catalogId: String = "",
    @SerializedName("image_url") val imageUrl: String = "",
    @SerializedName("width") val width: Int = 0,
    @SerializedName("height") val height: Int = 0,
    @SerializedName("crop_status") val cropStatus: String = "",
    @SerializedName("crop_error") val cropError: String = "",
    @SerializedName("created_at") val createdAt: String = ""
)

data class CatalogItem(
    @SerializedName("_id") val id: String = "",
    @SerializedName("catalog_id") val catalogId: String = "",
    @SerializedName("image_id") val imageId: String = "",
    @SerializedName("product_id") val productId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("remark") val remark: String = "",
    @SerializedName("image_url") val imageUrl: String = "",
    @SerializedName("thumb_url") val thumbUrl: String = "",
    @SerializedName("sort_order") val sortOrder: Int = 0,
    @SerializedName("status") val status: String = "",
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class CatalogDetail(
    @SerializedName("_id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("remark") val remark: String = "",
    @SerializedName("cover_url") val coverUrl: String = "",
    @SerializedName("status") val status: String = "",
    @SerializedName("image_count") val imageCount: Int = 0,
    @SerializedName("item_count") val itemCount: Int = 0,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = "",
    @SerializedName("images") val images: List<CatalogImage> = emptyList(),
    @SerializedName("items") val items: List<CatalogItem> = emptyList()
)

data class CreateCatalogReq(
    @SerializedName("inventory_id") val inventoryId: String,
    @SerializedName("title") val title: String,
    @SerializedName("remark") val remark: String = ""
)

data class UpdateCatalogReq(
    @SerializedName("title") val title: String? = null,
    @SerializedName("remark") val remark: String? = null,
    @SerializedName("status") val status: String? = null
)

data class CreateCatalogItemReq(
    @SerializedName("image_id") val imageId: String = "",
    @SerializedName("product_id") val productId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("remark") val remark: String = "",
    @SerializedName("image_url") val imageUrl: String,
    @SerializedName("thumb_url") val thumbUrl: String = "",
    @SerializedName("sort_order") val sortOrder: Int = 0
)

data class UpdateCatalogItemReq(
    @SerializedName("product_id") val productId: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("remark") val remark: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("thumb_url") val thumbUrl: String? = null,
    @SerializedName("sort_order") val sortOrder: Int? = null,
    @SerializedName("status") val status: String? = null
)

data class SegmentResult(
    @SerializedName("items") val items: List<CatalogItem> = emptyList()
)

data class StatsStock(
    @SerializedName("total_products") val totalProducts: Int = 0,
    @SerializedName("available") val available: Int = 0,
    @SerializedName("reserved") val reserved: Int = 0,
    @SerializedName("total") val total: Int = 0,
    @SerializedName("stock_value") val stockValue: Double = 0.0,
    @SerializedName("out_of_stock") val outOfStock: Int = 0
)

data class StatsOrderCounts(
    @SerializedName("pending_outbound") val pendingOutbound: Int = 0,
    @SerializedName("confirmed_outbound") val confirmedOutbound: Int = 0,
    @SerializedName("cancelled_outbound") val cancelledOutbound: Int = 0,
    @SerializedName("pending_reserves") val pendingReserves: Int = 0,
    @SerializedName("pending_returns") val pendingReturns: Int = 0,
    @SerializedName("confirmed_returns") val confirmedReturns: Int = 0
)

data class StatsSeriesRow(
    @SerializedName("series_name") val seriesName: String = "",
    @SerializedName("product_count") val productCount: Int = 0,
    @SerializedName("available") val available: Int = 0,
    @SerializedName("reserved") val reserved: Int = 0,
    @SerializedName("total") val total: Int = 0,
    @SerializedName("stock_value") val stockValue: Double = 0.0
)

data class StatsOverview(
    @SerializedName("inventory_name") val inventoryName: String = "",
    @SerializedName("days") val days: Int = 0,
    @SerializedName("stock") val stock: StatsStock = StatsStock(),
    @SerializedName("orders") val orders: StatsOrderCounts = StatsOrderCounts(),
    @SerializedName("series") val series: List<StatsSeriesRow> = emptyList()
)
