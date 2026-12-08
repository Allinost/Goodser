package com.goodser.app.data.api

import com.goodser.app.data.model.*
import com.goodser.app.data.model.GoodserTag
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface GoodserApi {
    // Inventories
    @POST("zzz-goodser/legacy/loadInventories")
    suspend fun loadInventories(): ApiResponse<List<Inventory>>

    @POST("zzz-goodser/legacy/createInventory")
    suspend fun createInventory(@Body req: CreateInventoryReq): ApiResponse<Inventory>

    @POST("zzz-goodser/legacy/updateInventory")
    suspend fun updateInventory(@Body req: UpdateInventoryReq): ApiResponse<Inventory>

    @POST("zzz-goodser/legacy/deleteInventory")
    suspend fun deleteInventory(@Body req: IdReq): ApiResponse<Any>

    // Products
    @POST("zzz-goodser/legacy/loadProducts")
    suspend fun loadProducts(@Body req: PaginatedReq): ApiResponse<PaginatedResp<Product>>

    @POST("zzz-goodser/legacy/queryProducts")
    suspend fun queryProducts(@Body req: QueryProductsReq): ApiResponse<PaginatedResp<Product>>

    @POST("zzz-goodser/legacy/createProduct")
    suspend fun createProduct(@Body req: CreateProductReq): ApiResponse<Product>

    @POST("zzz-goodser/legacy/updateProduct")
    suspend fun updateProductLegacy(@Body req: UpdateProductReq): ApiResponse<Product>

    @POST("zzz-goodser/legacy/deleteProduct")
    suspend fun deleteProduct(@Body req: IdReq): ApiResponse<Any>

    @POST("zzz-goodser/legacy/allocateSeq")
    suspend fun allocateSeq(@Body req: AllocateSeqReq): ApiResponse<AllocateSeqResp>

    // Inbound
    @POST("zzz-goodser/legacy/inboundSingle")
    suspend fun inboundSingle(@Body req: InboundSingleReq): ApiResponse<Product>

    @POST("zzz-goodser/legacy/inboundBatch")
    suspend fun inboundBatch(@Body req: InboundBatchReq): ApiResponse<InboundBatchResp>

    @POST("zzz-goodser/legacy/inboundSearchImport")
    suspend fun inboundSearchImport(@Body req: InboundSearchImportReq): ApiResponse<InboundSearchImportResp>

    @POST("zzz-goodser/legacy/loadInboundLogs")
    suspend fun loadInboundLogs(@Body req: PaginatedReq): ApiResponse<PaginatedResp<InboundLog>>

    @POST("zzz-goodser/legacy/createInboundLog")
    suspend fun createInboundLog(@Body req: CreateInboundLogReq): ApiResponse<InboundLog>

    @POST("zzz-goodser/legacy/updateInboundLog")
    suspend fun updateInboundLog(@Body req: UpdateInboundLogReq): ApiResponse<InboundLog>

    @POST("zzz-goodser/legacy/deleteInboundLog")
    suspend fun deleteInboundLog(@Body req: IdReq): ApiResponse<Any>

    // Outbound
    @POST("zzz-goodser/legacy/loadOutboundOrders")
    suspend fun loadOutboundOrders(@Body req: PaginatedReq): ApiResponse<PaginatedResp<OutboundOrder>>

    @POST("zzz-goodser/legacy/createOutbound")
    suspend fun createOutbound(@Body req: CreateOutboundReq): ApiResponse<OutboundOrder>

    @POST("zzz-goodser/legacy/confirmOutbound")
    suspend fun confirmOutbound(@Body req: IdReq): ApiResponse<OutboundOrder>

    @POST("zzz-goodser/legacy/cancelOutbound")
    suspend fun cancelOutbound(@Body req: IdReq): ApiResponse<OutboundOrder>

    @POST("zzz-goodser/legacy/cancelReserve")
    suspend fun cancelReserve(@Body req: IdReq): ApiResponse<OutboundOrder>

    @POST("zzz-goodser/legacy/reserveToOutbound")
    suspend fun reserveToOutbound(@Body req: ReserveToOutboundReq): ApiResponse<OutboundOrder>

    @POST("zzz-goodser/bundles/{bundleId}/preview")
    suspend fun previewBundle(
        @Path("bundleId") bundleId: String,
        @Body req: BundlePreviewReq
    ): ApiResponse<BundlePreviewResp>

    // Returns
    @GET("zzz-goodser/inventories/{inventoryId}/returns")
    suspend fun listReturns(
        @Path("inventoryId") inventoryId: String,
        @Query("outbound_order_id") outboundOrderId: String? = null
    ): ApiResponse<List<ReturnOrder>>

    @POST("zzz-goodser/inventories/{inventoryId}/outbound-orders/{outboundOrderId}/returns")
    suspend fun createReturn(
        @Path("inventoryId") inventoryId: String,
        @Path("outboundOrderId") outboundOrderId: String,
        @Body req: CreateReturnReq
    ): ApiResponse<ReturnOrder>

    @POST("zzz-goodser/inventories/{inventoryId}/returns/{returnId}/confirm")
    suspend fun confirmReturn(
        @Path("inventoryId") inventoryId: String,
        @Path("returnId") returnId: String
    ): ApiResponse<ReturnOrder>

    @POST("zzz-goodser/inventories/{inventoryId}/returns/{returnId}/cancel")
    suspend fun cancelReturn(
        @Path("inventoryId") inventoryId: String,
        @Path("returnId") returnId: String
    ): ApiResponse<ReturnOrder>

    // Dictionaries
    @GET("zzz-goodser/settings/dictionaries")
    suspend fun listDictionaries(
        @Query("kind") kind: String? = null,
        @Query("enabled") enabled: Boolean? = null
    ): ApiResponse<ItemsResp<Dictionary>>

    @POST("zzz-goodser/settings/dictionaries")
    suspend fun createDictionary(@Body req: CreateDictionaryReq): ApiResponse<Dictionary>

    @PUT("zzz-goodser/settings/dictionaries/{id}")
    suspend fun updateDictionary(
        @Path("id") id: String,
        @Body req: UpdateDictionaryReq
    ): ApiResponse<Dictionary>

    @DELETE("zzz-goodser/settings/dictionaries/{id}")
    suspend fun deleteDictionary(@Path("id") id: String): ApiResponse<Any>

    // Tags
    @POST("zzz-goodser/legacy/loadTags")
    suspend fun loadTags(): ApiResponse<List<GoodserTag>>

    @POST("zzz-goodser/legacy/createTag")
    suspend fun createTag(@Body req: CreateTagReq): ApiResponse<GoodserTag>

    @POST("zzz-goodser/legacy/updateTag")
    suspend fun updateTagLegacy(@Body req: UpdateTagReq): ApiResponse<GoodserTag>

    @POST("zzz-goodser/legacy/deleteTag")
    suspend fun deleteTag(@Body req: IdReq): ApiResponse<Any>

    // Status Codes
    @POST("zzz-goodser/legacy/loadStatusCodes")
    suspend fun loadStatusCodes(): ApiResponse<List<StatusCode>>

    @POST("zzz-goodser/legacy/addStatusCode")
    suspend fun addStatusCode(@Body req: AddStatusCodeReq): ApiResponse<StatusCode>

    @POST("zzz-goodser/legacy/updateStatusCode")
    suspend fun updateStatusCode(@Body req: UpdateStatusCodeReq): ApiResponse<StatusCode>

    @POST("zzz-goodser/legacy/removeStatusCode")
    suspend fun removeStatusCode(@Body req: IdReq): ApiResponse<Any>

    // Image
    @Multipart
    @POST("zzz-goodser/legacy/uploadImage")
    suspend fun uploadImage(@Part image: MultipartBody.Part): ApiResponse<UploadImageResp>

    // Recognition
    @Multipart
    @POST("zzz-goodser/inventories/{inventoryId}/recognitions")
    suspend fun createRecognition(
        @Path("inventoryId") inventoryId: String,
        @Part image: MultipartBody.Part,
        @Part("mode") mode: okhttp3.RequestBody
    ): ApiResponse<RecognitionJob>

    @GET("zzz-goodser/recognitions/{jobId}")
    suspend fun getRecognition(@Path("jobId") jobId: String): ApiResponse<RecognitionJob>

    @POST("zzz-goodser/recognitions/{jobId}/items/{itemId}/confirm")
    suspend fun confirmRecognitionItem(
        @Path("jobId") jobId: String,
        @Path("itemId") itemId: Long,
        @Body req: RecognitionConfirmReq
    ): ApiResponse<RecognitionJob>

    @POST("zzz-goodser/recognitions/{jobId}/apply")
    suspend fun applyRecognition(
        @Path("jobId") jobId: String,
        @Body req: RecognitionApplyReq
    ): ApiResponse<RecognitionJob>

    // Sync
    @POST("zzz-goodser/syncAll")
    suspend fun syncAll(): ApiResponse<SyncAllResp>

    // Views / taxonomy
    @GET("zzz-goodser/inventories/{inventoryId}/series")
    suspend fun listSeries(@Path("inventoryId") inventoryId: String): ApiResponse<ItemsResp<SeriesSummary>>

    @GET("zzz-goodser/inventories/{inventoryId}/combos")
    suspend fun listCombos(@Path("inventoryId") inventoryId: String): ApiResponse<ItemsResp<Combo>>

    @GET("zzz-goodser/combos/{id}")
    suspend fun getCombo(@Path("id") id: String): ApiResponse<Combo>

    @POST("zzz-goodser/inventories/{inventoryId}/combos")
    suspend fun createCombo(
        @Path("inventoryId") inventoryId: String,
        @Body req: CreateComboReq
    ): ApiResponse<Combo>

    @PUT("zzz-goodser/combos/{id}")
    suspend fun updateCombo(
        @Path("id") id: String,
        @Body req: UpdateComboReq
    ): ApiResponse<Combo>

    @DELETE("zzz-goodser/combos/{id}")
    suspend fun deleteCombo(@Path("id") id: String): ApiResponse<Any>

    @GET("zzz-goodser/inventories/{inventoryId}/bundles")
    suspend fun listBundles(@Path("inventoryId") inventoryId: String): ApiResponse<ItemsResp<Bundle>>

    @GET("zzz-goodser/bundles/{id}")
    suspend fun getBundle(@Path("id") id: String): ApiResponse<Bundle>

    @POST("zzz-goodser/inventories/{inventoryId}/bundles")
    suspend fun createBundle(
        @Path("inventoryId") inventoryId: String,
        @Body req: CreateBundleReq
    ): ApiResponse<Bundle>

    @PUT("zzz-goodser/bundles/{id}")
    suspend fun updateBundle(
        @Path("id") id: String,
        @Body req: UpdateBundleReq
    ): ApiResponse<Bundle>

    @DELETE("zzz-goodser/bundles/{id}")
    suspend fun deleteBundle(@Path("id") id: String): ApiResponse<Any>

    // Bundle pools
    @GET("zzz-goodser/bundle-pools")
    suspend fun listBundlePools(
        @Query("inventory_id") inventoryId: String,
        @Query("status") status: String? = null
    ): ApiResponse<ItemsResp<BundlePool>>

    @GET("zzz-goodser/bundle-pools/{id}")
    suspend fun getBundlePool(@Path("id") id: String): ApiResponse<BundlePool>

    @POST("zzz-goodser/bundle-pools")
    suspend fun createBundlePool(@Body req: CreateBundlePoolReq): ApiResponse<BundlePool>

    @PUT("zzz-goodser/bundle-pools/{id}")
    suspend fun updateBundlePool(
        @Path("id") id: String,
        @Body req: UpdateBundlePoolReq
    ): ApiResponse<BundlePool>

    @DELETE("zzz-goodser/bundle-pools/{id}")
    suspend fun deleteBundlePool(@Path("id") id: String): ApiResponse<Any>

    @GET("zzz-goodser/inventories/{inventoryId}/stats")
    suspend fun getInventoryStats(@Path("inventoryId") inventoryId: String): ApiResponse<StatsOverview>

    @GET("goodser-catalog/catalogs")
    suspend fun listCatalogs(@Query("inventory_id") inventoryId: String): ApiResponse<ItemsResp<Catalog>>

    @GET("goodser-catalog/catalogs/{id}")
    suspend fun getCatalog(@Path("id") catalogId: String): ApiResponse<CatalogDetail>

    @POST("goodser-catalog/catalogs")
    suspend fun createCatalog(@Body req: CreateCatalogReq): ApiResponse<Catalog>

    @DELETE("goodser-catalog/catalogs/{id}")
    suspend fun deleteCatalog(@Path("id") catalogId: String): ApiResponse<Any>

    @Multipart
    @POST("goodser-catalog/catalogs/{id}/images")
    suspend fun uploadCatalogImage(
        @Path("id") catalogId: String,
        @Part image: MultipartBody.Part
    ): ApiResponse<CatalogImage>

    @POST("goodser-catalog/catalog-images/{id}/segment")
    suspend fun segmentCatalogImage(@Path("id") imageId: String): ApiResponse<SegmentResult>

    @POST("goodser-catalog/catalogs/{id}/items")
    suspend fun createCatalogItem(
        @Path("id") catalogId: String,
        @Body req: CreateCatalogItemReq
    ): ApiResponse<CatalogItem>

    @PUT("goodser-catalog/catalog-items/{id}")
    suspend fun updateCatalogItem(
        @Path("id") itemId: String,
        @Body req: UpdateCatalogItemReq
    ): ApiResponse<CatalogItem>

    @DELETE("goodser-catalog/catalog-items/{id}")
    suspend fun deleteCatalogItem(@Path("id") itemId: String): ApiResponse<Any>

    @DELETE("goodser-catalog/catalog-images/{id}")
    suspend fun deleteCatalogImage(@Path("id") imageId: String): ApiResponse<Any>

    // Export
    @POST("zzz-goodser/inventories/{inventoryId}/exports/preview")
    suspend fun previewExport(
        @Path("inventoryId") inventoryId: String,
        @Body req: ExportRequest
    ): ApiResponse<ExportPreview>

    @POST("zzz-goodser/inventories/{inventoryId}/exports")
    suspend fun createExport(
        @Path("inventoryId") inventoryId: String,
        @Body req: ExportRequest
    ): ApiResponse<ExportJob>

    @GET("zzz-goodser/exports/{eid}")
    suspend fun getExport(@Path("eid") jobId: String): ApiResponse<ExportJob>

    @GET("zzz-goodser/inventories/{inventoryId}/exports")
    suspend fun listExports(
        @Path("inventoryId") inventoryId: String,
        @Query("limit") limit: Int = 20
    ): ApiResponse<List<ExportJob>>

    @DELETE("zzz-goodser/exports/{eid}")
    suspend fun deleteExport(@Path("eid") jobId: String): ApiResponse<Any>

    @GET("zzz-goodser/export-templates")
    suspend fun listExportTemplates(
        @Query("inventory_id") inventoryId: String? = null
    ): ApiResponse<List<ExportTemplate>>

    @POST("zzz-goodser/export-templates")
    suspend fun createExportTemplate(@Body req: ExportTemplateReq): ApiResponse<ExportTemplate>

    @PUT("zzz-goodser/export-templates/{tid}")
    suspend fun updateExportTemplate(
        @Path("tid") templateId: String,
        @Body req: ExportTemplateReq
    ): ApiResponse<ExportTemplate>

    @DELETE("zzz-goodser/export-templates/{tid}")
    suspend fun deleteExportTemplate(@Path("tid") templateId: String): ApiResponse<Any>

    // Recognition / embeddings ops
    @DELETE("zzz-goodser/recognitions")
    suspend fun purgeRecognitionHistory(): ApiResponse<RecognitionCleanupResult>

    @GET("zzz-goodser/inventories/{inventoryId}/embeddings/stats")
    suspend fun embeddingStats(
        @Path("inventoryId") inventoryId: String
    ): ApiResponse<EmbeddingStats>

    @POST("zzz-goodser/inventories/{inventoryId}/embeddings/rebuild")
    suspend fun rebuildEmbeddings(
        @Path("inventoryId") inventoryId: String
    ): ApiResponse<EmbeddingRebuildResult>
}
