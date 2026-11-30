package com.goodser.app.ui.scan

import com.goodser.app.MainDispatcherRule
import com.goodser.app.data.model.RecognitionApplyItem
import com.goodser.app.data.model.RecognitionApplyReq
import com.goodser.app.data.model.RecognitionCandidate
import com.goodser.app.data.model.RecognitionGroup
import com.goodser.app.data.model.RecognitionItem
import com.goodser.app.data.model.RecognitionJob
import com.goodser.app.data.repository.RecognitionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class RecognitionReviewViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `load maps items and keeps product candidates`() = runTest(main.dispatcher) {
        val repo = FakeRecognitionRepository(job())
        val viewModel = RecognitionReviewViewModel(repo)

        viewModel.load("rid")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.loading)
        assertEquals(2, state.rows.size)
        // catalog_item 候选没有 product_id，不能用于确认，应被过滤
        assertEquals(1, state.rows[0].candidates.size)
        assertEquals("p1", state.rows[0].candidates[0].productId)
        assertEquals("雨夜/收款码", state.rows[0].selectedName)
        assertEquals(0, state.confirmedKinds)
        assertFalse(state.canApply)
    }

    @Test
    fun `choose candidate confirms product`() = runTest(main.dispatcher) {
        val repo = FakeRecognitionRepository(job())
        val viewModel = RecognitionReviewViewModel(repo)

        viewModel.load("rid")
        advanceUntilIdle()
        viewModel.chooseCandidate(itemId = 1L, productId = "p2")
        advanceUntilIdle()

        assertEquals(1, repo.confirmCalls.size)
        val call = repo.confirmCalls.first()
        assertEquals(1L, call.itemId)
        assertEquals("p2", call.productId)
        assertEquals(true, call.confirmed)
        assertEquals(1, viewModel.state.value.confirmedKinds)
        assertTrue(viewModel.state.value.canApply)
    }

    @Test
    fun `quantity never goes below one`() = runTest(main.dispatcher) {
        val repo = FakeRecognitionRepository(job())
        val viewModel = RecognitionReviewViewModel(repo)

        viewModel.load("rid")
        advanceUntilIdle()
        viewModel.changeQuantity(1L, -5)
        advanceUntilIdle()

        assertTrue(repo.confirmCalls.isEmpty())
        assertEquals(1, viewModel.state.value.rows[0].item.quantity)
    }

    @Test
    fun `apply submits confirmed items and exposes draft`() = runTest(main.dispatcher) {
        val repo = FakeRecognitionRepository(job())
        val viewModel = RecognitionReviewViewModel(repo)

        viewModel.load("rid")
        advanceUntilIdle()
        viewModel.chooseCandidate(1L, "p1")
        advanceUntilIdle()
        viewModel.changeQuantity(1L, 1)
        advanceUntilIdle()

        viewModel.apply()
        advanceUntilIdle()

        val payload = repo.applyPayload
        assertNotNull(payload)
        val first = payload!!.items.first()
        assertEquals(1L, first.itemId)
        assertEquals("p1", first.productId)
        assertEquals(2, first.quantity)
        assertEquals(true, first.confirmed)

        val state = viewModel.state.value
        assertFalse(state.applying)
        assertEquals(1, state.appliedGroups?.size)
        assertEquals("雨夜/收款码", state.appliedGroups!!.first().name)
    }

    @Test
    fun `apply failure surfaces error and keeps state`() = runTest(main.dispatcher) {
        val repo = FakeRecognitionRepository(job()).apply {
            applyError = IllegalStateException("没有已确认的识别项")
        }
        val viewModel = RecognitionReviewViewModel(repo)

        viewModel.load("rid")
        advanceUntilIdle()
        viewModel.chooseCandidate(1L, "p1")
        advanceUntilIdle()
        viewModel.apply()
        advanceUntilIdle()

        assertEquals("没有已确认的识别项", viewModel.state.value.error)
        assertFalse(viewModel.state.value.applying)
        assertNull(viewModel.state.value.appliedGroups)
    }

    private fun job(): RecognitionJob = RecognitionJob(
        id = "rid",
        inventoryId = "inv-1",
        imageUrl = "https://example.com/scan.jpg",
        mode = "multi",
        status = "succeeded",
        items = listOf(
            RecognitionItem(
                id = 1L,
                productId = "p1",
                quantity = 1,
                confidence = 0.9,
                alternatives = listOf(
                    RecognitionCandidate(productId = "p1", name = "雨夜/收款码", score = 0.9),
                    RecognitionCandidate(sourceType = "catalog_item", sourceId = "c1", name = "图鉴", score = 0.4),
                ),
            ),
            RecognitionItem(
                id = 2L,
                productId = null,
                quantity = 1,
                confidence = 0.0,
                alternatives = emptyList(),
            ),
        ),
        groups = listOf(
            RecognitionGroup(productId = "p1", name = "雨夜/收款码", quantity = 1, score = 0.9, itemIds = listOf(1L)),
        ),
    )
}

private data class ConfirmCall(
    val itemId: Long,
    val productId: String?,
    val quantity: Int?,
    val confirmed: Boolean?,
)

private class FakeRecognitionRepository(initial: RecognitionJob) : RecognitionRepository() {
    var job: RecognitionJob = initial
    val confirmCalls = mutableListOf<ConfirmCall>()
    var applyPayload: RecognitionApplyReq? = null
    var applyError: Throwable? = null

    override suspend fun get(jobId: String): Result<RecognitionJob> = Result.success(job)

    override suspend fun confirm(
        jobId: String,
        itemId: Long,
        productId: String?,
        quantity: Int?,
        confirmed: Boolean?,
    ): Result<RecognitionJob> {
        confirmCalls += ConfirmCall(itemId, productId, quantity, confirmed)
        val updated = job.items.orEmpty().map { item ->
            if (item.id == itemId) {
                item.copy(
                    productId = productId ?: item.productId,
                    quantity = quantity ?: item.quantity,
                    confirmed = confirmed ?: item.confirmed,
                )
            } else {
                item
            }
        }
        job = job.copy(items = updated)
        return Result.success(job)
    }

    override suspend fun apply(jobId: String, items: List<RecognitionApplyItem>): Result<RecognitionJob> {
        applyPayload = RecognitionApplyReq(items)
        applyError?.let { return Result.failure(it) }
        job = job.copy(status = "applied")
        return Result.success(job)
    }

    override suspend fun create(inventoryId: String, file: File, mode: String): Result<RecognitionJob> =
        Result.success(job)
}
