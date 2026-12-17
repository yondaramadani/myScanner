package com.yondaramadani.myscanner.ui.ocr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yondaramadani.myscanner.R
import com.yondaramadani.myscanner.data.ReceiptMeta

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextScreen(
    text: String,
    receipt: ReceiptMeta,
    busy: Boolean,
    onBack: () -> Unit,
    onRecognize: () -> Unit,
) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ocr_title)) },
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.ocr_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (receipt.hasAny) {
                Text(stringResource(R.string.receipt_fields), style = MaterialTheme.typography.titleMedium)
                receipt.merchant?.let { Text(stringResource(R.string.receipt_merchant, it)) }
                receipt.date?.let { Text(stringResource(R.string.receipt_date, it)) }
                receipt.total?.let { Text(stringResource(R.string.receipt_total, it)) }
            }
            if (busy) {
                CircularProgressIndicator()
                Text(stringResource(R.string.ocr_running))
            } else if (text.isBlank()) {
                Text(stringResource(R.string.ocr_empty))
            } else {
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = onRecognize, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ocr_run))
            }
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("ocr", text))
                    Toast.makeText(context, context.getString(R.string.ocr_copied), Toast.LENGTH_SHORT).show()
                },
                enabled = text.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.ocr_copy))
            }
        }
    }
}
