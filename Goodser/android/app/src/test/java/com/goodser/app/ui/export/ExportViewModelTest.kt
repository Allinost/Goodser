package com.goodser.app.ui.export

import com.goodser.app.MainDispatcherRule
import com.goodser.app.data.model.ExportJob
import com.goodser.app.data.model.ExportPreview
import com.goodser.app.data.model.ExportRequest
import com.goodser.app.data.model.ExportTemplate
import com.goodser.app.data.model.ExportTemplateConfig
import com.goodser.app.data.model.PaginatedResp
import com.goodser.app.data.model.Product
import com.goodser.app.data.repository.ExportRepository
import com.goodser.app.data.repository.ProductRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `load fills rows and selection defaults`() = runTest(main.dispatcher) {
        val viewModel = ExportViewModel(FakeExportRepository(), FakeProductRepository(products()))

        viewModel.load("inv-1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.loading)
        assertEquals(3, state.rows.size)
        assertFalse(state.rows[0].selected)
        assertEquals(0, state.selectedCount)
        assertFalse(state.canSubmit)
    }

    @Test
    fun `load fetches every product page`() = runTest(main.dispatcher) {
        val paged = object : ProductRepository() {
            override suspend fun loadProducts(
                inventoryId: String,
                page: Int,
                pageSize: Int,
            ): Result<PaginatedResp<Product>> {
                val all = products()
                val items = when (page) {
                    1 -> all.take(2)
                    2 -> all.drop(2)
                    else -> emptyList()
                }
                return Result.success(
                    PaginatedResp(items = items, hasMore = page == 1, total = all.size)
                )
            }
        }
        val viewModel = ExportViewModel(FakeExportRepository(), paged)

        viewModel.load("inv-1")
        advanceUntilIdle()

        assertEquals(3, viewModel.state.value.rows.size)
    }

    @Test
    fun `filters narrow visible rows`() = runTest(main.dispatcher) {
        val items = listOf(
            product("p1", "A").copy(seriesId = "s1", statusCode = "A"),
            product("p2", "B").copy(seriesId = "s2", statusCode = "A"),
            product("p3", "C").copy(seriesId = "s1", statusCode = "B")
        )
        val viewModel = ExportViewModel(FakeExportRepository(), FakeProductRepository(items))

        viewModel.load("inv-1")
        advanceUntilIdle()

        viewModel.setSeriesFilter("s1")
        assertEquals(2, viewModel.state.value.visibleRows.size)

        viewModel.setStatusCodeFilter("B")
        assertEquals(1, viewModel.state.value.visibleRows.size)
        assertEquals("p3", viewModel.state.value.visibleRows.first().product.id)

        viewModel.clearFilters()
        viewModel.setQuery("B")
        assertEquals(1, viewModel.state.value.visibleRows.size)
        assertEquals("p2", viewModel.state.value.visibleRows.first().product.id)
    }

    @Test
    fun `apply template updates style options`() = runTest(main.dispatcher) {
        val repo = FakeExportRepository().apply {
            templateList = listOf(
                ExportTemplate(
                    id = "t1",
                    name = "Test",
                    config = ExportTemplateConfig(
                        columns = 5,
                        width = 3072,
                        background = "black",
                        textColor = "light",
                        format = "jpeg",
                        showName = false,
                        title = "Hello"
                    )
                )
            )
        }
        val viewModel = ExportViewModel(repo, FakeProductRepository(products()))

        viewModel.load("inv-1")
        advanceUntilIdle()
        viewModel.applyTemplate("t1")

        val state = viewModel.state.value
        assertEquals(5, state.columns)
        assertEquals(3072, state.width)
        assertEquals("black", state.background)
        assertEquals("light", state.textColor)
        assertEquals("jpeg", state.format)
        assertFalse(state.showName)
        assertEquals("Hello", state.title)
        assertEquals("t1", state.selectedTemplateId)
    }

    @Test
    fun `toggle and quantity clamp`() = runTest(main.dispatcher) {
        val viewModel = ExportViewModel(FakeExportRepository(), FakeProductRepository(products()))

        viewModel.load("inv-1")
        advanceUntilIdle()

        viewModel.toggle("p1")
        viewModel.changeQuantity("p1", -3)
        assertEquals(1, viewModel.state.value.rows.first { it.product.id == "p1" }.quantity)

        viewModel.changeQuantity("p1", 2)
        assertEquals(3, viewModel.state.value.rows.first { it.product.id == "p1" }.quantity)
        assertEquals(1, viewModel.state.value.selectedCount)
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun `toggleAll selects and clears every row`() = runTest(main.dispatcher) {
        val viewModel = ExportViewModel(FakeExportRepository(), FakeProductRepository(products()))

        viewModel.load("inv-1")
        advanceUntilIdle()
        viewModel.toggleAll()
        assertEquals(3, viewModel.state.value.selectedCount)

        viewModel.toggleAll()
        assertEquals(0, viewModel.state.value.selectedCount)
    }

    @Test
    fun `submit builds request from options and selections`() = runTest(main.dispatcher) {
        val exportRepo = FakeExportRepository()
        val viewModel = ExportViewModel(exportRepo, FakeProductRepository(products()))

        viewModel.load("inv-1")
        advanceUntilIdle()
        viewModel.toggle("p1")
        viewModel.changeQuantity("p1", 2)
        viewModel.setColumns(3)
        viewModel.setBackground("black")
        viewModel.setFormat("jpeg")
        viewModel.setShowName(false)
        viewModel.setPriceDisplay("unit")

        viewModel.submit()
        advanceUntilIdle()

        val request = exportRepo.createRequest
        assertNotNull(request)
        assertEquals(1, request!!.items.size)
        assertEquals("p1", request.items[0].id)
        assertEquals(3, request.items[0].quantity)
        assertEquals(3, request.columns)
        assertEquals("black", request.background)
        assertEquals("jpeg", request.format)
        assertEquals(false, request.showName)
        assertEquals("unit", request.priceDisplay)

        val state = viewModel.state.value
        assertFalse(state.submitting)
        assertEquals("https://example.com/flatlay.png", state.resultUrl)
    }
}

private fun products(): List<Product> = listOf(
    product("p1", "雨夜/收款码"),
    product("p2", "雨夜-吴邪"),
    product("p3", "门里门外明信片"),
)

private fun product(id: String, name: String): Product = Product(
    id = id,
    inventoryId = "inv-1",
    code = "C-$id",
    mainZone = "A",
    subZone = "A",
    seqNumber = 1,
    quantity = 1,
    statusCode = "A",
    name = name,
)

private class FakeProductRepository(private val items: List<Product>) : ProductRepository() {
    override suspend fun loadProducts(
        inventoryId: String,
        page: Int,
        pageSize: Int,
    ): Result<PaginatedResp<Product>> = Result.success(
        PaginatedResp(items = items, hasMore = false, total = items.size),
    )
}

private class FakeExportRepository : ExportRepository() {
    var createRequest: ExportRequest? = null
    var templateList: List<ExportTemplate> = emptyList()

    override suspend fun templates(inventoryId: String): Result<List<ExportTemplate>> =
        Result.success(templateList)

    override suspend fun preview(inventoryId: String, req: ExportRequest): Result<ExportPreview> =
        Result.success(ExportPreview())

    override suspend fun create(inventoryId: String, req: ExportRequest): Result<ExportJob> {
        createRequest = req
        return Result.success(
            ExportJob(
                id = "e1",
                inventoryId = inventoryId,
                status = "succeeded",
                resultUrl = "https://example.com/flatlay.png",
            ),
        )
    }

    override suspend fun get(jobId: String): Result<ExportJob> = Result.success(
        ExportJob(id = jobId, status = "succeeded", resultUrl = "https://example.com/flatlay.png"),
    )
}
