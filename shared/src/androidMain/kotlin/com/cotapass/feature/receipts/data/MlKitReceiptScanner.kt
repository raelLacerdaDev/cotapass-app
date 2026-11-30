package com.cotapass.feature.receipts.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.domain.ReceiptScanner
import com.cotapass.feature.receipts.domain.ReceiptSuggestion
import com.cotapass.feature.receipts.domain.suggestReceiptFields
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal class MlKitReceiptScanner : ReceiptScanner {
    override suspend fun scan(image: ByteArray, currency: ReceiptCurrency): ReceiptSuggestion =
        withContext(Dispatchers.Default) {
            val text = suspendCancellableCoroutine { continuation ->
                val bitmap = decodeForOcr(image)
                val recognizer = try {
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                } catch (failure: Exception) {
                    bitmap.recycle()
                    throw failure
                }
                try {
                    recognizer.process(InputImage.fromBitmap(bitmap, 0)).addOnCompleteListener { task ->
                        try {
                            if (task.isSuccessful) continuation.resume(task.result.text)
                            else continuation.resumeWithException(task.exception ?: IllegalStateException("Falha de OCR"))
                        } finally {
                            recognizer.close()
                            bitmap.recycle()
                        }
                    }
                } catch (failure: Exception) {
                    recognizer.close()
                    bitmap.recycle()
                    throw failure
                }
            }
            suggestReceiptFields(text, currency)
        }
}

private const val OCR_IMAGE_LIMIT = 2_400

private fun decodeForOcr(bytes: ByteArray): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val size = maxOf(info.size.width, info.size.height)
            if (size > OCR_IMAGE_LIMIT) decoder.setTargetSampleSize((size - 1) / OCR_IMAGE_LIMIT + 1)
        }
    }

    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    require(options.outWidth > 0 && options.outHeight > 0)
    var sample = 1
    while (maxOf(options.outWidth, options.outHeight) / sample > OCR_IMAGE_LIMIT) sample *= 2
    val orientation = try {
        bytes.inputStream().use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    } catch (_: java.io.IOException) {
        ExifInterface.ORIENTATION_NORMAL
    }
    val bitmap = requireNotNull(
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }),
    )
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
        }
    }
    if (matrix.isIdentity) return bitmap
    return try {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    } finally {
        bitmap.recycle()
    }
}
