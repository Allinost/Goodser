package com.goodser.app.ui.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goodser.app.data.model.ExportItemReq
import com.goodser.app.data.model.ExportJob
import com.goodser.app.data.model.ExportPreview
import com.goodser.app.data.model.ExportRequest
import com.goodser.app.data.model.ExportTemplate
import com.goodser.app.data.model.ExportTemplateConfig
import com.goodser.app.data.model.ExportTemplateReq
import com.goodser.app.data.model.Dictionary
import com.goodser.app.data.model.GoodserTag
import com.goodser.app.data.model.Product
import com.goodser.app.data.repository.DictionaryRepository
import com.goodser.app.data.repository.ExportRepository
import com.goodser.app.data.repository.ProductRepository
import com.goodser.app.data.repository.TagRepository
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
    val width: Int = 2048,
    val textColor: String = "auto",
    val title: String = "",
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
    val selectedZone: String? = null,
    val selectedStatusCode: String? = null,
    val selectedTagId: String? = null,
    val selectedSeriesId: String? = null,
    val selectedCharacterId: String? = null,
    val selectedSetTypeId: String? = null,
    val selectedProductTypeId: String? = null,
    val availableZones: List<String> = emptyList(),
    val availableStatusCodes: List<String> = emptyList(),
    val availableTags: List<GoodserTag> = emptyList(),
    val seriesOptions: List<Dictionary> = emptyList(),
    val characterOptions: List<Dictionary> = emptyList(),
    val setTypeOptions: List<Dictionary> = emptyList(),
    val productTypeOptions: List<Dictionary> = emptyList(),
    val showFilterPanel: Boolean = false,
    val history: List<ExportJob> = emptyList(),
    val historyLoading: Boolean = false,
    val historyError: String? = null,
    val deletingHistoryId: String? = null,
    val templates: List<ExportTemplate> = emptyList(),
    val templatesLoading: Boolean = false,
    val templatesError: String? = null,
    val selectedTemplateId: String = "",
    val templateSaving: Boolean = false
) {
    val selectedRows: List<ExportRow> get() = rows.filter { it.selected }
    val selectedCount: Int get() = selectedRows.size
    val canSubmit: Boolean get() = selectedCount > 0 && !submitting
    val visibleRows: List<ExportRow>
        get() {
            val keyword = query.trim()
            if (!hasActiveFilters && keyword.isBlank()) return rows
            return rows.filter { row ->
                val p = row.product
                val keywordMatch = keyword.isBlank() ||
                    p.name.contains(keyword, ignoreCase = true) ||
                    p.code.contains(keyword, ignoreCase = true) ||
                    p.remark?.contains(keyword, ignoreCase = true) == true
                val zoneMatch = selectedZone == null || p.mainZone == selectedZone!!.take(1)
                val statusMatch = selectedStatusCode == null || p.statusCode == selectedStatusCode
                val tagMatch = selectedTagId == null || p.tags?.contains(selectedTagId) == true
                val seriesMatch = selectedSeriesId == null || p.seriesId == selectedSeriesId
                val characterMatch = selectedCharacterId == null ||
                    p.characterIds?.contains(selectedCharacterId) == true
                val setTypeMatch = selectedSetTypeId == null || p.setTypeId == selectedSetTypeId
                val productTypeMatch = selectedProductTypeId == null || p.productTypeId == selectedProductTypeId
                keywordMatch && zoneMatch && statusMatch && tagMatch &&
                    seriesMatch && characterMatch && setTypeMatch && productTypeMatch
            }
        }
    val hasActiveFilters: Boolean
        get() = selectedZone != null || selectedStatusCode != null || selectedTagId != null ||
            selectedSeriesId != null || selectedCharacterId != null ||
            selectedSetTypeId != null || selectedProductTypeId != null
    val activeFilterCount: Int
        get() = listOf(
            selectedZone != null,
            selectedStatusCode != null,
            selectedTagId != null,
            selectedSeriesId != null,
            selectedCharacterId != null,
            selectedSetTypeId != null,
            selectedProductTypeId != null
        ).count { it }
    val visibleSelectedCount: Int get() = visibleRows.count { it.selected }
    val allVisibleSelected: Boolean get() = visibleRows.isNotEmpty() && visibleRows.all { it.selected }
}

class ExportViewModel @JvmOverloads constructor(
    private val exportRepo: ExportRepository = ExportRepository(),
    private val productRepo: ProductRepository = ProductRepository(),
    private val tagRepo: TagRepository = TagRepository(),
    private val dictionaryRepo: DictionaryRepository = DictionaryRepository(),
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
        val changedInventory = loadedInventory != inventoryId
        loadedInventory = inventoryId
        if (changedInventory) {
            _state.value = _state.value.copy(
                inventoryId = inventoryId,
                selectedTemplateId = "",
                templates = emptyList()
            )
            loadTemplates()
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, inventoryId = inventoryId, error = null)
            loadAllProducts(inventoryId).fold(
                onSuccess = { products ->
                    _state.value = _state.value.copy(
                        loading = false,
                        rows = products.map { ExportRow(product = it) },
                        availableZones = products.map { it.mainZone }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .sorted(),
                        availableStatusCodes = products.map { it.statusCode }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .sorted(),
                        error = null
                    )
                    loadFilterOptions()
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

    fun loadFilterOptions() {
        if (_state.value.inventoryId.isBlank()) return
        viewModelScope.launch {
            val tags = tagRepo.loadTags().getOrNull().orEmpty()
            val series = dictionaryRepo.load("series").getOrNull().orEmpty()
            val characters = dictionaryRepo.load("character").getOrNull().orEmpty()
            val setTypes = dictionaryRepo.load("set_type").getOrNull().orEmpty()
            val productTypes = dictionaryRepo.load("product_type").getOrNull().orEmpty()
            _state.value = _state.value.copy(
                availableTags = tags,
                seriesOptions = series,
                characterOptions = characters,
                setTypeOptions = setTypes,
                productTypeOptions = productTypes
            )
        }
    }

    fun toggleFilterPanel() {
        _state.value = _state.value.copy(showFilterPanel = !_state.value.showFilterPanel)
    }

    fun setZoneFilter(value: String?) {
        _state.value = _state.value.copy(
            selectedZone = value?.takeIf { it.isNotBlank() },
            preview = null
        )
    }

    fun setStatusCodeFilter(value: String?) {
        _state.value = _state.value.copy(
            selectedStatusCode = value?.takeIf { it.isNotBlank() },
            preview = null
        )
    }

    fun setTagFilter(value: String?) {
        _state.value = _state.value.copy(
            selectedTagId = value?.takeIf { it.isNotBlank() },
            preview = null
        )
    }

    fun setSeriesFilter(value: String?) {
        _state.value = _state.value.copy(
            selectedSeriesId = value?.takeIf { it.isNotBlank() },
            preview = null
        )
    }

    fun setCharacterFilter(value: String?) {
        _state.value = _state.value.copy(
            selectedCharacterId = value?.takeIf { it.isNotBlank() },
            preview = null
        )
    }

    fun setSetTypeFilter(value: String?) {
        _state.value = _state.value.copy(
            selectedSetTypeId = value?.takeIf { it.isNotBlank() },
            preview = null
        )
    }

    fun setProductTypeFilter(value: String?) {
        _state.value = _state.value.copy(
            selectedProductTypeId = value?.takeIf { it.isNotBlank() },
            preview = null
        )
    }

    fun clearFilters() {
        _state.value = _state.value.copy(
            selectedZone = null,
            selectedStatusCode = null,
            selectedTagId = null,
            selectedSeriesId = null,
            selectedCharacterId = null,
            selectedSetTypeId = null,
            selectedProductTypeId = null,
            preview = null
        )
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

    fun setWidth(value: Int) {
        _state.value = _state.value.copy(width = value.coerceIn(1024, 8192), preview = null)
    }

    fun setTextColor(value: String) {
        _state.value = _state.value.copy(textColor = value, preview = null)
    }

    fun setTitle(value: String) {
        _state.value = _state.value.copy(title = value, preview = null)
    }

    private fun templateConfig(state: ExportUiState): ExportTemplateConfig = ExportTemplateConfig(
        columns = state.columns,
        width = state.width,
        background = state.background,
        textColor = state.textColor,
        format = state.format,
        showName = state.showName,
        showPrice = state.showPrice,
        showQuantity = state.showQuantity,
        priceDisplay = state.priceDisplay,
        title = state.title
    )

    private fun buildRequest(state: ExportUiState): ExportRequest = ExportRequest(
        items = state.selectedRows.map { ExportItemReq(id = it.product.id, quantity = it.quantity) },
        columns = state.columns,
        width = state.width,
        background = state.background,
        textColor = state.textColor,
        format = state.format,
        showName = state.showName,
        showPrice = state.showPrice,
        showQuantity = state.showQuantity,
        priceDisplay = state.priceDisplay,
        title = state.title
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

    fun deleteHistory(jobId: String) {
        if (jobId.isBlank()) return
        _state.value = _state.value.copy(deletingHistoryId = jobId, historyError = null)
        viewModelScope.launch {
            exportRepo.deleteHistory(jobId).fold(
                onSuccess = {
                    _state.value = _state.value.copy(
                        history = _state.value.history.filterNot { it.id == jobId },
                        deletingHistoryId = null
                    )
                },
                onFailure = {
                    _state.value = _state.value.copy(
                        deletingHistoryId = null,
                        historyError = it.message ?: "删除导出记录失败"
                    )
                }
            )
        }
    }

    fun loadTemplates() {
        val inventoryId = _state.value.inventoryId
        if (inventoryId.isBlank()) return
        _state.value = _state.value.copy(templatesLoading = true, templatesError = null)
        viewModelScope.launch {
            exportRepo.templates(inventoryId).fold(
                onSuccess = {
                    _state.value = _state.value.copy(templates = it, templatesLoading = false)
                },
                onFailure = {
                    _state.value = _state.value.copy(
                        templatesLoading = false,
                        templatesError = it.message ?: "加载导出模板失败"
                    )
                }
            )
        }
    }

    fun applyTemplate(templateId: String) {
        if (templateId.isBlank()) {
            _state.value = _state.value.copy(selectedTemplateId = "")
            return
        }
        val template = _state.value.templates.firstOrNull { it.id == templateId } ?: return
        val cfg = template.config ?: return
        _state.value = _state.value.copy(
            selectedTemplateId = templateId,
            columns = cfg.columns.coerceIn(3, 5),
            width = cfg.width.coerceIn(1024, 8192),
            background = cfg.background,
            textColor = cfg.textColor,
            format = cfg.format,
            showName = cfg.showName,
            showPrice = cfg.showPrice,
            showQuantity = cfg.showQuantity,
            priceDisplay = cfg.priceDisplay,
            title = cfg.title,
            preview = null
        )
    }

    fun saveTemplate(name: String) {
        val current = _state.value
        val trimmed = name.trim()
        if (trimmed.isBlank() || current.inventoryId.isBlank() || current.templateSaving) return
        val req = ExportTemplateReq(
            inventoryId = current.inventoryId,
            name = trimmed,
            config = templateConfig(current),
            isDefault = false
        )
        val existing = current.selectedTemplateId
        _state.value = current.copy(templateSaving = true, templatesError = null)
        viewModelScope.launch {
            val result = if (existing.isNotBlank() && current.templates.any { it.id == existing }) {
                exportRepo.updateTemplate(existing, req)
            } else {
                exportRepo.createTemplate(req)
            }
            result.fold(
                onSuccess = { template ->
                    _state.value = _state.value.copy(
                        templateSaving = false,
                        selectedTemplateId = template.id
                    )
                    loadTemplates()
                },
                onFailure = {
                    _state.value = _state.value.copy(
                        templateSaving = false,
                        templatesError = it.message ?: "保存导出模板失败"
                    )
                }
            )
        }
    }

    fun deleteSelectedTemplate() {
        val current = _state.value
        val id = current.selectedTemplateId
        if (id.isBlank() || current.templateSaving) return
        _state.value = current.copy(templateSaving = true, templatesError = null)
        viewModelScope.launch {
            exportRepo.deleteTemplate(id).fold(
                onSuccess = {
                    _state.value = _state.value.copy(
                        templateSaving = false,
                        selectedTemplateId = ""
                    )
                    loadTemplates()
                },
                onFailure = {
                    _state.value = _state.value.copy(
                        templateSaving = false,
                        templatesError = it.message ?: "删除导出模板失败"
                    )
                }
            )
        }
    }

    fun clearTemplatesError() {
        if (_state.value.templatesError != null) {
            _state.value = _state.value.copy(templatesError = null)
        }
    }

    fun clearResult() {
        _state.value = _state.value.copy(resultUrl = null, jobStatus = null)
    }

    fun clearError() {
        if (_state.value.error != null) _state.value = _state.value.copy(error = null)
    }
}
