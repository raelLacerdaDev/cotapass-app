package com.raellacerda.developer.cotapass.receipts

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File

class ReceiptCameraFileProvider : FileProvider()

internal class CaptureReceiptPhoto : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input).apply {
            clipData = ClipData.newRawUri("Foto de recibo", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
}

internal fun Context.newReceiptCapture(): File {
    val directory = File(cacheDir, "receipt-camera")
    check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1_000L
    directory.listFiles()?.filter { it.name.startsWith("receipt-") && it.lastModified() < cutoff }?.forEach { it.delete() }
    return File.createTempFile("receipt-", ".jpg", directory)
}

internal fun Context.receiptCaptureUri(file: File): Uri =
    FileProvider.getUriForFile(this, "$packageName.receipt-camera", file)

internal fun Context.removeReceiptCapture(name: String) {
    File(File(cacheDir, "receipt-camera"), name).delete()
}
