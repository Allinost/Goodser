package com.goodser.app.ui.returns

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.CreateReturnReq
import com.goodser.app.data.model.OutboundOrder
import com.goodser.app.data.model.RETURN_REASONS
import com.goodser.app.data.model.ReturnItem
import com.goodser.app.data.repository.ReturnRepository
import com.goodser.app.ui.components.NetworkImage
import com.goodser.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateReturnDialog(
    order: OutboundOrder,
    inventoryId: String,
    onDismiss: () -> Unit,
    onCreated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ReturnRepository() }
    val orderItems = order.items.orEmpty()
    var quantities by remember {
        mutableStateOf(orderItems.associate { it.productId to 0 })
    }
    var reason by remember { mutableStateOf("return_refund") }
    var remark by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val total = quantities.values.sum()

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("发起退货", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp)) {
                Text("退货原因", fontSize = 13.sp, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RETURN_REASONS.forEach { (value, label) ->
                        FilterChip(
                            selected = reason == value,
                            onClick = { reason = value },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("退货商品", fontSize = 13.sp, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(orderItems, key = { it.productId }) { item ->
                        val qty = quantities[item.productId] ?: 0
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (qty > 0) Primary.copy(alpha = 0.08f) else SurfaceVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NetworkImage(
                                    url = item.imageUrl,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.productName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OnBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${item.productCode} · 可退 ${item.quantity}",
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                                OutlinedIconButton(
                                    onClick = {
                                        quantities = quantities + (item.productId to (qty - 1).coerceAtLeast(0))
                                    },
                                    enabled = qty > 0
                                ) {
                                    Icon(Icons.Default.Remove, "减少", modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    "$qty",
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Primary
                                )
                                OutlinedIconButton(
                                    onClick = {
                                        quantities = quantities + (item.productId to (qty + 1).coerceAtMost(item.quantity))
                                    },
                                    enabled = qty < item.quantity
                                ) {
                                    Icon(Icons.Default.Add, "增加", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("合计退货 $total 件", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Primary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注") },
                    placeholder = { Text("可选") },
                    minLines = 2,
                    maxLines = 3
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, color = Error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (submitting || total <= 0) return@Button
                    val returnItems = orderItems
                        .mapNotNull { item ->
                            val qty = quantities[item.productId] ?: 0
                            if (qty <= 0) null
                            else ReturnItem(
                                productId = item.productId,
                                productName = item.productName,
                                productCode = item.productCode,
                                quantity = qty,
                                imageUrl = item.imageUrl
                            )
                        }
                    scope.launch {
                        submitting = true
                        error = null
                        repo.create(
                            inventoryId = inventoryId,
                            outboundOrderId = order.id,
                            req = CreateReturnReq(
                                outboundOrderId = order.id,
                                reason = reason,
                                remark = remark.ifBlank { null },
                                items = returnItems
                            )
                        ).fold(
                            onSuccess = {
                                submitting = false
                                Toast.makeText(context, "退货单已创建", Toast.LENGTH_SHORT).show()
                                onCreated()
                            },
                            onFailure = {
                                submitting = false
                                error = it.message ?: "创建退货单失败"
                            }
                        )
                    }
                },
                enabled = total > 0 && !submitting,
                shape = RoundedCornerShape(8.dp)
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = OnPrimary
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text("提交退货")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) { Text("取消") }
        },
        shape = RoundedCornerShape(12.dp)
    )
}
