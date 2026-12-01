package com.goodser.app.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

class ImageCaptureHandler(
    val takePhoto: () -> Unit,
    val pickGallery: () -> Unit
)

/**
 * 拍照/相册选择后统一进入系统裁剪，裁剪结果通过 onImageReady 返回。
 * 若设备没有图片裁剪 Activity，则直接返回原图。
 */
@Composable
fun rememberImageCaptureHandler(onImageReady: (Uri) -> Unit): ImageCaptureHandler {
    val context = LocalContext.current
    val authority = "${context.packageName}.fileprovider"
    var cropSource by remember { mutableStateOf<Uri?>(null) }
    var cropOutput by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val cropLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val source = cropSource
        val output = cropOutput
        val uri = if (result.resultCode == Activity.RESULT_OK && output != null) output else source
        if (uri != null) onImageReady(uri)
        cropSource = null
        cropOutput = null
        pendingCameraFile = null
    }

    fun launchCrop(source: Uri) {
        val outputFile = File.createTempFile("goodser_crop_", ".jpg", context.cacheDir)
        val output = FileProvider.getUriForFile(context, authority, outputFile)
        cropSource = source
        cropOutput = output
        val intent = Intent("com.android.camera.action.CROP").apply {
            setDataAndType(source, "image/*")
            clipData = android.content.ClipData.newRawUri("image", source)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            putExtra("crop", "true")
            putExtra("aspectX", 1)
            putExtra("aspectY", 1)
            putExtra("outputX", 1024)
            putExtra("outputY", 1024)
            putExtra("scale", true)
            putExtra("return-data", false)
            putExtra(MediaStore.EXTRA_OUTPUT, output)
            putExtra("outputFormat", Bitmap.CompressFormat.JPEG.toString())
        }
        try {
            cropLauncher.launch(intent)
        } catch (_: Exception) {
            onImageReady(source)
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
