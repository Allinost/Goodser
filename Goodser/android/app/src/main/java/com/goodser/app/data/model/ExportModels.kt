package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class ExportItemReq(
    @SerializedName("type") val type: String = "product",
    @SerializedName("id") val id: String,
    @SerializedName("quantity") val quantity: Int = 1
)

data class ExportRequest(
    @SerializedName("items") val items: List<ExportItemReq>,
    @SerializedName("columns") val columns: Int = 4,
    @SerializedName("width") val width: Int = 2048,
    @SerializedName("background") val background: String = "white",
    @SerializedName("text_color") val textColor: String = "auto",
    @SerializedName("format") val format: String = "png",
    @SerializedName("show_name") val showName: Boolean = true,
    @SerializedName("show_price") val showPrice: Boolean = true,
    @SerializedName("show_quantity") val showQuantity: Boolean = true,
    @SerializedName("price_display") val priceDisplay: String = "total",
    @SerializedName("title") val title: String = ""
)

data class ExportComponent(
    @SerializedName("name") val name: String? = null,
    @SerializedName("quantity") val quantity: Int = 1,
    @SerializedName("amount") val amount: Double = 0.0
)

data class ExportLine(
    @SerializedName("type") val type: String = "product",
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("quantity") val quantity: Int = 1,
    @SerializedName("unit_price") val unitPrice: Double = 0.0,
    @SerializedName("amount") val amount: Double = 0.0,
    @SerializedName("price_mode") val priceMode: String = "",
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("components") val components: List<ExportComponent>? = null
)

data class ExportPreview(
    @SerializedName("lines") val lines: List<ExportLine>? = null,
    @SerializedName("total_amount") val totalAmount: Double = 0.0,
    @SerializedName("total_quantity") val totalQuantity: Int = 0,
    @SerializedName("columns") val columns: Int = 4,
    @SerializedName("width") val width: Int = 2048,
    @SerializedName("background") val background: String = "white",
    @SerializedName("format") val format: String = "png"
)

data class ExportJob(
    @SerializedName("id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("status") val status: String = "pending",
    @SerializedName("request") val request: ExportRequest? = null,
    @SerializedName("result_url") val resultUrl: String? = null,
    @SerializedName("error") val error: String? = null,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("finished_at") val finishedAt: String? = null,
    @SerializedName("expires_at") val expiresAt: String? = null
) {
    val isRunning: Boolean get() = status == "pending" || status == "processing"
    val isFinished: Boolean get() = status == "succeeded" || status == "failed"
    val itemCount: Int get() = request?.items?.size ?: 0
}

data class ExportTemplateConfig(
    @SerializedName("columns") val columns: Int = 4,
    @SerializedName("width") val width: Int = 2048,
    @SerializedName("background") val background: String = "white",
    @SerializedName("text_color") val textColor: String = "auto",
    @SerializedName("format") val format: String = "png",
    @SerializedName("show_name") val showName: Boolean = true,
    @SerializedName("show_price") val showPrice: Boolean = true,
    @SerializedName("show_quantity") val showQuantity: Boolean = true,
    @SerializedName("price_display") val priceDisplay: String = "total",
    @SerializedName("title") val title: String = ""
)

data class ExportTemplate(
    @SerializedName("id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String? = null,
    @SerializedName("name") val name: String = "",
    @SerializedName("config") val config: ExportTemplateConfig? = null,
    @SerializedName("is_default") val isDefault: Boolean = false,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class ExportTemplateReq(
    @SerializedName("inventory_id") val inventoryId: String,
    @SerializedName("name") val name: String,
    @SerializedName("config") val config: ExportTemplateConfig,
    @SerializedName("is_default") val isDefault: Boolean = false
)
