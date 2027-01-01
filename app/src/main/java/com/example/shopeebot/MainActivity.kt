package com.example.shopeebot

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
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
    private lateinit var seqEt: EditText
    private lateinit var logView: TextView
    private lateinit var linkEt: EditText
    private lateinit var variant1Et: EditText
    private lateinit var variant2Et: EditText

    // Teks "bagikan" dari Shopee berisi kalimat + link, ambil link-nya saja
    private fun extractLink(text: String): String =
        Regex("""https?://\S+""").find(text)?.value ?: ""

    private fun productLink(): String = extractLink(linkEt.text.toString())

    private fun variantGroups(): List<List<String>> =
        listOf(variant1Et, variant2Et)
            .map { et -> et.text.toString().split("/").map { it.trim() }.filter { it.isNotEmpty() } }
            .filter { it.isNotEmpty() }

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
            logView.text = "Offset jam: ${BotState.clockOffset} ms\nLog:\n" + BotState.logText(25)
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        when (getSharedPreferences("cfg", MODE_PRIVATE).getInt("theme", 0)) {
            1 -> setTheme(R.style.AppLight)
            2 -> setTheme(R.style.AppDark)
        }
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
        val refreshSecEt = EditText(this).apply {
            setText("3")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val refreshMethodEt = EditText(this).apply {
            setText("1")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val leadEt = EditText(this).apply {
            setText("200")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val preloadEt = EditText(this).apply {
            setText("2")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        variant1Et = EditText(this).apply {
            setText(prefs.getString("v1", ""))
            hint = "mis. Abu Misty / Hitam"
        }
        variant2Et = EditText(this).apply {
            setText(prefs.getString("v2", ""))
            hint = "mis. M / L"
        }
        linkEt = EditText(this).apply {
            setText(prefs.getString("link", ""))
            hint = "Tempel link produk Shopee di sini"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        val pasteBtn = Button(this).apply {
            text = "TEMPEL LINK"
            setOnClickListener {
                val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString() ?: ""
                val link = extractLink(clip)
                if (link.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Tidak ada link di clipboard", Toast.LENGTH_SHORT).show()
                } else {
                    linkEt.setText(link)
                }
            }
        }
        val openBtn = Button(this).apply {
            text = "CEK PRODUK"
            setOnClickListener {
                val link = productLink()
                if (link.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Isi link produk dulu", Toast.LENGTH_SHORT).show()
                } else {
                    openLink(link)
                }
            }
        }
        val linkButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val half = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(pasteBtn, half)
            addView(openBtn, LinearLayout.LayoutParams(half))
        }
        val productCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = pad.toFloat()
                setStroke(pad / 8, 0xFFEE4D2D.toInt())
            }
            addView(TextView(this@MainActivity).apply {
                text = "PILIH PRODUK"
                textSize = 18f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            addView(label("Link produk (dibuka otomatis saat MULAI)"))
            addView(linkEt)
            addView(linkButtons)
            addView(label("Varian 1, mis. warna (kosongkan jika tidak ada)"))
            addView(variant1Et)
            addView(label("Varian 2, mis. ukuran (kosongkan jika tidak ada)"))
            addView(variant2Et)
            addView(label("Tulis persis seperti di Shopee. Pakai / untuk cadangan, urut dari yang paling diinginkan."))
        }

        val openSettings = Button(this).apply {
            text = "1. Aktifkan Accessibility (Shopee Bot)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        // Urutan bawaan: beli, warna, storage, Beli Sekarang (berhenti di checkout)
        val urutanBawaan = "75.0,94.5,1500\n" +
            "P,700,14.8,66.7,35.6,66.7,57.6,66.7,78.4,66.7,15.7,72.0\n" +
            "P,700,10.2,81.6,28.0,81.6,45.7,81.6\n" +
            "50.0,94.3,1500\n"

        val start = Button(this).apply {
            text = "2. MULAI WAR"
            setOnClickListener {
                try {
                    val at = parseStart(timeEt.text.toString(), "0")
                    if (!BotState.serviceRunning) {
                        Toast.makeText(this@MainActivity, "Aktifkan Accessibility dulu", Toast.LENGTH_LONG).show()
                    } else if (at <= BotState.nowMs()) {
                        Toast.makeText(this@MainActivity, "Jam sudah lewat, isi jam yang akan datang", Toast.LENGTH_LONG).show()
                    } else {
                        if (seqEt.text.toString().isBlank()) seqEt.setText(urutanBawaan)
                        setRefresh(
                            at,
                            refreshSecEt.text.toString(),
                            refreshMethodEt.text.toString(),
                            productLink()
                        )
                        BotState.preloadAt = 0L
                        armSeq(at - leadMs(leadEt.text.toString()), 1)
                        val link = productLink()
                        if (link.isNotEmpty()) openLink(link)
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Isian salah (jam / urutan tap)", Toast.LENGTH_LONG).show()
                }
            }
        }

        val stop = Button(this).apply {
            text = "STOP"
            setOnClickListener {
                BotState.armed = false
                BotState.tapArmed = false
                BotState.tapLeft = 0
                BotState.seqArmed = false
                BotState.recordAt = 0L
                BotState.refreshAt = 0L
                BotState.preloadAt = 0L
                BotState.preflightAt = 0L
                BotState.status = "Dihentikan"
            }
        }

        val tapXEt = EditText(this).apply {
            setText("84")
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val tapYEt = EditText(this).apply {
            setText("94.5")
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val tapCountEt = EditText(this).apply {
            setText("1")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val tapStart = Button(this).apply {
            text = "MODE TAP: tap di jam sale + delay"
            setOnClickListener {
                try {
                    val at = parseStart(timeEt.text.toString(), offsetEt.text.toString()) - leadMs(leadEt.text.toString())
                    armTap(at, tapXEt.text.toString(), tapYEt.text.toString(), tapCountEt.text.toString())
                    setRefresh(
                        parseStart(timeEt.text.toString(), "0"),
                        refreshSecEt.text.toString(),
                        refreshMethodEt.text.toString(),
                        productLink()
                    )
                    scheduleExtras(
                        parseStart(timeEt.text.toString(), "0"),
                        preloadEt.text.toString(),
                        productLink()
                    )
                    Toast.makeText(
                        this@MainActivity,
                        "Mode tap aktif. Buka halaman Checkout dan diamkan.",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Isian salah (jam/posisi)", Toast.LENGTH_LONG).show()
                }
            }
        }
        val tapTest = Button(this).apply {
            text = "TES TAP (5 detik dari sekarang)"
            setOnClickListener {
                try {
                    armTap(
                        BotState.nowMs() + 5000L,
                        tapXEt.text.toString(), tapYEt.text.toString(), tapCountEt.text.toString()
                    )
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Isian posisi salah", Toast.LENGTH_LONG).show()
                }
            }
        }

        seqEt = EditText(this).apply {
            setText(BotState.seqText)
            hint = "x%,y%,jeda_ms (satu baris = satu tap)"
            minLines = 5
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val seqWaitEt = EditText(this).apply {
            setText("1")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val recBtn = Button(this).apply {
            text = "REKAM TITIK (mulai 8 detik lagi)"
            setOnClickListener {
                BotState.seqText = seqEt.text.toString()
                BotState.recordAt = BotState.nowMs() + 8000L
                BotState.status = "Rekam mulai 8 detik lagi"
            }
        }
        val seqStart = Button(this).apply {
            text = "MULAI URUTAN TAP (jam sale + delay)"
            setOnClickListener {
                try {
                    val at = parseStart(timeEt.text.toString(), offsetEt.text.toString()) - leadMs(leadEt.text.toString())
                    armSeq(at, seqWaitEt.text.toString().toIntOrNull() ?: 1)
                    setRefresh(
                        parseStart(timeEt.text.toString(), "0"),
                        refreshSecEt.text.toString(),
                        refreshMethodEt.text.toString(),
                        productLink()
                    )
                    scheduleExtras(
                        parseStart(timeEt.text.toString(), "0"),
                        preloadEt.text.toString(),
                        productLink()
                    )
                    Toast.makeText(
                        this@MainActivity,
                        "Urutan tap aktif. Buka layar awal di Shopee dan diamkan.",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Isian salah (jam / daftar titik)", Toast.LENGTH_LONG).show()
                }
            }
        }
        val seqTest = Button(this).apply {
            text = "TES URUTAN (mulai 5 detik lagi)"
            setOnClickListener {
                try {
                    armSeq(
                        BotState.nowMs() + 5000L,
                        seqWaitEt.text.toString().toIntOrNull() ?: 1
                    )
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Daftar titik salah", Toast.LENGTH_LONG).show()
                }
            }
        }

        val syncBtn = Button(this).apply {
            text = "SINKRON WAKTU SERVER"
            setOnClickListener { syncTime() }
        }
        val copyBtn = Button(this).apply {
            text = "SALIN LOG"
            setOnClickListener { copyLog() }
        }
        val themeBtn = Button(this).apply {
            val cur = this@MainActivity.getSharedPreferences("cfg", MODE_PRIVATE).getInt("theme", 0)
            text = "TEMA: " + listOf("Otomatis (ikut sistem)", "Terang", "Gelap")[cur] + " (tekan untuk ganti)"
            setOnClickListener {
                val prefs = this@MainActivity.getSharedPreferences("cfg", MODE_PRIVATE)
                prefs.edit().putInt("theme", (prefs.getInt("theme", 0) + 1) % 3).apply()
                BotState.seqText = seqEt.text.toString()
                this@MainActivity.recreate()
            }
        }

        val diag = Button(this).apply {
            text = "CEK LAYAR (pindah ke Shopee dalam 5 detik)"
            setOnClickListener {
                BotState.debugResult = "Pindah ke Shopee sekarang, layar diambil dalam 5 detik..."
                BotState.debugAt = BotState.nowMs() + 5000L
            }
        }

        statusView = TextView(this).apply { setPadding(0, pad, 0, 0) }
        logView = TextView(this).apply {
            textSize = 11f
            setPadding(0, pad / 2, 0, pad)
        }

        root.addView(openSettings)
        root.addView(productCard)
        root.addView(label("Jam flash sale (HH:mm:ss, waktu HP, hari ini)"))
        root.addView(timeEt)
        root.addView(label("Mulai menekan setelah jam sale (detik)"))
        root.addView(offsetEt)
        root.addView(label("Refresh otomatis X detik sebelum jam sale (0 = mati)"))
        root.addView(refreshSecEt)
        root.addView(label("Metode refresh: 1 = geser turun, 2 = buka ulang link"))
        root.addView(refreshMethodEt)
        root.addView(label("Lead: mulai menekan X ms lebih awal untuk kompensasi latensi (0-2000)"))
        root.addView(leadEt)
        root.addView(label("Pre-load: buka link produk X menit sebelum jam sale (0 = mati, butuh link)"))
        root.addView(preloadEt)
        root.addView(start)
        root.addView(stop)
        root.addView(label("MODE TAP - posisi tombol Buat Pesanan (% lebar layar)"))
        root.addView(tapXEt)
        root.addView(label("Posisi tombol (% tinggi layar)"))
        root.addView(tapYEt)
        root.addView(label("Jumlah tap (jeda 0,7 detik)"))
        root.addView(tapCountEt)
        root.addView(tapStart)
        root.addView(tapTest)
        root.addView(label("URUTAN TAP. Tap: x,y,jeda_ms | Pilih varian tersedia: P,jeda,x1,y1,x2,y2.. | Tunggu tombol aktif lalu tap: W,x,y,jeda,maxTunggu_ms | Tap + retry: K,x,y,jeda,maxCoba(1-5)"))
        root.addView(seqEt)
        root.addView(label("Langkah nomor berapa yang menunggu jam sale (1 = semua)"))
        root.addView(seqWaitEt)
        root.addView(recBtn)
        root.addView(seqStart)
        root.addView(seqTest)
        root.addView(diag)
        root.addView(syncBtn)
        root.addView(themeBtn)
        root.addView(copyBtn)
        root.addView(statusView)
        root.addView(logView)

        setContentView(ScrollView(this).apply { addView(root) })
        syncTime()
    }

    private fun parseStart(time: String, offset: String): Long {
        val parts = time.trim().split(":")
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, parts[0].toInt())
            set(Calendar.MINUTE, parts[1].toInt())
            set(Calendar.SECOND, parts.getOrElse(2) { "0" }.toInt())
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis + (offset.toIntOrNull() ?: 0) * 1000L
    }

    private fun armTap(at: Long, x: String, y: String, count: String) {
        BotState.armed = false
        BotState.tapXPct = x.toFloat()
        BotState.tapYPct = y.toFloat()
        BotState.tapLeft = (count.toIntOrNull() ?: 1).coerceIn(1, 10)
        BotState.tapNext = 0L
        BotState.tapAt = at
        BotState.tapArmed = true
        BotState.status = "Mode tap aktif"
    }

    private fun leadMs(s: String): Long = (s.trim().toLongOrNull() ?: 0L).coerceIn(0L, 2000L)

    private fun scheduleExtras(saleAt: Long, preloadMinStr: String, link: String) {
        val now = BotState.nowMs()
        BotState.preflightAt = if (saleAt - 60_000L > now) saleAt - 60_000L else 0L
        BotState.preloadAt = 0L
        val min = preloadMinStr.trim().toIntOrNull() ?: 0
        val l = link.trim()
        if (min > 0 && l.isNotEmpty()) {
            BotState.preloadLink = l
            val t = saleAt - min * 60_000L
            if (t <= now) openLink(l) else BotState.preloadAt = t
        }
    }

    private fun syncTime() {
        BotState.status = "Sinkron waktu server..."
        Thread {
            val off = TimeSync.measureOffset()
            if (off != null) {
                BotState.clockOffset = off
                val arah = if (off >= 0) "tertinggal" else "maju"
                BotState.status = "Sinkron OK: jam HP $arah ${Math.abs(off)} ms dari server"
            } else {
                BotState.status = "Sinkron waktu gagal (cek internet)"
            }
        }.start()
    }

    private fun copyLog() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("log", BotState.logText(300)))
        Toast.makeText(this, "Log disalin", Toast.LENGTH_SHORT).show()
    }

    private fun setRefresh(saleAt: Long, secStr: String, methodStr: String, link: String) {
        val sec = secStr.trim().toIntOrNull() ?: 0
        val at = saleAt - sec * 1000L
        if (sec > 0 && at > BotState.nowMs()) {
            BotState.refreshAt = at
            BotState.refreshMethod = if (methodStr.trim() == "2") 2 else 1
            BotState.refreshLink = link.trim()
        } else {
            BotState.refreshAt = 0L
        }
    }

    private fun armSeq(at: Long, waitIdx: Int) {
        BotState.seqText = seqEt.text.toString()
        val steps = ArrayList<TapStep>()
        for (raw in BotState.seqText.lines()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val p = line.split(",").map { it.trim() }
            if (p[0].equals("P", ignoreCase = true)) {
                val delay = p.getOrNull(1)?.toLongOrNull() ?: 700L
                val pts = ArrayList<Pair<Float, Float>>()
                var k = 2
                while (k + 1 < p.size) {
                    pts.add(Pair(p[k].toFloat(), p[k + 1].toFloat()))
                    k += 2
                }
                if (pts.isEmpty()) throw IllegalArgumentException("grup kosong")
                steps.add(TapStep(0f, 0f, delay, pts))
                continue
            }
            if (p[0].equals("W", ignoreCase = true)) {
                steps.add(
                    TapStep(
                        p[1].toFloat(), p[2].toFloat(),
                        p.getOrNull(3)?.toLongOrNull() ?: 700L,
                        kind = 'W',
                        param = p.getOrNull(4)?.toLongOrNull() ?: 6000L
                    )
                )
                continue
            }
            if (p[0].equals("K", ignoreCase = true)) {
                steps.add(
                    TapStep(
                        p[1].toFloat(), p[2].toFloat(),
                        p.getOrNull(3)?.toLongOrNull() ?: 1000L,
                        kind = 'K',
                        param = (p.getOrNull(4)?.toLongOrNull() ?: 3L).coerceIn(1L, 5L)
                    )
                )
                continue
            }
            steps.add(TapStep(p[0].toFloat(), p[1].toFloat(), p.getOrNull(2)?.toLongOrNull() ?: 700L))
        }
        if (steps.isEmpty()) throw IllegalArgumentException("kosong")
        BotState.armed = false
        BotState.tapArmed = false
        BotState.seqSteps = steps
        BotState.seqIndex = 0
        BotState.seqNext = 0L
        BotState.seqStartAt = at
        BotState.seqWaitIdx = waitIdx.coerceAtLeast(1)
        BotState.seqArmed = true
        BotState.status = "Urutan tap aktif (${steps.size} langkah)"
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
        if (seqEt.text.toString() != BotState.seqText) seqEt.setText(BotState.seqText)
        handler.post(refresh)
    }

    override fun onPause() {
        BotState.seqText = seqEt.text.toString()
        getSharedPreferences("cfg", MODE_PRIVATE).edit()
            .putString("link", linkEt.text.toString())
            .putString("v1", variant1Et.text.toString())
            .putString("v2", variant2Et.text.toString())
            .apply()
        handler.removeCallbacks(refresh)
        super.onPause()
    }
}
