package com.yondaramadani.myscanner.ui.document

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yondaramadani.myscanner.R
import com.yondaramadani.myscanner.data.ScanDocument
import com.yondaramadani.myscanner.data.ScanRepository
import com.yondaramadani.myscanner.export.PdfPageSize
import com.yondaramadani.myscanner.export.ShareHelper
import com.yondaramadani.myscanner.export.ShareOptions
import com.yondaramadani.myscanner.scan.ScanMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentScreen(
    document: ScanDocument,
    repository: ScanRepository,
    otherDocuments: List<ScanDocument>,
    sharing: Boolean,
    onBack: () -> Unit,
    onRename: (String) -> Unit,
    onTags: (List<String>) -> Unit,
    onAddPage: () -> Unit,
    onSharePdf: (ShareOptions) -> Unit,
    onShareImage: (Int, Boolean) -> Unit,
    onDeleteDocument: () -> Unit,
    onDeletePage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onRotateAll: () -> Unit,
    onApplyModeAll: (ScanMode) -> Unit,
    onMerge: (String) -> Unit,
    onOpenText: () -> Unit,
    onMarkup: (Int) -> Unit,
    onSignature: (Int) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { document.pageCount })
    var renameOpen by remember { mutableStateOf(false) }
    var renameValue by remember(document.title) { mutableStateOf(document.title) }
    var confirmDeleteDoc by remember { mutableStateOf(false) }
    var confirmDeletePage by remember { mutableStateOf(false) }
    var sharePdfOpen by remember { mutableStateOf(false) }
    var shareImageOpen by remember { mutableStateOf(false) }
    var mergeOpen by remember { mutableStateOf(false) }
    var pageSize by remember { mutableStateOf(PdfPageSize.A4) }
    var compress by remember { mutableStateOf(false) }
    var collage by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    val largePdf = ShareHelper.documentImageBytes(repository, document) > ShareHelper.LARGE_FILE_BYTES
    val currentPage = pagerState.currentPage.coerceIn(0, (document.pageCount - 1).coerceAtLeast(0))
    val largeImage = ShareHelper.pageFileSize(repository, document, currentPage) > ShareHelper.LARGE_FILE_BYTES

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(document.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { renameOpen = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.rename))
                    }
                    IconButton(onClick = { confirmDeleteDoc = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete_document))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(Color(0xFFE7E1D6)),
            ) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val path = repository.pageFile(document, page).absolutePath
                    val bitmap = remember(path, document.updatedAt) {
                        BitmapFactory.decodeFile(path)
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.page_indicator, page + 1, document.pageCount),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.page_indicator, pagerState.currentPage + 1, document.pageCount),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onMovePage(pagerState.currentPage, pagerState.currentPage - 1) },
                    enabled = pagerState.currentPage > 0,
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.move_left))
                }
                TextButton(onClick = { confirmDeletePage = true }) {
                    Text(stringResource(R.string.delete_page))
                }
                IconButton(
                    onClick = { onMovePage(pagerState.currentPage, pagerState.currentPage + 1) },
                    enabled = pagerState.currentPage < document.pageCount - 1,
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.move_right))
                }
            }
            Text(
                stringResource(R.string.tags_label),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    stringResource(R.string.tag_receipt),
                    stringResource(R.string.tag_invoice),
                    stringResource(R.string.tag_document),
                ).forEach { tag ->
                    FilterChip(
                        selected = document.tags.contains(tag),
                        onClick = {
                            onTags(if (document.tags.contains(tag)) document.tags - tag else document.tags + tag)
                        },
                        label = { Text(tag) },
                    )
                }
            }
            if (document.receipt.hasAny) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    document.receipt.merchant?.let { Text(stringResource(R.string.receipt_merchant, it)) }
                    document.receipt.date?.let { Text(stringResource(R.string.receipt_date, it)) }
                    document.receipt.total?.let { Text(stringResource(R.string.receipt_total, it)) }
                }
            }
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        compress = largePdf
                        sharePdfOpen = true
                    },
                    enabled = !sharing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text(stringResource(R.string.share_pdf))
                }
                Button(
                    onClick = {
                        if (largeImage) {
                            shareImageOpen = true
                        } else {
                            onShareImage(currentPage, false)
                        }
                    },
                    enabled = !sharing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text(
                        stringResource(
                            if (document.pageCount > 1) R.string.share_this_page else R.string.share_image,
                        ),
                    )
                }
                OutlinedButton(onClick = onAddPage, modifier = Modifier.fillMaxWidth(), enabled = !sharing) {
                    Text(stringResource(R.string.add_page))
                }
                OutlinedButton(onClick = onOpenText, modifier = Modifier.fillMaxWidth(), enabled = !sharing) {
                    Text(stringResource(R.string.ocr_title))
                }
                OutlinedButton(
                    onClick = { onMarkup(currentPage) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !sharing,
                ) { Text(stringResource(R.string.markup_title)) }
                OutlinedButton(
                    onClick = { onSignature(currentPage) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !sharing,
                ) { Text(stringResource(R.string.signature_title)) }
                OutlinedButton(onClick = onRotateAll, modifier = Modifier.fillMaxWidth(), enabled = !sharing) {
                    Text(stringResource(R.string.rotate_all))
                }
                Text(stringResource(R.string.apply_filter_all), style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = false, onClick = { onApplyModeAll(ScanMode.COLOR) }, label = { Text(stringResource(R.string.mode_color)) })
                    FilterChip(selected = false, onClick = { onApplyModeAll(ScanMode.GRAY) }, label = { Text(stringResource(R.string.mode_gray)) })
                    FilterChip(selected = false, onClick = { onApplyModeAll(ScanMode.BLACK_WHITE) }, label = { Text(stringResource(R.string.mode_bw)) })
                    FilterChip(selected = false, onClick = { onApplyModeAll(ScanMode.FAINT) }, label = { Text(stringResource(R.string.mode_faint)) })
                }
                if (otherDocuments.isNotEmpty()) {
                    OutlinedButton(onClick = { mergeOpen = true }, modifier = Modifier.fillMaxWidth(), enabled = !sharing) {
                        Text(stringResource(R.string.merge_documents))
                    }
                }
                if (sharing) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.padding(6.dp))
                        Text(stringResource(R.string.preparing_share))
                    }
                }
            }
        }
    }

    if (sharePdfOpen) {
        AlertDialog(
            onDismissRequest = { sharePdfOpen = false },
            title = { Text(stringResource(R.string.share_pdf)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.pdf_page_size))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = pageSize == PdfPageSize.A4, onClick = { pageSize = PdfPageSize.A4 }, label = { Text("A4") })
                        FilterChip(selected = pageSize == PdfPageSize.A5, onClick = { pageSize = PdfPageSize.A5 }, label = { Text("A5") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = pageSize == PdfPageSize.LETTER, onClick = { pageSize = PdfPageSize.LETTER }, label = { Text(stringResource(R.string.page_letter)) })
                        FilterChip(selected = pageSize == PdfPageSize.FIT, onClick = { pageSize = PdfPageSize.FIT }, label = { Text(stringResource(R.string.page_fit)) })
                    }
                    if (largePdf) {
                        Text(stringResource(R.string.large_file_hint))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = compress, onCheckedChange = { compress = it })
                        Text(stringResource(R.string.compress_share))
                    }
                    if (document.pageCount > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = collage, onCheckedChange = { collage = it })
                            Text(stringResource(R.string.collage_receipts))
                        }
                    }
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.pdf_password)) },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    sharePdfOpen = false
                    onSharePdf(
                        ShareOptions(
                            pageSize = pageSize,
                            compress = compress,
                            collage = collage,
                            password = password,
                        ),
                    )
                }) { Text(stringResource(R.string.share_pdf)) }
            },
            dismissButton = {
                TextButton(onClick = { sharePdfOpen = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (shareImageOpen) {
        AlertDialog(
            onDismissRequest = { shareImageOpen = false },
            title = { Text(stringResource(R.string.share_image)) },
            text = { Text(stringResource(R.string.large_file_hint)) },
            confirmButton = {
                TextButton(onClick = {
                    shareImageOpen = false
                    onShareImage(currentPage, true)
                }) { Text(stringResource(R.string.compress_share)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    shareImageOpen = false
                    onShareImage(currentPage, false)
                }) { Text(stringResource(R.string.share_full_size)) }
            },
        )
    }
    if (mergeOpen) {
        AlertDialog(
            onDismissRequest = { mergeOpen = false },
            title = { Text(stringResource(R.string.merge_documents)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.merge_hint))
                    otherDocuments.forEach { other ->
                        TextButton(onClick = {
                            mergeOpen = false
                            onMerge(other.id)
                        }) { Text(other.title) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mergeOpen = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text(stringResource(R.string.rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(renameValue)
                    renameOpen = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (confirmDeleteDoc) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDoc = false },
            title = { Text(stringResource(R.string.delete_document)) },
            text = { Text(stringResource(R.string.delete_document_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteDoc = false
                    onDeleteDocument()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDoc = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (confirmDeletePage) {
        AlertDialog(
            onDismissRequest = { confirmDeletePage = false },
            title = { Text(stringResource(R.string.delete_page)) },
            text = { Text(stringResource(R.string.delete_page_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeletePage = false
                    onDeletePage(pagerState.currentPage)
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePage = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
