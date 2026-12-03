package com.goodser.app.data.repository

import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.model.Bundle
import com.goodser.app.data.model.Catalog
import com.goodser.app.data.model.CatalogDetail
import com.goodser.app.data.model.Combo
import com.goodser.app.data.model.PaginatedResp
import com.goodser.app.data.model.Product
import com.goodser.app.data.model.QueryProductsReq
import com.goodser.app.data.model.SeriesSummary
import com.goodser.app.data.model.StatsOverview

open class TaxonomyRepository {
    open suspend fun series(inventoryId: String): Result<List<SeriesSummary>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listSeries(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data.items
        else throw Exception(resp.message ?: "加载系列视图失败")
    }

    open suspend fun combos(inventoryId: String): Result<List<Combo>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listCombos(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data.items
        else throw Exception(resp.message ?: "加载组合包失败")
    }

    open suspend fun bundles(inventoryId: String): Result<List<Bundle>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listBundles(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data.items
        else throw Exception(resp.message ?: "加载捆失败")
    }

    open suspend fun catalogs(inventoryId: String): Result<List<Catalog>> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.listCatalogs(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data.items
        else throw Exception(resp.message ?: "加载电子图鉴失败")
    }

    open suspend fun catalogDetail(catalogId: String): Result<CatalogDetail> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getCatalog(catalogId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载图鉴详情失败")
    }

    open suspend fun seriesProducts(
        inventoryId: String,
        seriesId: String,
        page: Int,
        pageSize: Int = 50
    ): Result<PaginatedResp<Product>> = runCatching {
        val resp = RetrofitClient.callWithFailover {
            it.queryProducts(
                QueryProductsReq(
                    inventoryId = inventoryId,
                    seriesId = seriesId,
                    page = page,
                    pageSize = pageSize
                )
            )
        }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载系列商品失败")
    }

    open suspend fun stats(inventoryId: String): Result<StatsOverview> = runCatching {
        val resp = RetrofitClient.callWithFailover { it.getInventoryStats(inventoryId) }
        if (resp.code == 0 && resp.data != null) resp.data
        else throw Exception(resp.message ?: "加载统计失败")
    }
}
