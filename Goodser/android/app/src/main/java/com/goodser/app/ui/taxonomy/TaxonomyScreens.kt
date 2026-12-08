package com.goodser.app.ui.taxonomy

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.*
import com.goodser.app.data.repository.CatalogRepository
import com.goodser.app.data.repository.ProductRepository
import com.goodser.app.data.repository.TaxonomyRepository
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.components.CompactDropdown
import com.goodser.app.ui.components.EmptyState
import com.goodser.app.ui.components.ErrorState
import com.goodser.app.ui.components.NetworkImage
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaxonomyScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Surface,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        },
        containerColor = Background
    ) { content(it) }
}

@Composable
private fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(Modifier.padding(12.dp), content = content)
    }
}

@Composable
fun SeriesScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit,
    onOpenSeries: (SeriesSummary) -> Unit = {}
) {
    val repo = remember { TaxonomyRepository() }
    var items by remember { mutableStateOf<List<SeriesSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(inventoryId, refreshKey) {
        if (inventoryId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        repo.series(inventoryId).fold(
            onSuccess = { items = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    TaxonomyScaffold("系列视图 · ${inventoryName.ifBlank { "当前库存" }}", onBack) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            items.isEmpty() -> EmptyState(title = "暂无系列", description = "商品设置系列后会在这里汇总", modifier = Modifier.padding(padding))
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(items) { s ->
                    SectionCard(modifier = Modifier.clickable { onOpenSeries(s) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.seriesName.ifBlank { "未命名系列" }, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground, modifier = Modifier.weight(1f))
                            Text("›", fontSize = 24.sp, color = TextSecondary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row {
                            Text("商品 ${s.productCount}", fontSize = 13.sp, color = Primary, modifier = Modifier.weight(1f))
                            Text("库存 ${s.available}/${s.totalQuantity}", fontSize = 13.sp, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CatalogScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit,
    onOpenCatalog: (Catalog) -> Unit = {}
) {
    val repo = remember { TaxonomyRepository() }
    val catalogRepo = remember { CatalogRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Catalog>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var createTitle by remember { mutableStateOf("") }
    var createRemark by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(inventoryId, refreshKey) {
        if (inventoryId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        repo.catalogs(inventoryId).fold(
            onSuccess = { items = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    TaxonomyScaffold("电子图鉴 · ${inventoryName.ifBlank { "当前库存" }}", onBack) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            items.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyState(title = "暂无图鉴", description = "可以新建图鉴并上传原图", modifier = Modifier.weight(1f))
                Spacer(Modifier.height(12.dp))
                Button(onClick = { showCreate = true }, shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("新建图鉴")
                }
            }
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                item {
                    Button(
                        onClick = { showCreate = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("新建图鉴")
                    }
                }
                items(items, key = { it.id }) { c ->
                    SectionCard(modifier = Modifier.clickable { onOpenCatalog(c) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NetworkImage(c.coverUrl.ifBlank { null }, null, Modifier.size(64.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (c.remark.isNotBlank()) Text(c.remark, fontSize = 12.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text("${c.imageCount} 张原图 · ${c.itemCount} 个柄图", fontSize = 12.sp, color = Primary)
                            }
                            Text("›", fontSize = 24.sp, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { if (!creating) showCreate = false },
            title = { Text("新建图鉴") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = createTitle,
                        onValueChange = { createTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("标题 *") }
                    )
                    OutlinedTextField(
                        value = createRemark,
                        onValueChange = { createRemark = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 3,
                        label = { Text("备注") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (createTitle.isBlank() || creating) return@Button
                        creating = true
                        scope.launch {
                            catalogRepo.create(inventoryId, createTitle.trim(), createRemark.trim()).fold(
                                onSuccess = {
                                    creating = false
                                    showCreate = false
                                    createTitle = ""
                                    createRemark = ""
                                    refreshKey++
                                },
                                onFailure = {
                                    creating = false
                                    error = it.message
                                }
                            )
                        }
                    },
                    enabled = createTitle.isNotBlank() && !creating
                ) {
                    if (creating) CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = OnPrimary
                    ) else Text("创建")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }, enabled = !creating) { Text("取消") }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun SeriesDetailScreen(
    inventoryId: String,
    seriesId: String,
    seriesName: String,
    onBack: () -> Unit,
    onProductClick: (String) -> Unit
) {
    val repo = remember { TaxonomyRepository() }
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf<SeriesSummary?>(null) }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(inventoryId, seriesId, refreshKey) {
        if (inventoryId.isBlank() || seriesId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        products = emptyList()
        page = 1
        repo.series(inventoryId).onSuccess { list ->
            summary = list.firstOrNull { it.seriesId == seriesId }
        }
        repo.seriesProducts(inventoryId, seriesId, 1).fold(
            onSuccess = {
                products = it.items
                hasMore = it.hasMore
                loading = false
            },
            onFailure = {
                error = it.message
                loading = false
            }
        )
    }

    fun loadMore() {
        if (loadingMore || !hasMore) return
        loadingMore = true
        scope.launch {
            repo.seriesProducts(inventoryId, seriesId, page + 1).fold(
                onSuccess = {
                    products = products + it.items
                    hasMore = it.hasMore
                    page += 1
                    loadingMore = false
                },
                onFailure = { loadingMore = false }
            )
        }
    }

    val title = summary?.seriesName?.ifBlank { seriesName } ?: seriesName
    val keyword = query.trim()
    val filteredProducts = products.filter { product ->
        keyword.isBlank() ||
            product.name.contains(keyword, ignoreCase = true) ||
            product.code.contains(keyword, ignoreCase = true) ||
            product.remark?.contains(keyword, ignoreCase = true) == true
    }
    TaxonomyScaffold("系列 · ${title.ifBlank { "详情" }}", onBack) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                item {
                    SectionCard {
                        Text(title.ifBlank { "未命名系列" }, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = OnBackground)
                        Spacer(Modifier.height(8.dp))
                        Row {
                            Text("商品 ${summary?.productCount ?: products.size}", fontSize = 13.sp, color = Primary, modifier = Modifier.weight(1f))
                            Text("可用 ${summary?.available ?: 0}", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                            Text("总量 ${summary?.totalQuantity ?: 0}", fontSize = 13.sp, color = TextSecondary)
                        }
                    }
                }
                item {
                    Column {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            placeholder = { Text("搜索商品名称、编码、备注", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, null, tint = TextSecondary)
                            },
                            trailingIcon = {
                                if (query.isNotBlank()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Default.Clear, "清空搜索", tint = TextSecondary)
                                    }
                                }
                            }
                        )
                        if (query.isNotBlank()) {
                            Text(
                                "筛选结果 ${filteredProducts.size} 件",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
                if (filteredProducts.isEmpty()) {
                    item {
                        EmptyState(
                            title = if (products.isEmpty()) "该系列暂无商品" else "没有匹配的商品",
                            description = if (products.isEmpty()) "在商品编辑里选择这个系列后就会出现在这里" else "试试更换搜索词",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { p ->
                        SectionCard(modifier = Modifier.clickable { onProductClick(p.id) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NetworkImage(p.imageUrl, null, Modifier.size(56.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        p.name.ifBlank { "未命名商品" },
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = OnBackground,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(p.code, fontSize = 11.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(3.dp))
                                    Row {
                                        Text("库存 ${p.quantity}", fontSize = 12.sp, color = Primary)
                                        val price = p.expectedPrice ?: p.marketPrice ?: p.originalPrice
                                        if (price != null && price > 0) {
                                            Spacer(Modifier.width(12.dp))
                                            Text("¥${"%.2f".format(Locale.CHINA, price)}", fontSize = 12.sp, color = TextSecondary)
                                        }
                                    }
                                }
                                Text("›", fontSize = 24.sp, color = TextSecondary)
                            }
                        }
                    }
                    if (hasMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                OutlinedButton(onClick = { loadMore() }, enabled = !loadingMore) {
                                    if (loadingMore) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    else Text("加载更多")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CatalogDetailScreen(
    catalogId: String,
    catalogName: String,
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    onDeleted: () -> Unit = onBack
) {
    val repo = remember { TaxonomyRepository() }
    val catalogRepo = remember { CatalogRepository() }
    val productRepo = remember { ProductRepository() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<CatalogDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }
    var uploading by remember { mutableStateOf(false) }
    var showDeleteCatalog by remember { mutableStateOf(false) }
    var segmentingId by remember { mutableStateOf("") }
    var editItem by remember { mutableStateOf<CatalogItem?>(null) }
    var deleteItem by remember { mutableStateOf<CatalogItem?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editRemark by remember { mutableStateOf("") }
    var editProductId by remember { mutableStateOf("") }
    var editSaving by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    var productQuery by remember { mutableStateOf("") }
    var productResults by remember { mutableStateOf<List<Product>>(emptyList()) }
    var productLoading by remember { mutableStateOf(false) }
    var showAddItem by remember { mutableStateOf(false) }
    var addImageId by remember { mutableStateOf("") }
    var addTitle by remember { mutableStateOf("") }
    var addRemark by remember { mutableStateOf("") }
    var addSaving by remember { mutableStateOf(false) }
    var deleteImage by remember { mutableStateOf<CatalogImage?>(null) }
    var deletingImageId by remember { mutableStateOf("") }

    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null || uploading) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            catalogRepo.uploadImage(context, catalogId, uri).fold(
                onSuccess = {
                    uploading = false
                    tab = 1
                    refreshKey++
                    Toast.makeText(context, "原图已上传", Toast.LENGTH_SHORT).show()
                },
                onFailure = {
                    uploading = false
                    Toast.makeText(context, it.message ?: "上传失败", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    LaunchedEffect(showProductPicker, productQuery) {
        if (!showProductPicker) return@LaunchedEffect
        productLoading = true
        val invId = detail?.inventoryId.orEmpty()
        if (invId.isBlank()) {
            productLoading = false
            return@LaunchedEffect
        }
        productRepo.queryProductsPage(
            QueryProductsReq(
                inventoryId = invId,
                keyword = productQuery.trim().ifBlank { null },
                page = 1,
                pageSize = 50
            )
        ).fold(
            onSuccess = { productResults = it.items; productLoading = false },
            onFailure = { productLoading = false }
        )
    }

    LaunchedEffect(catalogId, refreshKey) {
        if (catalogId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        repo.catalogDetail(catalogId).fold(
            onSuccess = { detail = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    val title = detail?.title?.ifBlank { catalogName } ?: catalogName
    TaxonomyScaffold(
        title.ifBlank { "图鉴详情" },
        onBack,
        actions = {
            if (uploading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp).padding(end = 4.dp),
                    strokeWidth = 2.dp,
                    color = Primary
                )
            } else {
                IconButton(onClick = { uploadPicker.launch("image/*") }) {
                    Icon(Icons.Default.Add, "上传原图", tint = Primary)
                }
            }
            IconButton(onClick = { showDeleteCatalog = true }) {
                Icon(Icons.Default.Delete, "删除图鉴", tint = Error)
            }
        }
    ) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            detail == null -> EmptyState(title = "图鉴不存在", modifier = Modifier.padding(padding))
            else -> {
                val d = detail!!
                val keyword = query.trim()
                val filteredItems = d.items
                    .filter { item ->
                        keyword.isBlank() ||
                            item.title.contains(keyword, ignoreCase = true) ||
                            item.remark.contains(keyword, ignoreCase = true)
                    }
                    .sortedBy { it.sortOrder }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Surface)
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                NetworkImage(d.coverUrl.ifBlank { null }, null, Modifier.size(76.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(d.title.ifBlank { "未命名图鉴" }, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = OnBackground)
                                    if (d.remark.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(d.remark, fontSize = 12.sp, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("${d.imageCount} 张原图 · ${d.itemCount} 个柄图", fontSize = 12.sp, color = Primary)
                                }
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                label = { Text("柄图 ${d.items.size}") }
                            )
                            FilterChip(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                label = { Text("原图 ${d.images.size}") }
                            )
                        }
                    }
                    if (tab == 0) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            OutlinedButton(
                                onClick = {
                                    if (d.images.isEmpty()) {
                                        Toast.makeText(context, "请先上传至少一张原图", Toast.LENGTH_SHORT).show()
                                    } else {
                                        addImageId = d.images.first().id
                                        addTitle = ""
                                        addRemark = ""
                                        showAddItem = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("手动新增柄图", fontSize = 13.sp)
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    placeholder = { Text("搜索柄图名称、条码、备注", fontSize = 13.sp) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, null, tint = TextSecondary)
                                    },
                                    trailingIcon = {
                                        if (query.isNotBlank()) {
                                            IconButton(onClick = { query = "" }) {
                                                Icon(Icons.Default.Clear, "清空搜索", tint = TextSecondary)
                                            }
                                        }
                                    }
                                )
                                if (query.isNotBlank()) {
                                    Text(
                                        "筛选结果 ${filteredItems.size} 个柄图",
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                        if (filteredItems.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    "没有匹配的柄图",
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            gridItems(filteredItems, key = { it.id }) { item ->
                                CatalogItemCard(
                                    item = item,
                                    onEdit = {
                                        editItem = item
                                        editTitle = item.title
                                        editRemark = item.remark
                                        editProductId = item.productId
                                    },
                                    onClick = {
                                        if (item.productId.isNotBlank()) onProductClick(item.productId)
                                    }
                                )
                            }
                        }
                    } else {
                        gridItems(d.images, key = { it.id }) { image ->
                            CatalogImageCard(
                                image = image,
                                segmenting = segmentingId == image.id,
                                deleting = deletingImageId == image.id,
                                onSegment = {
                                    if (segmentingId.isNotBlank()) return@CatalogImageCard
                                    segmentingId = image.id
                                    scope.launch {
                                        catalogRepo.segment(image.id).fold(
                                            onSuccess = { result ->
                                                segmentingId = ""
                                                refreshKey++
                                                Toast.makeText(
                                                    context,
                                                    "切割完成，新增 ${result.items.size} 个柄图",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onFailure = {
                                                segmentingId = ""
                                                Toast.makeText(
                                                    context,
                                                    it.message ?: "切割失败，请检查视觉服务",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        )
                                    }
                                },
                                onDelete = { deleteImage = image }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteCatalog) {
        ConfirmDialog(
            title = "删除图鉴",
            message = "确定删除「${title.ifBlank { "该图鉴" }}」？图鉴内的原图和柄图记录都会被删除。",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                showDeleteCatalog = false
                scope.launch {
                    catalogRepo.delete(catalogId).fold(
                        onSuccess = { onDeleted() },
                        onFailure = { Toast.makeText(context, it.message ?: "删除失败", Toast.LENGTH_LONG).show() }
                    )
                }
            },
            onDismiss = { showDeleteCatalog = false }
        )
    }

    if (showAddItem) {
        val images = detail?.images.orEmpty()
        val selectedImage = images.firstOrNull { it.id == addImageId }
        AlertDialog(
            onDismissRequest = { if (!addSaving) showAddItem = false },
            title = { Text("手动新增柄图") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactDropdown(
                        label = "选择原图",
                        value = selectedImage?.let { image -> "原图 ${images.indexOf(image) + 1}" } ?: "请选择",
                        options = images.mapIndexed { idx, image -> image.id to "原图 ${idx + 1}" },
                        onSelect = { addImageId = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addTitle,
                        onValueChange = { addTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("标题") }
                    )
                    OutlinedTextField(
                        value = addRemark,
                        onValueChange = { addRemark = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("说明") }
                    )
                    if (images.isEmpty()) {
                        Text("请先在「原图」里上传至少一张原图", color = Error, fontSize = 12.sp)
                    } else {
                        Text("默认使用整张原图作为柄图，之后可以在编辑里关联商品", fontSize = 11.sp, color = TextSecondary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (addSaving) return@Button
                        val image = images.firstOrNull { it.id == addImageId } ?: return@Button
                        addSaving = true
                        scope.launch {
                            val sortOrder = (detail?.items?.maxOfOrNull { it.sortOrder } ?: -1) + 1
                            catalogRepo.createItem(
                                catalogId,
                                CreateCatalogItemReq(
                                    imageId = image.id,
                                    title = addTitle.ifBlank { "手动柄图" },
                                    remark = addRemark,
                                    imageUrl = image.imageUrl,
                                    thumbUrl = image.imageUrl,
                                    sortOrder = sortOrder
                                )
                            ).fold(
                                onSuccess = {
                                    addSaving = false
                                    showAddItem = false
                                    refreshKey++
                                    Toast.makeText(context, "柄图已添加", Toast.LENGTH_SHORT).show()
                                },
                                onFailure = {
                                    addSaving = false
                                    Toast.makeText(context, it.message ?: "添加失败", Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    },
                    enabled = !addSaving && images.isNotEmpty()
                ) {
                    if (addSaving) CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = OnPrimary
                    ) else Text("添加")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddItem = false }, enabled = !addSaving) { Text("取消") }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }

    val imageToDelete = deleteImage
    if (imageToDelete != null) {
        ConfirmDialog(
            title = "删除原图",
            message = "删除后，该原图及其切割产生的柄图都会一并删除，无法恢复。",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                deleteImage = null
                deletingImageId = imageToDelete.id
                scope.launch {
                    catalogRepo.deleteImage(imageToDelete.id).fold(
                        onSuccess = {
                            deletingImageId = ""
                            refreshKey++
                            Toast.makeText(context, "原图已删除", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = {
                            deletingImageId = ""
                            Toast.makeText(context, it.message ?: "删除失败", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            },
            onDismiss = { deleteImage = null }
        )
    }

    if (editItem != null) {
        AlertDialog(
            onDismissRequest = { if (!editSaving) editItem = null },
            title = { Text("编辑柄图") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("标题") }
                    )
                    OutlinedTextField(
                        value = editRemark,
                        onValueChange = { editRemark = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("说明") }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (editProductId.isBlank()) "未关联商品" else "已关联商品 ${editProductId.take(8)}…",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            productQuery = ""
                            showProductPicker = true
                        }) { Text("选择商品", fontSize = 12.sp) }
                        if (editProductId.isNotBlank()) {
                            TextButton(onClick = { editProductId = "" }) { Text("解除", fontSize = 12.sp) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val item = editItem ?: return@Button
                        if (editSaving) return@Button
                        editSaving = true
                        scope.launch {
                            catalogRepo.updateItem(
                                item.id,
                                UpdateCatalogItemReq(
                                    title = editTitle,
                                    remark = editRemark,
                                    productId = editProductId
                                )
                            ).fold(
                                onSuccess = {
                                    editSaving = false
                                    editItem = null
                                    refreshKey++
                                },
                                onFailure = {
                                    editSaving = false
                                    Toast.makeText(context, it.message ?: "保存失败", Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    },
                    enabled = !editSaving
                ) {
                    if (editSaving) CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = OnPrimary
                    ) else Text("保存")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        deleteItem = editItem
                        editItem = null
                    }, enabled = !editSaving) {
                        Text("删除", color = Error)
                    }
                    TextButton(onClick = { editItem = null }, enabled = !editSaving) { Text("取消") }
                }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }

    val itemToDelete = deleteItem
    if (itemToDelete != null) {
        ConfirmDialog(
            title = "删除柄图",
            message = "确定删除「${itemToDelete.title.ifBlank { "该柄图" }}」？",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                deleteItem = null
                scope.launch {
                    catalogRepo.deleteItem(itemToDelete.id).fold(
                        onSuccess = { refreshKey++ },
                        onFailure = { Toast.makeText(context, it.message ?: "删除失败", Toast.LENGTH_LONG).show() }
                    )
                }
            },
            onDismiss = { deleteItem = null }
        )
    }

    if (showProductPicker) {
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("选择关联商品") },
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
                                            editProductId = product.id
                                            if (editTitle.isBlank()) editTitle = product.name
                                            showProductPicker = false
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
            confirmButton = { TextButton(onClick = { showProductPicker = false }) { Text("关闭") } },
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
private fun CatalogItemCard(item: CatalogItem, onEdit: () -> Unit, onClick: () -> Unit) {
    val lines = item.remark.lineSequence().toList()
    val price = lines.firstOrNull { it.startsWith("零售价") }
    val barcode = lines.firstOrNull { it.startsWith("条码") }
    val size = lines.firstOrNull { it.startsWith("尺寸") }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = item.productId.isNotBlank(), onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column {
            Box {
                NetworkImage(
                    (item.thumbUrl.ifBlank { item.imageUrl }).ifBlank { null },
                    null,
                    Modifier.fillMaxWidth().aspectRatio(1f)
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.align(Alignment.TopEnd).size(32.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                ) {
                    Icon(
                        Icons.Default.Edit,
                        "编辑柄图",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(Modifier.padding(8.dp)) {
                Text(
                    item.title.ifBlank { "未命名柄图" },
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = OnBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (price != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(price, fontSize = 12.sp, color = Primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (barcode != null) {
                    Text(barcode, fontSize = 10.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (size != null) {
                    Text(size, fontSize = 10.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun CatalogImageCard(
    image: CatalogImage,
    segmenting: Boolean,
    deleting: Boolean,
    onSegment: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column {
            NetworkImage(image.imageUrl.ifBlank { null }, null, Modifier.fillMaxWidth().aspectRatio(1f))
            Column(Modifier.padding(8.dp)) {
                Text(
                    when (image.cropStatus) {
                        "done" -> "已切割"
                        "processing" -> "切割中"
                        "failed" -> "切割失败"
                        else -> "待切割"
                    },
                    fontSize = 11.sp,
                    color = TextSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (segmenting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("切割中…", fontSize = 11.sp, color = TextSecondary)
                        }
                    } else {
                        TextButton(
                            onClick = onSegment,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("自动切割", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.weight(1f))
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
}

@Composable
fun CombosScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit,
    onOpenCombo: (String) -> Unit = {},
    onCreateCombo: () -> Unit = {}
) {
    val repo = remember { TaxonomyRepository() }
    var items by remember { mutableStateOf<List<Combo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(inventoryId, refreshKey) {
        if (inventoryId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        repo.combos(inventoryId).fold(
            onSuccess = { items = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    TaxonomyScaffold("组合包 · ${inventoryName.ifBlank { "当前库存" }}", onBack) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            items.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyState(
                    title = "暂无组合包",
                    description = "可以新建一个组合包",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onCreateCombo, shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("新建组合包")
                }
            }
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                item {
                    Button(
                        onClick = onCreateCombo,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("新建组合包")
                    }
                }
                items(items, key = { it.id }) { combo ->
                    SectionCard(modifier = Modifier.clickable { onOpenCombo(combo.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(combo.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground, modifier = Modifier.weight(1f))
                            Text("¥${"%.2f".format(combo.price)}", fontSize = 14.sp, color = Primary, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row {
                            Text(combo.code, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                            Text("可用 ${combo.availability} · ${combo.status}", fontSize = 12.sp, color = TextSecondary)
                        }
                        if (combo.items.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(combo.items.take(3).joinToString("、") { it.productName ?: it.bundleName ?: it.itemType } + if (combo.items.size > 3) "…" else "", fontSize = 12.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BundlesScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit,
    onOpenBundle: (String) -> Unit = {},
    onCreateBundle: () -> Unit = {},
    onOpenPools: () -> Unit = {}
) {
    val repo = remember { TaxonomyRepository() }
    var items by remember { mutableStateOf<List<Bundle>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(inventoryId, refreshKey) {
        if (inventoryId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        repo.bundles(inventoryId).fold(
            onSuccess = { items = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    TaxonomyScaffold(
        "捆 · ${inventoryName.ifBlank { "当前库存" }}",
        onBack,
        actions = {
            TextButton(onClick = onOpenPools) { Text("捆池") }
        }
    ) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            items.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyState(
                    title = "暂无捆",
                    description = "可以新建一个捆模板",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onCreateBundle, shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("新建捆")
                }
            }
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                item {
                    Button(
                        onClick = onCreateBundle,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("新建捆")
                    }
                }
                items(items, key = { it.id }) { b ->
                    SectionCard(modifier = Modifier.clickable { onOpenBundle(b.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(b.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground, modifier = Modifier.weight(1f))
                            Text(if (b.priceMode == "fixed") "¥${"%.2f".format(b.fixedPrice)}" else "按件计价", fontSize = 13.sp, color = Primary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row {
                            Text(b.code, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                            Text("可用 ${b.availability} · ${b.status}", fontSize = 12.sp, color = TextSecondary)
                        }
                        Spacer(Modifier.height(6.dp))
                        if (b.pool != null) {
                            Text(
                                "捆池 ${b.pool.name} · 成员 ${b.pool.items.size} 款",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                        Text("主区 ${b.mainProducts.size} 款 · 副区 ${b.subProducts.size} 款", fontSize = 12.sp, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun StatsScreen(inventoryId: String, inventoryName: String, onBack: () -> Unit) {
    val repo = remember { TaxonomyRepository() }
    var stats by remember { mutableStateOf<StatsOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(inventoryId, refreshKey) {
        if (inventoryId.isBlank()) return@LaunchedEffect
        loading = true
        error = null
        repo.stats(inventoryId).fold(
            onSuccess = { stats = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    TaxonomyScaffold("统计 · ${inventoryName.ifBlank { "当前库存" }}", onBack) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            stats == null -> EmptyState(title = "暂无统计", modifier = Modifier.padding(padding))
            else -> {
                val s = stats!!
                LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                            StatTile("商品总数", "${s.stock.totalProducts}", Modifier.weight(1f))
                            StatTile("库存总量", "${s.stock.total}", Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                            StatTile("可用", "${s.stock.available}", Modifier.weight(1f))
                            StatTile("预留", "${s.stock.reserved}", Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                            StatTile("库存价值", "¥${"%.2f".format(Locale.CHINA, s.stock.stockValue)}", Modifier.weight(1f))
                            StatTile("缺货商品", "${s.stock.outOfStock}", Modifier.weight(1f))
                        }
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text("订单概览", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = OnBackground)
                                Spacer(Modifier.height(8.dp))
                                StatLine("待出库", s.orders.pendingOutbound)
                                StatLine("已确认出库", s.orders.confirmedOutbound)
                                StatLine("已取消出库", s.orders.cancelledOutbound)
                                StatLine("待处理预留", s.orders.pendingReserves)
                                StatLine("待处理退货", s.orders.pendingReturns)
                            }
                        }
                    }
                    if (s.series.isNotEmpty()) {
                        item {
                            Text("系列分布", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = OnBackground, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        }
                        items(s.series) { row ->
                            SectionCard {
                                Row {
                                    Text(row.seriesName.ifBlank { "未分组" }, fontSize = 14.sp, color = OnBackground, modifier = Modifier.weight(1f))
                                    Text("${row.total} 件", fontSize = 13.sp, color = Primary)
                                }
                                Text("商品 ${row.productCount} · 可用 ${row.available} · 价值 ¥${"%.2f".format(Locale.CHINA, row.stockValue)}", fontSize = 12.sp, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.padding(4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, fontSize = 12.sp, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Primary)
        }
    }
}

@Composable
private fun StatLine(label: String, value: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, fontSize = 13.sp, color = TextSecondary, modifier = Modifier.weight(1f))
        Text("$value", fontSize = 13.sp, color = OnBackground, fontWeight = FontWeight.Medium)
    }
}
