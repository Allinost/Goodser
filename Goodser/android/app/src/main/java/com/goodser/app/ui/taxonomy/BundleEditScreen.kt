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
import com.goodser.app.data.repository.BundleRepository
import com.goodser.app.data.repository.DictionaryRepository
import com.goodser.app.data.repository.ProductRepository
import com.goodser.app.data.repository.StatusCodeRepository
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.components.CompactDropdown
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.components.CompactTextField
import com.goodser.app.ui.components.EmptyState
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

private data class BundleDraftProduct(
    val id: String,
    val name: String,
    val code: String,
    val quantity: Int = 1
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BundleEditScreen(
    bundleId: String?,
    inventoryId: String,
    onBack: () -> Unit
) {
    val bundleRepo = remember { BundleRepository() }
    val poolRepo = remember { BundlePoolRepository() }
    val productRepo = remember { ProductRepository() }
    val dictionaryRepo = remember { DictionaryRepository() }
    val statusCodeRepo = remember { StatusCodeRepository() }
    val scope = rememberCoroutineScope()
    val isEditing = bundleId != null

    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("active") }
    var priceMode by remember { mutableStateOf("sum") }
    var fixedPrice by remember { mutableStateOf("") }
    var minMainQuantity by remember { mutableStateOf("1") }
    var minSubQuantity by remember { mutableStateOf("0") }
    var maxSubQuantity by remember { mutableStateOf("0") }
    var mainProducts by remember { mutableStateOf<List<BundleDraftProduct>>(emptyList()) }
    var subProducts by remember { mutableStateOf<List<BundleDraftProduct>>(emptyList()) }
    var useMainFilter by remember { mutableStateOf(false) }
    var filterSeriesId by remember { mutableStateOf("") }
    var filterCharacterId by remember { mutableStateOf("") }
    var filterSetTypeId by remember { mutableStateOf("") }
    var filterProductTypeId by remember { mutableStateOf("") }
    var filterStatusCode by remember { mutableStateOf("") }
    var filterKeyword by remember { mutableStateOf("") }
    var pools by remember { mutableStateOf<List<BundlePool>>(emptyList()) }
    var poolId by remember { mutableStateOf("") }
    var seriesOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var characterOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var setTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var productTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var statusCodes by remember { mutableStateOf<List<StatusCode>>(emptyList()) }
    var loading by remember { mutableStateOf(isEditing) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf(false) }

    var showPicker by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf("main") }
    var productQuery by remember { mutableStateOf("") }
    var productResults by remember { mutableStateOf<List<Product>>(emptyList()) }
    var productLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        dictionaryRepo.load("series").onSuccess { seriesOptions = it }
        dictionaryRepo.load("character").onSuccess { characterOptions = it }
        dictionaryRepo.load("set_type").onSuccess { setTypeOptions = it }
        dictionaryRepo.load("product_type").onSuccess { productTypeOptions = it }
        statusCodeRepo.loadStatusCodes().onSuccess { statusCodes = it }
        poolRepo.list(inventoryId).onSuccess { pools = it }
    }

    LaunchedEffect(bundleId) {
        if (bundleId != null) {
            loading = true
            bundleRepo.get(bundleId).fold(
                onSuccess = { bundle ->
                    name = bundle.name
                    code = bundle.code
                    description = bundle.description.orEmpty()
                    status = bundle.status.ifBlank { "active" }
                    priceMode = bundle.priceMode.ifBlank { "sum" }
                    fixedPrice = bundle.fixedPrice.takeIf { it > 0 }?.toString() ?: ""
                    minMainQuantity = bundle.minMainQuantity.toString()
                    minSubQuantity = bundle.minSubQuantity.toString()
                    maxSubQuantity = bundle.maxSubQuantity.toString()
                    poolId = bundle.poolId.orEmpty()
                    bundle.mainFilter?.let { filter ->
                        useMainFilter = true
                        filterSeriesId = filter.seriesId
                        filterCharacterId = filter.characterId
                        filterSetTypeId = filter.setTypeId
                        filterProductTypeId = filter.productTypeId
                        filterStatusCode = filter.statusCode
                        filterKeyword = filter.keyword
                    }
                    mainProducts = bundle.mainProducts.map {
                        BundleDraftProduct(it.productId, it.productName, it.productCode, it.defaultQuantity.coerceAtLeast(1))
                    }
                    subProducts = bundle.subProducts.map {
                        BundleDraftProduct(it.productId, it.productName, it.productCode, it.defaultQuantity.coerceAtLeast(1))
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

    fun addProduct(product: Product) {
        if (pickerTarget == "main") {
            if (mainProducts.none { it.id == product.id }) {
                mainProducts = mainProducts + BundleDraftProduct(product.id, product.name, product.code)
            }
        } else {
            if (subProducts.none { it.id == product.id }) {
                subProducts = subProducts + BundleDraftProduct(product.id, product.name, product.code, 1)
            }
        }
        showPicker = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "编辑捆" else "新建捆") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = { showDelete = true }) {
                            Icon(Icons.Default.Delete, "删除捆", tint = Error)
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
                        Text("主商品来源", fontSize = 13.sp, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !useMainFilter,
                                onClick = { useMainFilter = false },
                                label = { Text("指定商品", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = useMainFilter,
                                onClick = { useMainFilter = true },
                                label = { Text("筛选条件", fontSize = 12.sp) }
                            )
                        }
                        if (useMainFilter) {
                            CompactDropdown(
                                "系列",
                                seriesOptions.firstOrNull { it.id == filterSeriesId }?.name ?: "不限",
                                listOf("" to "不限") + seriesOptions.map { it.id to it.name },
                                { filterSeriesId = it },
                                Modifier.fillMaxWidth()
                            )
                            CompactDropdown(
                                "角色",
                                characterOptions.firstOrNull { it.id == filterCharacterId }?.name ?: "不限",
                                listOf("" to "不限") + characterOptions.map { it.id to it.name },
                                { filterCharacterId = it },
                                Modifier.fillMaxWidth()
                            )
                            CompactDropdown(
                                "套装类型",
                                setTypeOptions.firstOrNull { it.id == filterSetTypeId }?.name ?: "不限",
                                listOf("" to "不限") + setTypeOptions.map { it.id to it.name },
                                { filterSetTypeId = it },
                                Modifier.fillMaxWidth()
                            )
                            CompactDropdown(
                                "商品类型",
                                productTypeOptions.firstOrNull { it.id == filterProductTypeId }?.name ?: "不限",
                                listOf("" to "不限") + productTypeOptions.map { it.id to it.name },
                                { filterProductTypeId = it },
                                Modifier.fillMaxWidth()
                            )
                            CompactDropdown(
                                "状态编码",
                                filterStatusCode.ifBlank { "不限" },
                                listOf("" to "不限") + statusCodes.map { it.code to it.code },
                                { filterStatusCode = it },
                                Modifier.fillMaxWidth()
                            )
                            CompactTextField(
                                filterKeyword, { filterKeyword = it }, "关键词",
                                placeholder = "商品名称/编码",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        CompactDropdown(
                            "捆池（可选）",
                            pools.firstOrNull { it.id == poolId }?.name ?: "不使用",
                            listOf("" to "不使用") + pools.map { it.id to it.name },
                            { poolId = it },
                            Modifier.fillMaxWidth()
                        )
                        Text("计价方式", fontSize = 13.sp, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = priceMode == "sum", onClick = { priceMode = "sum" }, label = { Text("合计", fontSize = 12.sp) })
                            FilterChip(selected = priceMode == "fixed", onClick = { priceMode = "fixed" }, label = { Text("固定价", fontSize = 12.sp) })
                            FilterChip(selected = priceMode == "main_only", onClick = { priceMode = "main_only" }, label = { Text("只收主商品", fontSize = 12.sp) })
                        }
                        if (priceMode == "fixed") {
                            CompactTextField(
                                fixedPrice, { fixedPrice = it }, "固定价", prefix = "¥",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactTextField(
                                minMainQuantity, { minMainQuantity = it.filter { c -> c.isDigit() } },
                                "主商品最少", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            CompactTextField(
                                minSubQuantity, { minSubQuantity = it.filter { c -> c.isDigit() } },
                                "副区最少", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            CompactTextField(
                                maxSubQuantity, { maxSubQuantity = it.filter { c -> c.isDigit() } },
                                "副区最多", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (!useMainFilter) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("主商品（${mainProducts.size}）", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnBackground, modifier = Modifier.weight(1f))
                                TextButton(onClick = { pickerTarget = "main"; productQuery = ""; showPicker = true }) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                    Text("添加", fontSize = 12.sp)
                                }
                            }
                            if (mainProducts.isEmpty()) {
                                Text("还没有主商品", fontSize = 12.sp, color = TextSecondary)
                            } else {
                                mainProducts.forEachIndexed { index, product ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(product.name, fontSize = 13.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(product.code, fontSize = 11.sp, color = TextSecondary)
                                        }
                                        IconButton(onClick = { mainProducts = mainProducts.toMutableList().also { it.removeAt(index) } }) {
                                            Icon(Icons.Default.Close, "移除", tint = Error, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (poolId.isNotBlank()) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "已绑定捆池：${pools.firstOrNull { it.id == poolId }?.name ?: poolId}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("副区商品将由捆池成员自动生成，保存后以捆池配置为准。", fontSize = 12.sp, color = TextSecondary)
                        }
                    }
                } else {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("副区商品（${subProducts.size}）", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnBackground, modifier = Modifier.weight(1f))
                                TextButton(onClick = { pickerTarget = "sub"; productQuery = ""; showPicker = true }) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                    Text("添加", fontSize = 12.sp)
                                }
                            }
                            if (subProducts.isEmpty()) {
                                Text("还没有副区商品", fontSize = 12.sp, color = TextSecondary)
                            } else {
                                subProducts.forEachIndexed { index, product ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(product.name, fontSize = 13.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(product.code, fontSize = 11.sp, color = TextSecondary)
                                        }
                                        OutlinedIconButton(onClick = {
                                            val qty = (product.quantity - 1).coerceAtLeast(1)
                                            subProducts = subProducts.toMutableList().also { it[index] = product.copy(quantity = qty) }
                                        }) { Icon(Icons.Default.Remove, "减少", modifier = Modifier.size(16.dp)) }
                                        Text("${product.quantity}", modifier = Modifier.padding(horizontal = 8.dp), fontSize = 13.sp, color = Primary)
                                        OutlinedIconButton(onClick = {
                                            subProducts = subProducts.toMutableList().also { it[index] = product.copy(quantity = product.quantity + 1) }
                                        }) { Icon(Icons.Default.Add, "增加", modifier = Modifier.size(16.dp)) }
                                        IconButton(onClick = { subProducts = subProducts.toMutableList().also { it.removeAt(index) } }) {
                                            Icon(Icons.Default.Close, "移除", tint = Error, modifier = Modifier.size(16.dp))
                                        }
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
                        if (useMainFilter) {
                            val hasFilter = listOf(
                                filterSeriesId, filterCharacterId, filterSetTypeId,
                                filterProductTypeId, filterStatusCode, filterKeyword
                            ).any { it.isNotBlank() }
                            if (!hasFilter) { error = "请至少设置一个主商品筛选条件"; return@Button }
                        } else if (mainProducts.isEmpty()) {
                            error = "请至少添加一个主商品"
                            return@Button
                        }
                        saving = true
                        error = null
                        scope.launch {
                            val mainIds = if (useMainFilter) emptyList() else mainProducts.map { it.id }
                            val mainFilter = if (useMainFilter) {
                                BundleMainFilter(
                                    seriesId = filterSeriesId,
                                    characterId = filterCharacterId,
                                    setTypeId = filterSetTypeId,
                                    productTypeId = filterProductTypeId,
                                    statusCode = filterStatusCode,
                                    keyword = filterKeyword
                                )
                            } else null
                            val subReqs = if (poolId.isNotBlank()) emptyList() else subProducts.map { BundleSubItemReq(it.id, it.quantity) }
                            val result = if (bundleId == null) {
                                bundleRepo.create(
                                    inventoryId,
                                    CreateBundleReq(
                                        inventoryId = inventoryId,
                                        code = code.ifBlank { "bundle_${System.currentTimeMillis()}" },
                                        name = name.trim(),
                                        description = description.ifBlank { null },
                                        status = status,
                                        mainProductIds = mainIds,
                                        mainFilter = mainFilter,
                                        poolId = poolId.ifBlank { null },
                                        subProducts = subReqs,
                                        minMainQuantity = minMainQuantity.toIntOrNull() ?: 1,
                                        minSubQuantity = minSubQuantity.toIntOrNull() ?: 0,
                                        maxSubQuantity = maxSubQuantity.toIntOrNull() ?: 0,
                                        priceMode = priceMode,
                                        fixedPrice = fixedPrice.toDoubleOrNull() ?: 0.0
                                    )
                                )
                            } else {
                                bundleRepo.update(
                                    UpdateBundleReq(
                                        id = bundleId,
                                        code = code.trim(),
                                        name = name.trim(),
                                        description = description.ifBlank { null },
                                        status = status,
                                        mainProductIds = mainIds,
                                        mainFilter = mainFilter,
                                        poolId = poolId.ifBlank { null },
                                        subProducts = subReqs,
                                        minMainQuantity = minMainQuantity.toIntOrNull() ?: 1,
                                        minSubQuantity = minSubQuantity.toIntOrNull() ?: 0,
                                        maxSubQuantity = maxSubQuantity.toIntOrNull() ?: 0,
                                        priceMode = priceMode,
                                        fixedPrice = fixedPrice.toDoubleOrNull() ?: 0.0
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
                    Text("保存捆")
                }
            }
        }
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(if (pickerTarget == "main") "添加主商品" else "添加副区商品") },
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
                                    modifier = Modifier.fillMaxWidth().clickable { addProduct(product) }.padding(vertical = 8.dp),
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

    if (showDelete && bundleId != null) {
        ConfirmDialog(
            title = "删除捆",
            message = "确定删除「${name.ifBlank { "该捆" }}」？此操作不可恢复。",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                showDelete = false
                scope.launch {
                    bundleRepo.delete(bundleId).fold(
                        onSuccess = { SyncEventBus.notifyRefresh(); onBack() },
                        onFailure = { error = it.message }
                    )
                }
            },
            onDismiss = { showDelete = false }
        )
    }
}
