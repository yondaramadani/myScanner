package com.yondaramadani.myscanner.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yondaramadani.myscanner.R
import com.yondaramadani.myscanner.scan.DocumentDetector
import com.yondaramadani.myscanner.scan.LiveFrame
import com.yondaramadani.myscanner.scan.Quad
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

private data class LiveOutline(
    val quad: Quad,
    val imageWidth: Int,
    val imageHeight: Int,
)

@Composable
fun CameraScreen(
    busy: Boolean,
    onCaptured: (String) -> Unit,
    onImported: (Uri) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onImported(uri)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            !granted -> PermissionPane(
                onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onImport = {
                    importLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onClose = onClose,
            )
            else -> CameraPane(
                busy = busy,
                onCaptured = onCaptured,
                onImport = {
                    importLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onClose = onClose,
            )
        }
    }
}

@Composable
private fun PermissionPane(onRequest: () -> Unit, onImport: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.camera_permission_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.camera_permission_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRequest) { Text(stringResource(R.string.grant_permission)) }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onImport) { Text(stringResource(R.string.import_photo)) }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onClose) { Text(stringResource(R.string.close)) }
    }
}

@Composable
private fun CameraPane(
    busy: Boolean,
    onCaptured: (String) -> Unit,
    onImport: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    val analysis = remember {
        ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
    }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    var flashOn by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var outline by remember { mutableStateOf<LiveOutline?>(null) }
    val analyzing = remember { AtomicBoolean(false) }
    val lastAnalysis = remember { AtomicLong(0L) }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        analysis.setAnalyzer(analysisExecutor) { image ->
            val now = SystemClock.elapsedRealtime()
            if (now - lastAnalysis.get() < 280L || !analyzing.compareAndSet(false, true)) {
                image.close()
                return@setAnalyzer
            }
            lastAnalysis.set(now)
            try {
                val bitmap = LiveFrame.uprightBitmap(image)
                val quad = DocumentDetector.detectOrNull(bitmap)
                val next = quad?.let { LiveOutline(it, bitmap.width, bitmap.height) }
                bitmap.recycle()
                previewView.post { outline = next }
            } catch (error: Exception) {
                Log.w("MyScanner", "Live detection failed", error)
            } finally {
                analyzing.set(false)
                image.close()
            }
        }
        val listener = Runnable {
            try {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider.unbindAll()
                boundCamera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                    analysis,
                )
            } catch (error: Exception) {
                Log.e("MyScanner", "Camera bind failed", error)
                cameraError = context.getString(R.string.camera_unavailable)
            }
        }
        future.addListener(listener, mainExecutor)
        onDispose {
            boundCamera = null
            analysis.clearAnalyzer()
            try {
                future.get().unbindAll()
            } catch (_: Exception) {
            }
            captureExecutor.shutdown()
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(flashOn, boundCamera) {
        try {
            boundCamera?.cameraControl?.enableTorch(flashOn)
        } catch (_: Exception) {
        }
        imageCapture.flashMode = if (flashOn) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        LiveEdgeOverlay(outline, Modifier.fillMaxSize())

        Row(
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
            }
            Text(stringResource(R.string.camera_title), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Row {
                IconButton(onClick = onImport) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = stringResource(R.string.import_photo), tint = Color.White)
                }
                IconButton(onClick = { flashOn = !flashOn }) {
                    Icon(
                        if (flashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = stringResource(if (flashOn) R.string.flash_on else R.string.flash_off),
                        tint = Color.White,
                    )
                }
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0x99000000))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                cameraError ?: stringResource(R.string.camera_hint),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            IconButton(
                enabled = !busy && !capturing && cameraError == null,
                onClick = {
                    capturing = true
                    val photo = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                    val options = ImageCapture.OutputFileOptions.Builder(photo).build()
                    imageCapture.takePicture(
                        options,
                        captureExecutor,
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                previewView.post {
                                    capturing = false
                                    onCaptured(photo.absolutePath)
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                previewView.post {
                                    capturing = false
                                    cameraError = exception.message ?: context.getString(R.string.camera_unavailable)
                                }
                            }
                        },
                    )
                },
                modifier = Modifier
                    .size(76.dp)
                    .border(4.dp, Color.White, CircleShape)
                    .background(Color.White.copy(alpha = 0.15f), CircleShape),
            ) {
                Box(
                    Modifier
                        .size(58.dp)
                        .background(Color.White, CircleShape),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.capture), color = Color.White)
        }

        if (busy || capturing) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.detecting), color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun LiveEdgeOverlay(outline: LiveOutline?, modifier: Modifier) {
    Canvas(modifier) {
        val current = outline ?: return@Canvas
        val scale = max(size.width / current.imageWidth, size.height / current.imageHeight)
        val drawnW = current.imageWidth * scale
        val drawnH = current.imageHeight * scale
        val left = (size.width - drawnW) / 2f
        val top = (size.height - drawnH) / 2f
        fun map(x: Float, y: Float) = Offset(left + x * scale, top + y * scale)
        val points = current.quad.points().map { map(it.x, it.y) }
        for (i in points.indices) {
            drawLine(Color(0xFFF2C14E), points[i], points[(i + 1) % points.size], strokeWidth = 6f)
        }
        points.forEach { drawCircle(Color.White, radius = 8f, center = it) }
    }
}
