package com.example.shopeebot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BotService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val chosen = mutableSetOf<String>()
    private var finalPressed = false
    private var captchaShown = false
    private var lastClick = 0L

    private val entryButtons = listOf("Beli Dengan Voucher", "Beli Sekarang")
    private val finalButton = "Buat Pesanan"

    private val tick = object : Runnable {
        override fun run() {
            try {
                step()
            } catch (e: Exception) {
                BotState.status = "Error: ${e.message}"
            }
            handler.postDelayed(this, if (BotState.tapArmed) 20L else 150L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        BotState.serviceRunning = true
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        BotState.serviceRunning = false
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun resetRun() {
        chosen.clear()
        finalPressed = false
        captchaShown = false
    }

    private fun step() {
        if (BotState.debugAt > 0 && System.currentTimeMillis() >= BotState.debugAt) {
            BotState.debugAt = 0
            BotState.debugResult = snapshot()
        }
        if (BotState.tapArmed) {
            tapStep()
            return
        }
        if (!BotState.armed) {
            resetRun()
            return
        }
        val now = System.currentTimeMillis()
        if (now < BotState.startAt) {
            BotState.status = "Menunggu ${(BotState.startAt - now) / 1000} detik..."
            return
        }
        if (now > BotState.stopAt) {
            BotState.armed = false
            BotState.status = "Waktu habis (tombol tidak ketemu atau stok habis)"
            return
        }
        if (now - lastClick < 300) return

        val root = rootInActiveWindow
        if (root == null) {
            BotState.status = "Tidak bisa membaca layar (root kosong)"
            return
        }
        val pkg = root.packageName?.toString() ?: ""
        if (!pkg.startsWith("com.shopee")) {
            BotState.status = "Menunggu layar Shopee (sekarang: $pkg)"
            return
        }

        val nodes = ArrayList<AccessibilityNodeInfo>()
        collect(root, nodes)
        if (nodes.isEmpty()) {
            BotState.status = "Di Shopee, tapi tidak ada teks yang terbaca"
            return
        }

        // 1) Captcha: tunggu kamu geser manual
        if (isCaptcha(nodes)) {
            if (!captchaShown) {
                captchaShown = true
                vibrate()
            }
            BotState.status = "CAPTCHA! Geser manual sekarang, bot menunggu..."
            return
        }
        captchaShown = false

        // 2) Halaman checkout
        val fin = find(nodes, finalButton)
        if (fin != null) {
            BotState.status = "Menekan Buat Pesanan"
            click(fin)
            finalPressed = true
            lastClick = now
            return
        }

        // 3) Tombol Buat Pesanan sudah hilang setelah ditekan = berhasil
        if (finalPressed) {
            BotState.armed = false
            BotState.status = "Selesai. Cek aplikasi Shopee untuk pembayaran."
            vibrate()
            return
        }

        // 4) Pop-up varian (ada tulisan "Jumlah")
        if (find(nodes, "Jumlah", exact = true) != null) {
            for (v in BotState.variants) {
                if (v !in chosen) {
                    chosen.add(v) // sekali saja, supaya tidak ter-unselect
                    val node = find(nodes, v, exact = true)
                    if (node != null) {
                        BotState.status = "Pilih varian: $v"
                        click(node)
                        lastClick = now
                        return
                    }
                }
            }
            val buy = find(nodes, "Beli Sekarang")
            if (buy != null) {
                BotState.status = "Menekan Beli Sekarang"
                click(buy)
                lastClick = now
            }
            return
        }

        // 5) Halaman produk
        for (label in entryButtons) {
            val node = find(nodes, label)
            if (node != null) {
                BotState.status = "Menekan $label"
                click(node)
                lastClick = now
                return
            }
        }
        BotState.status = "Di Shopee, tombol belum ketemu (${nodes.size} teks terbaca)"
    }

    private fun tapStep() {
        val now = System.currentTimeMillis()
        if (now < BotState.tapAt) {
            BotState.status = "Mode tap: menunggu ${(BotState.tapAt - now) / 1000} detik..."
            return
        }
        if (BotState.tapLeft > 0 && now >= BotState.tapNext) {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            val x = dm.widthPixels * BotState.tapXPct / 100f
            val y = dm.heightPixels * BotState.tapYPct / 100f
            val p = Path().apply { moveTo(x, y) }
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0, 50))
                .build()
            dispatchGesture(g, null, null)
            BotState.tapLeft--
            BotState.tapNext = now + 700
            BotState.status = "Tap di (${x.toInt()}, ${y.toInt()}), sisa ${BotState.tapLeft}"
        }
        if (BotState.tapLeft <= 0) {
            BotState.tapArmed = false
            BotState.status = "Mode tap selesai. Cek layar Shopee."
            vibrate()
        }
    }

    private fun snapshot(): String {
        val sb = StringBuilder()
        val ws = windows
        sb.append("Jumlah window: ${ws.size}\n")
        for (w in ws) {
            val r = w.root
            var cnt = -1
            if (r != null) {
                val l = ArrayList<AccessibilityNodeInfo>()
                collect(r, l)
                cnt = l.size
            }
            sb.append("- type=${w.type} aktif=${w.isActive} paket=${r?.packageName} teks=$cnt\n")
        }
        val root = rootInActiveWindow ?: return sb.toString() + "Root aktif kosong: layar tidak bisa dibaca"
        val nodes = ArrayList<AccessibilityNodeInfo>()
        collect(root, nodes)
        val sample = nodes.take(20).joinToString(" | ") { label(it) }
        return sb.toString() + "Paket aktif: ${root.packageName}\nTeks terbaca: ${nodes.size}\n$sample"
    }

    private fun label(n: AccessibilityNodeInfo): String =
        (n.text?.toString() ?: n.contentDescription?.toString() ?: "").trim().lowercase()

    private fun collect(n: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>) {
        if (n == null) return
        if (label(n).isNotEmpty()) out.add(n)
        for (i in 0 until n.childCount) collect(n.getChild(i), out)
    }

    private fun find(
        nodes: List<AccessibilityNodeInfo>,
        text: String,
        exact: Boolean = false
    ): AccessibilityNodeInfo? {
        val t = text.lowercase()
        return nodes.firstOrNull {
            val l = label(it)
            if (exact) l == t else l.startsWith(t)
        }
    }

    private fun isCaptcha(nodes: List<AccessibilityNodeInfo>): Boolean =
        nodes.any {
            val l = label(it)
            l == "verifikasi" || l.startsWith("geser untuk") || l.startsWith("slide to")
        }

    private fun click(n: AccessibilityNodeInfo) {
        var c: AccessibilityNodeInfo? = n
        while (c != null && !c.isClickable) c = c.parent
        if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return

        val r = Rect()
        n.getBoundsInScreen(r)
        val p = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, 40))
            .build()
        dispatchGesture(g, null, null)
    }

    private fun vibrate() {
        val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        v.vibrate(VibrationEffect.createOneShot(600, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
