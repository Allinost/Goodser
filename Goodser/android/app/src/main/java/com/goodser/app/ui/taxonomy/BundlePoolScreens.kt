package com.goodser.app.ui.taxonomy

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.*
import com.goodser.app.data.repository.BundlePoolRepository
import com.goodser.app.data.repository.ProductRepository
import com.goodser.app.data.repository.TaxonomyRepository
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.components.CompactTextField
import com.goodser.app.ui.components.EmptyState
import com.goodser.app.ui.components.ErrorState
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

private data class PoolDraftItem(
    val id: String,
    val name: String,
    val code: String,
    val quantity: Int = 1
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BundlePoolsScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit,
    onOpenPool: (String) -> Unit,
    onCreatePool: () -> Unit
) {
    val repo = remember { BundlePoolRepository() }
    var items by remember { mutableStateOf<List<BundlePool>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(inventoryId, refreshKey) {
        if (inventoryId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        repo.list(inventoryId).fold(
            onSuccess = { items = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("捆池管理 · ${inventoryName.ifBlank { "当前库存" }}") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                },
                actions = {
                    TextButton(onClick = onCreatePool) { Text("新建") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Surface,
                    titleContentColor = OnBackground,
                    navigationIconContentColor = OnBackground
                )
            )
        }
    ) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Primary)
            }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            items.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyState(
                    title = "暂无捆池",
                    description = "新建捆池后，捆可以使用池成员作为副区",
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = onCreatePool, shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("新建捆池")
                }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { pool ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenPool(pool.id) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Surface)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(pool.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground, modifier = Modifier.weight(1f))
                                Text(pool.status.ifBlank { "active" }, fontSize = 11.sp, color = TextSecondary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(pool.code, fontSize = 12.sp, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "成员 ${pool.items.size} 款 · 最少 ${pool.minItemCount} 件 · 门槛 ¥${"%.2f".format(pool.minAmount)}",
                                fontSize = 12.sp,
                                color = Primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BundlePoolEditScreen(
    poolId: String?,
    inventoryId: String,
    onBack: () -> Unit
) {
    val repo = remember { BundlePoolRepository() }
    val taxonomyRepo = remember { TaxonomyRepository() }
    val productRepo = remember { ProductRepository() }
    val scope = rememberCoroutineScope()
    val isEditing = poolId != null

    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("active") }
    var minItemCount by remember { mutableStateOf("1") }
    var minAmount by remember { mutableStateOf("0") }
    var items by remember { mutableStateOf<List<PoolDraftItem>>(emptyList()) }
    var loading by remember { mutableStateOf(isEditing) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf(false) }

    var showPicker by remember { mutableStateOf(false) }
    var productQuery by remember { mutableStateOf("") }
    var productResults by remember { mutableStateOf<List<Product>>(emptyList()) }
    var productLoading by remember { mutableStateOf(false) }

    LaunchedEffect(poolId) {
        if (poolId != null) {
            loading = true
            repo.get(poolId).fold(
                onSuccess = { pool ->
                    name = pool.name
                    code = pool.code
                    description = pool.description.orEmpty()
                    status = pool.status.ifBlank { "active" }
                    minItemCount = pool.minItemCount.toString()
                    minAmount = pool.minAmount.toString()
                    items = pool.items.map {
                        PoolDraftItem(it.productId, it.productName, it.productCode, it.defaultQuantity.coerceAtLeast(1))
                    }
                    loading = false
                },
                onFailure = { error = it.message; loading = false }
            )
        }
    }

    LaunchedEffect(showPicker, productQuery) {
        if (!showPicker) return@LaunchedEffect
        productLoading = true
        productRepo.queryProductsPage(
            QueryProductsReq(
                inventoryId = inventoryId,
                keyword = productQuery.trim().ifBlank { null },
                page = 1,
                pageSize = 50
            )
        ).fold(
            onSuccess = { productResults = it.items; productLoading = false },
            onFailure = { error = it.message; productLoading = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "编辑捆池" else "新建捆池") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = { showDelete = true }) {
                            Icon(Icons.Default.Delete, "删除捆池", tint = Error)
                        }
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
        if (loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Primary)
            }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).background(Background)) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactTextField(name, { name = it }, "名称 *", modifier = Modifier.fillMaxWidth())
                        CompactTextField(code, { code = it }, "编码", placeholder = "留空自动生成", modifier = Modifier.fillMaxWidth())
                        CompactTextField(
                            description, { description = it }, "描述",
                            singleLine = false, minLines = 2, modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("状态", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                            FilterChip(selected = status == "active", onClick = { status = "active" }, label = { Text("启用", fontSize = 12.sp) })
                            Spacer(Modifier.width(8.dp))
                            FilterChip(selected = status == "inactive", onClick = { status = "inactive" }, label = { Text("停用", fontSize = 12.sp) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactTextField(
                                minItemCount, { minItemCount = it.filter { c -> c.isDigit() } },
                                "最少件数", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            CompactTextField(
                                minAmount, { minAmount = it }, "最低金额", prefix = "¥",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("池成员（${items.size}）", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnBackground, modifier = Modifier.weight(1f))
                            TextButton(onClick = { productQuery = ""; showPicker = true }) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                Text("添加", fontSize = 12.sp)
                            }
                        }
                        if (items.isEmpty()) {
                            Text("还没有池成员", fontSize = 12.sp, color = TextSecondary)
                        } else {
                            items.forEachIndexed { index, item ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, fontSize = 13.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.code, fontSize = 11.sp, color = TextSecondary)
                                    }
                                    OutlinedIconButton(onClick = {
                                        val qty = (item.quantity - 1).coerceAtLeast(1)
                                        items = items.toMutableList().also { it[index] = item.copy(quantity = qty) }
                                    }) { Icon(Icons.Default.Remove, "减少", modifier = Modifier.size(16.dp)) }
                                    Text("${item.quantity}", modifier = Modifier.padding(horizontal = 8.dp), fontSize = 13.sp, color = Primary)
                                    OutlinedIconButton(onClick = {
                                        items = items.toMutableList().also { it[index] = item.copy(quantity = item.quantity + 1) }
                                    }) { Icon(Icons.Default.Add, "增加", modifier = Modifier.size(16.dp)) }
                                    IconButton(onClick = { items = items.toMutableList().also { it.removeAt(index) } }) {
                                        Icon(Icons.Default.Close, "移除", tint = Error, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (error != null) {
                    Text(error!!, color = Error, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
                }
                Spacer(Modifier.height(8.dp))
            }

            Surface(shadowElevation = 8.dp) {
                Button(
                    onClick = {
                        if (saving) return@Button
                        if (name.isBlank()) { error = "请输入名称"; return@Button }
                        if (items.isEmpty()) { error = "请至少添加一个池成员"; return@Button }
                        saving = true
                        error = null
                        scope.launch {
                            val itemReqs = items.map { BundlePoolItemReq(it.id, it.quantity) }
                            val result = if (poolId == null) {
                                repo.create(
                                    CreateBundlePoolReq(
                                        inventoryId = inventoryId,
                                        code = code.ifBlank { "pool_${System.currentTimeMillis()}" },
                                        name = name.trim(),
                                        description = description.ifBlank { null },
                                        status = status,
                                        minItemCount = minItemCount.toIntOrNull() ?: 1,
                                        minAmount = minAmount.toDoubleOrNull() ?: 0.0,
                                        items = itemReqs
                                    )
                                )
                            } else {
                                repo.update(
                                    UpdateBundlePoolReq(
                                        id = poolId,
                                        code = code.trim(),
                                        name = name.trim(),
                                        description = description.ifBlank { null },
                                        status = status,
                                        minItemCount = minItemCount.toIntOrNull() ?: 1,
                                        minAmount = minAmount.toDoubleOrNull() ?: 0.0,
                                        items = itemReqs
                                    )
                                )
                            }
                            saving = false
                            result.fold(
                                onSuccess = { SyncEventBus.notifyRefresh(); onBack() },
                                onFailure = { error = it.message }
                            )
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().padding(12.dp).height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = OnPrimary)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("保存捆池")
                }
            }
        }
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("添加池成员") },
            text = {
                Column(Modifier.heightIn(max = 520.dp)) {
                    OutlinedTextField(
                        value = productQuery,
                        onValueChange = { productQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("搜索商品名称、编码", fontSize = 13.sp) }
                    )
                    Spacer(Modifier.height(8.dp))
                    when {
                        productLoading -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Primary)
                        }
                        productResults.isEmpty() -> Text("没有匹配的商品", fontSize = 13.sp, color = TextSecondary)
                        else -> LazyColumn(Modifier.heightIn(max = 420.dp)) {
                            items(productResults, key = { it.id }) { product ->
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            if (items.none { it.id == product.id }) {
                                                items = items + PoolDraftItem(product.id, product.name, product.code)
                                            }
                                            showPicker = false
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(product.name, fontSize = 13.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${product.code} · 库存 ${product.quantity}", fontSize = 11.sp, color = TextSecondary)
                                    }
                                    Icon(Icons.Default.Add, null, tint = Primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("关闭") } },
            shape = RoundedCornerShape(12.dp)
        )
    }

    if (showDelete && poolId != null) {
        ConfirmDialog(
            title = "删除捆池",
            message = "确定删除「${name.ifBlank { "该捆池" }}」？被捆引用的捆池无法删除。",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                showDelete = false
                scope.launch {
                    repo.delete(poolId).fold(
                        onSuccess = { SyncEventBus.notifyRefresh(); onBack() },
                        onFailure = { error = it.message }
                    )
                }
            },
            onDismiss = { showDelete = false }
        )
    }
}
