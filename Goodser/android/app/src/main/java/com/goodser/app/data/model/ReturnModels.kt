package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class ReturnItem(
    @SerializedName("product_id") val productId: String = "",
    @SerializedName("product_name") val productName: String = "",
    @SerializedName("product_code") val productCode: String = "",
    @SerializedName("quantity") val quantity: Int = 0,
    @SerializedName("restock") val restock: Boolean? = null,
    @SerializedName("image_url") val imageUrl: String? = null
)

data class ReturnOrder(
    @SerializedName("_id") val id: String = "",
    @SerializedName("inventory_id") val inventoryId: String = "",
    @SerializedName("outbound_order_id") val outboundOrderId: String = "",
    @SerializedName("order_no") val orderNo: String = "",
    @SerializedName("status") val status: String = "",
    @SerializedName("reason") val reason: String = "",
    @SerializedName("remark") val remark: String? = null,
    @SerializedName("items") val items: List<ReturnItem>? = null,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = "",
    @SerializedName("confirmed_at") val confirmedAt: String? = null,
    @SerializedName("cancelled_at") val cancelledAt: String? = null
) {
    val totalQuantity: Int get() = items?.sumOf { it.quantity } ?: 0
}

data class CreateReturnReq(
    @SerializedName("outbound_order_id") val outboundOrderId: String,
    @SerializedName("reason") val reason: String = "return_refund",
    @SerializedName("remark") val remark: String? = null,
    @SerializedName("items") val items: List<ReturnItem>
)

val RETURN_REASONS = listOf(
    "refund_only" to "仅退款",
    "return_refund" to "退货退款",
    "shipping_damage" to "运输损坏",
    "other" to "其他"
)

fun returnReasonLabel(value: String): String =
    RETURN_REASONS.firstOrNull { it.first == value }?.second ?: value

fun returnStatusLabel(value: String): String = when (value) {
    "pending" -> "待处理"
    "confirmed" -> "已确认"
    "cancelled" -> "已取消"
    else -> value
}
