package com.wedding.guestbook

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File

const val VIDEO_DIR = "Movies/WeddingGuestbook"

data class Video(val uri: Uri, val name: String, val size: Long, val durationMs: Long, val addedMs: Long)

fun Context.prefs() = getSharedPreferences("guestbook", Context.MODE_PRIVATE)
fun Context.introFile() = File(filesDir, "intro.video")
fun Context.logoFile() = File(filesDir, "logo.img")
fun Context.coupleNames(): Pair<String, String> =
    (prefs().getString("bride", null) ?: "Alya") to (prefs().getString("groom", null) ?: "Dimas")

/** Video tamu milik aplikasi ini, terbaru dulu. */
fun Context.videos(): List<Video> {
    val base = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val cols = arrayOf(
        MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.DATE_ADDED,
    )
    val out = mutableListOf<Video>()
    contentResolver.query(
        base, cols, "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?", arrayOf("$VIDEO_DIR%"),
        "${MediaStore.Video.Media.DATE_ADDED} DESC",
    )?.use {
        while (it.moveToNext()) {
            out += Video(ContentUris.withAppendedId(base, it.getLong(0)), it.getString(1), it.getLong(2), it.getLong(3), it.getLong(4) * 1000)
        }
    }
    return out
}

fun Activity.immersive() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    WindowCompat.getInsetsController(window, window.decorView).apply {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.systemBars())
    }
}
