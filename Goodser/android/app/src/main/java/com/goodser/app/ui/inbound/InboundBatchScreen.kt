package com.goodser.app.ui.inbound

import androidx.compose.foundation.layout.ExperimentalLayoutApi

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goodser.app.data.model.*
import com.goodser.app.data.repository.*
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.components.CompactDropdown
import com.goodser.app.ui.components.CompactTextField
import com.goodser.app.ui.components.decodeEditableBitmap
import com.goodser.app.ui.theme.*
import com.goodser.app.util.LocalImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ZONES = listOf("A", "B", "C", "D", "E", "F", "G", "H")
private val TAG_COLORS = listOf(
    "#1890ff", "#52c41a", "#fa8c16", "#ff4d4f",
    "#722ed1", "#13c2c2", "#eb2f96", "#faad14",
    "#2f54eb", "#a0d911", "#f5222d", "#fa541c"
)

private fun parseTagColor(hex: String): Color {
    return try {
        val clean = hex.removePrefix("#")
        val argb = if (clean.length == 6) "FF$clean" else clean
        Color(argb.toLong(16))
    } catch (_: Exception) {
        Primary
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

@Composable
fun InboundBatchScreen(
    currentInventoryId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inventoryRepo = remember { InventoryRepository() }
    val productRepo = remember { ProductRepository() }
    val tagRepo = remember { TagRepository() }
    val statusCodeRepo = remember { StatusCodeRepository() }
    val repo = remember { InboundRepository() }

    var inventories by remember { mutableStateOf<List<Inventory>>(emptyList()) }
    var selectedInventoryId by remember { mutableStateOf(currentInventoryId) }
    var items by remember { mutableStateOf<List<InboundBatchItem>>(emptyList()) }
    var availableTags by remember { mutableStateOf<List<GoodserTag>>(emptyList()) }
    var statusCodes by remember { mutableStateOf<List<StatusCode>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }
    var inventoryExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        inventoryRepo.loadInventories().fold(onSuccess = { inventories = it }, onFailure = {})
        tagRepo.loadTags().fold(onSuccess = { availableTags = it }, onFailure = {})
        statusCodeRepo.loadStatusCodes().fold(onSuccess = { statusCodes = it }, onFailure = {})
    }
    LaunchedEffect(success) { if (success) { SyncEventBus.notifyRefresh(); onBack() } }

    val selectedInventoryName = inventories.find { it.id == selectedInventoryId }?.name ?: "请选择"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("批量入库") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface, titleContentColor = TextPrimary, navigationIconContentColor = TextPrimary)
            )
        },
        bottomBar = {
            if (items.isNotEmpty()) {
                Surface(shadowElevation = 8.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (error != null) { Text(error!!, color = Error, fontSize = 13.sp); Spacer(Modifier.height(8.dp)) }
                        Button(
                            onClick = {
                                scope.launch {
                                    loading = true; error = null
                                    try {
                                        val localImages = items.map { it.localImages }
                                        val uploadedItems = items.map { item ->
                                            if (item.localImages.isEmpty()) item
                                            else {
                                                val urls = item.localImages.map { image ->
                                                    productRepo.uploadBitmap(image.bitmap).getOrThrow()
                                                }
                                                item.copy(
                                                    imageUrl = urls.firstOrNull(),
                                                    images = urls.ifEmpty { null },
                                                    localImages = emptyList()
                                                )
                                            }
                                        }
                                        items = uploadedItems
                                        repo.batch(InboundBatchReq(inventoryId = selectedInventoryId, items = uploadedItems)).fold(
                                            onSuccess = {
                                                withContext(Dispatchers.IO) {
                                                    uploadedItems.forEachIndexed { index, item ->
                                                        val remote = item.images ?: listOfNotNull(item.imageUrl)
                                                        localImages.getOrNull(index)
                                                            ?.zip(remote)
                                                            ?.forEach { (image, url) ->
                                                                LocalImageStore.cacheBitmap(context, url, image.bitmap)
                                                            }
                                                    }
                                                }
                                                loading = false
                                                success = true
                                            },
                                            onFailure = { loading = false; error = it.message }
                                        )
                                    } catch (e: Exception) {
                                        loading = false
                                        error = e.message
                                    }
                                }
                            },
                            enabled = !loading && selectedInventoryId.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = OnPrimary)
                            else Text("确认批量入库 (${items.size}件)", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).background(Background)
        ) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        CompactDropdown(
                            "入库目录 *",
                            selectedInventoryName,
                            inventories.map { it.id to it.name },
                            { selectedInventoryId = it },
                            Modifier.fillMaxWidth()
                        )
                    }
                }

                if (items.isNotEmpty()) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("已添加 ${items.size} 件商品", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            items.forEachIndexed { index, item ->
                                BatchItemRow(
                                    index = index + 1,
                                    item = item,
                                    tags = availableTags,
                                    onDelete = { items = items.toMutableList().also { list -> if (index < list.size) list.removeAt(index) } }
                                )
                                if (index < items.size - 1) HorizontalDivider(color = Divider, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }

                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    BatchAddForm(
                        inventoryId = selectedInventoryId,
                        availableTags = availableTags,
                        statusCodes = statusCodes,
                        productRepo = productRepo,
                        tagRepo = tagRepo,
                        onAdd = { items = items + it }
                    )
                }

                Spacer(Modifier.height(72.dp))
            }
        }
    }
}

@Composable
private fun BatchItemRow(index: Int, item: InboundBatchItem, tags: List<GoodserTag>, onDelete: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$index.", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = TextSecondary, modifier = Modifier.width(24.dp))
            val localImage = item.localImages.firstOrNull()
            if (localImage != null) {
                Image(
                    bitmap = localImage.bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(8.dp))
            } else if (!item.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.imageUrl,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text("${item.mainZone}-${item.subZone} | 数量: ${item.quantity ?: 0} | ${item.statusCode}", fontSize = 12.sp, color = TextSecondary)
                val itemTags = item.tags?.mapNotNull { tid -> tags.find { it.id == tid } }
                if (!itemTags.isNullOrEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        itemTags.forEach { tag ->
                            Surface(shape = RoundedCornerShape(4.dp), color = parseTagColor(tag.color).copy(alpha = 0.1f)) {
                                Text(tag.name, fontSize = 11.sp, color = parseTagColor(tag.color), fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }
                }
            }
            TextButton(onClick = onDelete) { Text("删除", color = Error, fontSize = 13.sp) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

@Composable
private fun BatchAddForm(
    inventoryId: String,
    availableTags: List<GoodserTag>,
    statusCodes: List<StatusCode>,
    productRepo: ProductRepository,
    tagRepo: TagRepository,
    onAdd: (InboundBatchItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dictionaryRepo = remember { DictionaryRepository() }

    var name by remember { mutableStateOf("") }
    var originalPrice by remember { mutableStateOf("") }
    var marketPrice by remember { mutableStateOf("") }
    var expectedPrice by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var storageLocation by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var images by remember { mutableStateOf<List<LocalImage>>(emptyList()) }
    var mainZone by remember { mutableStateOf("A") }
    var subZone by remember { mutableStateOf("A") }
    var statusCode by remember { mutableStateOf("A") }
    var selectedTagIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var seriesOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var characterOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var setTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var productTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var selectedSeriesId by remember { mutableStateOf("") }
    var selectedCharacterIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSetTypeId by remember { mutableStateOf("") }
    var selectedProductTypeId by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var showNewTagDialog by remember { mutableStateOf(false) }

    var mainZoneExpanded by remember { mutableStateOf(false) }
    var subZoneExpanded by remember { mutableStateOf(false) }
    var statusCodeExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { decodeEditableBitmap(context, it) }
                if (bitmap != null) images = images + LocalImage(bitmap = bitmap)
                else formError = "无法读取图片"
            }
        }
    }

    LaunchedEffect(Unit) {
        dictionaryRepo.load("series").onSuccess { seriesOptions = it }
        dictionaryRepo.load("character").onSuccess { characterOptions = it }
        dictionaryRepo.load("set_type").onSuccess { setTypeOptions = it }
        dictionaryRepo.load("product_type").onSuccess { productTypeOptions = it }
    }

    Column(modifier = Modifier.padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("添加商品", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))

        CompactTextField(value = name, onValueChange = { name = it }, label = "商品名称 *", modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactTextField(value = originalPrice, onValueChange = { originalPrice = it }, label = "原价", prefix = "¥", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            CompactTextField(value = marketPrice, onValueChange = { marketPrice = it }, label = "市场价", prefix = "¥", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))

        CompactTextField(value = expectedPrice, onValueChange = { expectedPrice = it }, label = "预期出售价", prefix = "¥", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(8.dp))

        CompactTextField(value = quantity, onValueChange = { quantity = it.filter { c -> c.isDigit() } }, label = "库存数量 *", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(8.dp))

        CompactTextField(value = storageLocation, onValueChange = { storageLocation = it }, label = "仓储位置", placeholder = "如: A区-1架-2层", modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(8.dp))

        CompactTextField(value = remark, onValueChange = { remark = it }, label = "备注信息", singleLine = false, minLines = 2, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(10.dp))

        Text("商品图片", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEachIndexed { idx, image ->
                Box(modifier = Modifier.size(80.dp)) {
                    Image(
                        bitmap = image.bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Box(modifier = Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable { images = images.toMutableList().also { list -> if (idx < list.size) list.removeAt(idx) } }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, "移除", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            if (images.size < 9) {
                Box(modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, Divider, RoundedCornerShape(8.dp)).clickable { imagePicker.launch("image/*") }, contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.PhotoCamera, null, tint = TextSecondary, modifier = Modifier.size(24.dp))
                        Text("添加图片", fontSize = 10.sp, color = TextSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            CompactDropdown("主分区 *", mainZone, ZONES.map { it to it }, { mainZone = it }, Modifier.weight(1f))
            CompactDropdown("子分区 *", subZone, ZONES.map { it to it }, { subZone = it }, Modifier.weight(1f))
            CompactDropdown(
                "状态 *",
                statusCodes.find { it.code == statusCode }?.code ?: statusCode,
                statusCodes.map { it.code to "${it.code} - ${it.label}" },
                { statusCode = it },
                Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))

        Text("分类", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        CompactDropdown(
            "系列",
            seriesOptions.firstOrNull { it.id == selectedSeriesId }?.name ?: "无",
            listOf("" to "无") + seriesOptions.map { it.id to it.name },
            { selectedSeriesId = it },
            Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        CompactDropdown(
            "套装类型",
            setTypeOptions.firstOrNull { it.id == selectedSetTypeId }?.name ?: "无",
            listOf("" to "无") + setTypeOptions.map { it.id to it.name },
            { selectedSetTypeId = it },
            Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        CompactDropdown(
            "商品类型",
            productTypeOptions.firstOrNull { it.id == selectedProductTypeId }?.name ?: "无",
            listOf("" to "无") + productTypeOptions.map { it.id to it.name },
            { selectedProductTypeId = it },
            Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Text("角色", fontSize = 12.sp, color = TextSecondary)
        if (characterOptions.isEmpty()) {
            Text("暂无角色字典", fontSize = 12.sp, color = TextSecondary)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                characterOptions.forEach { character ->
                    val selected = character.id in selectedCharacterIds
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedCharacterIds = if (selected) {
                                selectedCharacterIds - character.id
                            } else {
                                selectedCharacterIds + character.id
                            }
                        },
                        label = { Text(character.name, fontSize = 12.sp) }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("商品标签", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = TextPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = { showNewTagDialog = true }) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp), tint = Primary)
                Spacer(Modifier.width(2.dp))
                Text("新建", fontSize = 13.sp, color = Primary)
            }
        }
        Spacer(Modifier.height(4.dp))
        if (availableTags.isEmpty()) {
            Text("暂无标签", fontSize = 13.sp, color = TextSecondary)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                availableTags.forEach { tag ->
                    val isSelected = tag.id in selectedTagIds
                    val tagColor = parseTagColor(tag.color)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) tagColor.copy(alpha = 0.1f) else TagGrayBg,
                        onClick = { selectedTagIds = if (isSelected) selectedTagIds - tag.id else selectedTagIds + tag.id }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (isSelected) tagColor else TagGrayText))
                            Spacer(Modifier.width(6.dp))
                            Text(tag.name, fontSize = 12.sp, color = if (isSelected) tagColor else TextSecondary, fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal)
                        }
                    }
                }
            }
        }

        if (formError != null) { Spacer(Modifier.height(8.dp)); Text(formError!!, color = Error, fontSize = 13.sp) }

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = {
                if (name.isBlank()) { formError = "请输入商品名称"; return@OutlinedButton }
                val qty = quantity.toIntOrNull()
                if (qty == null || qty <= 0) { formError = "请输入有效数量"; return@OutlinedButton }
                if (inventoryId.isBlank()) { formError = "请选择入库目录"; return@OutlinedButton }
                formError = null
                scope.launch {
                    productRepo.allocateSeq(inventoryId, mainZone, subZone).fold(
                        onSuccess = { seq ->
                            onAdd(InboundBatchItem(
                                code = "$mainZone$subZone-${seq.toString().padStart(4, '0')}",
                                mainZone = mainZone, subZone = subZone, seqNumber = seq,
                                quantity = qty, statusCode = statusCode, name = name,
                                originalPrice = originalPrice.toDoubleOrNull(), marketPrice = marketPrice.toDoubleOrNull(),
                                expectedPrice = expectedPrice.toDoubleOrNull(), remark = remark.ifBlank { null },
                                storageLocation = storageLocation.ifBlank { null },
                                imageUrl = null, images = null, tags = selectedTagIds.toList().ifEmpty { null },
                                seriesId = selectedSeriesId.ifBlank { null },
                                setTypeId = selectedSetTypeId.ifBlank { null },
                                productTypeId = selectedProductTypeId.ifBlank { null },
                                characterIds = selectedCharacterIds.toList().ifEmpty { null },
                                localImages = images
                            ))
                            name = ""; originalPrice = ""; marketPrice = ""; expectedPrice = ""
                            quantity = ""; storageLocation = ""; remark = ""
                            images = emptyList(); selectedTagIds = emptySet()
                            selectedSeriesId = ""; selectedCharacterIds = emptySet()
                            selectedSetTypeId = ""; selectedProductTypeId = ""
                            mainZone = "A"; subZone = "A"; statusCode = "A"
                        },
                        onFailure = { formError = it.message }
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("+ 添加到列表", fontSize = 14.sp)
        }
    }

    if (showNewTagDialog) {
        NewTagDialog(
            tagRepo = tagRepo,
            onCreated = { tag ->
                showNewTagDialog = false
                selectedTagIds = selectedTagIds + tag.id
            },
            onDismiss = { showNewTagDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewTagDialog(
    tagRepo: TagRepository,
    onCreated: (GoodserTag) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("#1890ff") }
    var creating by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(12.dp),
        title = { Text("新建标签", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("标签名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text("选择颜色", fontSize = 13.sp, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TAG_COLORS.forEach { hex ->
                        val isSelected = color == hex
                        Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(parseTagColor(hex)).clickable { color = hex }, contentAlignment = Alignment.Center) {
                            if (isSelected) Text("✓", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        creating = true
                        scope.launch {
                            tagRepo.create(name, color).fold(
                                onSuccess = { onCreated(it) },
                                onFailure = { creating = false }
                            )
                        }
                    }
                },
                enabled = name.isNotBlank() && !creating
            ) { Text("创建", color = Primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) } }
    )
}
