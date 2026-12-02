package com.khp.qrchecker

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var cardResult: LinearLayout
    private lateinit var cardCompare: LinearLayout
    private lateinit var tvTid: TextView
    private lateinit var tvTime: TextView
    private lateinit var tvExp: TextView
    private lateinit var tvVersion: TextView
    private lateinit var tvRaw: TextView
    private lateinit var etPrinted: EditText
    private lateinit var tvCompare: TextView

    private var currentTid: String? = null

    private val pickPhoto = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) decodePhoto(uri)
    }

    private val scanQr = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val text = result.data?.getStringExtra(ScannerActivity.EXTRA_QR_TEXT)
            if (!text.isNullOrBlank()) handleQrText(text)
        }
    }

    private val requestCamera = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scanQr.launch(Intent(this, ScannerActivity::class.java))
        } else {
            Toast.makeText(this, R.string.need_camera, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tv_status)
        cardResult = findViewById(R.id.card_result)
        cardCompare = findViewById(R.id.card_compare)
        tvTid = findViewById(R.id.tv_tid)
        tvTime = findViewById(R.id.tv_time)
        tvExp = findViewById(R.id.tv_exp)
        tvVersion = findViewById(R.id.tv_version)
        tvRaw = findViewById(R.id.tv_raw)
        etPrinted = findViewById(R.id.et_printed)
        tvCompare = findViewById(R.id.tv_compare)

        findViewById<Button>(R.id.btn_scan).setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                scanQr.launch(Intent(this, ScannerActivity::class.java))
            } else {
                requestCamera.launch(Manifest.permission.CAMERA)
            }
        }

        findViewById<Button>(R.id.btn_pick).setOnClickListener {
            pickPhoto.launch("image/*")
        }

        findViewById<Button>(R.id.btn_copy).setOnClickListener {
            val tid = currentTid ?: return@setOnClickListener
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("tid", tid))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
        }

        etPrinted.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = updateCompare()
        })
    }

    private fun decodePhoto(uri: Uri) {
        showStatus(getString(R.string.decoding))
        cardResult.visibility = View.GONE
        cardCompare.visibility = View.GONE
        lifecycleScope.launch(Dispatchers.Default) {
            val text = decodeBitmapFromUri(uri)
            withContext(Dispatchers.Main) {
                if (text.isNullOrBlank()) {
                    showStatus(getString(R.string.no_qr))
                } else {
                    handleQrText(text)
                }
            }
        }
    }

    private fun decodeBitmapFromUri(uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sample > 1600) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            bitmap.recycle()
            QrImageDecoder.decode(pixels, w, h)
        } catch (e: Exception) {
            null
        }
    }

    private fun handleQrText(text: String) {
        when (val result = QrParser.parse(text)) {
            is QrResult.Kprsc -> {
                currentTid = result.tid
                showStatus(null)
                cardResult.visibility = View.VISIBLE
                tvTid.text = result.tid
                tvTime.text = TimeFormat.formatDateTime(result.tsMs)
                tvExp.text = TimeFormat.formatDate(result.expMs)
                tvVersion.text = result.version.ifEmpty { "—" }
                tvRaw.text = result.rawText
                cardCompare.visibility = View.VISIBLE
                etPrinted.text?.clear()
                updateCompare()
            }
            is QrResult.Raw -> {
                currentTid = null
                cardResult.visibility = View.GONE
                cardCompare.visibility = View.GONE
                showStatus(getString(R.string.not_kbzpay) + "\n\n" + result.rawText)
            }
            null -> showStatus(getString(R.string.no_qr))
        }
    }

    private fun updateCompare() {
        val typed = etPrinted.text?.toString()?.replace("\\s".toRegex(), "") ?: ""
        val tid = currentTid
        if (typed.isEmpty() || tid == null) {
            tvCompare.visibility = View.GONE
            return
        }
        tvCompare.visibility = View.VISIBLE
        if (typed == tid) {
            tvCompare.setText(R.string.compare_match)
            tvCompare.setTextColor(getColor(R.color.green))
        } else {
            tvCompare.setText(R.string.compare_mismatch)
            tvCompare.setTextColor(getColor(R.color.red))
        }
    }

    private fun showStatus(message: String?) {
        if (message.isNullOrBlank()) {
            tvStatus.visibility = View.GONE
        } else {
            tvStatus.visibility = View.VISIBLE
            tvStatus.text = message
        }
    }
}
