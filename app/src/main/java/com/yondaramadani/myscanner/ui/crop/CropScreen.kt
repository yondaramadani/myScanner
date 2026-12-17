package com.yondaramadani.myscanner.ui.crop

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yondaramadani.myscanner.R
import com.yondaramadani.myscanner.scan.Quad
import com.yondaramadani.myscanner.scan.ScanPoint
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropScreen(
    bitmap: Bitmap,
    quad: Quad,
    busy: Boolean,
    onQuadChange: (Quad) -> Unit,
    onRetake: () -> Unit,
    onRotate: () -> Unit,
    onContinue: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.crop_title)) },
                navigationIcon = {
                    IconButton(onClick = onRetake) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.retake))
                    }
                },
                actions = {
                    IconButton(onClick = onRotate, enabled = !busy) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = stringResource(R.string.rotate))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Text(
                stringResource(R.string.crop_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF1B1B1B)),
            ) {
                CropCanvas(bitmap, quad, onQuadChange)
                if (busy) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color.White)
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.correcting), color = Color.White)
                        }
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onRetake, modifier = Modifier.weight(1f), enabled = !busy) {
                    Text(stringResource(R.string.retake))
                }
                OutlinedButton(onClick = onRotate, modifier = Modifier.weight(1f), enabled = !busy) {
                    Text(stringResource(R.string.rotate))
                }
                Button(onClick = onContinue, modifier = Modifier.weight(1f), enabled = !busy) {
                    Text(stringResource(R.string.continue_action))
                }
            }
        }
    }
}

@Composable
private fun CropCanvas(bitmap: Bitmap, quad: Quad, onQuadChange: (Quad) -> Unit) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var activeCorner by remember { mutableIntStateOf(-1) }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val latestQuad by rememberUpdatedState(quad)
    val latestOnQuadChange by rememberUpdatedState(onQuadChange)

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
            .pointerInput(bitmap, viewSize) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val mapped = imageRect(viewSize, bitmap.width, bitmap.height)
                        activeCorner = nearestCorner(latestQuad, offset, mapped, bitmap)
                    },
                    onDragEnd = { activeCorner = -1 },
                    onDragCancel = { activeCorner = -1 },
                    onDrag = { change, _ ->
                        change.consume()
                        if (activeCorner < 0 || viewSize == IntSize.Zero) return@detectDragGestures
                        val mapped = imageRect(viewSize, bitmap.width, bitmap.height)
                        val point = viewToImage(change.position, mapped, bitmap)
                        latestOnQuadChange(latestQuad.withPoint(activeCorner, point))
                    },
                )
            },
    ) {
        Image(
            bitmap = imageBitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
        Canvas(Modifier.fillMaxSize()) {
            if (viewSize == IntSize.Zero) return@Canvas
            val mapped = imageRect(viewSize, bitmap.width, bitmap.height)
            val pts = quad.points().map { imageToView(it, mapped, bitmap) }
            for (i in pts.indices) {
                drawLine(Color(0xFFF2C14E), pts[i], pts[(i + 1) % pts.size], strokeWidth = 4f)
            }
            pts.forEach { point ->
                drawCircle(Color.White, radius = 16f, center = point)
                drawCircle(Color(0xFF0F3D3E), radius = 16f, center = point, style = Stroke(width = 4f))
            }
        }
    }
}

private data class ImageRect(val left: Float, val top: Float, val width: Float, val height: Float)

private fun imageRect(view: IntSize, imageW: Int, imageH: Int): ImageRect {
    if (view.width == 0 || view.height == 0) return ImageRect(0f, 0f, 1f, 1f)
    val scale = min(view.width / imageW.toFloat(), view.height / imageH.toFloat())
    val w = imageW * scale
    val h = imageH * scale
    return ImageRect((view.width - w) / 2f, (view.height - h) / 2f, w, h)
}

private fun imageToView(point: ScanPoint, rect: ImageRect, bitmap: Bitmap): Offset {
    return Offset(
        rect.left + point.x / bitmap.width * rect.width,
        rect.top + point.y / bitmap.height * rect.height,
    )
}

private fun viewToImage(offset: Offset, rect: ImageRect, bitmap: Bitmap): ScanPoint {
    val x = ((offset.x - rect.left) / rect.width) * bitmap.width
    val y = ((offset.y - rect.top) / rect.height) * bitmap.height
    return ScanPoint(
        x.coerceIn(0f, bitmap.width - 1f),
        y.coerceIn(0f, bitmap.height - 1f),
    )
}

private fun nearestCorner(quad: Quad, offset: Offset, rect: ImageRect, bitmap: Bitmap): Int {
    var best = -1
    var bestDist = 48f * 48f
    quad.points().forEachIndexed { index, point ->
        val view = imageToView(point, rect, bitmap)
        val dx = view.x - offset.x
        val dy = view.y - offset.y
        val d = dx * dx + dy * dy
        if (d < bestDist) {
            bestDist = d
            best = index
        }
    }
    return best
}
