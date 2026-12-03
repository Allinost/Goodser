package com.goodser.app.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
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
import com.goodser.app.data.model.LocalImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 编辑后的图片先保存在内存中，入库提交时才上传。
 * 未提交的图片不会写入手机磁盘。
 */
class ImageCaptureHandler(
    val takePhoto: () -> Unit,
    val pickGallery: () -> Unit
)

@Composable
fun rememberImageCaptureHandler(onImageReady: (LocalImage) -> Unit): ImageCaptureHandler {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authority = "${context.packageName}.fileprovider"
    var editingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun openEditor(uri: Uri, cleanup: (() -> Unit)? = null) {
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { decodeEditableBitmap(context, uri) }
            cleanup?.invoke()
            if (bitmap != null) editingBitmap = bitmap
            else Toast.makeText(context, "无法读取图片", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null) {
            openEditor(FileProvider.getUriForFile(context, authority, file)) {
                file.delete()
            }
        } else {
            file?.delete()
        }
    }

    fun launchCamera() {
        val file = File.createTempFile("goodser_camera_", ".jpg", context.cacheDir)
        pendingCameraFile = file
        cameraLauncher.launch(FileProvider.getUriForFile(context, authority, file))
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) openEditor(uri) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) launchCamera() }

    fun requestCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            launchCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    editingBitmap?.let { bitmap ->
        CropEditorDialog(
            bitmap = bitmap,
            onCancel = { editingBitmap = null },
            onDone = { output ->
                editingBitmap = null
                onImageReady(LocalImage(bitmap = output))
            }
        )
    }

    return ImageCaptureHandler(
        takePhoto = { requestCamera() },
        pickGallery = { galleryLauncher.launch("image/*") }
    )
}

fun decodeEditableBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = min(1f, 1600f / max(info.size.width, info.size.height))
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            var sample = 1
            while (max(options.outWidth, options.outHeight) / sample > 1600) sample *= 2
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            }
        }
    } catch (_: Exception) {
        null
    }
}

/** 需要真正上传文件时（例如拍照识别），把内存图片临时写成文件。 */
fun bitmapToCacheFile(context: Context, bitmap: Bitmap, prefix: String): File? {
    return try {
        val file = File.createTempFile(prefix, ".jpg", context.cacheDir)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        file
    } catch (_: Exception) {
        null
    }
}
