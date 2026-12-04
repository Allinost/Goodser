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
import com.goodser.app.data.repository.ComboRepository
import com.goodser.app.data.repository.ProductRepository
import com.goodser.app.data.repository.TaxonomyRepository
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.components.CompactTextField
import com.goodser.app.ui.components.EmptyState
import com.goodser.app.ui.components.SearchBar
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

private data class ComboDraftItem(
    val type: String,
    val id: String,
    val name: String,
    val code: String,
    val quantity: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComboEditScreen(
    comboId: String?,
    inventoryId: String,
    onBack: () -> Unit
) {
    val comboRepo = remember { ComboRepository() }
    val productRepo = remember { ProductRepository() }
    val taxonomyRepo = remember { TaxonomyRepository() }
    val scope = rememberCoroutineScope()
    val isEditing = comboId != null

    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("active") }
    var items by remember { mutableStateOf<List<ComboDraftItem>>(emptyList()) }
    var loading by remember { mutableStateOf(isEditing) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf(false) }

    var showProductPicker by remember { mutableStateOf(false) }
    var showBundlePicker by remember { mutableStateOf(false) }
    var productQuery by remember { mutableStateOf("") }
    var productResults by remember { mutableStateOf<List<Product>>(emptyList()) }
    var productLoading by remember { mutableStateOf(false) }
    var bundles by remember { mutableStateOf<List<Bundle>>(emptyList()) }
    var bundleLoading by remember { mutableStateOf(false) }

    LaunchedEffect(comboId) {
        if (comboId != null) {
            loading = true
            comboRepo.get(comboId).fold(
                onSuccess = { combo ->
                    name = combo.name
                    code = combo.code
                    description = combo.description.orEmpty()
                    price = combo.price.takeIf { it > 0 }?.toString() ?: ""
                    status = combo.status.ifBlank { "active" }
                    items = combo.items.map { item ->
                        ComboDraftItem(
                            type = item.itemType.ifBlank { if (item.bundleId.isNullOrBlank()) "product" else "bundle" },
                            id = item.productId ?: item.bundleId.orEmpty(),
                            name = item.productName ?: item.bundleName ?: "未命名",
                            code = item.productCode.orEmpty(),
                            quantity = item.quantity.coerceAtLeast(1)
                        )
                    }
                    loading = false
                },
                onFailure = { error = it.message; loading = false }
            )
        }
    }

    LaunchedEffect(showProductPicker, productQuery) {
        if (!showProductPicker) return@LaunchedEffect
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

    LaunchedEffect(showBundlePicker) {
        if (!showBundlePicker) return@LaunchedEffect
        bundleLoading = true
        taxonomyRepo.bundles(inventoryId).fold(
            onSuccess = { bundles = it; bundleLoading = false },
            onFailure = { error = it.message; bundleLoading = false }
        )
    }

    fun addItem(type: String, id: String, itemName: String, itemCode: String) {
        val existing = items.indexOfFirst { it.type == type && it.id == id }
        items = if (existing >= 0) {
            items.toMutableList().also {
                it[existing] = it[existing].copy(quantity = it[existing].quantity + 1)
            }
        } else {
            items + ComboDraftItem(type, id, itemName, itemCode, 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "编辑组合包" else "新建组合包") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = { showDelete = true }) {
                            Icon(Icons.Default.Delete, "删除组合包", tint = Error)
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
                        CompactTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "名称 *",
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompactTextField(
                            value = code,
                            onValueChange = { code = it },
                            label = "编码",
                            placeholder = "留空自动生成",
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompactTextField(
                            value = price,
                            onValueChange = { price = it },
                            label = "价格",
                            prefix = "¥",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompactTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = "描述",
                            singleLine = false,
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("状态", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                            FilterChip(
                                selected = status == "active",
                                onClick = { status = "active" },
                                label = { Text("启用", fontSize = 12.sp) }
                            )
                            Spacer(Modifier.width(8.dp))
                            FilterChip(
                                selected = status == "inactive",
                                onClick = { status = "inactive" },
                                label = { Text("停用", fontSize = 12.sp) }
                            )
                        }
                    }
                }

                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "组合内容（${items.size}）",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = OnBackground,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { productQuery = ""; showProductPicker = true }) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                Text("商品", fontSize = 12.sp)
                            }
                            TextButton(onClick = { showBundlePicker = true }) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                Text("捆", fontSize = 12.sp)
                            }
                        }
                        if (items.isEmpty()) {
                            EmptyState(
                                title = "还没有组合内容",
                                description = "添加商品或捆到组合包",
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            items.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = OnBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${if (item.type == "bundle") "捆" else "商品"}${item.code.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    OutlinedIconButton(
                                        onClick = {
                                            val qty = (item.quantity - 1).coerceAtLeast(1)
                                            items = items.toMutableList().also { it[index] = item.copy(quantity = qty) }
                                        }
                                    ) {
                                        Icon(Icons.Default.Remove, "减少", modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        "${item.quantity}",
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        fontSize = 13.sp,
                                        color = Primary
                                    )
                                    OutlinedIconButton(
                                        onClick = {
                                            items = items.toMutableList().also {
                                                it[index] = item.copy(quantity = item.quantity + 1)
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Add, "增加", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = {
                                        items = items.toMutableList().also { it.removeAt(index) }
                                    }) {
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
                        if (name.isBlank()) {
                            error = "请输入名称"
                            return@Button
                        }
                        if (items.isEmpty()) {
                            error = "请至少添加一个组合内容"
                            return@Button
                        }
                        saving = true
                        error = null
                        scope.launch {
                            val itemReqs = items.map {
                                ComboItemReq(
                                    itemType = it.type,
                                    productId = if (it.type == "product") it.id else "",
                                    bundleId = if (it.type == "bundle") it.id else "",
                                    quantity = it.quantity
                                )
                            }
                            val result = if (comboId == null) {
                                comboRepo.create(
                                    inventoryId,
                                    CreateComboReq(
                                        inventoryId = inventoryId,
                                        code = code.ifBlank { "combo_${System.currentTimeMillis()}" },
                                        name = name.trim(),
                                        description = description.ifBlank { null },
                                        price = price.toDoubleOrNull() ?: 0.0,
                                        status = status,
                                        items = itemReqs
                                    )
                                )
                            } else {
                                comboRepo.update(
                                    UpdateComboReq(
                                        id = comboId,
                                        code = code.trim(),
                                        name = name.trim(),
                                        description = description.ifBlank { null },
                                        price = price.toDoubleOrNull() ?: 0.0,
                                        status = status,
                                        items = itemReqs
                                    )
                                )
                            }
                            saving = false
                            result.fold(
                                onSuccess = {
                                    SyncEventBus.notifyRefresh()
                                    onBack()
                                },
                                onFailure = { error = it.message }
                            )
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().padding(12.dp).height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = OnPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("保存组合包")
                }
            }
        }
    }

    if (showProductPicker) {
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("添加商品") },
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
                        productLoading -> Box(
                            Modifier.fillMaxWidth().height(120.dp),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator(color = Primary) }
                        productResults.isEmpty() -> Text("没有匹配的商品", fontSize = 13.sp, color = TextSecondary)
                        else -> LazyColumn(Modifier.heightIn(max = 420.dp)) {
                            items(productResults, key = { it.id }) { product ->
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            addItem("product", product.id, product.name, product.code)
                                            showProductPicker = false
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(product.name, fontSize = 13.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${product.code} · 库存 ${product.quantity}",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    Icon(Icons.Default.Add, null, tint = Primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProductPicker = false }) { Text("关闭") }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }

    if (showBundlePicker) {
        AlertDialog(
            onDismissRequest = { showBundlePicker = false },
            title = { Text("添加捆") },
            text = {
                Column(Modifier.heightIn(max = 520.dp)) {
                    when {
                        bundleLoading -> Box(
                            Modifier.fillMaxWidth().height(120.dp),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator(color = Primary) }
                        bundles.isEmpty() -> Text("暂无捆模板", fontSize = 13.sp, color = TextSecondary)
                        else -> LazyColumn(Modifier.heightIn(max = 440.dp)) {
                            items(bundles, key = { it.id }) { bundle ->
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            addItem("bundle", bundle.id, bundle.name, bundle.code)
                                            showBundlePicker = false
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(bundle.name, fontSize = 13.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${bundle.code} · 可用 ${bundle.availability}",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    Icon(Icons.Default.Add, null, tint = Primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBundlePicker = false }) { Text("关闭") }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }

    if (showDelete && comboId != null) {
        ConfirmDialog(
            title = "删除组合包",
            message = "确定删除「${name.ifBlank { "该组合包" }}」？此操作不可恢复。",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                showDelete = false
                scope.launch {
                    comboRepo.delete(comboId).fold(
                        onSuccess = {
                            SyncEventBus.notifyRefresh()
                            onBack()
                        },
                        onFailure = { error = it.message }
                    )
                }
            },
            onDismiss = { showDelete = false }
        )
    }
}
