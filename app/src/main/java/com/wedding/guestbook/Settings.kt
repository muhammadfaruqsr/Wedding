package com.wedding.guestbook

import android.content.Context
import androidx.camera.video.Quality

/** Semua pengaturan yang bisa diubah dari Admin. */
class Settings(context: Context) {
    private val prefs = context.prefs()

    var quality: String
        get() = prefs.getString("quality", "FHD")!!
        set(v) = put("quality", v)
    var backCamera: Boolean
        get() = prefs.getBoolean("backCamera", false)
        set(v) = put("backCamera", v)
    var stabilization: Boolean
        get() = prefs.getBoolean("stabilization", false)
        set(v) = put("stabilization", v)
    var lock30fps: Boolean
        get() = prefs.getBoolean("lock30fps", true)
        set(v) = put("lock30fps", v)
    var maxSeconds: Int
        get() = prefs.getInt("maxSeconds", 60)
        set(v) = put("maxSeconds", v)
    var countdown: Int
        get() = prefs.getInt("countdown", 3)
        set(v) = put("countdown", v)
    var thanksSeconds: Int
        get() = prefs.getInt("thanksSeconds", 15)
        set(v) = put("thanksSeconds", v)
    var effects: Boolean
        get() = prefs.getBoolean("effects", true)
        set(v) = put("effects", v)
    var eyebrow: String
        get() = prefs.getString("eyebrow", "The Wedding of")!!
        set(v) = put("eyebrow", v)
    var subtitle: String
        get() = prefs.getString("subtitle", "Abadikan pesan dan doa terbaikmu")!!
        set(v) = put("subtitle", v)

    private fun put(key: String, value: Any) {
        val edit = prefs.edit()
        when (value) {
            is String -> edit.putString(key, value)
            is Boolean -> edit.putBoolean(key, value)
            is Int -> edit.putInt(key, value)
        }
        edit.apply()
    }

    companion object {
        /** Urut dari tertinggi. */
        val QUALITIES = listOf(
            Triple("UHD", "4K", Quality.UHD), Triple("FHD", "1080p", Quality.FHD),
            Triple("HD", "720p", Quality.HD), Triple("SD", "480p", Quality.SD),
        )
    }
}
