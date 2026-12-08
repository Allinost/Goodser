package com.goodser.app.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goodser.app.data.model.*
import com.goodser.app.data.repository.DictionaryRepository
import com.goodser.app.data.repository.InventoryRepository
import com.goodser.app.data.repository.ProductRepository
import com.goodser.app.data.repository.TagRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 50

data class InventoryListUiState(
    val inventories: List<Inventory> = emptyList(),
    val currentInventory: Inventory? = null,
    val products: List<Product> = emptyList(),
    val hasMore: Boolean = false,
    val page: Int = 1,
    val query: String = "",
    val selectedZone: String? = null,
    val selectedStatusCode: String? = null,
    val selectedTagId: String? = null,
    val selectedSeriesId: String? = null,
    val selectedCharacterId: String? = null,
    val selectedSetTypeId: String? = null,
    val selectedProductTypeId: String? = null,
    val seriesOptions: List<Dictionary> = emptyList(),
    val characterOptions: List<Dictionary> = emptyList(),
    val setTypeOptions: List<Dictionary> = emptyList(),
    val productTypeOptions: List<Dictionary> = emptyList(),
    val sortBy: String? = null,
    val sortOrder: String? = null,
    val totalCount: Int = 0,
    val availableZones: List<String> = emptyList(),
    val availableStatusCodes: List<String> = emptyList(),
    val availableTags: List<GoodserTag> = emptyList(),
    val showFilterPanel: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null
)

class InventoryListViewModel : ViewModel() {
    private val inventoryRepo = InventoryRepository()
    private val productRepo = ProductRepository()
    private val tagRepo = TagRepository()
    private val dictionaryRepo = DictionaryRepository()
    private val _state = MutableStateFlow(InventoryListUiState())
    val state: StateFlow<InventoryListUiState> = _state

    init { loadInventories() }

    fun loadInventories() {
        viewModelScope.launch {
            inventoryRepo.loadInventories().fold(
                onSuccess = { list ->
                    _state.value = _state.value.copy(inventories = list)
                    if (list.isNotEmpty() && _state.value.currentInventory == null) {
                        selectInventory(list.first())
                    }
                },
                onFailure = { _state.value = _state.value.copy(error = it.message) }
            )
        }
    }

    fun selectInventory(inventory: Inventory) {
        _state.value = _state.value.copy(currentInventory = inventory, products = emptyList(), page = 1, hasMore = false)
        loadProducts()
        refreshFilterOptions()
    }

    fun refreshFilterOptions() {
        val inv = _state.value.currentInventory ?: return
        viewModelScope.launch {
            val zones = mutableSetOf<String>()
            val codes = mutableSetOf<String>()
            productRepo.queryProducts(QueryProductsReq(inv.id, pageSize = 200)).fold(
                onSuccess = { list ->
                    list.forEach {
                        zones.add(it.mainZone)
                        if (it.subZone.isNotBlank()) zones.add("${it.mainZone}${it.subZone}")
                        codes.add(it.statusCode)
                    }
                },
                onFailure = {}
            )
            val tags = tagRepo.loadTags().getOrNull() ?: emptyList()
            val series = dictionaryRepo.load("series").getOrNull() ?: emptyList()
            val characters = dictionaryRepo.load("character").getOrNull() ?: emptyList()
            val setTypes = dictionaryRepo.load("set_type").getOrNull() ?: emptyList()
            val productTypes = dictionaryRepo.load("product_type").getOrNull() ?: emptyList()
            _state.value = _state.value.copy(
                availableZones = zones.toList().sorted(),
                availableStatusCodes = codes.toList().sorted(),
                availableTags = tags,
                seriesOptions = series,
                characterOptions = characters,
                setTypeOptions = setTypes,
                productTypeOptions = productTypes
            )
        }
    }

    private fun hasActiveQuery(): Boolean {
        val s = _state.value
        return s.query.isNotBlank() ||
            s.selectedZone != null ||
            s.selectedStatusCode != null ||
            s.selectedTagId != null ||
            s.selectedSeriesId != null ||
            s.selectedCharacterId != null ||
            s.selectedSetTypeId != null ||
            s.selectedProductTypeId != null ||
            s.sortBy != null ||
            s.sortOrder != null
    }

    private fun buildQuery(page: Int, pageSize: Int): QueryProductsReq {
        val s = _state.value
        return QueryProductsReq(
            inventoryId = s.currentInventory?.id.orEmpty(),
            keyword = s.query.ifBlank { null },
            statusCode = s.selectedStatusCode,
            mainZone = s.selectedZone?.take(1),
            tagId = s.selectedTagId,
            seriesId = s.selectedSeriesId,
            characterId = s.selectedCharacterId,
            setTypeId = s.selectedSetTypeId,
            productTypeId = s.selectedProductTypeId,
            page = page,
            pageSize = pageSize,
            sortBy = s.sortBy,
            sortOrder = s.sortOrder
        )
    }

    private var requestSeq = 0

    private fun loadPage(reset: Boolean) {
        val inv = _state.value.currentInventory ?: return
        if (!reset && (_state.value.loading || !_state.value.hasMore)) return
        val page = if (reset) 1 else _state.value.page + 1
        val seq = ++requestSeq
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            val result = if (hasActiveQuery()) {
                productRepo.queryProductsPage(buildQuery(page, PAGE_SIZE))
            } else {
                productRepo.loadProducts(inv.id, page, PAGE_SIZE)
            }
            if (seq != requestSeq) return@launch
            result.fold(
                onSuccess = { resp ->
                    _state.value = _state.value.copy(
                        products = if (reset) resp.items else _state.value.products + resp.items,
                        totalCount = resp.total,
                        hasMore = resp.hasMore,
                        page = page,
                        error = null,
                        loading = false
                    )
                },
                onFailure = { _state.value = _state.value.copy(loading = false, error = it.message) }
            )
        }
    }

    fun loadProducts() = loadPage(reset = true)

    fun search() = loadPage(reset = true)

    fun loadMore() = loadPage(reset = false)

    fun setSort(sortBy: String?, sortOrder: String?) {
        _state.value = _state.value.copy(sortBy = sortBy, sortOrder = sortOrder)
        search()
    }

    fun setQuery(q: String) { _state.value = _state.value.copy(query = q) }

    fun setZoneFilter(zone: String?) {
        _state.value = _state.value.copy(selectedZone = zone.takeIf { it?.isNotBlank() == true })
        search()
    }

    fun setStatusCodeFilter(code: String?) {
        _state.value = _state.value.copy(selectedStatusCode = code.takeIf { it?.isNotBlank() == true })
        search()
    }

    fun setTagFilter(tagId: String?) {
        _state.value = _state.value.copy(selectedTagId = tagId.takeIf { it?.isNotBlank() == true })
        search()
    }

    fun setSeriesFilter(id: String?) {
        _state.value = _state.value.copy(selectedSeriesId = id.takeIf { it?.isNotBlank() == true })
        search()
    }

    fun setCharacterFilter(id: String?) {
        _state.value = _state.value.copy(selectedCharacterId = id.takeIf { it?.isNotBlank() == true })
        search()
    }

    fun setSetTypeFilter(id: String?) {
        _state.value = _state.value.copy(selectedSetTypeId = id.takeIf { it?.isNotBlank() == true })
        search()
    }

    fun setProductTypeFilter(id: String?) {
        _state.value = _state.value.copy(selectedProductTypeId = id.takeIf { it?.isNotBlank() == true })
        search()
    }

    fun toggleFilterPanel() {
        _state.value = _state.value.copy(showFilterPanel = !_state.value.showFilterPanel)
    }

    fun clearFilters() {
        _state.value = _state.value.copy(
            selectedZone = null,
            selectedStatusCode = null,
            selectedTagId = null,
            selectedSeriesId = null,
            selectedCharacterId = null,
            selectedSetTypeId = null,
            selectedProductTypeId = null
        )
        search()
    }

    fun createInventory(name: String) {
        viewModelScope.launch {
            inventoryRepo.create(name).fold(
                onSuccess = { loadInventories() },
                onFailure = { _state.value = _state.value.copy(error = it.message) }
            )
        }
    }

    fun deleteProducts(ids: List<String>, onResult: (deleted: Int, error: String?) -> Unit) {
        if (ids.isEmpty()) {
            onResult(0, null)
            return
        }
        viewModelScope.launch {
            var deleted = 0
            var lastError: String? = null
            for (id in ids) {
                productRepo.delete(id).fold(
                    onSuccess = { deleted++ },
                    onFailure = { lastError = it.message }
                )
            }
            search()
            onResult(deleted, lastError)
        }
    }

    fun deleteInventory(id: String) {
        viewModelScope.launch {
            inventoryRepo.delete(id).fold(
                onSuccess = { loadInventories() },
                onFailure = { _state.value = _state.value.copy(error = it.message) }
            )
        }
    }
}
