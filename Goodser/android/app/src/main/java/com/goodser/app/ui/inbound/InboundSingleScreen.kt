package com.goodser.app.ui.inbound

import androidx.compose.foundation.layout.ExperimentalLayoutApi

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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.*
import com.goodser.app.data.repository.DictionaryRepository
import com.goodser.app.data.repository.InboundRepository
import com.goodser.app.data.repository.InventoryRepository
import com.goodser.app.data.repository.ProductRepository
import com.goodser.app.data.repository.StatusCodeRepository
import com.goodser.app.data.repository.TagRepository
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.components.CompactDropdown
import com.goodser.app.ui.components.CompactTextField
import com.goodser.app.ui.components.rememberImageCaptureHandler
import com.goodser.app.ui.theme.*
import com.goodser.app.util.ImageCacheManager
import com.goodser.app.util.LocalImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ZONES = listOf("A", "B", "C", "D", "E", "F", "G", "H")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

@Composable
fun InboundSingleScreen(
    currentInventoryId: String,
    currentInventoryName: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inboundRepo = remember { InboundRepository() }
    val productRepo = remember { ProductRepository() }
    val tagRepo = remember { TagRepository() }
    val statusCodeRepo = remember { StatusCodeRepository() }
    val inventoryRepo = remember { InventoryRepository() }
    val dictionaryRepo = remember { DictionaryRepository() }

    var inventories by remember { mutableStateOf<List<Inventory>>(emptyList()) }
    var selectedInventoryId by remember { mutableStateOf(currentInventoryId) }
    var name by remember { mutableStateOf("") }
    var images by remember { mutableStateOf<List<LocalImage>>(emptyList()) }
    var mainZone by remember { mutableStateOf("A") }
    var subZone by remember { mutableStateOf("A") }
    var statusCode by remember { mutableStateOf("A") }
    var quantity by remember { mutableStateOf("") }
    var originalPrice by remember { mutableStateOf("") }
    var marketPrice by remember { mutableStateOf("") }
    var expectedPrice by remember { mutableStateOf("") }
    var storageLocation by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var selectedTagIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var availableTags by remember { mutableStateOf<List<GoodserTag>>(emptyList()) }
    var statusCodes by remember { mutableStateOf<List<StatusCode>>(emptyList()) }
    var seriesOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var characterOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var setTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var productTypeOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var selectedSeriesId by remember { mutableStateOf("") }
    var selectedCharacterIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSetTypeId by remember { mutableStateOf("") }
    var selectedProductTypeId by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }

    val imageCapture = rememberImageCaptureHandler { image ->
        images = (images + image).distinctBy { it.id }
    }

    LaunchedEffect(Unit) {
        inventoryRepo.loadInventories().fold(
            onSuccess = { list ->
                inventories = list
                if (selectedInventoryId.isBlank()) selectedInventoryId = list.firstOrNull()?.id ?: ""
            },
            onFailure = {}
        )
        tagRepo.loadTags().fold(onSuccess = { availableTags = it }, onFailure = {})
        statusCodeRepo.loadStatusCodes().fold(onSuccess = { statusCodes = it }, onFailure = {})
        dictionaryRepo.load("series").onSuccess { seriesOptions = it }
        dictionaryRepo.load("character").onSuccess { characterOptions = it }
        dictionaryRepo.load("set_type").onSuccess { setTypeOptions = it }
        dictionaryRepo.load("product_type").onSuccess { productTypeOptions = it }
    }
    LaunchedEffect(success) { if (success) { SyncEventBus.notifyRefresh(); onBack() } }

    val selectedInventoryName = inventories.find { it.id == selectedInventoryId }?.name
        ?: currentInventoryName.ifBlank { if (selectedInventoryId.isBlank()) "未选择" else "当前库存" }

    val previewCode = if (mainZone.isNotBlank() && subZone.isNotBlank() && quantity.toIntOrNull() != null && quantity.toInt() > 0) {
        "$mainZone-$subZone-XXXX-${quantity}-$statusCode"
    } else ""

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("新增入库") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Surface, titleContentColor = TextPrimary, navigationIconContentColor = TextPrimary)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp).background(Background)
            ) {
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        CompactDropdown(
                            label = "入库目录 *",
                            value = selectedInventoryName,
                            options = inventories.map { it.id to it.name },
                            onSelect = { selectedInventoryId = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Surface)) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("商品图片", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        if (images.isNotEmpty()) Text("（${images.size}张，首图为主图）", fontSize = 12.sp, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            images.forEachIndexed { index, image ->
                                Box(modifier = Modifier.size(72.dp)) {
                                    Image(
                                        bitmap = image.bitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    IconButton(onClick = { images = images.toMutableList().also { list -> if (index < list.size) list.removeAt(index) } }, modifier = Modifier.align(Alignment.TopEnd).size(20.dp)) {
                                        Icon(Icons.Default.Close, "删除", tint = Error, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            if (images.size < 9) {
                                Box(
                                    modifier = Modifier.size(72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, Outline, RoundedCornerShape(8.dp))
                                        .clickable { imageCapture.takePhoto() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.PhotoCamera, null, tint = TextSecondary, modifier = Modifier.size(22.dp))
                                        Text("拍照", fontSize = 10.sp, color = TextSecondary)
                                    }
                                }
                                Box(
                                    modifier = Modifier.size(72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, Outline, RoundedCornerShape(8.dp))
                                        .clickable { imageCapture.pickGallery() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.PhotoLibrary, null, tint = TextSecondary, modifier = Modifier.size(22.dp))
                                        Text("相册", fontSize = 10.sp, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        CompactTextField(value = name, onValueChange = { name = it }, label = "商品名称 *", modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactTextField(value = originalPrice, onValueChange = { originalPrice = it }, label = "原价", prefix = "¥", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            CompactTextField(value = marketPrice, onValueChange = { marketPrice = it }, label = "市场价", prefix = "¥", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactTextField(value = expectedPrice, onValueChange = { expectedPrice = it }, label = "预期出售价", prefix = "¥", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            CompactTextField(value = quantity, onValueChange = { quantity = it.filter { c -> c.isDigit() } }, label = "库存数量 *", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        CompactTextField(value = storageLocation, onValueChange = { storageLocation = it }, label = "仓储位置", placeholder = "如: A区-1架-2层", modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        CompactTextField(value = remark, onValueChange = { remark = it }, label = "备注信息", singleLine = false, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(10.dp))

                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("分区与状态", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        Spacer(Modifier.height(8.dp))

                        CompactDropdown("主分区 *", mainZone, ZONES.map { it to it }, { mainZone = it }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))

                        CompactDropdown("子分区 *", subZone, ZONES.map { it to it }, { subZone = it }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))

                        CompactDropdown(
                            "状态编码 *",
                            statusCodes.find { it.code == statusCode }?.let { "${it.code} - ${it.label}" } ?: statusCode,
                            statusCodes.map { it.code to "${it.code} - ${it.label}" },
                            { statusCode = it },
                            Modifier.fillMaxWidth()
                        )

                        if (previewCode.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("生成编码: ", fontSize = 12.sp, color = TextSecondary)
                                Text(previewCode, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("分类", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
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

                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("商品标签", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        if (availableTags.isEmpty()) {
                            Text("暂无可用标签", fontSize = 13.sp, color = TextSecondary)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                availableTags.forEach { tag ->
                                    val selected = selectedTagIds.contains(tag.id)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedTagIds = if (selected) selectedTagIds - tag.id else selectedTagIds + tag.id
                                        },
                                        label = { Text(tag.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(shadowElevation = 8.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (error != null) { Text(error!!, color = Error, fontSize = 13.sp); Spacer(Modifier.height(8.dp)) }
                    Button(
                        onClick = {
                            if (selectedInventoryId.isBlank()) return@Button
                            scope.launch {
                                loading = true; error = null
                                try {
                                    val qty = quantity.toIntOrNull() ?: 0
                                    if (name.isBlank()) { error = "请输入商品名称"; loading = false; return@launch }
                                    if (qty <= 0) { error = "请输入有效数量"; loading = false; return@launch }
                                    val remoteImages = images.map { image ->
                                        productRepo.uploadBitmap(image.bitmap).getOrThrow()
                                    }
                                    val seq = productRepo.allocateSeq(selectedInventoryId, mainZone, subZone).getOrNull() ?: 1
                                    inboundRepo.single(InboundSingleReq(
                                        inventoryId = selectedInventoryId, code = "----",
                                        mainZone = mainZone, subZone = subZone, seqNumber = seq,
                                        quantity = qty, statusCode = statusCode, name = name,
                                        originalPrice = originalPrice.toDoubleOrNull(), marketPrice = marketPrice.toDoubleOrNull(),
                                        expectedPrice = expectedPrice.toDoubleOrNull(), remark = remark.ifBlank { null },
                                        storageLocation = storageLocation.ifBlank { null },
                                        imageUrl = remoteImages.firstOrNull(), images = remoteImages.ifEmpty { null }, tags = selectedTagIds.ifEmpty { null },
                                        seriesId = selectedSeriesId.ifBlank { null },
                                        setTypeId = selectedSetTypeId.ifBlank { null },
                                        productTypeId = selectedProductTypeId.ifBlank { null },
                                        characterIds = selectedCharacterIds.toList().ifEmpty { null }
                                    )).fold(
                                        onSuccess = {
                                            withContext(Dispatchers.IO) {
                                                remoteImages.zip(images).forEach { (url, image) ->
                                                    LocalImageStore.cacheBitmap(context, url, image.bitmap)
                                                }
                                            }
                                            loading = false
                                            success = true
                                        },
                                        onFailure = { loading = false; error = it.message }
                                    )
                                } catch (e: Exception) { loading = false; error = e.message }
                            }
                        },
                        enabled = !loading && name.isNotBlank() && selectedInventoryId.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = OnPrimary)
                        else Text("确认入库")
                    }
                }
            }
        }
    }
}
