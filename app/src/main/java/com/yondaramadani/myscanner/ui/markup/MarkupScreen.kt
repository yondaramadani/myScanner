package com.yondaramadani.myscanner.ui.markup

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yondaramadani.myscanner.R
import kotlin.math.min

private data class StrokeLine(
    val points: List<Offset>,
    val color: Color,
    val width: Float,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkupScreen(
    bitmap: Bitmap,
    signatureMode: Boolean,
    onBack: () -> Unit,
    onSave: (Bitmap) -> Unit,
) {
    val strokes = remember { mutableStateListOf<StrokeLine>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var ink by remember { mutableStateOf(if (signatureMode) Color(0xFF102A2B) else Color(0xFFC62828)) }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val strokeWidth = if (signatureMode) 7f else 5f

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (signatureMode) R.string.signature_title else R.string.markup_title))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
                stringResource(if (signatureMode) R.string.signature_hint else R.string.markup_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF1B1B1B))
                    .onSizeChanged { viewSize = it }
                    .pointerInput(bitmap, viewSize, ink) {
                        detectDragGestures(
                            onDragStart = { offset -> current = listOf(offset) },
                            onDragEnd = {
                                if (current.size > 1) {
                                    strokes.add(StrokeLine(current, ink, strokeWidth))
                                }
                                current = emptyList()
                            },
                            onDragCancel = { current = emptyList() },
                            onDrag = { change, _ ->
                                change.consume()
                                current = current + change.position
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
                    fun drawStroke(points: List<Offset>, color: Color, width: Float) {
                        if (points.size < 2) return
                        val path = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(
                            path,
                            color,
                            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                    strokes.forEach { drawStroke(it.points, it.color, it.width) }
                    drawStroke(current, ink, strokeWidth)
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = ink == Color(0xFFC62828), onClick = { ink = Color(0xFFC62828) }, label = { Text(stringResource(R.string.ink_red)) })
                FilterChip(selected = ink == Color(0xFF102A2B), onClick = { ink = Color(0xFF102A2B) }, label = { Text(stringResource(R.string.ink_black)) })
                FilterChip(selected = ink == Color(0xFF1565C0), onClick = { ink = Color(0xFF1565C0) }, label = { Text(stringResource(R.string.ink_blue)) })
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { strokes.clear() },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.clear_markup)) }
                Button(
                    onClick = { onSave(flatten(bitmap, strokes, viewSize)) },
                    modifier = Modifier.weight(1f),
                    enabled = strokes.isNotEmpty(),
                ) { Text(stringResource(R.string.save)) }
            }
        }
    }
}

private fun flatten(bitmap: Bitmap, strokes: List<StrokeLine>, viewSize: IntSize): Bitmap {
    val output = bitmap.copy(Bitmap.Config.ARGB_8888, true)
    if (viewSize.width == 0 || viewSize.height == 0) return output
    val scale = min(viewSize.width / bitmap.width.toFloat(), viewSize.height / bitmap.height.toFloat())
    val drawnW = bitmap.width * scale
    val drawnH = bitmap.height * scale
    val left = (viewSize.width - drawnW) / 2f
    val top = (viewSize.height - drawnH) / 2f
    val canvas = AndroidCanvas(output)
    strokes.forEach { stroke ->
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(
                255,
                (stroke.color.red * 255).toInt(),
                (stroke.color.green * 255).toInt(),
                (stroke.color.blue * 255).toInt(),
            )
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
            this.strokeWidth = stroke.width / scale
        }
        val path = android.graphics.Path()
        stroke.points.forEachIndexed { index, point ->
            val x = ((point.x - left) / scale).coerceIn(0f, bitmap.width - 1f)
            val y = ((point.y - top) / scale).coerceIn(0f, bitmap.height - 1f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }
    return output
}
