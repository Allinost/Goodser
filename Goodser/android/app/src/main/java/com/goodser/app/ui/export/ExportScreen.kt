package com.goodser.app.ui.export

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.goodser.app.data.model.ExportJob
import com.goodser.app.data.model.ExportTemplate
import com.goodser.app.ui.components.CompactDropdown
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.components.NetworkImage
import com.goodser.app.ui.components.formatDateTime
import com.goodser.app.ui.theme.*

@Composable
fun ExportScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit,
    viewModel: ExportViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var showHistory by remember { mutableStateOf(false) }
    var showSaveTemplate by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }
    var deleteHistoryJob by remember { mutableStateOf<ExportJob?>(null) }
    LaunchedEffect(inventoryId) { viewModel.load(inventoryId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("导出平铺图", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text(
                    inventoryName.ifBlank { "未选择库存目录" },
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
            TextButton(onClick = {
                showHistory = true
                viewModel.loadHistory()
            }) {
                Text("历史", fontSize = 13.sp)
            }
            if (state.loading || state.submitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp).padding(end = 4.dp),
                    color = Primary,
                    strokeWidth = 2.dp
                )
            }
        }

        val error = state.error
        if (!error.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable { viewModel.clearError() },
                shape = RoundedCornerShape(8.dp),
                color = Error.copy(alpha = 0.12f)
            ) {
                Text(
                    error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = Error,
                    fontSize = 12.sp
                )
            }
        }

        when {
            state.loading -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(color = Primary) }

            state.rows.isEmpty() -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("当前库存没有可导出的商品", fontSize = 13.sp, color = TextSecondary)
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    TemplateOptions(
                        state = state,
                        viewModel = viewModel,
                        onSaveRequest = {
                            templateName = state.templates
                                .firstOrNull { it.id == state.selectedTemplateId }?.name.orEmpty()
                            showSaveTemplate = true
                        }
                    )
                }

                item { StyleOptions(state, viewModel) }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::setQuery,
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            placeholder = { Text("搜索商品名称、编码、备注", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary)
                            },
                            trailingIcon = {
                                if (state.query.isNotBlank()) {
                                    IconButton(onClick = { viewModel.setQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "清空搜索", tint = TextSecondary)
                                    }
                                }
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.toggleFilterPanel() },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                Icons.Default.FilterList,
                                contentDescription = "筛选",
                                modifier = Modifier.size(18.dp)
                            )
                            if (state.activeFilterCount > 0) {
                                Spacer(Modifier.width(4.dp))
                                Text("${state.activeFilterCount}", fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (state.showFilterPanel) {
                    item { ExportFilterPanel(state, viewModel) }
                }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "商品（已选 ${state.selectedCount} / 可见 ${state.visibleRows.size} / 共 ${state.rows.size}）",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            if (state.query.isNotBlank() || state.hasActiveFilters) {
                                Text(
                                    "筛选结果 ${state.visibleRows.size} 件",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                        TextButton(
                            onClick = { viewModel.toggleAll() },
                            enabled = state.visibleRows.isNotEmpty()
                        ) {
                            Text(if (state.allVisibleSelected) "取消全选" else "全选", fontSize = 12.sp)
                        }
                    }
                }

                if (state.visibleRows.isEmpty()) {
                    item {
                        Text(
                            "没有匹配的商品",
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                } else {
                    items(state.visibleRows, key = { it.product.id }) { row ->
                        ProductRow(
                            row = row,
                            onToggle = { viewModel.toggle(row.product.id) },
                            onQuantity = { delta -> viewModel.changeQuantity(row.product.id, delta) }
                        )
                    }
                }
            }
        }

        Surface(shadowElevation = 8.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                state.preview?.let { preview ->
                    Text(
                        "共 ${preview.totalQuantity} 件 · 合计 ¥${formatAmount(preview.totalAmount)}",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.preview() },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        enabled = state.selectedCount > 0 && !state.previewing && !state.submitting
                    ) {
                        if (state.previewing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("预览")
                        }
                    }
                    Button(
                        onClick = { viewModel.submit() },
                        modifier = Modifier.weight(2f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        enabled = state.canSubmit
                    ) {
                        if (state.submitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = OnPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("导出中…")
                        } else {
                            Text("导出平铺图（${state.selectedCount} 款）")
                        }
                    }
                }
            }
        }
    }

    val resultUrl = state.resultUrl
    if (!resultUrl.isNullOrBlank()) {
        ExportResultDialog(
            url = resultUrl,
            onCopy = { copyToClipboard(context, resultUrl) },
            onOpen = { openUrl(context, resultUrl) },
            onSave = { downloadToPhone(context, resultUrl) },
            onDismiss = { viewModel.clearResult() }
        )
    }

    if (showHistory) {
        ExportHistoryDialog(
            state = state,
            onRetry = { viewModel.loadHistory() },
            onOpen = { url -> openUrl(context, url) },
            onSave = { url -> downloadToPhone(context, url) },
            onDelete = { job -> deleteHistoryJob = job },
            onDismiss = {
                showHistory = false
                viewModel.clearHistoryError()
            }
        )
    }

    if (showSaveTemplate) {
        AlertDialog(
            onDismissRequest = { if (!state.templateSaving) showSaveTemplate = false },
            title = { Text(if (state.selectedTemplateId.isBlank()) "保存为模板" else "更新模板", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = templateName,
                        onValueChange = { templateName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("模板名称") },
                        placeholder = { Text("例如：4 列白底默认版式") }
                    )
                    if (!state.templatesError.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.templatesError.orEmpty(), color = Error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveTemplate(templateName)
                        showSaveTemplate = false
                    },
                    enabled = templateName.isNotBlank() && !state.templateSaving
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplate = false }, enabled = !state.templateSaving) {
                    Text("取消")
                }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }

    val jobToDelete = deleteHistoryJob
    if (jobToDelete != null) {
        ConfirmDialog(
            title = "删除导出记录",
            message = "确定删除 ${formatDateTime(jobToDelete.createdAt)} 的导出记录吗？已生成的图片可能无法再次下载。",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                deleteHistoryJob = null
                viewModel.deleteHistory(jobToDelete.id)
            },
            onDismiss = { deleteHistoryJob = null }
        )
    }
}

@Composable
private fun ExportHistoryDialog(
    state: ExportUiState,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit,
    onSave: (String) -> Unit,
    onDelete: (ExportJob) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导出历史", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp)) {
                when {
                    state.historyLoading -> Box(
                        Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator(color = Primary) }

                    state.historyError != null -> Column {
                        Text(state.historyError, color = Error, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onRetry) { Text("重试") }
                    }

                    state.history.isEmpty() -> Box(
                        Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("暂无导出记录", fontSize = 13.sp, color = TextSecondary) }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.history, key = { it.id }) { job ->
                            ExportHistoryRow(
                                job = job,
                                deleting = state.deletingHistoryId == job.id,
                                onOpen = onOpen,
                                onSave = onSave,
                                onDelete = { onDelete(job) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun ExportHistoryRow(
    job: ExportJob,
    deleting: Boolean,
    onOpen: (String) -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (job.status) {
                        "succeeded" -> "已完成"
                        "failed" -> "失败"
                        "processing" -> "生成中"
                        else -> "等待中"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = when (job.status) {
                        "succeeded" -> Success
                        "failed" -> Error
                        else -> Warning
                    },
                    modifier = Modifier.weight(1f)
                )
                Text("${job.itemCount} 款", fontSize = 11.sp, color = TextSecondary)
            }
            Spacer(Modifier.height(2.dp))
            Text(formatDateTime(job.createdAt), fontSize = 11.sp, color = TextSecondary)
            if (!job.error.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(job.error, fontSize = 11.sp, color = Error, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val url = job.resultUrl
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!url.isNullOrBlank()) {
                    TextButton(onClick = { onOpen(url) }) { Text("打开", fontSize = 12.sp) }
                    TextButton(onClick = { onSave(url) }) { Text("保存到手机", fontSize = 12.sp) }
                }
                TextButton(onClick = onDelete, enabled = !deleting) {
                    if (deleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = Error
                        )
                    } else {
                        Text("删除", fontSize = 12.sp, color = Error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportFilterPanel(
    state: ExportUiState,
    viewModel: ExportViewModel
) {
    val tagLabel = state.availableTags.firstOrNull { it.id == state.selectedTagId }?.name ?: "全部标签"
    val seriesLabel = state.seriesOptions.firstOrNull { it.id == state.selectedSeriesId }?.name ?: "全部系列"
    val characterLabel = state.characterOptions.firstOrNull { it.id == state.selectedCharacterId }?.name ?: "全部角色"
    val setTypeLabel = state.setTypeOptions.firstOrNull { it.id == state.selectedSetTypeId }?.name ?: "全部套装"
    val productTypeLabel = state.productTypeOptions.firstOrNull { it.id == state.selectedProductTypeId }?.name ?: "全部类型"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("筛选", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                Spacer(Modifier.weight(1f))
                if (state.activeFilterCount > 0) {
                    Text("已选 ${state.activeFilterCount} 项", fontSize = 11.sp, color = Primary)
                    Spacer(Modifier.width(8.dp))
                }
                TextButton(onClick = { viewModel.clearFilters() }, enabled = state.activeFilterCount > 0) {
                    Text("清除", fontSize = 12.sp)
                }
            }

            CompactDropdown(
                label = "区域",
                value = state.selectedZone ?: "全部区域",
                options = listOf("" to "全部区域") + state.availableZones.map { it to it },
                onSelect = viewModel::setZoneFilter,
                modifier = Modifier.fillMaxWidth()
            )
            CompactDropdown(
                label = "状态编码",
                value = state.selectedStatusCode ?: "全部状态",
                options = listOf("" to "全部状态") + state.availableStatusCodes.map { it to it },
                onSelect = viewModel::setStatusCodeFilter,
                modifier = Modifier.fillMaxWidth()
            )
            CompactDropdown(
                label = "标签",
                value = tagLabel,
                options = listOf("" to "全部标签") + state.availableTags.map { it.id to it.name },
                onSelect = viewModel::setTagFilter,
                modifier = Modifier.fillMaxWidth()
            )
            CompactDropdown(
                label = "系列",
                value = seriesLabel,
                options = listOf("" to "全部系列") + state.seriesOptions.map { it.id to it.name },
                onSelect = viewModel::setSeriesFilter,
                modifier = Modifier.fillMaxWidth()
            )
            CompactDropdown(
                label = "角色",
                value = characterLabel,
                options = listOf("" to "全部角色") + state.characterOptions.map { it.id to it.name },
                onSelect = viewModel::setCharacterFilter,
                modifier = Modifier.fillMaxWidth()
            )
            CompactDropdown(
                label = "套装类型",
                value = setTypeLabel,
                options = listOf("" to "全部套装") + state.setTypeOptions.map { it.id to it.name },
                onSelect = viewModel::setSetTypeFilter,
                modifier = Modifier.fillMaxWidth()
            )
            CompactDropdown(
                label = "商品类型",
                value = productTypeLabel,
                options = listOf("" to "全部类型") + state.productTypeOptions.map { it.id to it.name },
                onSelect = viewModel::setProductTypeFilter,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TemplateOptions(
    state: ExportUiState,
    viewModel: ExportViewModel,
    onSaveRequest: () -> Unit
) {
    val selected = state.templates.firstOrNull { it.id == state.selectedTemplateId }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("导出模板", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                Spacer(Modifier.weight(1f))
                if (state.templatesLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Primary)
                }
            }
            CompactDropdown(
                label = "套用模板",
                value = selected?.name ?: "不使用模板",
                options = listOf("" to "不使用模板") + state.templates.map { it.id to it.name },
                onSelect = viewModel::applyTemplate,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onSaveRequest,
                    enabled = !state.templateSaving,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (selected == null) "保存为模板" else "更新模板", fontSize = 12.sp)
                }
                TextButton(
                    onClick = { viewModel.deleteSelectedTemplate() },
                    enabled = selected != null && !state.templateSaving
                ) {
                    Text("删除模板", fontSize = 12.sp, color = if (selected == null) TextSecondary else Error)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { viewModel.loadTemplates() }, enabled = !state.templatesLoading) {
                    Text("刷新", fontSize = 12.sp)
                }
            }
            if (state.templates.isEmpty() && !state.templatesLoading) {
                Text("暂无模板，保存当前设置即可创建", fontSize = 11.sp, color = TextSecondary)
            }
            if (!state.templatesError.isNullOrBlank()) {
                Text(state.templatesError.orEmpty(), fontSize = 11.sp, color = Error)
            }
        }
    }
}

@Composable
private fun StyleOptions(state: ExportUiState, viewModel: ExportViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("样式", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)

            OptionRow(label = "背景") {
                ChipOption("白色", "white", state.background, viewModel::setBackground)
                ChipOption("黑色", "black", state.background, viewModel::setBackground)
                ChipOption("透明", "transparent", state.background, viewModel::setBackground)
            }

            OptionRow(label = "列数") {
                listOf(3, 4, 5).forEach { value ->
                    FilterChip(
                        selected = state.columns == value,
                        onClick = { viewModel.setColumns(value) },
                        label = { Text("$value 列", fontSize = 11.sp) }
                    )
                }
            }

            OptionRow(label = "格式") {
                ChipOption("PNG", "png", state.format, viewModel::setFormat)
                ChipOption("JPEG", "jpeg", state.format, viewModel::setFormat)
            }

            OptionRow(label = "宽度") {
                listOf(2048, 3072, 4096).forEach { value ->
                    FilterChip(
                        selected = state.width == value,
                        onClick = { viewModel.setWidth(value) },
                        label = { Text("$value", fontSize = 11.sp) }
                    )
                }
            }

            OptionRow(label = "文字") {
                ChipOption("自动", "auto", state.textColor, viewModel::setTextColor)
                ChipOption("深色", "dark", state.textColor, viewModel::setTextColor)
                ChipOption("浅色", "light", state.textColor, viewModel::setTextColor)
            }

            OptionRow(label = "价格") {
                ChipOption("总价", "total", state.priceDisplay, viewModel::setPriceDisplay)
                ChipOption("单件", "unit", state.priceDisplay, viewModel::setPriceDisplay)
            }

            SwitchRow("显示名称", state.showName, viewModel::setShowName)
            SwitchRow("显示价格", state.showPrice, viewModel::setShowPrice)
            SwitchRow("显示数量", state.showQuantity, viewModel::setShowQuantity)

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                label = { Text("导出标题（可选）", fontSize = 12.sp) },
                placeholder = { Text("例如：2026-12-08 商品清单", fontSize = 12.sp) }
            )
        }
    }
}

@Composable
private fun OptionRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(44.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun ChipOption(label: String, value: String, current: String, onSelect: (String) -> Unit) {
    FilterChip(
        selected = current == value,
        onClick = { onSelect(value) },
        label = { Text(label, fontSize = 11.sp) }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ProductRow(
    row: ExportRow,
    onToggle: () -> Unit,
    onQuantity: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (row.selected) Primary.copy(alpha = 0.08f) else Surface
        )
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = row.selected, onCheckedChange = { onToggle() })
            NetworkImage(
                url = row.product.imageUrl,
                contentDescription = row.product.name,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    row.product.name.ifBlank { "未命名商品" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(row.product.code.ifBlank { null }, "库存 ${row.product.quantity}")
                        .joinToString(" · "),
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
            if (row.selected) {
                OutlinedIconButton(onClick = { onQuantity(-1) }) {
                    Icon(Icons.Default.Remove, contentDescription = "减少", modifier = Modifier.size(16.dp))
                }
                Text(
                    "${row.quantity}",
                    modifier = Modifier.padding(horizontal = 8.dp),
                    fontSize = 13.sp,
                    color = TextPrimary
                )
                OutlinedIconButton(onClick = { onQuantity(1) }) {
                    Icon(Icons.Default.Add, contentDescription = "增加", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ExportResultDialog(
    url: String,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导出完成") },
        text = {
            Column {
                Text("平铺图已生成：", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text(url, fontSize = 11.sp, color = TextSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text("保存到手机") } },
        dismissButton = {
            Row {
                TextButton(onClick = onOpen) { Text("打开") }
                TextButton(onClick = onCopy) { Text("复制链接") }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        },
        shape = RoundedCornerShape(12.dp)
    )
}

private fun formatAmount(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else String.format("%.2f", value)

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("导出链接", text))
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun downloadToPhone(context: Context, url: String) {
    try {
        val name = "goodser-flatlay-${System.currentTimeMillis()}.png"
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Goodser 平铺图")
            .setDescription("正在保存到手机下载目录")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
        Toast.makeText(context, "已开始保存到下载目录", Toast.LENGTH_LONG).show()
    } catch (e: Exception) {
        Toast.makeText(context, "保存失败：${e.message}", Toast.LENGTH_LONG).show()
    }
}
