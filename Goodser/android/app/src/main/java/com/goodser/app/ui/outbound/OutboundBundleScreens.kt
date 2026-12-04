package com.goodser.app.ui.outbound

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import com.goodser.app.data.repository.OrderRepository
import com.goodser.app.data.repository.TaxonomyRepository
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.components.CompactDropdown
import com.goodser.app.ui.components.CompactTextField
import com.goodser.app.ui.components.EmptyState
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

private data class ComboBundleDraft(
    val mainProductId: String = "",
    val mainQuantity: Int = 1,
    val subQuantities: Map<String, Int> = emptyMap()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BundleOutboundScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit
) {
    val repo = remember { OrderRepository() }
    val taxonomyRepo = remember { TaxonomyRepository() }
    val scope = rememberCoroutineScope()

    var bundles by remember { mutableStateOf<List<Bundle>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var bundleId by remember { mutableStateOf("") }
    var mainProductId by remember { mutableStateOf("") }
    var mainQuantity by remember { mutableStateOf("1") }
    var bundleQuantity by remember { mutableStateOf("1") }
    var subQuantities by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var orderInfo by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<BundlePreviewResp?>(null) }
    var previewLoading by remember { mutableStateOf(false) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(inventoryId) {
        if (inventoryId.isBlank()) {
            loading = false
            loadError = "请先选择库存目录"
            return@LaunchedEffect
        }
        loading = true
        taxonomyRepo.bundles(inventoryId).fold(
            onSuccess = { bundles = it; loading = false },
            onFailure = { loadError = it.message; loading = false }
        )
    }

    val selectedBundle = bundles.find { it.id == bundleId }

    LaunchedEffect(bundleId, bundles) {
        val bundle = selectedBundle ?: return@LaunchedEffect
        mainProductId = bundle.mainProducts.firstOrNull()?.productId.orEmpty()
        subQuantities = bundle.subProducts.associate { it.productId to 0 }
        preview = null
        previewError = null
    }

    fun buildSubItems(bundle: Bundle): List<BundleOrderSubItem> =
        bundle.subProducts.mapNotNull { item ->
            val qty = subQuantities[item.productId] ?: 0
            if (qty > 0) BundleOrderSubItem(item.productId, qty) else null
        }

    fun refreshPreview() {
        val bundle = selectedBundle ?: return
        if (mainProductId.isBlank()) return
        previewLoading = true
        previewError = null
        scope.launch {
            repo.previewBundle(
                bundle.id,
                BundlePreviewReq(
                    mainProductId = mainProductId,
                    mainQuantity = mainQuantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    quantity = bundleQuantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    subItems = buildSubItems(bundle)
                )
            ).fold(
                onSuccess = { preview = it; previewLoading = false },
                onFailure = { preview = null; previewError = it.message; previewLoading = false }
            )
        }
    }

    fun submit() {
        val bundle = selectedBundle ?: return
        if (submitting) return
        val mainQty = mainQuantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val qty = bundleQuantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
        if (mainProductId.isBlank()) {
            error = "请选择主商品"
            return
        }
        submitting = true
        error = null
        scope.launch {
            repo.create(
                CreateOutboundReq(
                    inventoryId = inventoryId,
                    orderNo = "OUT",
                    type = "outbound",
                    orderInfo = orderInfo.ifBlank { null },
                    remark = remark.ifBlank { null },
                    items = emptyList(),
                    bundle = BundleOrderSelection(
                        bundleId = bundle.id,
                        mainProductId = mainProductId,
                        mainQuantity = mainQty,
                        quantity = qty,
                        subItems = buildSubItems(bundle)
                    )
                )
            ).fold(
                onSuccess = {
                    submitting = false
                    SyncEventBus.notifyRefresh()
                    onBack()
                },
                onFailure = {
                    submitting = false
                    error = it.message ?: "创建出库单失败"
                }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("按捆出库") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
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
        if (loadError != null || bundles.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                EmptyState(
                    title = "暂无可出库的捆",
                    description = loadError ?: "请先在捆管理里创建并配置捆",
                    modifier = Modifier.weight(1f)
                )
            }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).background(Background)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(inventoryName.ifBlank { "当前库存" }, fontSize = 13.sp, color = TextSecondary)
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactDropdown(
                            "选择捆 *",
                            selectedBundle?.name ?: "请选择",
                            bundles.map { it.id to "${it.name}（${it.code}）" },
                            { bundleId = it },
                            Modifier.fillMaxWidth()
                        )
                        CompactTextField(orderInfo, { orderInfo = it }, "订单信息（可选）", modifier = Modifier.fillMaxWidth())
                        CompactTextField(remark, { remark = it }, "订单备注（可选）", singleLine = false, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                }

                if (selectedBundle != null) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("捆配置", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground)
                            CompactDropdown(
                                "主商品 *",
                                selectedBundle.mainProducts.firstOrNull { it.productId == mainProductId }?.productName ?: "请选择",
                                selectedBundle.mainProducts.map {
                                    it.productId to "${it.productName}（可用 ${it.available}）"
                                },
                                {
                                    mainProductId = it
                                    preview = null
                                },
                                Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CompactTextField(
                                    mainQuantity, { mainQuantity = it.filter { c -> c.isDigit() } },
                                    "主商品数量 / 单捆",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                CompactTextField(
                                    bundleQuantity, { bundleQuantity = it.filter { c -> c.isDigit() } },
                                    "捆数",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("副区商品数量 / 单捆", fontWeight = FontWeight.Medium, fontSize = 14.sp, color = OnBackground)
                            Spacer(Modifier.height(6.dp))
                            selectedBundle.subProducts.forEach { item ->
                                val qty = subQuantities[item.productId] ?: 0
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.productName, fontSize = 13.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.productCode} · 可用 ${item.available}", fontSize = 11.sp, color = TextSecondary)
                                    }
                                    OutlinedIconButton(onClick = {
                                        subQuantities = subQuantities + (item.productId to (qty - 1).coerceAtLeast(0))
                                        preview = null
                                    }) { Icon(Icons.Default.Remove, "减少", modifier = Modifier.size(16.dp)) }
                                    Text("$qty", modifier = Modifier.padding(horizontal = 8.dp), fontSize = 13.sp, color = Primary)
                                    OutlinedIconButton(onClick = {
                                        subQuantities = subQuantities + (item.productId to (qty + 1).coerceAtMost(item.available.coerceAtLeast(qty + 1)))
                                        preview = null
                                    }) { Icon(Icons.Default.Add, "增加", modifier = Modifier.size(16.dp)) }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { refreshPreview() }, enabled = !previewLoading) {
                            if (previewLoading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Text("计算价格")
                        }
                        preview?.let {
                            Text(
                                "单捆 ¥${"%.2f".format(it.unitPrice)} · ${it.quantity} 捆 · 总价 ¥${"%.2f".format(it.totalPrice)}",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    previewError?.let { Text(it, color = Error, fontSize = 12.sp) }
                    error?.let { Text(it, color = Error, fontSize = 13.sp) }
                }
            }

            Surface(shadowElevation = 8.dp) {
                Button(
                    onClick = { submit() },
                    enabled = selectedBundle != null && !submitting,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (submitting) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = OnPrimary, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("确认按捆出库")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComboOutboundScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit
) {
    val repo = remember { OrderRepository() }
    val taxonomyRepo = remember { TaxonomyRepository() }
    val scope = rememberCoroutineScope()

    var combos by remember { mutableStateOf<List<Combo>>(emptyList()) }
    var bundles by remember { mutableStateOf<List<Bundle>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var comboId by remember { mutableStateOf("") }
    var comboQuantity by remember { mutableStateOf("1") }
    var bundleSelections by remember { mutableStateOf<Map<String, ComboBundleDraft>>(emptyMap()) }
    var orderInfo by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(inventoryId) {
        if (inventoryId.isBlank()) {
            loading = false
            loadError = "请先选择库存目录"
            return@LaunchedEffect
        }
        loading = true
        taxonomyRepo.combos(inventoryId).fold(
            onSuccess = { combos = it },
            onFailure = { loadError = it.message }
        )
        taxonomyRepo.bundles(inventoryId).onSuccess { bundles = it }
        loading = false
    }

    val selectedCombo = combos.find { it.id == comboId }

    LaunchedEffect(comboId, combos, bundles) {
        val combo = selectedCombo ?: return@LaunchedEffect
        val next = mutableMapOf<String, ComboBundleDraft>()
        combo.items.forEach { item ->
            val bundleId = item.bundleId
            if (!bundleId.isNullOrBlank()) {
                val bundle = bundles.find { it.id == bundleId }
                next[bundleId] = ComboBundleDraft(
                    mainProductId = bundle?.mainProducts?.firstOrNull()?.productId.orEmpty(),
                    mainQuantity = 1,
                    subQuantities = bundle?.subProducts?.associate { it.productId to 0 }.orEmpty()
                )
            }
        }
        bundleSelections = next
    }

    fun updateBundle(bundleId: String, transform: (ComboBundleDraft) -> ComboBundleDraft) {
        val current = bundleSelections[bundleId] ?: ComboBundleDraft()
        bundleSelections = bundleSelections + (bundleId to transform(current))
    }

    fun submit() {
        val combo = selectedCombo ?: return
        if (submitting) return
        val selections = mutableListOf<ComboBundleSelection>()
        for (item in combo.items) {
            val bundleId = item.bundleId
            if (!bundleId.isNullOrBlank()) {
                val draft = bundleSelections[bundleId] ?: ComboBundleDraft()
                if (draft.mainProductId.isBlank()) {
                    error = "请为组合包内的捆选择主商品"
                    return
                }
                val bundle = bundles.find { it.id == bundleId }
                val subItems = bundle?.subProducts.orEmpty().mapNotNull { sub ->
                    val qty = draft.subQuantities[sub.productId] ?: 0
                    if (qty > 0) BundleOrderSubItem(sub.productId, qty) else null
                }
                selections.add(
                    ComboBundleSelection(
                        bundleId = bundleId,
                        mainProductId = draft.mainProductId,
                        mainQuantity = draft.mainQuantity,
                        subItems = subItems
                    )
                )
            }
        }
        submitting = true
        error = null
        scope.launch {
            repo.create(
                CreateOutboundReq(
                    inventoryId = inventoryId,
                    orderNo = "OUT",
                    type = "outbound",
                    orderInfo = orderInfo.ifBlank { null },
                    remark = remark.ifBlank { null },
                    items = emptyList(),
                    comboId = combo.id,
                    comboQuantity = comboQuantity.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    comboBundles = selections
                )
            ).fold(
                onSuccess = {
                    submitting = false
                    SyncEventBus.notifyRefresh()
                    onBack()
                },
                onFailure = {
                    submitting = false
                    error = it.message ?: "创建出库单失败"
                }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("按组合包出库") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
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
        if (loadError != null || combos.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                EmptyState(
                    title = "暂无可出库的组合包",
                    description = loadError ?: "请先在组合包管理里创建组合包",
                    modifier = Modifier.weight(1f)
                )
            }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).background(Background)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(inventoryName.ifBlank { "当前库存" }, fontSize = 13.sp, color = TextSecondary)
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactDropdown(
                            "选择组合包 *",
                            selectedCombo?.name ?: "请选择",
                            combos.map { it.id to "${it.name}（${it.code}）" },
                            { comboId = it },
                            Modifier.fillMaxWidth()
                        )
                        CompactTextField(
                            comboQuantity, { comboQuantity = it.filter { c -> c.isDigit() } },
                            "组合包数量",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompactTextField(orderInfo, { orderInfo = it }, "订单信息（可选）", modifier = Modifier.fillMaxWidth())
                        CompactTextField(remark, { remark = it }, "订单备注（可选）", singleLine = false, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                }

                selectedCombo?.let { combo ->
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("组合内容", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground)
                            combo.items.forEach { item ->
                                if (item.itemType == "bundle" || !item.bundleId.isNullOrBlank()) {
                                    val bundleId = item.bundleId.orEmpty()
                                    val bundle = bundles.find { it.id == bundleId }
                                    val draft = bundleSelections[bundleId] ?: ComboBundleDraft()
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "捆：${item.bundleName ?: bundle?.name ?: bundleId} × ${item.quantity}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Primary
                                    )
                                    if (bundle == null) {
                                        Text("捆数据未找到", fontSize = 12.sp, color = Error)
                                    } else {
                                        CompactDropdown(
                                            "主商品",
                                            bundle.mainProducts.firstOrNull { it.productId == draft.mainProductId }?.productName ?: "请选择",
                                            bundle.mainProducts.map { it.productId to "${it.productName}（可用 ${it.available}）" },
                                            { selected ->
                                                updateBundle(bundleId) { draft -> draft.copy(mainProductId = selected) }
                                            },
                                            Modifier.fillMaxWidth()
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("主商品数量 / 单捆", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                                            OutlinedIconButton(onClick = {
                                                updateBundle(bundleId) { it.copy(mainQuantity = (it.mainQuantity - 1).coerceAtLeast(1)) }
                                            }) { Icon(Icons.Default.Remove, "减少", modifier = Modifier.size(16.dp)) }
                                            Text("${draft.mainQuantity}", modifier = Modifier.padding(horizontal = 8.dp), fontSize = 13.sp, color = Primary)
                                            OutlinedIconButton(onClick = {
                                                updateBundle(bundleId) { it.copy(mainQuantity = it.mainQuantity + 1) }
                                            }) { Icon(Icons.Default.Add, "增加", modifier = Modifier.size(16.dp)) }
                                        }
                                        bundle.subProducts.forEach { sub ->
                                            val qty = draft.subQuantities[sub.productId] ?: 0
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    "${sub.productName}（可用 ${sub.available}）",
                                                    fontSize = 12.sp,
                                                    color = OnBackground,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                OutlinedIconButton(onClick = {
                                                    updateBundle(bundleId) {
                                                        it.copy(subQuantities = it.subQuantities + (sub.productId to (qty - 1).coerceAtLeast(0)))
                                                    }
                                                }) { Icon(Icons.Default.Remove, "减少", modifier = Modifier.size(16.dp)) }
                                                Text("$qty", modifier = Modifier.padding(horizontal = 8.dp), fontSize = 13.sp, color = Primary)
                                                OutlinedIconButton(onClick = {
                                                    updateBundle(bundleId) {
                                                        it.copy(subQuantities = it.subQuantities + (sub.productId to qty + 1))
                                                    }
                                                }) { Icon(Icons.Default.Add, "增加", modifier = Modifier.size(16.dp)) }
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        "商品：${item.productName ?: item.productCode ?: ""} × ${item.quantity}",
                                        fontSize = 13.sp,
                                        color = OnBackground
                                    )
                                }
                            }
                        }
                    }
                }
                error?.let { Text(it, color = Error, fontSize = 13.sp) }
            }

            Surface(shadowElevation = 8.dp) {
                Button(
                    onClick = { submit() },
                    enabled = selectedCombo != null && !submitting,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (submitting) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = OnPrimary, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("确认按组合包出库")
                }
            }
        }
    }
}
