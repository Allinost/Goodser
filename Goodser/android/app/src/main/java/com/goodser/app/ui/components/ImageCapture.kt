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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.yalantis.ucrop.UCrop
import com.yalantis.ucrop.model.AspectRatio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

class ImageCaptureHandler(
    val takePhoto: () -> Unit,
    val pickGallery: () -> Unit
)

/**
 * 拍照/相册选择后直接进入默认 9:16 的裁剪器。
 * 底部可切换：无、1:1、2:3、9:16、16:9、3:2、圆、椭圆、自由；保留 UCrop 的旋转与缩放。
 * 圆形/椭圆根据裁剪结果的宽高比自动加透明遮罩。
 */
@Composable
fun rememberImageCaptureHandler(onImageReady: (Uri) -> Unit): ImageCaptureHandler {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authority = "${context.packageName}.fileprovider"
    var cropOutput by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun createCacheUri(prefix: String, extension: String = ".png"): Uri {
        val file = File.createTempFile(prefix, extension, context.cacheDir)
        return FileProvider.getUriForFile(context, authority, file)
    }

    val cropLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val output = cropOutput
        cropOutput = null
        pendingCameraFile = null
        if (result.resultCode != Activity.RESULT_OK || output == null) return@rememberLauncherForActivityResult
        scope.launch {
            val finalUri = withContext(Dispatchers.Default) {
                val mask = maskForResult(context, output)
                if (mask == null) output else applyMask(context, output, mask)
            }
            onImageReady(finalUri)
        }
    }

    fun launchCrop(source: Uri) {
        val (width, height) = imageSize(context, source)
        val sourceAspect = if (height > 0) width.toFloat() / height.toFloat() else 9f / 16f
        val output = createCacheUri("goodser_crop_", ".png")
        cropOutput = output
        val options = UCrop.Options().apply {
            setCompressionFormat(Bitmap.CompressFormat.PNG)
            setCompressionQuality(90)
            setFreeStyleCropEnabled(true)
            setHideBottomControls(false)
            setShowCropGrid(true)
            setToolbarTitle("裁剪图片")
            setAspectRatioOptions(
                3, // 默认 9:16
                AspectRatio("无", width.toFloat().coerceAtLeast(1f), height.toFloat().coerceAtLeast(1f)),
                AspectRatio("1:1", 1f, 1f),
                AspectRatio("2:3", 2f, 3f),
                AspectRatio("9:16", 9f, 16f),
                AspectRatio("16:9", 16f, 9f),
                AspectRatio("3:2", 3f, 2f),
                AspectRatio("圆", 1.03f, 1f),
                AspectRatio("椭圆", 2.06f, 3f),
                AspectRatio("自由", sourceAspect, sourceAspect)
            )
        }
        try {
            cropLauncher.launch(UCrop.of(source, output).withOptions(options).getIntent(context))
        } catch (e: Exception) {
            Toast.makeText(context, "无法打开裁剪器：${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            launchCrop(FileProvider.getUriForFile(context, authority, file))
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
        if (uri != null) launchCrop(uri)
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

    return ImageCaptureHandler(
        takePhoto = { requestCamera() },
        pickGallery = { galleryLauncher.launch("image/*") }
    )
}

private enum class MaskType { CIRCLE, ELLIPSE }

private fun imageSize(context: Context, uri: Uri): Pair<Int, Int> {
    return try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        options.outWidth to options.outHeight
    } catch (_: Exception) {
        1 to 1
    }
}

private fun maskForResult(context: Context, uri: Uri): MaskType? {
    val (w, h) = imageSize(context, uri)
    if (w <= 0 || h <= 0) return null
    val ratio = w.toFloat() / h.toFloat()
    return when {
        abs(ratio - 1.03f) < 0.025f -> MaskType.CIRCLE
        abs(ratio - (2.06f / 3f)) < 0.02f -> MaskType.ELLIPSE
        else -> null
    }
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
