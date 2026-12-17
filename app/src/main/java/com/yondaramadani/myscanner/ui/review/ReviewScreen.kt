package com.yondaramadani.myscanner.ui.review

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yondaramadani.myscanner.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    pageFiles: List<String>,
    title: String,
    tags: List<String>,
    showTitleField: Boolean,
    busy: Boolean,
    onTitleChange: (String) -> Unit,
    onTagsChange: (List<String>) -> Unit,
    onBack: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onSave: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { pageFiles.size.coerceAtLeast(1) })
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.review_title)) },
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
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.review_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showTitleField) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.document_name)) },
                )
                Text(stringResource(R.string.tags_label), style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        stringResource(R.string.tag_receipt),
                        stringResource(R.string.tag_invoice),
                        stringResource(R.string.tag_document),
                    ).forEach { tag ->
                        FilterChip(
                            selected = tags.contains(tag),
                            onClick = {
                                onTagsChange(if (tags.contains(tag)) tags - tag else tags + tag)
                            },
                            label = { Text(tag) },
                        )
                    }
                }
            }
            if (pageFiles.isEmpty()) {
                Text(stringResource(R.string.no_pages_left))
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFFE7E1D6)),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        val path = pageFiles.getOrNull(page)
                        val bitmap = remember(path) { path?.let { BitmapFactory.decodeFile(it) } }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.page_indicator, page + 1, pageFiles.size),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                }
                Text(
                    stringResource(
                        R.string.page_indicator,
                        (pagerState.currentPage + 1).coerceAtMost(pageFiles.size),
                        pageFiles.size,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val page = pagerState.currentPage.coerceIn(0, pageFiles.lastIndex)
                            onMovePage(page, page - 1)
                        },
                        enabled = !busy && pagerState.currentPage > 0,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.move_left))
                    }
                    OutlinedButton(
                        onClick = {
                            val page = pagerState.currentPage.coerceIn(0, pageFiles.lastIndex)
                            onMovePage(page, page + 1)
                        },
                        enabled = !busy && pagerState.currentPage < pageFiles.lastIndex,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.move_right))
                    }
                }
                OutlinedButton(
                    onClick = { onDeletePage(pagerState.currentPage.coerceIn(0, pageFiles.lastIndex)) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.delete_page))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onAddPage, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.add_page))
                }
                Button(
                    onClick = onSave,
                    enabled = !busy && pageFiles.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.save_document))
                }
            }
        }
    }
}
