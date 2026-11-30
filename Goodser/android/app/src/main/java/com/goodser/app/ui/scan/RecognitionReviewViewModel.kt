package com.goodser.app.ui.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goodser.app.data.model.RecognitionApplyItem
import com.goodser.app.data.model.RecognitionCandidate
import com.goodser.app.data.model.RecognitionGroup
import com.goodser.app.data.model.RecognitionItem
import com.goodser.app.data.model.RecognitionJob
import com.goodser.app.data.repository.RecognitionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ReviewRow(
    val item: RecognitionItem,
    val candidates: List<RecognitionCandidate>,
    val updating: Boolean = false
) {
    val itemId: Long get() = item.id ?: 0L
    val selectedName: String
        get() = candidates.firstOrNull { it.productId == item.productId }?.displayName
            ?: item.productId?.take(8)
            ?: "未匹配"
}

data class RecognitionReviewUiState(
    val loading: Boolean = true,
    val jobId: String = "",
    val rows: List<ReviewRow> = emptyList(),
    val imageUrl: String? = null,
    val error: String? = null,
    val applying: Boolean = false,
    val appliedGroups: List<RecognitionGroup>? = null
) {
    val confirmedRows: List<ReviewRow> get() = rows.filter { it.item.confirmed && !it.item.productId.isNullOrBlank() }
    val confirmedKinds: Int get() = confirmedRows.size
    val confirmedQuantity: Int get() = confirmedRows.sumOf { it.item.quantity.coerceAtLeast(1) }
    val canApply: Boolean get() = confirmedKinds > 0 && !applying
}

class RecognitionReviewViewModel @JvmOverloads constructor(
    private val repo: RecognitionRepository = RecognitionRepository(),
) : ViewModel() {
    private val _state = MutableStateFlow(RecognitionReviewUiState())
    val state: StateFlow<RecognitionReviewUiState> = _state
    private var loadedJobId = ""

    fun load(jobId: String) {
        if (jobId.isBlank()) {
            _state.value = _state.value.copy(loading = false, error = "识别任务 ID 为空")
            return
        }
        if (jobId == loadedJobId && _state.value.rows.isNotEmpty()) return
        loadedJobId = jobId
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, jobId = jobId, error = null)
            repo.get(jobId).fold(
                onSuccess = { job -> applyJob(job, loading = false) },
                onFailure = { err ->
                    _state.value = _state.value.copy(loading = false, error = err.message ?: "加载识别结果失败")
                }
            )
        }
    }

    private fun applyJob(job: RecognitionJob, loading: Boolean = false) {
        val rows = job.items.orEmpty().map { item -> toRow(item) }
        _state.value = _state.value.copy(
            loading = loading,
            rows = rows,
            imageUrl = job.imageUrl,
            error = null
        )
    }

    private fun toRow(item: RecognitionItem): ReviewRow {
        val alternatives = item.alternatives.orEmpty().filter { !it.productId.isNullOrBlank() }
        val candidates = alternatives.toMutableList()
        val selected = item.productId
        if (!selected.isNullOrBlank() && candidates.none { it.productId == selected }) {
            candidates.add(RecognitionCandidate(productId = selected, score = item.confidence))
        }
        return ReviewRow(item = item, candidates = candidates)
    }

    /** 从 Top-K 候选中选择商品，默认同时标记为已确认。 */
    fun chooseCandidate(itemId: Long, productId: String) {
        update(itemId, productId = productId, confirmed = true)
    }

    fun changeQuantity(itemId: Long, delta: Int) {
        val row = _state.value.rows.firstOrNull { it.itemId == itemId } ?: return
        val next = (row.item.quantity + delta).coerceIn(1, 999)
        if (next == row.item.quantity) return
        update(itemId, quantity = next)
    }

    fun setConfirmed(itemId: Long, confirmed: Boolean) {
        val row = _state.value.rows.firstOrNull { it.itemId == itemId } ?: return
        if (row.item.productId.isNullOrBlank() && confirmed) {
            _state.value = _state.value.copy(error = "请先为该识别项选择商品")
            return
        }
        update(itemId, confirmed = confirmed)
    }

    private fun update(itemId: Long, productId: String? = null, quantity: Int? = null, confirmed: Boolean? = null) {
        val jobId = _state.value.jobId
        if (jobId.isBlank() || itemId <= 0) return
        markUpdating(itemId, true)
        viewModelScope.launch {
            repo.confirm(jobId, itemId, productId = productId, quantity = quantity, confirmed = confirmed).fold(
                onSuccess = { job -> applyJob(job) },
                onFailure = { err ->
                    markUpdating(itemId, false)
                    _state.value = _state.value.copy(error = err.message ?: "更新识别项失败")
                }
            )
        }
    }

    private fun markUpdating(itemId: Long, updating: Boolean) {
        _state.value = _state.value.copy(
            rows = _state.value.rows.map { if (it.itemId == itemId) it.copy(updating = updating) else it },
            error = null
        )
    }

    /** 提交复核结果，后端只生成入库草稿，不直接改库存。 */
    fun apply() {
        val current = _state.value
        if (current.applying || current.jobId.isBlank()) return
        val payload = current.rows.mapNotNull { row ->
            val id = row.item.id ?: return@mapNotNull null
            RecognitionApplyItem(
                itemId = id,
                productId = row.item.productId,
                quantity = row.item.quantity,
                confirmed = row.item.confirmed
            )
        }
        if (payload.isEmpty()) {
            _state.value = current.copy(error = "没有可提交的识别项")
            return
        }
        _state.value = current.copy(applying = true, error = null)
        viewModelScope.launch {
            repo.apply(current.jobId, payload).fold(
                onSuccess = { job ->
                    _state.value = _state.value.copy(
                        applying = false,
                        appliedGroups = job.groups ?: emptyList(),
                        rows = job.items.orEmpty().map { toRow(it) }
                    )
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(applying = false, error = err.message ?: "提交识别结果失败")
                }
            )
        }
    }

    fun clearApplied() {
        _state.value = _state.value.copy(appliedGroups = null)
    }

    fun clearError() {
        if (_state.value.error != null) _state.value = _state.value.copy(error = null)
    }
}
