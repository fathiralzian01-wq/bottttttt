package com.example.shopeebot

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statusView: TextView

    private val refresh = object : Runnable {
        override fun run() {
            val base = if (!BotState.serviceRunning) {
                "Status: Accessibility belum aktif"
            } else {
                "Status: ${BotState.status}"
            }
            statusView.text = if (BotState.debugResult.isNotEmpty()) {
                base + "\n\nHasil cek layar:\n" + BotState.debugResult
            } else base
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun label(t: String) = TextView(this).apply {
            text = t
            setPadding(0, pad, 0, 0)
        }

        val timeEt = EditText(this).apply {
            setText("12:00:00")
            inputType = InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME
        }
        val offsetEt = EditText(this).apply {
            setText("5")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val variantEt = EditText(this).apply {
            setText("Abu Misty, M")
        }
        val linkEt = EditText(this).apply {
            hint = "https://shopee.co.id/... atau https://shp.ee/..."
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }

        val openSettings = Button(this).apply {
            text = "1. Aktifkan Accessibility (Shopee Bot)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val start = Button(this).apply {
            text = "2. MULAI (arm bot)"
            setOnClickListener {
                try {
                    val parts = timeEt.text.toString().trim().split(":")
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                        set(Calendar.MINUTE, parts[1].toInt())
                        set(Calendar.SECOND, parts.getOrElse(2) { "0" }.toInt())
                        set(Calendar.MILLISECOND, 0)
                    }
                    val offset = offsetEt.text.toString().toIntOrNull() ?: 0
                    BotState.startAt = cal.timeInMillis + offset * 1000L
                    BotState.stopAt = BotState.startAt + 180_000L
                    BotState.variants = variantEt.text.toString()
                        .split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    BotState.armed = true
                    BotState.status = "Siap, menunggu jam sale"
                    val link = linkEt.text.toString().trim()
                    if (link.isNotEmpty()) openLink(link)
                    Toast.makeText(
                        this@MainActivity,
                        "Bot aktif. Buka halaman produk di Shopee lalu diamkan.",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        this@MainActivity,
                        "Format jam salah. Contoh: 12:00:00",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        val stop = Button(this).apply {
            text = "STOP"
            setOnClickListener {
                BotState.armed = false
                BotState.status = "Dihentikan"
            }
        }

        val diag = Button(this).apply {
            text = "CEK LAYAR (pindah ke Shopee dalam 5 detik)"
            setOnClickListener {
                BotState.debugResult = "Pindah ke Shopee sekarang, layar diambil dalam 5 detik..."
                BotState.debugAt = System.currentTimeMillis() + 5000L
            }
        }

        statusView = TextView(this).apply { setPadding(0, pad, 0, 0) }

        root.addView(openSettings)
        root.addView(label("Link produk yang mau dibeli (dibuka otomatis saat MULAI)"))
        root.addView(linkEt)
        root.addView(label("Jam flash sale (HH:mm:ss, waktu HP, hari ini)"))
        root.addView(timeEt)
        root.addView(label("Mulai menekan setelah jam sale (detik)"))
        root.addView(offsetEt)
        root.addView(label("Varian, pisahkan dengan koma (sesuai teks di pop-up)"))
        root.addView(variantEt)
        root.addView(start)
        root.addView(stop)
        root.addView(diag)
        root.addView(statusView)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun openLink(url: String) {
        val base = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(Intent(base).setPackage("com.shopee.id"))
        } catch (e: Exception) {
            try {
                startActivity(base)
            } catch (e2: Exception) {
                Toast.makeText(this, "Link tidak bisa dibuka", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }
}
