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
                item { StyleOptions(state, viewModel) }

                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        modifier = Modifier.fillMaxWidth(),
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
                }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "商品（已选 ${state.selectedCount} / 共 ${state.rows.size}）",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            if (state.query.isNotBlank()) {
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
            onDismiss = {
                showHistory = false
                viewModel.clearHistoryError()
            }
        )
    }
}

@Composable
private fun ExportHistoryDialog(
    state: ExportUiState,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit,
    onSave: (String) -> Unit,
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
                            ExportHistoryRow(job, onOpen, onSave)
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
    onOpen: (String) -> Unit,
    onSave: (String) -> Unit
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
            if (!url.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onOpen(url) }) { Text("打开", fontSize = 12.sp) }
                    TextButton(onClick = { onSave(url) }) { Text("保存到手机", fontSize = 12.sp) }
                }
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

            OptionRow(label = "价格") {
                ChipOption("总价", "total", state.priceDisplay, viewModel::setPriceDisplay)
                ChipOption("单件", "unit", state.priceDisplay, viewModel::setPriceDisplay)
            }

            SwitchRow("显示名称", state.showName, viewModel::setShowName)
            SwitchRow("显示价格", state.showPrice, viewModel::setShowPrice)
            SwitchRow("显示数量", state.showQuantity, viewModel::setShowQuantity)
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
