package com.goodser.app.ui.returns

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.ReturnOrder
import com.goodser.app.data.model.returnReasonLabel
import com.goodser.app.data.model.returnStatusLabel
import com.goodser.app.data.repository.ReturnRepository
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.components.EmptyState
import com.goodser.app.ui.components.ErrorState
import com.goodser.app.ui.components.SearchBar
import com.goodser.app.ui.components.formatDateTime
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReturnsScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit
) {
    val repo = remember { ReturnRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<ReturnOrder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var actionTarget by remember { mutableStateOf<ReturnOrder?>(null) }
    var actionType by remember { mutableStateOf("") }
    var acting by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(inventoryId, refreshKey) {
        if (inventoryId.isBlank()) {
            loading = false
            error = "请先选择库存目录"
            return@LaunchedEffect
        }
        loading = true
        error = null
        repo.load(inventoryId).fold(
            onSuccess = { items = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    val filtered = items.filter { item ->
        val statusMatch = statusFilter == null || item.status == statusFilter
        val keyword = query.trim()
        val keywordMatch = keyword.isBlank() ||
            item.orderNo.contains(keyword, ignoreCase = true) ||
            item.reason.contains(keyword, ignoreCase = true) ||
            item.items.orEmpty().any {
                it.productName.contains(keyword, ignoreCase = true) ||
                    it.productCode.contains(keyword, ignoreCase = true)
            }
        statusMatch && keywordMatch
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("退货单", fontWeight = FontWeight.SemiBold)
                        if (inventoryName.isNotBlank()) {
                            Text(inventoryName, fontSize = 12.sp, color = TextSecondary)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Surface,
                    titleContentColor = OnBackground,
                    navigationIconContentColor = OnBackground
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).background(Background)) {
            SearchBar(
                query = query,
                onQueryChange = { query = it },
                onSearch = {},
                placeholder = "搜索订单号、商品名称、编码..."
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("全部", fontSize = 12.sp) }
                )
                listOf("pending" to "待处理", "confirmed" to "已确认", "cancelled" to "已取消")
                    .forEach { (value, label) ->
                        FilterChip(
                            selected = statusFilter == value,
                            onClick = {
                                statusFilter = if (statusFilter == value) null else value
                            },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
            }

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary)
                }
                error != null -> ErrorState(
                    error ?: "加载失败",
                    onRetry = { refreshKey++ },
                    modifier = Modifier.padding(16.dp)
                )
                filtered.isEmpty() -> EmptyState(
                    title = if (items.isEmpty()) "暂无退货单" else "没有匹配的退货单",
                    description = if (items.isEmpty()) "在出库单详情里可以发起退货" else "试试更换搜索词或状态筛选",
                    modifier = Modifier.padding(16.dp)
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ReturnCard(item) { type ->
                            actionTarget = item
                            actionType = type
                            actionError = null
                        }
                    }
                }
            }
        }
    }

    val target = actionTarget
    if (target != null) {
        ConfirmDialog(
            title = if (actionType == "confirm") "确认退货" else "取消退货",
            message = if (actionType == "confirm") {
                "确认退货单「${target.orderNo}」？确认后会按退货原因回库或仅退款。"
            } else {
                "确定取消退货单「${target.orderNo}」？"
            },
            confirmText = if (actionType == "confirm") "确认退货" else "取消退货",
            isDestructive = actionType != "confirm",
            onDismiss = { if (!acting) actionTarget = null },
            onConfirm = {
                if (acting) return@ConfirmDialog
                scope.launch {
                    acting = true
                    actionError = null
                    val result = if (actionType == "confirm") {
                        repo.confirm(inventoryId, target.id)
                    } else {
                        repo.cancel(inventoryId, target.id)
                    }
                    acting = false
                    result.fold(
                        onSuccess = {
                            actionTarget = null
                            SyncEventBus.notifyRefresh()
                            refreshKey++
                        },
                        onFailure = { actionError = it.message }
                    )
                }
            }
        )
        if (actionError != null) {
            AlertDialog(
                onDismissRequest = { actionError = null },
                title = { Text("操作失败") },
                text = { Text(actionError ?: "请稍后重试") },
                confirmButton = {
                    TextButton(onClick = { actionError = null }) { Text("知道了") }
                }
            )
        }
    }
}

@Composable
private fun ReturnCard(item: ReturnOrder, onAction: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.orderNo,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = OnBackground,
                    modifier = Modifier.weight(1f)
                )
                ReturnStatusTag(item.status)
            }
            Spacer(Modifier.height(4.dp))
            Row {
                Text(
                    returnReasonLabel(item.reason),
                    fontSize = 12.sp,
                    color = Primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "共 ${item.totalQuantity} 件",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
            if (!item.remark.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(item.remark, fontSize = 12.sp, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val itemText = item.items.orEmpty()
                .take(3)
                .joinToString("、") { "${it.productName} x${it.quantity}" }
            if (itemText.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    itemText + if ((item.items?.size ?: 0) > 3) "…" else "",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(formatDateTime(item.createdAt), fontSize = 11.sp, color = TextSecondary)
            if (item.status == "pending") {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onAction("cancel") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Error)
                    ) { Text("取消退货") }
                    Button(
                        onClick = { onAction("confirm") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) { Text("确认退货") }
                }
            }
        }
    }
}

@Composable
private fun ReturnStatusTag(status: String) {
    val (bg, fg) = when (status) {
        "confirmed" -> Success.copy(alpha = 0.12f) to Success
        "cancelled" -> Error.copy(alpha = 0.12f) to Error
        else -> Warning.copy(alpha = 0.16f) to Warning
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            returnStatusLabel(status),
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
