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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.yondaramadani.myscanner.scan.AutoCaptureTracker
import com.yondaramadani.myscanner.scan.CaptureMode
import com.yondaramadani.myscanner.scan.DocumentDetector
import com.yondaramadani.myscanner.scan.IdCardGuide
import com.yondaramadani.myscanner.scan.LiveFrame
import com.yondaramadani.myscanner.scan.Quad
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

private data class LiveOutline(
    val quads: List<Quad>,
    val imageWidth: Int,
    val imageHeight: Int,
)

@Composable
fun CameraScreen(
    busy: Boolean,
    captureMode: CaptureMode,
    onCaptureMode: (CaptureMode) -> Unit,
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
                captureMode = captureMode,
                onCaptureMode = onCaptureMode,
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
    captureMode: CaptureMode,
    onCaptureMode: (CaptureMode) -> Unit,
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
    var autoCapture by remember { mutableStateOf(true) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var outline by remember { mutableStateOf<LiveOutline?>(null) }
    val analyzing = remember { AtomicBoolean(false) }
    val lastAnalysis = remember { AtomicLong(0L) }
    val tracker = remember { AutoCaptureTracker() }
    val latestAuto = rememberUpdatedState(autoCapture)
    val latestBusy = rememberUpdatedState(busy)
    val latestMode = rememberUpdatedState(captureMode)
    val latestOnCaptured = rememberUpdatedState(onCaptured)
    val capturingFlag = remember { AtomicBoolean(false) }

    fun takePhoto() {
        if (capturingFlag.get() || latestBusy.value || cameraError != null) return
        if (!capturingFlag.compareAndSet(false, true)) return
        capturing = true
        tracker.reset()
        val photo = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(photo).build()
        imageCapture.takePicture(
            options,
            captureExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    previewView.post {
                        capturingFlag.set(false)
                        capturing = false
                        latestOnCaptured.value(photo.absolutePath)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    previewView.post {
                        capturingFlag.set(false)
                        capturing = false
                        cameraError = exception.message ?: context.getString(R.string.camera_unavailable)
                    }
                }
            },
        )
    }

    val latestTakePhoto = rememberUpdatedState(newValue = { takePhoto() })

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
                val mode = latestMode.value
                val quads = when (mode) {
                    CaptureMode.MULTI_RECEIPT -> DocumentDetector.detectAll(bitmap, 6)
                    CaptureMode.ID_CARD -> listOf(
                        IdCardGuide.prefer(DocumentDetector.detectOrNull(bitmap), bitmap.width, bitmap.height),
                    )
                    else -> listOfNotNull(DocumentDetector.detectOrNull(bitmap))
                }
                val next = if (quads.isEmpty()) null else LiveOutline(quads, bitmap.width, bitmap.height)
                val shouldShoot = latestAuto.value &&
                    !latestBusy.value &&
                    !capturingFlag.get() &&
                    quads.size == 1 &&
                    tracker.onFrame(quads.first(), bitmap.width, bitmap.height, now)
                if (quads.isEmpty()) tracker.onMissing()
                bitmap.recycle()
                previewView.post {
                    outline = next
                    if (shouldShoot) latestTakePhoto.value.invoke()
                }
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

    LaunchedEffect(autoCapture, captureMode) {
        tracker.reset()
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        LiveEdgeOverlay(outline, captureMode, Modifier.fillMaxSize())

        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .align(Alignment.TopCenter),
        ) {
            Row(
                Modifier.fillMaxWidth(),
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
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CaptureChip(stringResource(R.string.capture_document), captureMode == CaptureMode.DOCUMENT) {
                    onCaptureMode(CaptureMode.DOCUMENT)
                }
                CaptureChip(stringResource(R.string.capture_book), captureMode == CaptureMode.BOOK) {
                    onCaptureMode(CaptureMode.BOOK)
                }
                CaptureChip(stringResource(R.string.capture_id), captureMode == CaptureMode.ID_CARD) {
                    onCaptureMode(CaptureMode.ID_CARD)
                }
                CaptureChip(stringResource(R.string.capture_whiteboard), captureMode == CaptureMode.WHITEBOARD) {
                    onCaptureMode(CaptureMode.WHITEBOARD)
                }
                CaptureChip(stringResource(R.string.capture_multi), captureMode == CaptureMode.MULTI_RECEIPT) {
                    onCaptureMode(CaptureMode.MULTI_RECEIPT)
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
                cameraError ?: hintFor(captureMode, autoCapture),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.auto_capture), color = Color.White)
                Switch(checked = autoCapture, onCheckedChange = { autoCapture = it })
            }
            Spacer(Modifier.height(12.dp))
            IconButton(
                enabled = !busy && !capturing && cameraError == null,
                onClick = { takePhoto() },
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
private fun hintFor(mode: CaptureMode, autoCapture: Boolean): String {
    val base = when (mode) {
        CaptureMode.BOOK -> stringResource(R.string.camera_hint_book)
        CaptureMode.ID_CARD -> stringResource(R.string.camera_hint_id)
        CaptureMode.WHITEBOARD -> stringResource(R.string.camera_hint_whiteboard)
        CaptureMode.MULTI_RECEIPT -> stringResource(R.string.camera_hint_multi)
        CaptureMode.DOCUMENT -> stringResource(R.string.camera_hint)
    }
    return if (autoCapture) "$base ${stringResource(R.string.camera_hint_auto)}" else base
}

@Composable
private fun CaptureChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color(0x66000000),
            labelColor = Color.White,
            selectedContainerColor = Color(0xFFF2C14E),
            selectedLabelColor = Color(0xFF102A2B),
        ),
    )
}

@Composable
private fun LiveEdgeOverlay(outline: LiveOutline?, mode: CaptureMode, modifier: Modifier) {
    Canvas(modifier) {
        val current = outline ?: return@Canvas
        val scale = max(size.width / current.imageWidth, size.height / current.imageHeight)
        val drawnW = current.imageWidth * scale
        val drawnH = current.imageHeight * scale
        val left = (size.width - drawnW) / 2f
        val top = (size.height - drawnH) / 2f
        fun map(x: Float, y: Float) = Offset(left + x * scale, top + y * scale)
        current.quads.forEach { quad ->
            val points = quad.points().map { map(it.x, it.y) }
            for (i in points.indices) {
                drawLine(Color(0xFFF2C14E), points[i], points[(i + 1) % points.size], strokeWidth = 6f)
            }
            points.forEach { drawCircle(Color.White, radius = 8f, center = it) }
            if (mode == CaptureMode.BOOK && points.size == 4) {
                val midTop = Offset((points[0].x + points[1].x) / 2f, (points[0].y + points[1].y) / 2f)
                val midBot = Offset((points[3].x + points[2].x) / 2f, (points[3].y + points[2].y) / 2f)
                drawLine(Color(0xAAFFFFFF), midTop, midBot, strokeWidth = 3f)
            }
        }
    }
}
