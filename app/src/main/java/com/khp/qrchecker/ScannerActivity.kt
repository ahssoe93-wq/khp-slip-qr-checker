package com.khp.qrchecker

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Size
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class ScannerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_QR_TEXT = "qr_text"
    }

    private var finished = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scanner)

        findViewById<Button>(R.id.btn_cancel).setOnClickListener { finish() }

        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(
                    findViewById<PreviewView>(R.id.preview_view).surfaceProvider,
                )
            }
            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(
                        Executors.newSingleThreadExecutor(),
                        QrAnalyzer { text -> runOnUiThread { onQrFound(text) } },
                    )
                }
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis,
            )
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onQrFound(text: String) {
        if (finished) return
        finished = true
        setResult(RESULT_OK, Intent().putExtra(EXTRA_QR_TEXT, text))
        finish()
    }

    /** Reads the Y (grayscale) plane straight into the decoder. */
    private class QrAnalyzer(
        private val onFound: (String) -> Unit,
    ) : ImageAnalysis.Analyzer {
        private var lastAttempt = 0L
        private var done = false

        override fun analyze(image: ImageProxy) {
            try {
                if (done) return
                val now = SystemClock.elapsedRealtime()
                if (now - lastAttempt < 300) return
                lastAttempt = now
                val plane = image.planes[0]
                val w = image.width
                val h = image.height
                val rowStride = plane.rowStride
                val gray = ByteArray(w * h)
                val buffer = plane.buffer
                for (y in 0 until h) {
                    buffer.position(y * rowStride)
                    buffer.get(gray, y * w, w)
                }
                val text = QrImageDecoder.decodeGray(gray, w, h)
                if (text != null) {
                    done = true
                    onFound(text)
                }
            } catch (e: Exception) {
                // Ignore one bad frame; the next frame is tried.
            } finally {
                image.close()
            }
        }
    }
}
