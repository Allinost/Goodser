package com.goodser.app.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.goodser.app.data.model.RecognitionGroup
import com.goodser.app.data.model.RecognitionItem
import com.goodser.app.ui.theme.*
import java.io.File

@Composable
fun ScanScreen(
    inventoryId: String,
    inventoryName: String,
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    onReview: (String) -> Unit,
    viewModel: ScanViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.job?.jobId, state.job?.status) {
        val job = state.job ?: return@LaunchedEffect
        if (job.status == "succeeded" && job.jobId.isNotBlank()) {
            viewModel.reset()
            onReview(job.jobId)
        }
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hasPermission, previewView) {
        val view = previewView ?: return@LaunchedEffect
        if (!hasPermission) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(view.surfaceProvider)
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCapture = capture
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    capture
                )
            } catch (e: Exception) {
                captureError = "相机初始化失败: ${e.message}"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose { cameraProvider?.unbindAll() }
    }

    val capture = {
        val target = imageCapture
        if (target == null) {
            captureError = "相机未就绪"
        } else {
            captureError = null
            val file = File(context.cacheDir, "goodser_scan_${System.currentTimeMillis()}.jpg")
            val output = ImageCapture.OutputFileOptions.Builder(file).build()
            target.takePicture(
                output,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        viewModel.scan(inventoryId, file)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        captureError = "拍照失败: ${exception.message}"
                    }
                }
            )
        }
    }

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
                Text("拍照识别", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text(
                    inventoryName.ifBlank { "未选择库存目录" },
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
            IconButton(onClick = { viewModel.reset(); captureError = null }) {
                Icon(Icons.Default.Refresh, contentDescription = "重置", tint = TextSecondary)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black)
        ) {
            if (hasPermission) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("需要相机权限才能拍照识别", color = Color.White, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("授权相机")
                    }
                }
            }

            if (state.uploading) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("正在识别…", color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            val error = captureError ?: state.error
            if (!error.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(12.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Error.copy(alpha = 0.92f)
                ) {
                    Text(
                        error,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Surface(shadowElevation = 8.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                ResultPanel(
                    groups = state.job?.groups.orEmpty(),
                    items = state.job?.items.orEmpty(),
                    onProductClick = onProductClick
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = capture,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = hasPermission && !state.uploading
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("拍照识别谷子")
                }
            }
        }
    }
}

@Composable
private fun ResultPanel(
    groups: List<RecognitionGroup>,
    items: List<RecognitionItem>,
    onProductClick: (String) -> Unit
) {
    if (groups.isEmpty() && items.isEmpty()) {
        Text(
            "拍一张包含谷子的照片，系统会框选并匹配库中商品。识别结果需人工确认。",
            fontSize = 12.sp,
            color = TextSecondary
        )
        return
    }
    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
        if (groups.isNotEmpty()) {
            items(groups) { group ->
                val pid = group.productId
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .then(if (pid != null) Modifier.clickable { onProductClick(pid) } else Modifier),
                    colors = CardDefaults.cardColors(containerColor = Surface)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                group.name ?: if (pid != null) "商品 $pid" else "未匹配",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            Text(
                                listOfNotNull(group.code, "识别数量 ×${group.quantity}").joinToString(" · "),
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Text(
                            "${(group.score * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = if (group.score >= 0.9) Success else Warning,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            items(items) { item ->
                val pid = item.productId
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .then(if (pid != null) Modifier.clickable { onProductClick(pid) } else Modifier),
                    colors = CardDefaults.cardColors(containerColor = Surface)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                pid?.let { "商品 $it" } ?: "未匹配",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            Text("识别数量 ×${item.quantity}", fontSize = 11.sp, color = TextSecondary)
                        }
                        Text(
                            "${(item.confidence * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
