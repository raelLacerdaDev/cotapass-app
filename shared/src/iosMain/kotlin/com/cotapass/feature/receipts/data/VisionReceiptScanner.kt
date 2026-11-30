package com.cotapass.feature.receipts.data

import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.domain.ReceiptScanner
import com.cotapass.feature.receipts.domain.ReceiptSuggestion
import com.cotapass.feature.receipts.domain.suggestReceiptFields
import kotlin.coroutines.resume
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRequestTextRecognitionLevelAccurate

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class VisionReceiptScanner : ReceiptScanner {
    override suspend fun scan(image: ByteArray, currency: ReceiptCurrency): ReceiptSuggestion =
        withContext(Dispatchers.Default) {
            val text = suspendCancellableCoroutine { continuation ->
                val data = image.usePinned { NSData.create(bytes = it.addressOf(0), length = image.size.toULong()) }
                val request = VNRecognizeTextRequest().apply {
                    recognitionLevel = VNRequestTextRecognitionLevelAccurate
                    automaticallyDetectsLanguage = true
                }
                continuation.invokeOnCancellation { request.cancel() }
                if (!continuation.isActive) return@suspendCancellableCoroutine
                val handler = VNImageRequestHandler(data = data, options = emptyMap<Any?, Any>())
                check(handler.performRequests(listOf(request), error = null))
                val lines = request.results.orEmpty().filterIsInstance<VNRecognizedTextObservation>().mapNotNull { line ->
                    (line.topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string
                }
                continuation.resume(lines.joinToString("\n"))
            }
            suggestReceiptFields(text, currency)
        }
}
