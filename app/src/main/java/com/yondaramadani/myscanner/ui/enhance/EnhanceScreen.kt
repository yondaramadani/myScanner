package com.yondaramadani.myscanner.ui.enhance

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yondaramadani.myscanner.R
import com.yondaramadani.myscanner.scan.ScanMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhanceScreen(
    preview: Bitmap?,
    mode: ScanMode,
    pageCount: Int,
    cleanup: Boolean,
    dewarp: Boolean,
    applyToAll: Boolean,
    busy: Boolean,
    onMode: (ScanMode) -> Unit,
    onCleanup: (Boolean) -> Unit,
    onDewarp: (Boolean) -> Unit,
    onApplyToAll: (Boolean) -> Unit,
    onBack: () -> Unit,
    onRotate: () -> Unit,
    onRetake: () -> Unit,
    onAddPage: () -> Unit,
    onReview: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.enhance_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = onRotate, enabled = !busy && preview != null) {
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
                stringResource(R.string.enhance_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFE7E1D6)),
                contentAlignment = Alignment.Center,
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = stringResource(R.string.enhance_title),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                if (busy) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.processing))
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModeChip(stringResource(R.string.mode_color), mode == ScanMode.COLOR, !busy) {
                    onMode(ScanMode.COLOR)
                }
                ModeChip(stringResource(R.string.mode_gray), mode == ScanMode.GRAY, !busy) {
                    onMode(ScanMode.GRAY)
                }
                ModeChip(stringResource(R.string.mode_bw), mode == ScanMode.BLACK_WHITE, !busy) {
                    onMode(ScanMode.BLACK_WHITE)
                }
                ModeChip(stringResource(R.string.mode_faint), mode == ScanMode.FAINT, !busy) {
                    onMode(ScanMode.FAINT)
                }
                ModeChip(stringResource(R.string.mode_whiteboard), mode == ScanMode.WHITEBOARD, !busy) {
                    onMode(ScanMode.WHITEBOARD)
                }
            }
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ToggleRow(stringResource(R.string.cleanup_toggle), cleanup, !busy, onCleanup)
                ToggleRow(stringResource(R.string.dewarp_toggle), dewarp, !busy, onDewarp)
                if (pageCount > 0) {
                    ToggleRow(stringResource(R.string.apply_to_all), applyToAll, !busy, onApplyToAll)
                    Text(
                        stringResource(R.string.page_count, pageCount),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onRetake,
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.retake))
                }
                OutlinedButton(
                    onClick = onRotate,
                    modifier = Modifier.weight(1f),
                    enabled = !busy && preview != null,
                ) {
                    Text(stringResource(R.string.rotate))
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onAddPage,
                    modifier = Modifier.weight(1f),
                    enabled = !busy && preview != null,
                ) {
                    Text(stringResource(R.string.add_page))
                }
                Button(
                    onClick = onReview,
                    modifier = Modifier.weight(1f),
                    enabled = !busy && preview != null,
                ) {
                    Text(stringResource(R.string.review_pages))
                }
            }
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled)
    }
}
