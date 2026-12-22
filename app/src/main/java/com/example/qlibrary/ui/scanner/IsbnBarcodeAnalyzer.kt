package com.example.qlibrary.ui.scanner

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean

class IsbnBarcodeAnalyzer(
    private val debounceIntervalMs: Long = 2000L,
    private val onIsbnDetected: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val options = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(
            Barcode.FORMAT_EAN_13,
            Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A,
            Barcode.FORMAT_UPC_E,
        )
        .build()

    private val scanner = BarcodeScanning.getClient(options)

    private val debounceLock = Any()
    private var lastScannedIsbn: String? = null
    private var lastScanTimestamp: Long = 0L

    private val isProcessing = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed.get() || !isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val currentTime = System.currentTimeMillis()
        var handedOffToScanner = false

        try {
            val mediaImage = imageProxy.image ?: return
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    if (isClosed.get()) return@addOnSuccessListener
                    for (barcode in barcodes) {
                        val rawValue = barcode.rawValue ?: barcode.displayValue ?: continue
                        val validIsbn = IsbnValidator.extractValidIsbn(rawValue) ?: continue
                        val shouldEmit = synchronized(debounceLock) {
                            if (validIsbn != lastScannedIsbn || (currentTime - lastScanTimestamp) > debounceIntervalMs) {
                                lastScannedIsbn = validIsbn
                                lastScanTimestamp = currentTime
                                true
                            } else {
                                false
                            }
                        }
                        if (shouldEmit) {
                            onIsbnDetected(validIsbn)
                            break
                        }
                    }
                }
                .addOnFailureListener {
                    // Ignore frame processing errors silently
                }
                .addOnCompleteListener {
                    try {
                        isProcessing.set(false)
                    } finally {
                        imageProxy.close()
                    }
                }
            handedOffToScanner = true
        } catch (_: Exception) {
            // Ensure frame is always released even if InputImage creation or scanner.process throws synchronously
        } finally {
            if (!handedOffToScanner) {
                isProcessing.set(false)
                imageProxy.close()
            }
        }
    }

    fun resetDebounce() {
        synchronized(debounceLock) {
            lastScannedIsbn = null
            lastScanTimestamp = 0L
        }
    }

    fun close() {
        if (isClosed.compareAndSet(false, true)) {
            runCatching { scanner.close() }
        }
    }
}
