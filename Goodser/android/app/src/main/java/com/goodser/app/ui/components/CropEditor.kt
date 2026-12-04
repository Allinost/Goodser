package com.goodser.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import com.goodser.app.ui.theme.Primary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditTab(val label: String) { CROP("裁剪"), ROTATE("旋转"), SCALE("缩放"), CORRECT("校正") }

private enum class CropMode(val label: String, val ratio: Float? = null, val mask: MaskType = MaskType.NONE, val noCrop: Boolean = false) {
    NONE("无", noCrop = true),
    R1_1("1:1", 1f),
    R2_3("2:3", 2f / 3f),
    R3_2("3:2", 3f / 2f),
    R9_16("9:16", 9f / 16f),
    R16_9("16:9", 16f / 9f),
    CIRCLE("圆", 1f, MaskType.CIRCLE),
    ELLIPSE("椭圆", 2f / 3f, MaskType.ELLIPSE),
    ELLIPSE_H("椭圆", 3f / 2f, MaskType.ELLIPSE),
    FREE("自由", noCrop = false)
}

private enum class MaskType { NONE, CIRCLE, ELLIPSE }

@Composable
fun CropEditorDialog(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    var working by remember { mutableStateOf(bitmap) }
    var tab by remember { mutableStateOf(EditTab.CROP) }
    var mode by remember { mutableStateOf(CropMode.R9_16) }
    var cropRect by remember { mutableStateOf<Rect?>(null) }
    var freeRect by remember { mutableStateOf(Rect(0.05f, 0.05f, 0.95f, 0.95f)) }
    var scale by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var correctionOn by remember { mutableStateOf(false) }
    var quad by remember { mutableStateOf(identityQuad()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var freeDragging by remember { mutableIntStateOf(-1) }
    var correcting by remember { mutableIntStateOf(-1) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    DisposableEffect(view) {
        val activity = view.context.findActivity()
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (previousStatus != null) controller.isAppearanceLightStatusBars = previousStatus
            if (previousNav != null) controller.isAppearanceLightNavigationBars = previousNav
        }
    }

    LaunchedEffect(mode, canvasSize, tab) {
        if (canvasSize.width == 0 || canvasSize.height == 0) return@LaunchedEffect
        cropRect = when {
            mode.noCrop -> null
            mode == CropMode.FREE -> freeRect
            mode.ratio != null -> fixedCropRect(mode.ratio!!, canvasSize)
            else -> null
        }
    }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color(0xFF111318), modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(bottom = 76.dp).navigationBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onCancel) { Text("取消", color = Color.White) }
                    Text(
                        "调整图片",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    TextButton(
                        onClick = {
                            if (saving) return@TextButton
                            saving = true
                            scope.launch {
                                val output = withContext(Dispatchers.Default) {
                                    renderOutput(working, canvasSize, scale, rotation, offset, cropRect, mode)
                                }
                                saving = false
                                onDone(output)
                            }
                        }
                    ) {
                        if (saving) CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Primary
                        ) else Text("完成", color = Primary)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .background(Color(0xFF0B0D10))
                        .clipToBounds()
                        .onSizeChanged { canvasSize = it }
                ) {
                    val matrix = previewMatrix(working, canvasSize, scale, rotation, offset)
                    val currentMatrix by rememberUpdatedState(matrix)
                    val currentQuad by rememberUpdatedState(quad)
                    val currentFreeRect by rememberUpdatedState(freeRect)
                    ComposeCanvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .pointerInput(tab, mode, correctionOn, canvasSize) {
                                if ((tab == EditTab.CORRECT && correctionOn) ||
                                    (tab == EditTab.CROP && mode == CropMode.FREE)
                                ) return@pointerInput
                                detectTransformGestures { _, pan, zoom, rotate ->
                                    scale = (scale * zoom).coerceIn(1f, 6f)
                                    rotation += rotate
                                    offset += pan
                                }
                            }
                    ) {
                        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@ComposeCanvas
                        drawIntoCanvas { canvas ->
                            canvas.save()
                            canvas.nativeCanvas.concat(matrix)
                            canvas.nativeCanvas.drawBitmap(
                                working,
                                0f,
                                0f,
                                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                            )
                            canvas.restore()
                        }

                        cropRect?.let { rectNorm ->
                            val rect = Rect(
                                rectNorm.left * size.width,
                                rectNorm.top * size.height,
                                rectNorm.right * size.width,
                                rectNorm.bottom * size.height
                            )
                            val dim = androidx.compose.ui.graphics.Path().apply {
                                fillType = PathFillType.EvenOdd
                                addRect(Rect(0f, 0f, size.width, size.height))
                                if (mode.mask == MaskType.CIRCLE || mode.mask == MaskType.ELLIPSE) {
                                    addOval(rect)
                                } else {
                                    addRect(rect)
                                }
                            }
                            drawPath(dim, Color.Black.copy(alpha = 0.48f))
                            if (mode.mask == MaskType.CIRCLE || mode.mask == MaskType.ELLIPSE) {
                                drawOval(Color.White, rect.topLeft, rect.size, style = Stroke(2.dp.toPx()))
                            } else {
                                drawRect(Color.White, rect.topLeft, rect.size, style = Stroke(2.dp.toPx()))
                            }
                            if (tab == EditTab.CROP && mode == CropMode.FREE) {
                                val rectHandles = rectHandles(rect)
                                rectHandles.forEachIndexed { index, p ->
                                    val radius = if (index < 4) 9.dp.toPx() else 7.dp.toPx()
                                    drawCircle(Color.White, radius, p)
                                    drawCircle(Primary, radius, p, style = Stroke(2.dp.toPx()))
                                }
                            }
                        }

                        if (tab == EditTab.CORRECT && correctionOn) {
                            val handles = quadHandles(quad).map { q ->
                                val p = floatArrayOf(q.x * working.width, q.y * working.height)
                                matrix.mapPoints(p)
                                Offset(p[0], p[1])
                            }
                            val points = handles.take(4)
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(points[0].x, points[0].y)
                                lineTo(points[1].x, points[1].y)
                                lineTo(points[2].x, points[2].y)
                                lineTo(points[3].x, points[3].y)
                                close()
                            }
                            drawPath(path, Color(0xFF69B1FF), style = Stroke(2.dp.toPx()))
                            handles.forEachIndexed { index, p ->
                                val radius = if (index < 4) 12.dp.toPx() else 7.dp.toPx()
                                drawCircle(Color.White, radius, p)
                                drawCircle(Primary, radius, p, style = Stroke(3.dp.toPx()))
                            }
                        }
                    }

                    if (tab == EditTab.CORRECT && correctionOn) {
                        Box(
                            Modifier.fillMaxSize().pointerInput(working, canvasSize) {
                                detectDragGestures(
                                    onDragStart = { pos ->
                                        val m = currentMatrix
                                        val points = quadHandles(currentQuad).map { q ->
                                            val p = floatArrayOf(q.x * working.width, q.y * working.height)
                                            m.mapPoints(p)
                                            Offset(p[0], p[1])
                                        }
                                        correcting = points.indexOfFirst { (it - pos).getDistance() < 80f }
                                    },
                                    onDrag = { change, _ ->
                                        if (correcting in 0..7) {
                                            val m = currentMatrix
                                            val inv = Matrix().apply { m.invert(this) }
                                            val p = floatArrayOf(change.position.x, change.position.y)
                                            inv.mapPoints(p)
                                            val newPoint = Offset(
                                                (p[0] / working.width).coerceIn(0f, 1f),
                                                (p[1] / working.height).coerceIn(0f, 1f)
                                            )
                                            val q = currentQuad.toMutableList()
                                            if (correcting < 4) {
                                                q[correcting] = newPoint
                                            } else {
                                                val pairs = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0)
                                                val (a, b) = pairs[correcting - 4]
                                                val mid = Offset((q[a].x + q[b].x) / 2f, (q[a].y + q[b].y) / 2f)
                                                val dx = newPoint.x - mid.x
                                                val dy = newPoint.y - mid.y
                                                q[a] = Offset((q[a].x + dx).coerceIn(0f, 1f), (q[a].y + dy).coerceIn(0f, 1f))
                                                q[b] = Offset((q[b].x + dx).coerceIn(0f, 1f), (q[b].y + dy).coerceIn(0f, 1f))
                                            }
                                            quad = q
                                        }
                                    },
                                    onDragEnd = { correcting = -1 },
                                    onDragCancel = { correcting = -1 }
                                )
                            }
                        )
                    }

                    if (tab == EditTab.CROP && mode == CropMode.FREE && cropRect != null) {
                        Box(
                            Modifier.fillMaxSize().pointerInput(canvasSize) {
                                detectDragGestures(
                                    onDragStart = { pos ->
                                        val rect = currentFreeRect.toScreen(canvasSize)
                                        val handles = rectHandles(rect)
                                        freeDragging = handles.indexOfFirst { (it - pos).getDistance() < 80f }
                                        if (freeDragging == -1 && rect.contains(pos)) freeDragging = 8
                                    },
                                    onDrag = { change, drag ->
                                        if (freeDragging == -1) return@detectDragGestures
                                        val r = currentFreeRect
                                        if (freeDragging == 8) {
                                            freeRect = r.moveBy(
                                                drag.x / canvasSize.width,
                                                drag.y / canvasSize.height
                                            )
                                        } else {
                                            val x = (change.position.x / canvasSize.width).coerceIn(0.02f, 0.98f)
                                            val y = (change.position.y / canvasSize.height).coerceIn(0.02f, 0.98f)
                                            val minSize = 0.08f
                                            freeRect = when (freeDragging) {
                                                0 -> Rect(x.coerceAtMost(r.right - minSize), y.coerceAtMost(r.bottom - minSize), r.right, r.bottom)
                                                1 -> Rect(r.left, y.coerceAtMost(r.bottom - minSize), x.coerceAtLeast(r.left + minSize), r.bottom)
                                                2 -> Rect(r.left, r.top, x.coerceAtLeast(r.left + minSize), y.coerceAtLeast(r.top + minSize))
                                                3 -> Rect(x.coerceAtMost(r.right - minSize), r.top, r.right, y.coerceAtLeast(r.top + minSize))
                                                4 -> Rect(r.left, y.coerceAtMost(r.bottom - minSize), r.right, r.bottom)
                                                5 -> Rect(r.left, r.top, x.coerceAtLeast(r.left + minSize), r.bottom)
                                                6 -> Rect(r.left, r.top, r.right, y.coerceAtLeast(r.top + minSize))
                                                else -> Rect(x.coerceAtMost(r.right - minSize), r.top, r.right, r.bottom)
                                            }
                                        }
                                        cropRect = freeRect
                                    },
                                    onDragEnd = { freeDragging = -1 },
                                    onDragCancel = { freeDragging = -1 }
                                )
                            }
                        )
                    }
                }

                Panel(
                    tab = tab,
                    mode = mode,
                    scale = scale,
                    rotation = rotation,
                    correctionOn = correctionOn,
                    onMode = { mode = it; tab = EditTab.CROP },
                    onScale = { scale = it },
                    onRotation = { rotation = it },
                    onToggleCorrection = { correctionOn = !correctionOn },
                    onResetCorrection = { quad = identityQuad() },
                    onApplyCorrection = {
                        if (correctionOn) {
                            scope.launch {
                                val warped = withContext(Dispatchers.Default) { warpPerspective(working, quad) }
                                working = warped
                                quad = identityQuad()
                                correctionOn = false
                                scale = 1f
                                rotation = 0f
                                offset = Offset.Zero
                            }
                        }
                    },
                    onTab = {
                        tab = it
                        if (it == EditTab.CORRECT) correctionOn = true
                    }
                )
            }
        }
    }
}

@Composable
private fun Panel(
    tab: EditTab,
    mode: CropMode,
    scale: Float,
    rotation: Float,
    correctionOn: Boolean,
    onMode: (CropMode) -> Unit,
    onScale: (Float) -> Unit,
    onRotation: (Float) -> Unit,
    onToggleCorrection: () -> Unit,
    onResetCorrection: () -> Unit,
    onApplyCorrection: () -> Unit,
    onTab: (EditTab) -> Unit
) {
    Column(Modifier.fillMaxWidth().background(Color(0xFF171A20))) {
        when (tab) {
            EditTab.CROP -> Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val displayModes = listOf(
                    CropMode.NONE, CropMode.R1_1, CropMode.R2_3,
                    CropMode.R9_16, CropMode.CIRCLE, CropMode.ELLIPSE, CropMode.FREE
                )
                displayModes.forEach { item ->
                    val toggled = when {
                        item == CropMode.R2_3 && mode == CropMode.R3_2 -> true
                        item == CropMode.R9_16 && mode == CropMode.R16_9 -> true
                        item == CropMode.ELLIPSE && mode == CropMode.ELLIPSE_H -> true
                        else -> mode == item
                    }
                    val label = when {
                        item == CropMode.R2_3 && mode == CropMode.R3_2 -> "3:2"
                        item == CropMode.R9_16 && mode == CropMode.R16_9 -> "16:9"
                        else -> item.label
                    }
                    Text(
                        label,
                        color = if (toggled) Color.White else Color(0xFFB7BDC7),
                        fontSize = 13.sp,
                        modifier = Modifier
                            .background(if (toggled) Primary else Color(0xFF272B33), RoundedCornerShape(15.dp))
                            .clickable {
                                when {
                                    item == CropMode.R2_3 && toggled ->
                                        onMode(if (mode == CropMode.R2_3) CropMode.R3_2 else CropMode.R2_3)
                                    item == CropMode.R9_16 && toggled ->
                                        onMode(if (mode == CropMode.R9_16) CropMode.R16_9 else CropMode.R9_16)
                                    item == CropMode.ELLIPSE && toggled ->
                                        onMode(if (mode == CropMode.ELLIPSE) CropMode.ELLIPSE_H else CropMode.ELLIPSE)
                                    else -> onMode(item)
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
            EditTab.ROTATE -> Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("旋转 ${rotation.roundToInt()}°", color = Color.White, fontSize = 13.sp)
                Slider(value = rotation, onValueChange = onRotation, valueRange = -180f..180f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onRotation(rotation - 90f) }) { Text("-90°") }
                    OutlinedButton(onClick = { onRotation(rotation + 90f) }) { Text("+90°") }
                    TextButton(onClick = { onRotation(0f) }) { Text("重置") }
                }
            }
            EditTab.SCALE -> Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("缩放 ${"%.1f".format(scale)}x", color = Color.White, fontSize = 13.sp)
                Slider(value = scale, onValueChange = onScale, valueRange = 1f..6f)
                TextButton(onClick = { onScale(1f) }) { Text("重置") }
            }
            EditTab.CORRECT -> Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = onToggleCorrection) {
                    Text(if (correctionOn) "关闭校正" else "梯形校正")
                }
                TextButton(onClick = onResetCorrection) { Text("重置") }
                Spacer(Modifier.weight(1f))
                Button(onClick = onApplyCorrection, enabled = correctionOn) { Text("应用校正") }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            EditTab.entries.forEach { item ->
                Text(
                    item.label,
                    color = if (tab == item) Primary else Color(0xFFB7BDC7),
                    fontWeight = if (tab == item) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 15.sp,
                    modifier = Modifier.clickable { onTab(item) }.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

private fun fixedCropRect(ratio: Float, size: IntSize): Rect {
    val maxWidth = size.width * 0.9f
    val maxHeight = size.height * 0.72f
    var w = maxWidth
    var h = w / ratio
    if (h > maxHeight) {
        h = maxHeight
        w = h * ratio
    }
    val left = (size.width - w) / 2f / size.width
    val top = (size.height - h) / 2f / size.height
    return Rect(left, top, left + w / size.width, top + h / size.height)
}

private fun rectHandles(rect: Rect): List<Offset> {
    val cx = (rect.left + rect.right) / 2f
    val cy = (rect.top + rect.bottom) / 2f
    return listOf(
        rect.topLeft, rect.topRight, rect.bottomRight, rect.bottomLeft,
        Offset(cx, rect.top), Offset(rect.right, cy), Offset(cx, rect.bottom), Offset(rect.left, cy)
    )
}

private fun quadHandles(quad: List<Offset>): List<Offset> {
    val mids = listOf(
        Offset((quad[0].x + quad[1].x) / 2f, (quad[0].y + quad[1].y) / 2f),
        Offset((quad[1].x + quad[2].x) / 2f, (quad[1].y + quad[2].y) / 2f),
        Offset((quad[2].x + quad[3].x) / 2f, (quad[2].y + quad[3].y) / 2f),
        Offset((quad[3].x + quad[0].x) / 2f, (quad[3].y + quad[0].y) / 2f)
    )
    return quad + mids
}

private fun Rect.toScreen(size: IntSize): Rect =
    Rect(left * size.width, top * size.height, right * size.width, bottom * size.height)

private fun Rect.moveBy(dx: Float, dy: Float): Rect {
    val width = right - left
    val height = bottom - top
    var l = (left + dx).coerceIn(0f, 1f - width)
    var t = (top + dy).coerceIn(0f, 1f - height)
    if (l < 0f) l = 0f
    if (t < 0f) t = 0f
    return Rect(l, t, l + width, t + height)
}

private fun previewMatrix(bitmap: Bitmap, size: IntSize, scale: Float, rotation: Float, offset: Offset): Matrix {
    val base = if (size.width <= 0 || size.height <= 0) 1f else
        min(size.width.toFloat() / bitmap.width, size.height.toFloat() / bitmap.height)
    return Matrix().apply {
        postTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
        postScale(base * scale, base * scale)
        postRotate(rotation)
        postTranslate(size.width / 2f + offset.x, size.height / 2f + offset.y)
    }
}

private fun renderOutput(
    bitmap: Bitmap,
    size: IntSize,
    scale: Float,
    rotation: Float,
    offset: Offset,
    crop: Rect?,
    mode: CropMode
): Bitmap {
    val factor = 2f
    val width = (size.width * factor).roundToInt().coerceAtLeast(1)
    val height = (size.height * factor).roundToInt().coerceAtLeast(1)
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    if (mode.mask == MaskType.NONE) canvas.drawColor(android.graphics.Color.WHITE)
    canvas.scale(factor, factor)
    val matrix = previewMatrix(bitmap, size, scale, rotation, offset)
    canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    val target = crop?.let {
        android.graphics.Rect(
            (it.left * width).roundToInt(),
            (it.top * height).roundToInt(),
            (it.right * width).roundToInt(),
            (it.bottom * height).roundToInt()
        )
    } ?: android.graphics.Rect(0, 0, width, height)
    val safe = android.graphics.Rect(
        target.left.coerceIn(0, width - 1),
        target.top.coerceIn(0, height - 1),
        target.right.coerceIn(1, width),
        target.bottom.coerceIn(1, height)
    )
    var cropped = Bitmap.createBitmap(output, safe.left, safe.top, safe.width(), safe.height())
    if (mode.mask != MaskType.NONE) cropped = applyMask(cropped, mode.mask)
    return cropped
}

private fun warpPerspective(bitmap: Bitmap, quad: List<Offset>): Bitmap {
    val width = bitmap.width.toFloat()
    val height = bitmap.height.toFloat()
    val src = floatArrayOf(
        quad[0].x * width, quad[0].y * height,
        quad[1].x * width, quad[1].y * height,
        quad[2].x * width, quad[2].y * height,
        quad[3].x * width, quad[3].y * height
    )
    val dst = floatArrayOf(0f, 0f, width, 0f, width, height, 0f, height)
    val matrix = Matrix().apply { setPolyToPoly(src, 0, dst, 0, 4) }
    val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
    Canvas(output).drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    return output
}

private fun applyMask(bitmap: Bitmap, mask: MaskType): Bitmap {
    val width = bitmap.width
    val height = bitmap.height
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    val path = Path().apply {
        if (mask == MaskType.CIRCLE) {
            addCircle(width / 2f, height / 2f, minOf(width, height) / 2f, Path.Direction.CW)
        } else {
            addOval(RectF(0f, 0f, width.toFloat(), height.toFloat()), Path.Direction.CW)
        }
    }
    canvas.drawPath(path, paint)
    return output
}

private fun identityQuad(): List<Offset> = listOf(
    Offset(0f, 0f), Offset(1f, 0f), Offset(1f, 1f), Offset(0f, 1f)
)

private fun Context.findActivity(): Activity? {
    var context: Context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return context as? Activity
}
