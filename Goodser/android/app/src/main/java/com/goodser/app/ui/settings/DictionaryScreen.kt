package com.goodser.app.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.CreateDictionaryReq
import com.goodser.app.data.model.DICTIONARY_KINDS
import com.goodser.app.data.model.Dictionary
import com.goodser.app.data.model.UpdateDictionaryReq
import com.goodser.app.data.model.dictionaryKindLabel
import com.goodser.app.data.repository.DictionaryRepository
import com.goodser.app.ui.components.CompactDropdown
import com.goodser.app.ui.components.CompactTextField
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.components.EmptyState
import com.goodser.app.ui.components.ErrorState
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionaryScreen(onBack: () -> Unit) {
    val repo = remember { DictionaryRepository() }
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf("series") }
    var items by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var seriesOptions by remember { mutableStateOf<List<Dictionary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Dictionary?>(null) }
    var deleteTarget by remember { mutableStateOf<Dictionary?>(null) }
    var saving by remember { mutableStateOf(false) }
    var formName by remember { mutableStateOf("") }
    var formCode by remember { mutableStateOf("") }
    var formSort by remember { mutableStateOf("0") }
    var formEnabled by remember { mutableStateOf(true) }
    var formParentId by remember { mutableStateOf("") }

    LaunchedEffect(kind, refreshKey) {
        loading = true
        error = null
        repo.load(kind).fold(
            onSuccess = { items = it; loading = false },
            onFailure = { error = it.message; loading = false }
        )
    }

    LaunchedEffect(kind, refreshKey) {
        if (kind == "character") {
            repo.load("series").onSuccess { seriesOptions = it }
        }
    }

    fun openCreate() {
        editing = null
        formName = ""
        formCode = ""
        formSort = "0"
        formEnabled = true
        formParentId = ""
        showDialog = true
    }

    fun openEdit(item: Dictionary) {
        editing = item
        formName = item.name
        formCode = item.code
        formSort = item.sortOrder.toString()
        formEnabled = item.enabled
        formParentId = item.parentId.orEmpty()
        showDialog = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("字典管理", fontWeight = FontWeight.SemiBold) },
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
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { openCreate() },
                containerColor = Primary
            ) {
                Icon(Icons.Default.Add, "新建", tint = OnPrimary)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DICTIONARY_KINDS.forEach { (value, label) ->
                    FilterChip(
                        selected = kind == value,
                        onClick = { kind = value },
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
                items.isEmpty() -> EmptyState(
                    title = "暂无${dictionaryKindLabel(kind)}",
                    description = "点击右下角新建",
                    modifier = Modifier.padding(16.dp)
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OnBackground
                                    )
                                    Text(
                                        item.code + if (!item.enabled) " · 已停用" else "",
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                    if (kind == "character" && !item.parentId.isNullOrBlank()) {
                                        val parent = seriesOptions.firstOrNull { it.id == item.parentId }
                                        if (parent != null) {
                                            Text("所属系列：${parent.name}", fontSize = 11.sp, color = TextSecondary)
                                        }
                                    }
                                }
                                IconButton(onClick = { openEdit(item) }) {
                                    Icon(Icons.Default.Edit, "编辑", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteTarget = item }) {
                                    Icon(Icons.Default.Delete, "删除", tint = Error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { if (!saving) showDialog = false },
            title = {
                Text(if (editing == null) "新建${dictionaryKindLabel(kind)}" else "编辑${dictionaryKindLabel(kind)}")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactTextField(
                        value = formName,
                        onValueChange = { formName = it },
                        label = "名称 *",
                        modifier = Modifier.fillMaxWidth()
                    )
                    CompactTextField(
                        value = formCode,
                        onValueChange = { formCode = it },
                        label = "编码",
                        placeholder = "留空自动生成",
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (kind == "character") {
                        val options = listOf("" to "无") + seriesOptions.map { it.id to it.name }
                        val label = seriesOptions.firstOrNull { it.id == formParentId }?.name ?: "无"
                        CompactDropdown(
                            label = "所属系列",
                            value = label,
                            options = options,
                            onSelect = { formParentId = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    CompactTextField(
                        value = formSort,
                        onValueChange = { formSort = it.filter { c -> c.isDigit() } },
                        label = "排序",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("启用", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                        Switch(checked = formEnabled, onCheckedChange = { formEnabled = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (formName.isBlank() || saving) return@Button
                        saving = true
                        scope.launch {
                            val code = formCode.ifBlank { "${kind}_${System.currentTimeMillis()}" }
                            val result = if (editing == null) {
                                repo.create(
                                    CreateDictionaryReq(
                                        kind = kind,
                                        code = code,
                                        name = formName.trim(),
                                        parentId = formParentId.ifBlank { null },
                                        sortOrder = formSort.toIntOrNull() ?: 0,
                                        enabled = formEnabled
                                    )
                                )
                            } else {
                                repo.update(
                                    UpdateDictionaryReq(
                                        id = editing!!.id,
                                        code = code,
                                        name = formName.trim(),
                                        parentId = formParentId.ifBlank { null },
                                        sortOrder = formSort.toIntOrNull() ?: 0,
                                        enabled = formEnabled
                                    )
                                )
                            }
                            saving = false
                            result.fold(
                                onSuccess = {
                                    showDialog = false
                                    refreshKey++
                                },
                                onFailure = { error = it.message }
                            )
                        }
                    },
                    enabled = formName.isNotBlank() && !saving
                ) {
                    if (saving) CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = OnPrimary
                    ) else Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }, enabled = !saving) { Text("取消") }
            },
            shape = RoundedCornerShape(12.dp)
        )
    }

    val target = deleteTarget
    if (target != null) {
        ConfirmDialog(
            title = "删除${dictionaryKindLabel(kind)}",
            message = "确定删除「${target.name}」？被商品或捆引用的字典无法删除。",
            confirmText = "删除",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    repo.delete(target.id).fold(
                        onSuccess = { refreshKey++ },
                        onFailure = { error = it.message }
                    )
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
