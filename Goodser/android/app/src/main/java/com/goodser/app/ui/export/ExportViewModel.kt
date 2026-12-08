package com.goodser.app.ui.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goodser.app.data.model.ExportItemReq
import com.goodser.app.data.model.ExportJob
import com.goodser.app.data.model.ExportPreview
import com.goodser.app.data.model.ExportRequest
import com.goodser.app.data.model.Product
import com.goodser.app.data.repository.ExportRepository
import com.goodser.app.data.repository.ProductRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ExportRow(
    val product: Product,
    val selected: Boolean = false,
    val quantity: Int = 1
)

data class ExportUiState(
    val inventoryId: String = "",
    val loading: Boolean = true,
    val rows: List<ExportRow> = emptyList(),
    val background: String = "white",
    val columns: Int = 4,
    val format: String = "png",
    val showName: Boolean = true,
    val showPrice: Boolean = true,
    val showQuantity: Boolean = true,
    val priceDisplay: String = "total",
    val previewing: Boolean = false,
    val preview: ExportPreview? = null,
    val submitting: Boolean = false,
    val jobStatus: String? = null,
    val resultUrl: String? = null,
    val error: String? = null,
    val query: String = "",
    val history: List<ExportJob> = emptyList(),
    val historyLoading: Boolean = false,
    val historyError: String? = null
) {
    val selectedRows: List<ExportRow> get() = rows.filter { it.selected }
    val selectedCount: Int get() = selectedRows.size
    val canSubmit: Boolean get() = selectedCount > 0 && !submitting
    val visibleRows: List<ExportRow>
        get() {
            val keyword = query.trim()
            if (keyword.isBlank()) return rows
            return rows.filter { row ->
                val product = row.product
                product.name.contains(keyword, ignoreCase = true) ||
                    product.code.contains(keyword, ignoreCase = true) ||
                    product.remark?.contains(keyword, ignoreCase = true) == true
            }
        }
    val visibleSelectedCount: Int get() = visibleRows.count { it.selected }
    val allVisibleSelected: Boolean get() = visibleRows.isNotEmpty() && visibleRows.all { it.selected }
}

class ExportViewModel @JvmOverloads constructor(
    private val exportRepo: ExportRepository = ExportRepository(),
    private val productRepo: ProductRepository = ProductRepository(),
) : ViewModel() {
    private val _state = MutableStateFlow(ExportUiState())
    val state: StateFlow<ExportUiState> = _state
    private var loadedInventory = ""

    fun load(inventoryId: String) {
        if (inventoryId.isBlank()) {
            _state.value = _state.value.copy(loading = false, error = "请先选择库存目录")
            return
        }
        if (inventoryId == loadedInventory && _state.value.rows.isNotEmpty()) return
        loadedInventory = inventoryId
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, inventoryId = inventoryId, error = null)
            loadAllProducts(inventoryId).fold(
                onSuccess = { products ->
                    _state.value = _state.value.copy(
                        loading = false,
                        rows = products.map { ExportRow(product = it) },
                        error = null
                    )
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(loading = false, error = err.message ?: "加载商品失败")
                }
            )
        }
    }

    /** 导出需要覆盖整个库存，按分页把所有商品取完。 */
    private suspend fun loadAllProducts(inventoryId: String): Result<List<Product>> = runCatching {
        val all = mutableListOf<Product>()
        var page = 1
        while (true) {
            val resp = productRepo.loadProducts(inventoryId, page, 100).getOrThrow()
            all += resp.items
            if (!resp.hasMore || resp.items.isEmpty()) break
            page++
            if (page > 100) break
        }
        all
    }

    fun toggle(productId: String) {
        _state.value = _state.value.copy(
            rows = _state.value.rows.map {
                if (it.product.id == productId) it.copy(selected = !it.selected) else it
            },
            preview = null
        )
    }

    fun setQuery(value: String) {
        _state.value = _state.value.copy(query = value)
    }

    fun toggleAll() {
        val current = _state.value
        val visible = current.visibleRows
        if (visible.isEmpty()) return
        val target = !current.allVisibleSelected
        val visibleIds = visible.map { it.product.id }.toSet()
        _state.value = current.copy(
            rows = current.rows.map {
                if (it.product.id in visibleIds) it.copy(selected = target) else it
            },
            preview = null
        )
    }

    fun changeQuantity(productId: String, delta: Int) {
        _state.value = _state.value.copy(
            rows = _state.value.rows.map { row ->
                if (row.product.id != productId) row
                else row.copy(quantity = (row.quantity + delta).coerceIn(1, 999))
            },
            preview = null
        )
    }

    fun setBackground(value: String) {
        _state.value = _state.value.copy(background = value, preview = null)
    }

    fun setColumns(value: Int) {
        _state.value = _state.value.copy(columns = value, preview = null)
    }

    fun setFormat(value: String) {
        _state.value = _state.value.copy(format = value, preview = null)
    }

    fun setShowName(value: Boolean) {
        _state.value = _state.value.copy(showName = value, preview = null)
    }

    fun setShowPrice(value: Boolean) {
        _state.value = _state.value.copy(showPrice = value, preview = null)
    }

    fun setShowQuantity(value: Boolean) {
        _state.value = _state.value.copy(showQuantity = value, preview = null)
    }

    fun setPriceDisplay(value: String) {
        _state.value = _state.value.copy(priceDisplay = value, preview = null)
    }

    private fun buildRequest(state: ExportUiState): ExportRequest = ExportRequest(
        items = state.selectedRows.map { ExportItemReq(id = it.product.id, quantity = it.quantity) },
        columns = state.columns,
        background = state.background,
        format = state.format,
        showName = state.showName,
        showPrice = state.showPrice,
        showQuantity = state.showQuantity,
        priceDisplay = state.priceDisplay
    )

    /** 预览由服务端计算价格，客户端只展示。 */
    fun preview() {
        val current = _state.value
        if (current.previewing || current.selectedCount == 0) return
        _state.value = current.copy(previewing = true, error = null)
        viewModelScope.launch {
            exportRepo.preview(current.inventoryId, buildRequest(current)).fold(
                onSuccess = { result ->
                    _state.value = _state.value.copy(previewing = false, preview = result)
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(previewing = false, error = err.message ?: "导出预览失败")
                }
            )
        }
    }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit || current.inventoryId.isBlank()) return
        _state.value = current.copy(
            submitting = true,
            error = null,
            resultUrl = null,
            jobStatus = null
        )
        viewModelScope.launch {
            exportRepo.create(current.inventoryId, buildRequest(current)).fold(
                onSuccess = { job -> poll(job) },
                onFailure = { err ->
                    _state.value = _state.value.copy(submitting = false, error = err.message ?: "创建导出任务失败")
                }
            )
        }
    }

    private suspend fun poll(initial: ExportJob) {
        var job = initial
        _state.value = _state.value.copy(jobStatus = job.status)
        for (i in 0 until 60) {
            if (job.isFinished) break
            delay(1000)
            exportRepo.get(job.id).onSuccess { job = it }
            _state.value = _state.value.copy(jobStatus = job.status)
        }
        _state.value = _state.value.copy(
            submitting = false,
            jobStatus = job.status,
            resultUrl = job.resultUrl,
            error = if (job.status == "failed") job.error ?: "导出失败" else if (!job.isFinished) "导出超时，请稍后在导出历史中查看" else null
        )
    }

    fun loadHistory() {
        val inventoryId = _state.value.inventoryId
        if (inventoryId.isBlank() || _state.value.historyLoading) return
        _state.value = _state.value.copy(historyLoading = true, historyError = null)
        viewModelScope.launch {
            exportRepo.history(inventoryId).fold(
                onSuccess = {
                    _state.value = _state.value.copy(history = it, historyLoading = false)
                },
                onFailure = {
                    _state.value = _state.value.copy(
                        historyLoading = false,
                        historyError = it.message ?: "加载导出历史失败"
                    )
                }
            )
        }
    }

    fun clearHistoryError() {
        if (_state.value.historyError != null) {
            _state.value = _state.value.copy(historyError = null)
        }
    }

    fun clearResult() {
        _state.value = _state.value.copy(resultUrl = null, jobStatus = null)
    }

    fun clearError() {
        if (_state.value.error != null) _state.value = _state.value.copy(error = null)
    }
}
