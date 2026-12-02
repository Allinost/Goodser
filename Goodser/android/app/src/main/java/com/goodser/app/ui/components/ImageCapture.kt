package com.goodser.app.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.goodser.app.ui.theme.OnBackground
import com.goodser.app.ui.theme.Primary
import com.yalantis.ucrop.UCrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ImageCaptureHandler(
    val takePhoto: () -> Unit,
    val pickGallery: () -> Unit
)

private enum class CropShape(
    val label: String,
    val aspectX: Float? = null,
    val aspectY: Float? = null,
    val freeStyle: Boolean = false,
    val mask: MaskType = MaskType.NONE
) {
    SQUARE("1:1", 1f, 1f),
    WIDE("16:9", 16f, 9f),
    TALL("9:16", 9f, 16f),
    CIRCLE("圆形", 1f, 1f, mask = MaskType.CIRCLE),
    ELLIPSE("椭圆", freeStyle = true, mask = MaskType.ELLIPSE),
    FREE("自由长方形", freeStyle = true)
}

private enum class MaskType { NONE, CIRCLE, ELLIPSE }

/**
 * 拍照/相册选择后先选裁剪形状，再进入 UCrop 裁剪。
 * 圆形/椭圆会额外做透明遮罩输出 PNG。
 */
@Composable
fun rememberImageCaptureHandler(onImageReady: (Uri) -> Unit): ImageCaptureHandler {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authority = "${context.packageName}.fileprovider"
    var pendingSource by remember { mutableStateOf<Uri?>(null) }
    var showShapeDialog by remember { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<Uri?>(null) }
    var cropOutput by remember { mutableStateOf<Uri?>(null) }
    var cropMask by remember { mutableStateOf(MaskType.NONE) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun createCacheUri(prefix: String, extension: String = ".jpg"): Uri {
        val file = File.createTempFile(prefix, extension, context.cacheDir)
        return FileProvider.getUriForFile(context, authority, file)
    }

    val cropLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val source = cropSource
        val output = cropOutput
        val mask = cropMask
        cropSource = null
        cropOutput = null
        cropMask = MaskType.NONE
        pendingCameraFile = null
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val cropped = output ?: source ?: return@rememberLauncherForActivityResult
        scope.launch {
            val finalUri = withContext(Dispatchers.Default) {
                if (mask == MaskType.NONE) cropped else applyMask(context, cropped, mask)
            }
            onImageReady(finalUri)
        }
    }

    fun launchCrop(source: Uri, shape: CropShape) {
        val output = createCacheUri("goodser_crop_", if (shape.mask == MaskType.NONE) ".jpg" else ".png")
        cropSource = source
        cropOutput = output
        cropMask = shape.mask
        val options = UCrop.Options().apply {
            setCompressionFormat(if (shape.mask == MaskType.NONE) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG)
            setCompressionQuality(90)
            setFreeStyleCropEnabled(shape.freeStyle)
            setCircleDimmedLayer(shape.mask == MaskType.CIRCLE)
            setShowCropGrid(true)
            setHideBottomControls(false)
            setToolbarTitle("裁剪图片")
        }
        val uCrop = UCrop.of(source, output).withOptions(options)
        if (shape.aspectX != null && shape.aspectY != null) {
            uCrop.withAspectRatio(shape.aspectX, shape.aspectY)
        }
        try {
            cropLauncher.launch(uCrop.getIntent(context))
        } catch (e: Exception) {
            Toast.makeText(context, "无法打开裁剪器：${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            pendingSource = FileProvider.getUriForFile(context, authority, file)
            showShapeDialog = true
        }
    }

    fun launchCamera() {
        val file = File.createTempFile("goodser_camera_", ".jpg", context.cacheDir)
        pendingCameraFile = file
        cameraLauncher.launch(FileProvider.getUriForFile(context, authority, file))
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            pendingSource = uri
            showShapeDialog = true
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
    }

    fun requestCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            launchCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (showShapeDialog && pendingSource != null) {
        AlertDialog(
            onDismissRequest = { showShapeDialog = false; pendingSource = null },
            title = { Text("选择裁剪形状") },
            text = {
                Column {
                    CropShape.entries.forEach { shape ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val source = pendingSource
                                    showShapeDialog = false
                                    pendingSource = null
                                    if (source != null) launchCrop(source, shape)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(shape.label, fontSize = 15.sp, color = OnBackground)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShapeDialog = false; pendingSource = null }) {
                    Text("取消", color = Primary)
                }
            }
        )
    }

    return ImageCaptureHandler(
        takePhoto = { requestCamera() },
        pickGallery = { galleryLauncher.launch("image/*") }
    )
}

private fun applyMask(context: Context, uri: Uri, mask: MaskType): Uri {
    val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        ?: return uri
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
    val file = File.createTempFile("goodser_mask_", ".png", context.cacheDir)
    FileOutputStream(file).use { output.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
