package com.goodser.app.ui.inventory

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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface EditImage {
    data class Remote(val url: String) : EditImage
    data class Local(val image: LocalImage) : EditImage
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

@Composable
fun ProductEditScreen(
    productId: String?,
    currentInventoryId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val productRepo = remember { ProductRepository() }
    val tagRepo = remember { TagRepository() }
    val statusCodeRepo = remember { StatusCodeRepository() }
    val inboundRepo = remember { InboundRepository() }
    val dictionaryRepo = remember { DictionaryRepository() }

    var name by remember { mutableStateOf("") }
    var originalPrice by remember { mutableStateOf("") }
    var marketPrice by remember { mutableStateOf("") }
    var expectedPrice by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var storageLocation by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var mainZone by remember { mutableStateOf("") }
    var subZone by remember { mutableStateOf("") }
    var statusCode by remember { mutableStateOf("A") }
    var editImages by remember { mutableStateOf<List<EditImage>>(emptyList()) }
    var selectedTagIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var availableZones by remember { mutableStateOf<List<String>>(emptyList()) }
    var availableSubZones by remember { mutableStateOf<List<String>>(emptyList()) }
    var statusCodes by remember { mutableStateOf<List<StatusCode>>(emptyList()) }
    var allTags by remember { mutableStateOf<List<GoodserTag>>(emptyList()) }
    var seriesOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var characterOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var setTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var productTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var selectedSeriesId by remember { mutableStateOf("") }
    var selectedCharacterIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSetTypeId by remember { mutableStateOf("") }
    var selectedProductTypeId by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showNewTagDialog by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }
    var newTagColor by remember { mutableStateOf("#1890ff") }

    var mainZoneExpanded by remember { mutableStateOf(false) }
    var subZoneExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                error = null
                val bitmap = withContext(Dispatchers.IO) { decodeEditableBitmap(context, it) }
                if (bitmap != null) {
                    editImages = editImages + EditImage.Local(LocalImage(bitmap = bitmap))
                } else {
                    error = "无法读取图片"
                }
            }
        }
    }

    val isEditing = productId != null

    LaunchedEffect(currentInventoryId) {
        tagRepo.loadTags().fold(onSuccess = { allTags = it }, onFailure = {})
        statusCodeRepo.loadStatusCodes().fold(onSuccess = { statusCodes = it }, onFailure = {})
        dictionaryRepo.load("series").onSuccess { seriesOptions = it }
        dictionaryRepo.load("character").onSuccess { characterOptions = it }
        dictionaryRepo.load("set_type").onSuccess { setTypeOptions = it }
        dictionaryRepo.load("product_type").onSuccess { productTypeOptions = it }
        productRepo.queryProducts(QueryProductsReq(inventoryId = currentInventoryId, pageSize = 200)).fold(
            onSuccess = { products ->
                availableZones = products.map { it.mainZone }.distinct().sorted()
                availableSubZones = products.map { it.subZone }.distinct().sorted()
            },
            onFailure = {}
        )
    }

    LaunchedEffect(productId, currentInventoryId) {
        if (productId != null) {
            loading = true
            productRepo.queryProducts(QueryProductsReq(inventoryId = currentInventoryId, pageSize = 200)).fold(
                onSuccess = { products ->
                    products.find { it.id == productId }?.let { p ->
                        name = p.name
                        originalPrice = p.originalPrice?.toString() ?: ""
                        marketPrice = p.marketPrice?.toString() ?: ""
                        expectedPrice = p.expectedPrice?.toString() ?: ""
                        quantity = p.quantity.toString()
                        storageLocation = p.storageLocation ?: ""
                        remark = p.remark ?: ""
                        mainZone = p.mainZone
                        subZone = p.subZone
                        statusCode = p.statusCode
                        editImages = (p.images ?: p.imageUrl?.let { listOf(it) } ?: emptyList())
                            .map { EditImage.Remote(it) }
                        selectedTagIds = (p.tags ?: emptyList()).toSet()
                        selectedSeriesId = p.seriesId.orEmpty()
                        selectedCharacterIds = (p.characterIds ?: emptyList()).toSet()
                        selectedSetTypeId = p.setTypeId.orEmpty()
                        selectedProductTypeId = p.productTypeId.orEmpty()
                    }
                    loading = false
                },
                onFailure = { e -> error = e.message; loading = false }
            )
        }
    }

    val codePreview = buildString {
        if (mainZone.isNotBlank()) {
            append(mainZone)
            append(subZone)
            append("-")
            if (isEditing) {
                append(productId?.let { "____" } ?: "____")
            } else {
                append("____")
            }
        }
    }

    val saveEnabled = name.isNotBlank() && quantity.isNotBlank() && mainZone.isNotBlank() && subZone.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "编辑商品" else "新建商品") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Surface, titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        }
    ) { padding ->
        if (loading && isEditing) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .background(Background)
            ) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("商品图片", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnBackground)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            editImages.forEachIndexed { index, image ->
                                Box(modifier = Modifier.size(80.dp)) {
                                    when (image) {
                                        is EditImage.Remote -> AsyncImage(
                                            model = image.url,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        is EditImage.Local -> Image(
                                            bitmap = image.image.bitmap.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.5f))
                                            .clickable { editImages = editImages.toMutableList().also { list -> if (index < list.size) list.removeAt(index) } },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Close, "移除", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = 1.dp,
                                        color = Divider,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { imagePicker.launch("image/*") },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("📷", fontSize = 24.sp)
                                    Text("添加", fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        CompactTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "商品名称 *",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactTextField(
                                value = originalPrice,
                                onValueChange = { originalPrice = it },
                                label = "原价",
                                prefix = "¥",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            CompactTextField(
                                value = marketPrice,
                                onValueChange = { marketPrice = it },
                                label = "市场价",
                                prefix = "¥",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        CompactTextField(
                            value = expectedPrice,
                            onValueChange = { expectedPrice = it },
                            label = "预期出售价",
                            prefix = "¥",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        CompactTextField(
                            value = quantity,
                            onValueChange = { quantity = it.filter { c -> c.isDigit() } },
                            label = "库存数量 *",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        CompactTextField(
                            value = storageLocation,
                            onValueChange = { storageLocation = it },
                            label = "仓储位置",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        CompactTextField(
                            value = remark,
                            onValueChange = { remark = it },
                            label = "备注信息",
                            singleLine = false,
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("分区与编码", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnBackground)
                        Spacer(Modifier.height(10.dp))

                        CompactDropdown(
                            "主分区",
                            mainZone,
                            (availableZones + listOf("A", "B", "C", "D", "E")).distinct().map { it to it },
                            { mainZone = it },
                            Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))

                        CompactDropdown(
                            "子分区",
                            subZone,
                            (availableSubZones + listOf("1", "2", "3", "4", "5", "6", "7", "8", "9")).distinct().map { it to it },
                            { subZone = it },
                            Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))

                        CompactDropdown(
                            "状态编码",
                            statusCodes.find { it.code == statusCode }?.let { "${it.code} - ${it.label}" } ?: statusCode,
                            statusCodes.map { it.code to "${it.code} - ${it.label}" },
                            { statusCode = it },
                            Modifier.fillMaxWidth()
                        )

                        if (codePreview.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TagBlueBg
                            ) {
                                Text(
                                    "生成编码: $codePreview",
                                    fontSize = 13.sp,
                                    color = TagBlueText,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

Spacer(Modifier.height(10.dp))

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("分类", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnBackground)
                        Spacer(Modifier.height(8.dp))
                        CompactDropdown(
                            "系列",
                            seriesOptions.firstOrNull { it.id == selectedSeriesId }?.name ?: "无",
                            listOf("" to "无") + seriesOptions.map { it.id to it.name },
                            { selectedSeriesId = it },
                            Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        CompactDropdown(
                            "套装类型",
                            setTypeOptions.firstOrNull { it.id == selectedSetTypeId }?.name ?: "无",
                            listOf("" to "无") + setTypeOptions.map { it.id to it.name },
                            { selectedSetTypeId = it },
                            Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        CompactDropdown(
                            "商品类型",
                            productTypeOptions.firstOrNull { it.id == selectedProductTypeId }?.name ?: "无",
                            listOf("" to "无") + productTypeOptions.map { it.id to it.name },
                            { selectedProductTypeId = it },
                            Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("角色", fontSize = 13.sp, color = TextSecondary)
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
                    }
                }

                Spacer(Modifier.height(10.dp))

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("标签", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnBackground, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showNewTagDialog = true; newTagName = ""; newTagColor = "#1890ff" }) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp), tint = Primary)
                                Spacer(Modifier.width(2.dp))
                                Text("新建", fontSize = 13.sp, color = Primary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (allTags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                allTags.forEach { tag ->
                                    val isSelected = tag.id in selectedTagIds
                                    val tagColor = parseTagColor(tag.color)
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSelected) tagColor.copy(alpha = 0.1f) else SurfaceVariant,
                                        onClick = {
                                            selectedTagIds = if (isSelected) selectedTagIds - tag.id
                                            else selectedTagIds + tag.id
                                        }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(8.dp).clip(CircleShape)
                                                    .background(if (isSelected) tagColor else TagGrayText)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                tag.name,
                                                fontSize = 12.sp,
                                                color = if (isSelected) tagColor else TextSecondary,
                                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text("暂无标签", fontSize = 13.sp, color = TextSecondary)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (error != null) {
                    Text(error!!, color = Error, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(8.dp))
                }

                Button(
                    onClick = {
                        saving = true
                        error = null
                        scope.launch {
                            val qty = quantity.toIntOrNull()
                            val oPrice = originalPrice.toDoubleOrNull()
                            val mPrice = marketPrice.toDoubleOrNull()
                            val ePrice = expectedPrice.toDoubleOrNull()
                            val tags = selectedTagIds.toList().ifEmpty { null }
                            val remoteImageUrls = mutableListOf<String>()
                            for (item in editImages) {
                                when (item) {
                                    is EditImage.Remote -> remoteImageUrls.add(item.url)
                                    is EditImage.Local -> {
                                        val uploadResult = productRepo.uploadBitmap(item.image.bitmap)
                                        if (uploadResult.isFailure) {
                                            saving = false
                                            error = uploadResult.exceptionOrNull()?.message ?: "图片上传失败"
                                            return@launch
                                        }
                                        remoteImageUrls.add(uploadResult.getOrThrow())
                                    }
                                }
                            }
                            if (isEditing && productId != null) {
                                productRepo.update(
                                    UpdateProductReq(
                                        id = productId,
                                        name = name,
                                        quantity = qty,
                                        originalPrice = oPrice,
                                        marketPrice = mPrice,
                                        expectedPrice = ePrice,
                                        storageLocation = storageLocation.ifBlank { null },
                                        remark = remark.ifBlank { null },
                                        statusCode = statusCode,
                                        mainZone = mainZone,
                                        subZone = subZone,
                                        imageUrl = remoteImageUrls.firstOrNull(),
                                        images = remoteImageUrls.ifEmpty { null },
                                        tags = tags,
                                        seriesId = selectedSeriesId.ifBlank { null },
                                        setTypeId = selectedSetTypeId.ifBlank { null },
                                        productTypeId = selectedProductTypeId.ifBlank { null },
                                        characterIds = selectedCharacterIds.toList().ifEmpty { null }
                                    )
                                ).fold(
                                    onSuccess = { saving = false; SyncEventBus.notifyRefresh(); onBack() },
                                    onFailure = { e -> error = e.message; saving = false }
                                )
                            } else {
                                productRepo.allocateSeq(currentInventoryId, mainZone, subZone).fold(
                                    onSuccess = { seq ->
                                        inboundRepo.single(
                                            InboundSingleReq(
                                                inventoryId = currentInventoryId,
                                                code = "$mainZone$subZone-${seq.toString().padStart(4, '0')}",
                                                mainZone = mainZone,
                                                subZone = subZone,
                                                seqNumber = seq,
                                                quantity = qty,
                                                statusCode = statusCode,
                                                name = name,
                                                originalPrice = oPrice,
                                                marketPrice = mPrice,
                                                expectedPrice = ePrice,
                                                remark = remark.ifBlank { null },
                                                storageLocation = storageLocation.ifBlank { null },
                                                imageUrl = remoteImageUrls.firstOrNull(),
                                                images = remoteImageUrls.ifEmpty { null },
                                                tags = tags,
                                                seriesId = selectedSeriesId.ifBlank { null },
                                                setTypeId = selectedSetTypeId.ifBlank { null },
                                                productTypeId = selectedProductTypeId.ifBlank { null },
                                                characterIds = selectedCharacterIds.toList().ifEmpty { null }
                                            )
                                        ).fold(
                                            onSuccess = { saving = false; SyncEventBus.notifyRefresh(); onBack() },
                                            onFailure = { e -> error = e.message; saving = false }
                                        )
                                    },
                                    onFailure = { e -> error = e.message; saving = false }
                                )
                            }
                        }
                    },
                    enabled = saveEnabled && !saving,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    if (saving) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = OnPrimary, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (isEditing) "保存修改" else "确认新建", color = OnPrimary, modifier = Modifier.padding(vertical = 4.dp))
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showNewTagDialog) {
        AlertDialog(
            onDismissRequest = { showNewTagDialog = false },
            shape = RoundedCornerShape(12.dp),
            title = { Text("新建标签", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        label = { Text("标签名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("选择颜色", fontSize = 13.sp, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        tagColors.forEach { colorHex ->
                            val isSelected = newTagColor == colorHex
                            Box(
                                modifier = Modifier.size(36.dp)
                                    .clip(CircleShape)
                                    .background(parseTagColor(colorHex))
                                    .clickable { newTagColor = colorHex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Text("✓", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newTagName.isNotBlank()) {
                            showNewTagDialog = false
                            scope.launch {
                                tagRepo.create(newTagName, newTagColor).fold(
                                    onSuccess = {
                                        tagRepo.loadTags().fold(
                                            onSuccess = { allTags = it },
                                            onFailure = {}
                                        )
                                    },
                                    onFailure = {}
                                )
                            }
                        }
                    },
                    enabled = newTagName.isNotBlank()
                ) {
                    Text("创建", color = Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewTagDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}

private val tagColors = listOf(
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


