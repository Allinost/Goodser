package com.goodser.app.ui.scan

import com.goodser.app.MainDispatcherRule
import com.goodser.app.data.model.RecognitionItem
import com.goodser.app.data.model.RecognitionJob
import com.goodser.app.data.repository.RecognitionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun `blank inventory is rejected before uploading`() = runTest(main.dispatcher) {
        val repo = FakeScanRepository()
        val viewModel = ScanViewModel(repo)

        viewModel.scan("", File("scan.jpg"))
        advanceUntilIdle()

        assertEquals("请先选择库存目录", viewModel.state.value.error)
        assertFalse(repo.createCalled)
    }

    @Test
    fun `successful scan exposes job`() = runTest(main.dispatcher) {
        val repo = FakeScanRepository()
        val viewModel = ScanViewModel(repo)

        viewModel.scan("inv-1", File("scan.jpg"))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNotNull(state.job)
        assertEquals("succeeded", state.job?.status)
        assertEquals(1, state.job?.items?.size)
        assertFalse(state.uploading)
        assertEquals("inv-1", repo.lastInventoryId)
        assertEquals("multi", repo.lastMode)
    }

    @Test
    fun `failed scan surfaces error`() = runTest(main.dispatcher) {
        val repo = FakeScanRepository().apply { createError = IllegalStateException("视觉服务不可用") }
        val viewModel = ScanViewModel(repo)

        viewModel.scan("inv-1", File("scan.jpg"))
        advanceUntilIdle()

        assertEquals("视觉服务不可用", viewModel.state.value.error)
        assertFalse(viewModel.state.value.uploading)
        assertTrue(viewModel.state.value.job == null)
    }
}

private class FakeScanRepository : RecognitionRepository() {
    var createCalled = false
    var lastInventoryId = ""
    var lastMode = ""
    var createError: Throwable? = null

    override suspend fun create(inventoryId: String, file: File, mode: String): Result<RecognitionJob> {
        createCalled = true
        lastInventoryId = inventoryId
        lastMode = mode
        createError?.let { return Result.failure(it) }
        return Result.success(
            RecognitionJob(
                id = "rid",
                inventoryId = inventoryId,
                imageUrl = "",
                mode = mode,
                status = "succeeded",
                items = listOf(RecognitionItem(id = 1L, productId = "p1", quantity = 1, confidence = 1.0)),
            ),
        )
    }
}
