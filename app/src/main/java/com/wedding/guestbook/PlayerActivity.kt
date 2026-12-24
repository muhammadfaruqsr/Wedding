package com.wedding.guestbook

import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity

/** Pemutar fullscreen (preview intro & galeri). Kembali = tombol back. */
class PlayerActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val video = VideoView(this)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            addView(video, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        })
        immersive()
        video.setMediaController(MediaController(this).apply { setAnchorView(video) })
        video.setVideoURI(intent.data ?: return finish())
        video.start()
    }
}
