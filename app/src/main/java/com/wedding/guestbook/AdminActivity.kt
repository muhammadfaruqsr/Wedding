package com.wedding.guestbook

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import kotlin.concurrent.thread

class AdminActivity : AppCompatActivity() {

    private lateinit var root: LinearLayout
    private var unlocked = false
    private var picking = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoClose = Runnable { finish() }

    private val pickIntro = registerForActivityResult(ActivityResultContracts.GetContent()) { import(it, introFile()) }
    private val pickLogo = registerForActivityResult(ActivityResultContracts.GetContent()) { import(it, logoFile()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val pad = (32 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        setContentView(ScrollView(this).apply { addView(root) })
        showLock()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        handler.removeCallbacks(autoClose)
        handler.postDelayed(autoClose, 10 * 60 * 1000L)
    }

    // Keluar dari aplikasi = terkunci lagi
    override fun onStop() {
        super.onStop()
        if (!picking && !isChangingConfigurations && !isFinishing && !playing) finish()
    }

    private var playing = false
    override fun onResume() {
        super.onResume()
        picking = false
        playing = false
        if (unlocked) showDashboard()
    }

    private fun text(value: String, style: Int = R.style.Wrap) =
        TextView(this, null, 0, style).apply { text = value; root.addView(this, wrap()) }

    private fun button(label: String, ghost: Boolean = true, parent: LinearLayout = root, action: () -> Unit) =
        Button(this, null, 0, if (ghost) R.style.Ghost else R.style.Btn).apply {
            text = label
            setOnClickListener { action() }
            parent.addView(this, wrap().apply { height = (56 * resources.displayMetrics.density).toInt() })
        }

    private fun field(hintText: String, value: String = "", pin: Boolean = false) = EditText(this).apply {
        hint = hintText
        setText(value)
        setSingleLine()
        gravity = Gravity.CENTER
        filters = arrayOf<InputFilter>(InputFilter.LengthFilter(if (pin) 8 else 30))
        if (pin) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        root.addView(this, LinearLayout.LayoutParams((360 * resources.displayMetrics.density).toInt(), -2))
    }

    private fun wrap() = LinearLayout.LayoutParams(-2, -2)
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun showLock() {
        root.removeAllViews()
        text("Dashboard Admin", R.style.Section)
        val input = field("PIN admin", pin = true)
        button("MASUK", ghost = false) {
            val prefs = prefs()
            val wait = prefs.getLong("lockUntil", 0) - SystemClock.elapsedRealtime()
            when {
                wait in 1..30_000 -> toast("Terlalu banyak percobaan. Tunggu ${wait / 1000 + 1} detik.")
                Pin.matches(input.text.toString(), prefs.getString("pin", null)) -> {
                    prefs.edit().remove("fails").apply()
                    unlocked = true
                    showDashboard()
                }
                else -> {
                    val fails = prefs.getInt("fails", 0) + 1
                    prefs.edit().putInt("fails", fails % 5).apply()
                    if (fails >= 5) prefs.edit().putLong("lockUntil", SystemClock.elapsedRealtime() + 30_000).apply()
                    input.text.clear()
                    toast("PIN salah")
                }
            }
        }
        button("KEMBALI") { finish() }
    }

    private fun showDashboard() {
        root.removeAllViews()
        button("LAYAR TAMU") { finish() }
        if (prefs().getString("pin", null) == null) {
            text("PIN awal 1234 masih dipakai. Ganti sebelum acara!").setTextColor(getColor(R.color.error))
        }

        text("Nama Pengantin", R.style.Section)
        val (b, g) = coupleNames()
        val bride = field("Pengantin 1", b)
        val groom = field("Pengantin 2", g)
        button("SIMPAN NAMA", ghost = false) {
            val first = bride.text.toString().trim()
            val second = groom.text.toString().trim()
            if (first.isEmpty() || second.isEmpty()) return@button toast("Kedua nama wajib diisi")
            prefs().edit().putString("bride", first).putString("groom", second).apply()
            toast("Nama disimpan")
        }

        text("Video Intro", R.style.Section)
        if (introFile().exists()) {
            button("PUTAR FULLSCREEN") { play(Uri.fromFile(introFile())) }
            button("HAPUS INTRO") { confirm("Hapus video intro?") { introFile().delete(); showDashboard() } }
        }
        button("PILIH VIDEO INTRO") { picking = true; pickIntro.launch("video/*") }

        text("Logo Acara", R.style.Section)
        if (logoFile().exists()) button("HAPUS LOGO") { logoFile().delete(); showDashboard() }
        button("PILIH LOGO") { picking = true; pickLogo.launch("image/*") }

        text("Kamera", R.style.Section)
        root.addView(CheckBox(this).apply {
            text = "Batasi ke 1080p (bila 4K tersendat atau memori terbatas)"
            isChecked = prefs().getBoolean("fullHd", false)
            setOnCheckedChangeListener { _, on -> prefs().edit().putBoolean("fullHd", on).apply() }
        }, wrap())

        text("Ganti PIN", R.style.Section)
        val newPin = field("PIN baru (4–8 angka)", pin = true)
        val again = field("Ulangi PIN baru", pin = true)
        button("SIMPAN PIN") {
            val value = newPin.text.toString()
            if (!Pin.isValidFormat(value) || value != again.text.toString()) return@button toast("PIN tidak valid atau tidak sama")
            prefs().edit().putString("pin", Pin.hash(value)).apply()
            toast("PIN disimpan")
            showDashboard()
        }

        val videos = videos()
        text("Galeri", R.style.Section)
        text("${videos.size} video · ${Formatter.formatFileSize(this, videos.sumOf { it.size })} · Movies/WeddingGuestbook")
        videos.forEach { video ->
            val seconds = video.durationMs / 1000
            text("${video.name}\n%d:%02d · %s".format(seconds / 60, seconds % 60, Formatter.formatFileSize(this, video.size)))
                .setPadding(0, 40, 0, 0)
            val row = LinearLayout(this)
            root.addView(row, wrap())
            button("PUTAR", parent = row) { play(video.uri) }
            button("BAGIKAN", parent = row) {
                picking = true
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "video/mp4"
                    putExtra(Intent.EXTRA_STREAM, video.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, "Bagikan video"))
            }
            button("HAPUS", parent = row) {
                confirm("Hapus ${video.name}? Tidak bisa dibatalkan.") {
                    contentResolver.delete(video.uri, null, null)
                    showDashboard()
                }
            }
        }
    }

    private fun play(uri: Uri) {
        playing = true
        startActivity(Intent(this, PlayerActivity::class.java).setData(uri))
    }

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Ya") { _, _ -> action() }
            .show()
    }

    /** Salin berkas pilihan ke penyimpanan aplikasi; berkas lama baru diganti bila salinan utuh. */
    private fun import(uri: Uri?, target: File) {
        if (uri == null) return
        toast("Menyalin…")
        thread {
            val temp = File(filesDir, "${target.name}.tmp")
            val ok = runCatching {
                contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
                check(temp.length() > 0)
                if (target == logoFile()) check(BitmapFactory.decodeFile(temp.path) != null)
                check(temp.renameTo(target))
            }.isSuccess
            temp.delete()
            runOnUiThread {
                toast(if (ok) "Tersimpan" else "Berkas tidak bisa dipakai")
                if (!isDestroyed) showDashboard()
            }
        }
    }
}
