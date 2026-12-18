package com.yondaramadani.myscanner.export

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File

object PdfEncryptor {
    fun protect(context: Context, input: File, output: File, password: String) {
        require(password.isNotBlank())
        PDFBoxResourceLoader.init(context.applicationContext)
        PDDocument.load(input).use { document ->
            val permissions = AccessPermission()
            val policy = StandardProtectionPolicy(password, password, permissions)
            policy.encryptionKeyLength = 128
            document.protect(policy)
            output.parentFile?.mkdirs()
            document.save(output)
        }
    }
}
