package com.wedding.guestbook

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.text.format.Formatter
import android.util.Size
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Recorder
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.concurrent.thread

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

class AdminActivity : AppCompatActivity() {

    private enum class Tab(val label: String) { GALLERY("Galeri"), EVENT("Acara"), CAMERA("Rekaman"), SECURITY("Keamanan") }

    private lateinit var scroll: ScrollView
    private lateinit var page: LinearLayout
    private val settings by lazy { Settings(this) }
    private var tab = Tab.GALLERY
    private var unlocked = false
    private var leaving = false // sedang membuka pemilih berkas / pemutar / bagikan
    private var cameras: ProcessCameraProvider? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoClose = Runnable { finish() }

    private val pickIntro = registerForActivityResult(ActivityResultContracts.GetContent()) { import(it, introFile()) }
    private val pickLogo = registerForActivityResult(ActivityResultContracts.GetContent()) { import(it, logoFile()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        page = column().apply { gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(24), dp(32), dp(24), dp(48)) }
        scroll = ScrollView(this).apply { addView(page) }
        setContentView(scroll)
        showLock()
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            cameras = runCatching { future.get() }.getOrNull()
            if (unlocked && tab == Tab.CAMERA) render()
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        handler.removeCallbacks(autoClose)
        handler.postDelayed(autoClose, 10 * 60 * 1000L)
    }

    // Keluar dari aplikasi = terkunci lagi
    override fun onStop() {
        super.onStop()
        if (!leaving && !isChangingConfigurations && !isFinishing) finish()
    }

    override fun onResume() {
        super.onResume()
        leaving = false
        if (unlocked) render()
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoClose)
        super.onDestroy()
    }

    /* ---------- Komponen ---------- */

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun contentWidth() = minOf(resources.displayMetrics.widthPixels - dp(48), dp(920))
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun ViewGroup.label(value: String, size: Float = 15f, color: Int = R.color.ivory, serif: Boolean = false) =
        TextView(this@AdminActivity).also {
            it.text = value
            it.textSize = size
            it.setTextColor(getColor(color))
            if (serif) it.typeface = resources.getFont(R.font.serif)
            addView(it, LinearLayout.LayoutParams(WRAP, WRAP))
        }

    private fun ViewGroup.button(text: String, primary: Boolean = false, action: () -> Unit) =
        Button(this@AdminActivity, null, 0, if (primary) R.style.Btn else R.style.Ghost).also {
            it.text = text
            it.textSize = 13f
            it.letterSpacing = 0.1f
            it.minWidth = 0
            it.minimumWidth = 0
            it.setPadding(dp(22), 0, dp(22), 0)
            it.setOnClickListener { action() }
            addView(it, LinearLayout.LayoutParams(WRAP, dp(48)).apply { setMargins(0, dp(8), dp(10), 0) })
        }

    private fun card(title: String, hint: String? = null, parent: ViewGroup = page): LinearLayout =
        column().also {
            it.setBackgroundResource(R.drawable.card)
            it.setPadding(dp(24), dp(20), dp(24), dp(24))
            it.label(title, 26f, R.color.gold, serif = true)
            if (hint != null) it.label(hint, 13f).alpha = 0.65f
            parent.addView(it, LinearLayout.LayoutParams(contentWidth(), WRAP).apply { bottomMargin = dp(16) })
        }

    private fun ViewGroup.field(caption: String, value: String = "", max: Int = 30, pin: Boolean = false): EditText {
        label(caption, 12f, R.color.gold).setPadding(0, dp(14), 0, dp(6))
        return EditText(this@AdminActivity).also {
            it.setText(value)
            it.setSingleLine()
            it.setBackgroundResource(R.drawable.input)
            it.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(max))
            if (pin) it.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            addView(it, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    /** Deretan pilihan; yang aktif berwarna emas. */
    private fun <T> ViewGroup.choice(caption: String, options: List<Pair<String, T>>, selected: T, pick: (T) -> Unit) {
        label(caption, 12f, R.color.gold).setPadding(0, dp(14), 0, 0)
        val line = row()
        addView(line)
        options.forEach { (name, value) ->
            line.button(name, primary = value == selected) { pick(value); render() }
        }
    }

    private fun onOff(caption: String, parent: ViewGroup, value: Boolean, on: String = "Aktif", off: String = "Mati", set: (Boolean) -> Unit) =
        parent.choice(caption, listOf(on to true, off to false), value, set)

    /* ---------- Kunci PIN ---------- */

    private fun showLock() {
        page.removeAllViews()
        val box = card("Dashboard Admin", "Masukkan PIN untuk melanjutkan.")
        val input = box.field("PIN", max = 8, pin = true)
        val actions = row()
        box.addView(actions)
        actions.button("MASUK", primary = true) {
            val prefs = prefs()
            val wait = prefs.getLong("lockUntil", 0) - SystemClock.elapsedRealtime()
            when {
                wait in 1..30_000 -> toast("Terlalu banyak percobaan. Tunggu ${wait / 1000 + 1} detik.")
                Pin.matches(input.text.toString(), prefs.getString("pin", null)) -> {
                    prefs.edit().remove("fails").apply()
                    unlocked = true
                    render()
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
        actions.button("KEMBALI") { finish() }
    }

    /* ---------- Dashboard ---------- */

    private fun render() {
        val position = scroll.scrollY
        page.removeAllViews()
        val videos = videos()
        val (bride, groom) = coupleNames()

        val header = row()
        page.addView(header, LinearLayout.LayoutParams(contentWidth(), WRAP))
        val title = column()
        header.addView(title, LinearLayout.LayoutParams(0, WRAP, 1f))
        title.label("DASHBOARD ADMIN", 11f, R.color.gold).letterSpacing = 0.3f
        title.label("$bride & $groom", 34f, serif = true)
        header.button("LAYAR TAMU", primary = true) { finish() }

        val stats = row()
        page.addView(stats, LinearLayout.LayoutParams(contentWidth(), WRAP).apply { setMargins(0, dp(16), 0, dp(8)) })
        stat(stats, "${videos.size}", "Video tamu")
        stat(stats, clock(videos.sumOf { it.durationMs }), "Total durasi")
        stat(stats, Formatter.formatShortFileSize(this, videos.sumOf { it.size }), "Terpakai")
        stat(stats, Formatter.formatShortFileSize(this, StatFs(filesDir.path).availableBytes), "Sisa ruang")

        val tabs = row().apply { gravity = Gravity.CENTER }
        page.addView(tabs, LinearLayout.LayoutParams(contentWidth(), WRAP).apply { bottomMargin = dp(16) })
        Tab.entries.forEach { t ->
            tabs.button(t.label.uppercase(), primary = t == tab) { tab = t; render(); scroll.scrollTo(0, 0) }
        }

        if (prefs().getString("pin", null) == null) {
            card("⚠ PIN awal masih dipakai", "Ganti PIN 1234 di tab Keamanan sebelum acara.")
        }
        when (tab) {
            Tab.GALLERY -> gallery(videos)
            Tab.EVENT -> event(bride, groom)
            Tab.CAMERA -> camera()
            Tab.SECURITY -> security()
        }
        scroll.post { scroll.scrollTo(0, position) }
    }

    private fun stat(parent: LinearLayout, value: String, caption: String) {
        val box = column().apply {
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.card)
            setPadding(dp(8), dp(14), dp(8), dp(14))
        }
        box.label(value, 28f, R.color.gold, serif = true)
        box.label(caption, 12f).alpha = 0.65f
        parent.addView(box, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
    }

    private fun clock(ms: Long) = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

    private fun gallery(videos: List<Video>) {
        if (videos.isEmpty()) {
            card("Belum ada video", "Rekaman tamu muncul di sini. Berkas tersimpan di Movies/WeddingGuestbook.")
            return
        }
        val columns = if (contentWidth() >= dp(700)) 3 else 2
        val cell = contentWidth() / columns
        val grid = GridLayout(this).apply { columnCount = columns }
        page.addView(grid, LinearLayout.LayoutParams(contentWidth(), WRAP))
        videos.forEachIndexed { index, video ->
            val box = column().apply { setBackgroundResource(R.drawable.card); setPadding(dp(10), dp(10), dp(10), dp(12)) }
            val thumb = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(0xFF000000.toInt())
                contentDescription = "Putar ${video.name}"
                setOnClickListener { play(video.uri) }
            }
            box.addView(thumb, LinearLayout.LayoutParams(MATCH, (cell - dp(32)) * 3 / 4))
            thread {
                val bitmap = runCatching { contentResolver.loadThumbnail(video.uri, Size(480, 360), null) }.getOrNull()
                runOnUiThread { thumb.setImageBitmap(bitmap) }
            }
            box.label("Video #${videos.size - index}", 20f, R.color.gold, serif = true).setPadding(0, dp(8), 0, 0)
            box.label("${clock(video.durationMs)} · ${Formatter.formatShortFileSize(this, video.size)}", 12f)
            val time = android.text.format.DateFormat.format("d MMM, HH:mm", video.addedMs)
            box.label(time.toString(), 12f).alpha = 0.65f
            val actions = row()
            box.addView(actions)
            actions.button("BAGIKAN") { share(video) }
            actions.button("HAPUS") {
                confirm("Hapus ${video.name}? Tidak bisa dibatalkan.") {
                    contentResolver.delete(video.uri, null, null)
                    render()
                }
            }
            grid.addView(box, GridLayout.LayoutParams().apply {
                width = cell - dp(8)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            })
        }
    }

    private fun event(bride: String, groom: String) {
        val text = card("Teks Layar Sambutan")
        val first = text.field("Pengantin 1", bride)
        val second = text.field("Pengantin 2", groom)
        val eyebrow = text.field("Teks di atas nama", settings.eyebrow, 40)
        val subtitle = text.field("Teks ajakan", settings.subtitle, 80)
        text.button("SIMPAN", primary = true) {
            val a = first.text.toString().trim()
            val b = second.text.toString().trim()
            if (a.isEmpty() || b.isEmpty()) return@button toast("Kedua nama wajib diisi")
            prefs().edit().putString("bride", a).putString("groom", b).apply()
            settings.eyebrow = eyebrow.text.toString().trim()
            settings.subtitle = subtitle.text.toString().trim()
            toast("Tersimpan")
            render()
        }

        val intro = card("Video Intro", if (introFile().exists()) "Terpasang. Diputar sebelum tamu merekam." else "Belum ada. Tamu langsung ke hitung mundur.")
        val introActions = row()
        intro.addView(introActions)
        introActions.button(if (introFile().exists()) "GANTI VIDEO" else "PILIH VIDEO", primary = true) { leaving = true; pickIntro.launch("video/*") }
        if (introFile().exists()) {
            introActions.button("PUTAR") { play(Uri.fromFile(introFile())) }
            introActions.button("HAPUS") { confirm("Hapus video intro?") { introFile().delete(); render() } }
        }

        val logo = card("Logo Acara", "PNG transparan paling bagus. Tampil di layar sambutan.")
        BitmapFactory.decodeFile(logoFile().path)?.let {
            logo.addView(ImageView(this).apply { setImageBitmap(it) }, LinearLayout.LayoutParams(MATCH, dp(100)))
        }
        val logoActions = row()
        logo.addView(logoActions)
        logoActions.button("PILIH LOGO", primary = true) { leaving = true; pickLogo.launch("image/*") }
        if (logoFile().exists()) logoActions.button("HAPUS") { logoFile().delete(); render() }

        val look = card("Tampilan")
        onOff("Animasi mewah (mandala, kilau, debu emas, confetti)", look, settings.effects) { settings.effects = it }
    }

    private fun camera() {
        val video = card("Kualitas Video", "Hanya resolusi yang didukung kamera terpilih yang ditampilkan.")
        onOff("Kamera", video, settings.backCamera, on = "Belakang", off = "Depan") { settings.backCamera = it }

        val selector = if (settings.backCamera) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        val supported = runCatching {
            val info = selector.filter(cameras!!.availableCameraInfos).first()
            Recorder.getVideoCapabilities(info).getSupportedQualities(DynamicRange.SDR)
        }.getOrNull()
        val options = Settings.QUALITIES.filter { supported == null || it.third in supported }
        // Pilihan lama tidak didukung kamera ini → tandai yang benar-benar akan dipakai
        val active = options.find { it.first == settings.quality }?.first ?: options.firstOrNull()?.first
        video.choice("Resolusi", options.map { it.second to it.first }, active) { settings.quality = it!! }

        onOff("Stabilisasi (bila didukung)", video, settings.stabilization) { settings.stabilization = it }
        onOff("Frame rate", video, settings.lock30fps, on = "Tetap 30 fps", off = "Otomatis") { settings.lock30fps = it }

        val flow = card("Alur Rekaman")
        flow.choice("Durasi maksimal", listOf("30 dtk" to 30, "60 dtk" to 60, "90 dtk" to 90, "2 mnt" to 120), settings.maxSeconds) { settings.maxSeconds = it }
        flow.choice("Hitung mundur", listOf("3" to 3, "5" to 5, "10" to 10), settings.countdown) { settings.countdown = it }
        flow.choice("Kembali ke awal setelah", listOf("10 dtk" to 10, "15 dtk" to 15, "30 dtk" to 30), settings.thanksSeconds) { settings.thanksSeconds = it }
    }

    private fun security() {
        val box = card("Ganti PIN", "4–8 angka. PIN hanya membatasi akses di tablet ini.")
        val newPin = box.field("PIN baru", max = 8, pin = true)
        val again = box.field("Ulangi PIN baru", max = 8, pin = true)
        box.button("SIMPAN PIN", primary = true) {
            val value = newPin.text.toString()
            if (!Pin.isValidFormat(value) || value != again.text.toString()) return@button toast("PIN tidak valid atau tidak sama")
            prefs().edit().putString("pin", Pin.hash(value)).apply()
            toast("PIN disimpan")
            render()
        }
    }

    /* ---------- Aksi ---------- */

    private fun play(uri: Uri) {
        leaving = true
        startActivity(Intent(this, PlayerActivity::class.java).setData(uri))
    }

    private fun share(video: Video) {
        leaving = true
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, video.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Bagikan video"))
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
                if (!isDestroyed && unlocked) render()
            }
        }
    }
}
