package com.goodser.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodser.app.data.model.Product
import com.goodser.app.ui.theme.*

@Composable
fun ProductCard(
    product: Product,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    selected: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (selected) Primary.copy(alpha = 0.08f) else Surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Checkbox(checked = selected, onCheckedChange = { onClick() })
                Spacer(Modifier.width(4.dp))
            }
            NetworkImage(
                url = product.imageUrl?.ifBlank { null } ?: product.images?.firstOrNull(),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // 第一行：编码 / 状态
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        product.code,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusTag(
                        text = statusLabel(product.statusCode),
                        bg = TagBlueBg,
                        textColor = TagBlueText
                    )
                }

                // 第二行：名称 / 价格
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        product.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = OnBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val price = product.expectedPrice ?: product.marketPrice ?: product.originalPrice
                    if (price != null && price > 0) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "¥${"%.2f".format(price)}",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }

                // 第三行：库存 / 标记
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "库存 ${product.quantity}",
                        fontSize = 13.sp,
                        color = Primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (product.reservedQuantity > 0) {
                        Text(
                            "+${product.reservedQuantity}",
                            fontSize = 12.sp,
                            color = Warning,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        product.storageLocation?.takeIf { it.isNotBlank() } ?: "-",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
        HorizontalDivider(color = Divider, thickness = 0.5.dp)
    }
}

@Composable
fun StatusTag(text: String, bg: androidx.compose.ui.graphics.Color, textColor: androidx.compose.ui.graphics.Color) {
    Text(
        text = text,
        fontSize = 11.sp,
        color = textColor,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .background(bg, androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

fun statusLabel(code: String): String = when (code) {
    "A" -> "在库"
    "B" -> "待售"
    "C" -> "已售"
    "D" -> "报废"
    else -> code
}
