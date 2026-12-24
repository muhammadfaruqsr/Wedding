package com.wedding.guestbook

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Range
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.MediaController
import android.widget.TextView
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val BYTES_PER_SECOND = 8L * 1024 * 1024 // perkiraan atas untuk 4K

class MainActivity : AppCompatActivity() {

    private enum class State { WELCOME, INTRO, COUNTDOWN, RECORDING, SAVING, THANKS }

    private var state = State.WELCOME
    private var stateSince = 0L
    private val settings by lazy { Settings(this) }
    private val handler = Handler(Looper.getMainLooper())
    private var provider: ProcessCameraProvider? = null
    private var capture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var hotspotTaps = 0
    private var lastTapAt = 0L

    private val preview by lazy { findViewById<PreviewView>(R.id.preview) }
    private val introVideo by lazy { findViewById<VideoView>(R.id.introVideo) }
    private val result by lazy { findViewById<VideoView>(R.id.result) }
    private val error by lazy { findViewById<TextView>(R.id.error) }
    private val saved by lazy { findViewById<TextView>(R.id.saved) }

    private val permissions = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    private fun granted() = permissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (granted()) begin()
        else error.text = "Izin kamera dan mikrofon ditolak. Aktifkan lewat Pengaturan → Aplikasi → Wedding Guestbook → Izin."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        on(R.id.start) { start() }
        on(R.id.skip) { countdown() }
        on(R.id.finish) { stopRecording() }
        on(R.id.restart) { welcome() }
        on(R.id.hotspot) { adminTap() }
        introVideo.setOnCompletionListener { countdown() }
        introVideo.setOnErrorListener { _, _, _ -> countdown(); true }
    }

    override fun onResume() {
        super.onResume()
        val (bride, groom) = coupleNames()
        findViewById<TextView>(R.id.names).text = "$bride\n&\n$groom"
        findViewById<TextView>(R.id.eyebrow).text = settings.eyebrow
        findViewById<TextView>(R.id.subtitle).text = settings.subtitle
        if (state == State.WELCOME) enterWelcome()
        findViewById<ImageView>(R.id.logo).apply {
            val bitmap = BitmapFactory.decodeFile(logoFile().path)
            setImageBitmap(bitmap)
            visibility = if (bitmap == null) View.GONE else View.VISIBLE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    // Aplikasi ditinggalkan: rekaman yang berjalan difinalisasi (tetap tersimpan), sesi direset.
    override fun onStop() {
        super.onStop()
        recording?.stop()
        recording = null
        welcome()
    }

    private fun on(id: Int, action: () -> Unit) = findViewById<View>(id).setOnClickListener { action() }

    private fun show(next: State) {
        state = next
        stateSince = SystemClock.elapsedRealtime()
        fun visible(id: Int, on: Boolean) {
            findViewById<View>(id).visibility = if (on) View.VISIBLE else View.GONE
        }
        visible(R.id.welcome, next == State.WELCOME)
        visible(R.id.intro, next == State.INTRO)
        visible(R.id.countdown, next == State.COUNTDOWN)
        visible(R.id.recording, next == State.RECORDING || next == State.SAVING)
        visible(R.id.thanks, next == State.THANKS)
        visible(R.id.preview, next == State.COUNTDOWN || next == State.RECORDING || next == State.SAVING)
    }

    private fun welcome() {
        handler.removeCallbacksAndMessages(null)
        introVideo.stopPlayback()
        result.stopPlayback()
        provider?.unbindAll()
        show(State.WELCOME)
        enterWelcome()
    }

    private fun enterWelcome() {
        findViewById<LuxuryView>(R.id.welcomeFx).play()
        val content = findViewById<ViewGroup>(R.id.welcomeContent)
        for (i in 0 until content.childCount) {
            content.getChildAt(i).apply {
                animate().cancel()
                alpha = if (settings.effects) 0f else 1f
                translationY = if (settings.effects) 40f else 0f
                animate().alpha(1f).translationY(0f).setStartDelay(150L * i).setDuration(700).start()
            }
        }
    }

    private fun fail(message: String) {
        welcome()
        error.text = message
    }

    private fun start() {
        if (state != State.WELCOME) return
        error.text = ""
        if (granted()) begin() else askPermissions.launch(permissions)
    }

    private fun begin() {
        if (StatFs(filesDir.path).availableBytes < (settings.maxSeconds + 30) * BYTES_PER_SECOND) {
            fail("Ruang penyimpanan tablet hampir penuh. Mohon beri tahu panitia.")
            return
        }
        if (introFile().exists()) {
            show(State.INTRO)
            introVideo.setVideoURI(Uri.fromFile(introFile()))
            introVideo.start()
        } else {
            countdown()
        }
    }

    private fun countdown() {
        if (state != State.WELCOME && state != State.INTRO) return
        introVideo.stopPlayback()
        show(State.COUNTDOWN)
        findViewById<TextView>(R.id.number).text = ""
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (state != State.COUNTDOWN) return@addListener
            try {
                bindCamera(future.get())
                tick(settings.countdown)
            } catch (e: Exception) {
                fail("Kamera tidak dapat dibuka. Tutup aplikasi kamera lain lalu coba lagi.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera(cameraProvider: ProcessCameraProvider) {
        provider = cameraProvider
        val wanted = if (settings.backCamera) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        val selector = when {
            cameraProvider.hasCamera(wanted) -> wanted
            settings.backCamera -> CameraSelector.DEFAULT_FRONT_CAMERA
            else -> CameraSelector.DEFAULT_BACK_CAMERA
        }
        val info = selector.filter(cameraProvider.availableCameraInfos).first()
        val quality = (Settings.QUALITIES.find { it.first == settings.quality } ?: Settings.QUALITIES[0]).third
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(quality, FallbackStrategy.lowerQualityOrHigherThan(quality))
            )
            .build()

        // Anti getar/kedut: stabilisasi bawaan perangkat + frame rate tetap 30 fps, bila didukung.
        fun bind(tuned: Boolean) {
            val video = VideoCapture.Builder(recorder).apply {
                if (tuned) {
                    if (settings.stabilization && Recorder.getVideoCapabilities(info).isStabilizationSupported) setVideoStabilizationEnabled(true)
                    val fps = Range(30, 30)
                    if (settings.lock30fps && fps in info.supportedFrameRateRanges) setTargetFrameRate(fps)
                }
                setTargetRotation(preview.display.rotation)
            }.build()
            val view = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(this, selector, view, video)
            capture = video
        }
        try {
            bind(true)
        } catch (e: IllegalArgumentException) {
            bind(false) // kombinasi tidak didukung perangkat
        }
    }

    // Hitung mundur baru berjalan setelah gambar kamera benar-benar tampil.
    private fun tick(n: Int, waited: Int = 0) {
        if (state != State.COUNTDOWN) return
        if (preview.previewStreamState.value != PreviewView.StreamState.STREAMING) {
            if (waited >= 50) fail("Kamera belum menampilkan gambar. Silakan coba lagi.")
            else handler.postDelayed({ tick(n, waited + 1) }, 100)
            return
        }
        if (n == 0) {
            startRecording()
            return
        }
        findViewById<TextView>(R.id.number).apply {
            text = n.toString()
            alpha = 0f
            scaleX = 1.8f
            scaleY = 1.8f
            animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(500).start()
        }
        handler.postDelayed({ tick(n - 1) }, 1000)
    }

    // Izin sudah diperiksa di start()
    @android.annotation.SuppressLint("MissingPermission")
    private fun startRecording() {
        val video = capture ?: return fail("Kamera tidak aktif. Silakan coba lagi.")
        val name = "guestbook-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, VIDEO_DIR)
        }
        val options = MediaStoreOutputOptions
            .Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values)
            .build()

        video.targetRotation = preview.display.rotation
        show(State.RECORDING)
        findViewById<Button>(R.id.finish).isEnabled = true
        val timer = findViewById<TextView>(R.id.timer)
        timer.text = "● REC  00:00"
        recording = video.output.prepareRecording(this, options)
            .withAudioEnabled() // audio kamera asli, tanpa noise/echo processing
            .start(ContextCompat.getMainExecutor(this)) { event ->
                when (event) {
                    is VideoRecordEvent.Status -> {
                        val seconds = event.recordingStats.recordedDurationNanos / 1_000_000_000
                        timer.text = "● REC  %02d:%02d".format(seconds / 60, seconds % 60)
                        if (seconds >= settings.maxSeconds) stopRecording()
                    }
                    is VideoRecordEvent.Finalize -> onFinalized(event)
                }
            }
    }

    private fun stopRecording() {
        if (state != State.RECORDING) return
        show(State.SAVING)
        findViewById<Button>(R.id.finish).isEnabled = false
        recording?.stop()
        recording = null
    }

    private fun onFinalized(event: VideoRecordEvent.Finalize) {
        // Sesi sudah direset (aplikasi ditinggalkan): file tetap tersimpan, layar tidak diubah.
        if (state != State.RECORDING && state != State.SAVING) return
        recording = null
        val uri = event.outputResults.outputUri
        if (uri == Uri.EMPTY) {
            fail("Video gagal disimpan (kode ${event.error}). Mohon coba lagi atau beri tahu panitia.")
            return
        }
        provider?.unbindAll()
        show(State.THANKS)
        findViewById<LuxuryView>(R.id.thanksFx).play(celebrate = true)
        saved.text = if (event.hasError()) "Video tersimpan sebagian. Mohon beri tahu panitia." else "✓ Video tersimpan"
        result.setMediaController(MediaController(this).apply { setAnchorView(result) })
        result.setVideoURI(uri)
        result.setOnErrorListener { _, _, _ -> true }
        result.start()
        thanksTick(0)
    }

    // Kembali otomatis; tidak menghitung selama tamu menonton videonya.
    private fun thanksTick(idle: Int) {
        if (state != State.THANKS) return
        if (idle >= settings.thanksSeconds) return welcome()
        findViewById<Button>(R.id.restart).text = "KEMBALI KE AWAL (${settings.thanksSeconds - idle})"
        handler.postDelayed({ thanksTick(if (result.isPlaying) 0 else idle + 1) }, 1000)
    }

    private fun adminTap() {
        val now = SystemClock.elapsedRealtime()
        hotspotTaps = if (now - lastTapAt < 900) hotspotTaps + 1 else 1
        lastTapAt = now
        if (hotspotTaps == 3) {
            hotspotTaps = 0
            startActivity(Intent(this, AdminActivity::class.java))
        }
    }

    // Tombol volume / remote Bluetooth / keyboard = aksi utama layar.
    private val triggerKeys = setOf(
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_CAMERA,
        KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_PAGE_DOWN,
    )

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode !in triggerKeys) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val age = SystemClock.elapsedRealtime() - stateSince
            when {
                state == State.WELCOME && age > 700 -> start()
                state == State.INTRO && age > 700 -> countdown()
                state == State.RECORDING && age > 1500 -> stopRecording()
                state == State.THANKS && age > 1500 -> welcome()
            }
        }
        return true
    }
}
