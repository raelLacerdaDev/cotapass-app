package com.raellacerda.developer.cotapass.receipts

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.cotapass.core.platform.MAX_RECEIPT_PHOTO_BYTES
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

internal fun ContentResolver.readReceiptImage(uri: Uri): ByteArray? {
    val bytes = openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            if (output.size() + count > MAX_RECEIPT_PHOTO_BYTES) return null
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: return null
    val preview = decodeReceiptPreview(bytes) ?: return null
    preview.recycle()
    return bytes
}

internal fun decodeReceiptPreview(bytes: ByteArray, maxSize: Int = 1600): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > maxSize) {
                decoder.setTargetSampleSize((longest - 1) / maxSize + 1)
            }
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            null
        } else {
            var sample = 1
            while (maxOf(options.outWidth, options.outHeight) / sample > maxSize) sample *= 2
            options.inJustDecodeBounds = false
            options.inSampleSize = sample
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }
    }
} catch (_: Exception) {
    null
}
