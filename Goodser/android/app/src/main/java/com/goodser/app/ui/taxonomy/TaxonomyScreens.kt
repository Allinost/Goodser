package com.goodser.app.ui.taxonomy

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.*
import com.goodser.app.data.repository.TaxonomyRepository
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
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Column(Modifier.padding(12.dp), content = content)
    }
}

@Composable
fun SeriesScreen(inventoryId: String, inventoryName: String, onBack: () -> Unit) {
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
                    SectionCard {
                        Text(s.seriesName.ifBlank { "未命名系列" }, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground)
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
fun CatalogScreen(inventoryId: String, inventoryName: String, onBack: () -> Unit) {
    val repo = remember { TaxonomyRepository() }
    var items by remember { mutableStateOf<List<Catalog>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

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
            items.isEmpty() -> EmptyState(title = "暂无图鉴", description = "可在 Web 端创建图鉴并切割柄图", modifier = Modifier.padding(padding))
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(items, key = { it.id }) { c ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NetworkImage(c.coverUrl.ifBlank { null }, null, Modifier.size(64.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (c.remark.isNotBlank()) Text(c.remark, fontSize = 12.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text("${c.imageCount} 张原图 · ${c.itemCount} 个柄图", fontSize = 12.sp, color = Primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CombosScreen(inventoryId: String, inventoryName: String, onBack: () -> Unit) {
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
            items.isEmpty() -> EmptyState(title = "暂无组合包", description = "可在 Web 端创建组合包", modifier = Modifier.padding(padding))
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(items, key = { it.id }) { combo ->
                    SectionCard {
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
fun BundlesScreen(inventoryId: String, inventoryName: String, onBack: () -> Unit) {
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

    TaxonomyScaffold("捆 · ${inventoryName.ifBlank { "当前库存" }}", onBack) { padding ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> ErrorState(error ?: "加载失败", onRetry = { refreshKey++ }, modifier = Modifier.padding(padding))
            items.isEmpty() -> EmptyState(title = "暂无捆", description = "可在 Web 端创建捆模板", modifier = Modifier.padding(padding))
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(items, key = { it.id }) { b ->
                    SectionCard {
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
