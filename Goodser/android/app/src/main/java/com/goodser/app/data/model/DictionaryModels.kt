package com.goodser.app.data.model

import com.google.gson.annotations.SerializedName

data class Dictionary(
    @SerializedName("_id") val id: String = "",
    @SerializedName("kind") val kind: String = "",
    @SerializedName("code") val code: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("parent_id") val parentId: String? = null,
    @SerializedName("sort_order") val sortOrder: Int = 0,
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("created_at") val createdAt: String = "",
    @SerializedName("updated_at") val updatedAt: String = ""
)

data class CreateDictionaryReq(
    @SerializedName("kind") val kind: String,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("parent_id") val parentId: String? = null,
    @SerializedName("sort_order") val sortOrder: Int = 0,
    @SerializedName("enabled") val enabled: Boolean = true
)

data class UpdateDictionaryReq(
    @SerializedName("id") val id: String,
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("parent_id") val parentId: String? = null,
    @SerializedName("sort_order") val sortOrder: Int? = null,
    @SerializedName("enabled") val enabled: Boolean? = null
)

val DICTIONARY_KINDS = listOf(
    "series" to "系列",
    "character" to "角色",
    "set_type" to "套装类型",
    "product_type" to "商品类型"
)

fun dictionaryKindLabel(kind: String): String =
    DICTIONARY_KINDS.firstOrNull { it.first == kind }?.second ?: kind
