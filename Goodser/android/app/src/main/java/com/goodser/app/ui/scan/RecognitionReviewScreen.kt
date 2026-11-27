package com.goodser.app.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.goodser.app.data.model.RecognitionCandidate
import com.goodser.app.data.model.RecognitionGroup
import com.goodser.app.ui.theme.*

@Composable
fun RecognitionReviewScreen(
    jobId: String,
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    viewModel: RecognitionReviewViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(jobId) { viewModel.load(jobId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("识别复核", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text(
                    if (state.rows.isEmpty()) "正在读取识别结果" else "检测到 ${state.rows.size} 个商品框",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
            if (state.loading || state.applying) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp).padding(end = 4.dp),
                    color = Primary,
                    strokeWidth = 2.dp
                )
            }
        }

        val error = state.error
        if (!error.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable { viewModel.clearError() },
                shape = RoundedCornerShape(8.dp),
                color = Error.copy(alpha = 0.12f)
            ) {
                Text(
                    error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = Error,
                    fontSize = 12.sp
                )
            }
        }

        when {
            state.loading -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Primary)
            }

            state.rows.isEmpty() -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "没有识别到商品框。可以返回重新拍照，或换一张更清晰的照片。",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Primary.copy(alpha = 0.08f)
                    ) {
                        Text(
                            "已确认 ${state.confirmedKinds} 款 / ${state.confirmedQuantity} 件。" +
                                "每个框从候选里选商品、调整数量后打开确认；提交只生成入库草稿，不直接改库存。",
                            modifier = Modifier.padding(12.dp),
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
                itemsIndexed(state.rows, key = { _, row -> row.itemId }) { index, row ->
                    ReviewItemCard(
                        index = index,
                        row = row,
                        onChoose = { productId -> viewModel.chooseCandidate(row.itemId, productId) },
                        onQuantity = { delta -> viewModel.changeQuantity(row.itemId, delta) },
                        onConfirm = { checked -> viewModel.setConfirmed(row.itemId, checked) },
                        onProductClick = onProductClick
                    )
                }
            }
        }

        Surface(shadowElevation = 8.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Button(
                    onClick = { viewModel.apply() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = state.canApply
                ) {
                    if (state.applying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("提交中…")
                    } else {
                        Text("生成入库草稿（${state.confirmedKinds} 款 / ${state.confirmedQuantity} 件）")
                    }
                }
            }
        }
    }

    val appliedGroups = state.appliedGroups
    if (appliedGroups != null) {
        AppliedDraftDialog(
            groups = appliedGroups,
            onDone = {
                viewModel.clearApplied()
                onBack()
            }
        )
    }
}

@Composable
private fun ReviewItemCard(
    index: Int,
    row: ReviewRow,
    onChoose: (String) -> Unit,
    onQuantity: (Int) -> Unit,
    onConfirm: (Boolean) -> Unit,
    onProductClick: (String) -> Unit
) {
    val item = row.item
    val unmatched = item.productId.isNullOrBlank()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.confirmed) Primary.copy(alpha = 0.08f) else Surface
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(if (unmatched) Warning.copy(alpha = 0.15f) else Primary.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${index + 1}", fontSize = 12.sp, color = if (unmatched) Warning else Primary)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        row.selectedName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        buildString {
                            append("数量 ×${item.quantity.coerceAtLeast(1)}")
                            if (item.confidence > 0) append(" · 置信度 ${(item.confidence * 100).toInt()}%")
                            if (unmatched) append(" · 未匹配")
                        },
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
                if (row.updating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Primary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Switch(
                        checked = item.confirmed,
                        onCheckedChange = onConfirm,
                        enabled = !unmatched
                    )
                }
            }

            if (row.candidates.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(row.candidates, key = { it.productId ?: it.sourceId ?: it.displayName }) { candidate ->
                        CandidateChip(
                            candidate = candidate,
                            selected = candidate.productId != null && candidate.productId == item.productId,
                            onClick = { candidate.productId?.let(onChoose) }
                        )
                    }
                }
            }

            if (unmatched) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "没有相似商品：可以到商品列表新建商品，再回到这里重新识别。",
                    fontSize = 11.sp,
                    color = Warning
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("数量", fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.width(8.dp))
                OutlinedIconButton(onClick = { onQuantity(-1) }, enabled = !row.updating) {
                    Icon(Icons.Default.Remove, contentDescription = "减少", modifier = Modifier.size(16.dp))
                }
                Text(
                    "${item.quantity.coerceAtLeast(1)}",
                    modifier = Modifier.padding(horizontal = 12.dp),
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                OutlinedIconButton(onClick = { onQuantity(1) }, enabled = !row.updating) {
                    Icon(Icons.Default.Add, contentDescription = "增加", modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.weight(1f))
                if (!unmatched) {
                    TextButton(onClick = { item.productId?.let(onProductClick) }) {
                        Text("查看商品", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateChip(
    candidate: RecognitionCandidate,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        FilterChip(
            selected = true,
            onClick = onClick,
            label = {
                Text(
                    "${candidate.displayName} ${(candidate.score * 100).toInt()}%",
                    fontSize = 11.sp
                )
            }
        )
    } else {
        AssistChip(
            onClick = onClick,
            label = {
                Text(
                    "${candidate.displayName} ${(candidate.score * 100).toInt()}%",
                    fontSize = 11.sp
                )
            }
        )
    }
}

@Composable
private fun AppliedDraftDialog(
    groups: List<RecognitionGroup>,
    onDone: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("已生成入库草稿") },
        text = {
            Column {
                Text("以下商品待入库：", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                groups.filter { it.quantity > 0 }.forEach { group ->
                    Text("• ${group.displayName} × ${group.quantity}", fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "草稿保存在识别记录中，库存数量没有变化。",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDone) { Text("完成") }
        },
        shape = RoundedCornerShape(12.dp)
    )
}
