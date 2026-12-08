package com.goodser.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.EmbeddingStats
import com.goodser.app.data.repository.RecognitionRepository
import com.goodser.app.ui.components.ConfirmDialog
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintenanceScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { RecognitionRepository() }

    var stats by remember { mutableStateOf<EmbeddingStats?>(null) }
    var statsLoading by remember { mutableStateOf(true) }
    var statsError by remember { mutableStateOf<String?>(null) }
    var rebuilding by remember { mutableStateOf(false) }
    var purging by remember { mutableStateOf(false) }
    var showRebuildConfirm by remember { mutableStateOf(false) }
    var showPurgeConfirm by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }

    fun loadStats() {
        if (inventoryId.isBlank()) {
            statsLoading = false
            statsError = "请先选择库存目录"
            return
        }
        statsLoading = true
        statsError = null
        scope.launch {
            repo.embeddingStats(inventoryId).fold(
                onSuccess = { stats = it; statsLoading = false },
                onFailure = { statsError = it.message; statsLoading = false }
            )
        }
    }

    LaunchedEffect(inventoryId, refreshKey) { loadStats() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("识别与运维") },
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
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                inventoryName.ifBlank { "当前库存" },
                fontSize = 12.sp,
                color = TextSecondary
            )

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Surface)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("向量索引", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = OnBackground, modifier = Modifier.weight(1f))
                        if (statsLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else TextButton(onClick = { refreshKey++ }) { Text("刷新", fontSize = 12.sp) }
                    }
                    when {
                        statsError != null -> {
                            Text(statsError.orEmpty(), fontSize = 12.sp, color = Error)
                            TextButton(onClick = { refreshKey++ }) { Text("重试") }
                        }
                        stats != null -> {
                            val s = stats!!
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatItem("商品", s.products.toString(), Modifier.weight(1f))
                                StatItem("有图", s.productsWithImage.toString(), Modifier.weight(1f))
                                StatItem("向量", s.embeddings.toString(), Modifier.weight(1f))
                            }
                            if (s.models.isNotEmpty()) {
                                Text(
                                    s.models.entries.joinToString("、") { "${it.key}：${it.value}" },
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                "重建会把当前库存所有商品图片重新写入向量索引，商品较多时需要一段时间。",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            Button(
                                onClick = { showRebuildConfirm = true },
                                enabled = !rebuilding,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                if (rebuilding) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = OnPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (rebuilding) "重建中…" else "重建向量索引")
                            }
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Surface)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("识别历史", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = OnBackground)
                    Text(
                        "清空所有识别任务记录和识别原图文件，已生成的商品不会受影响。",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = { showPurgeConfirm = true },
                        enabled = !purging,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        if (purging) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (purging) "清理中…" else "清空识别历史", color = Error)
                    }
                }
            }
        }
    }

    if (showRebuildConfirm) {
        ConfirmDialog(
            title = "重建向量索引",
            message = "将重新计算当前库存所有商品图片的向量，期间识别结果可能暂时不准确。继续吗？",
            confirmText = "开始重建",
            onConfirm = {
                showRebuildConfirm = false
                rebuilding = true
                scope.launch {
                    repo.rebuildEmbeddings(inventoryId).fold(
                        onSuccess = {
                            rebuilding = false
                            Toast.makeText(
                                context,
                                "重建完成：总数 ${it.total}，成功 ${it.indexed}，失败 ${it.failed}",
                                Toast.LENGTH_LONG
                            ).show()
                            refreshKey++
                        },
                        onFailure = {
                            rebuilding = false
                            Toast.makeText(context, it.message ?: "重建失败", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            },
            onDismiss = { showRebuildConfirm = false }
        )
    }

    if (showPurgeConfirm) {
        ConfirmDialog(
            title = "清空识别历史",
            message = "将删除所有识别任务记录和识别原图文件，操作不可恢复。已入库的商品不受影响。",
            confirmText = "清空",
            isDestructive = true,
            onConfirm = {
                showPurgeConfirm = false
                purging = true
                scope.launch {
                    repo.purgeHistory().fold(
                        onSuccess = {
                            purging = false
                            Toast.makeText(
                                context,
                                "已清理 ${it.deletedJobs} 条记录、${it.deletedObjects} 个文件" +
                                    if (it.failedObjects > 0) "，${it.failedObjects} 个失败" else "",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onFailure = {
                            purging = false
                            Toast.makeText(context, it.message ?: "清理失败", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            },
            onDismiss = { showPurgeConfirm = false }
        )
    }
}

@Composable
private fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, fontSize = 11.sp, color = TextSecondary)
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Primary)
    }
}
