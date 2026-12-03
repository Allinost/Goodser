package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.QueryProductsReq

/**
 * 收集当前数据库中所有仍被引用的图片 URL，用于分析图片无用缓存。
 */
class ImageCacheRepository {

    suspend fun collectValidImageUrls(): Result<Set<String>> = runCatching {
        val urls = mutableSetOf<String>()
        val inventoryResp = RetrofitClient.callWithFailover { it.loadInventories() }
        if (inventoryResp.code != 0) throw Exception(inventoryResp.message ?: "加载库存目录失败")
        val inventories = inventoryResp.data ?: emptyList()

        for (inventory in inventories) {
            var page = 1
            while (page <= 50) {
                val resp = RetrofitClient.callWithFailover {
                    it.queryProducts(
                        QueryProductsReq(
                            inventoryId = inventory.id,
                            page = page,
                            pageSize = 100
                        )
                    )
                }
                if (resp.code != 0) throw Exception(resp.message ?: "加载商品图片失败")
                val data = resp.data ?: break
                data.items.forEach { product ->
                    product.imageUrl?.takeIf { url -> url.isNotBlank() }?.let(urls::add)
                    product.images?.forEach { url -> if (url.isNotBlank()) urls.add(url) }
                }
                if (!data.hasMore) break
                page++
            }

            val catalogResp = RetrofitClient.callWithFailover { it.listCatalogs(inventory.id) }
            if (catalogResp.code != 0) throw Exception(catalogResp.message ?: "加载图鉴失败")
            val catalogs = catalogResp.data?.items ?: emptyList()
            for (catalog in catalogs) {
                val detailResp = RetrofitClient.callWithFailover { it.getCatalog(catalog.id) }
                if (detailResp.code != 0) throw Exception(detailResp.message ?: "加载图鉴详情失败")
                val detail = detailResp.data ?: throw Exception("图鉴详情为空")
                if (detail.coverUrl.isNotBlank()) urls.add(detail.coverUrl)
                detail.images.forEach { image ->
                    if (image.imageUrl.isNotBlank()) urls.add(image.imageUrl)
                }
                detail.items.forEach { item ->
                    if (item.imageUrl.isNotBlank()) urls.add(item.imageUrl)
                    if (item.thumbUrl.isNotBlank()) urls.add(item.thumbUrl)
                }
            }

            val comboResp = RetrofitClient.callWithFailover { it.listCombos(inventory.id) }
            if (comboResp.code != 0) throw Exception(comboResp.message ?: "加载组合包失败")
            comboResp.data?.items?.forEach { combo ->
                combo.imageUrl?.takeIf { url -> url.isNotBlank() }?.let(urls::add)
            }

            val bundleResp = RetrofitClient.callWithFailover { it.listBundles(inventory.id) }
            if (bundleResp.code != 0) throw Exception(bundleResp.message ?: "加载捆失败")
            bundleResp.data?.items?.forEach { bundle ->
                (bundle.mainProducts + bundle.subProducts).forEach { product ->
                    product.imageUrl?.takeIf { url -> url.isNotBlank() }?.let(urls::add)
                }
            }
        }
        urls
    }
}
