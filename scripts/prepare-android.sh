#!/usr/bin/env bash
# Menyiapkan folder www/ (isi web) lalu, bila "all", membuat proyek Android Capacitor.
# Dipakai oleh GitHub Actions; boleh juga dijalankan di laptop (butuh Node 20+).
set -euo pipefail
cd "$(dirname "$0")/.."

MODE="${1:-all}"

echo "== Menyalin berkas web ke www/"
rm -rf www && mkdir -p www
cp index.html admin.html *.css *.js manifest.webmanifest www/
cp -r fonts icons www/
[ -d assets ] && cp -r assets www/ || true
# fx/pwa/sw tetap ikut; sw.js tidak berbahaya di dalam APK.

[ "$MODE" = "web" ] && exit 0

echo "== Membuat proyek Android"
[ -d android ] || npx cap add android
npx cap sync android

MANIFEST="android/app/src/main/AndroidManifest.xml"
echo "== Menambah izin kamera & mikrofon"
python3 - "$MANIFEST" <<'PY'
import sys
p = sys.argv[1]
t = open(p, encoding="utf-8").read()
perms = [
    '<uses-permission android:name="android.permission.CAMERA" />',
    '<uses-permission android:name="android.permission.RECORD_AUDIO" />',
    '<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />',
    '<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28" />',
    '<uses-feature android:name="android.hardware.camera" android:required="false" />',
    '<uses-feature android:name="android.hardware.camera.front" android:required="false" />',
    '<uses-feature android:name="android.hardware.microphone" android:required="false" />',
]
add = "".join("\n    " + x for x in perms if x not in t)
anchor = "</manifest>"
assert anchor in t
t = t.replace(anchor, add.lstrip("\n") and (add + "\n" + anchor), 1)
open(p, "w", encoding="utf-8").write(t)
print("Manifest diperbarui")
PY

echo "== Tombol fisik/Bluetooth (volume, headset, remote selfie) → aplikasi"
JAVA_DIR="android/app/src/main/java/com/wedding/guestbook"
mkdir -p "$JAVA_DIR"
cat > "$JAVA_DIR/MainActivity.java" <<'JAVA'
package com.wedding.guestbook;

import android.view.KeyEvent;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

  private static boolean isTriggerKey(int k) {
    return k == KeyEvent.KEYCODE_VOLUME_UP
        || k == KeyEvent.KEYCODE_VOLUME_DOWN
        || k == KeyEvent.KEYCODE_CAMERA
        || k == KeyEvent.KEYCODE_HEADSETHOOK
        || k == KeyEvent.KEYCODE_MEDIA_PLAY
        || k == KeyEvent.KEYCODE_MEDIA_PAUSE
        || k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        || k == KeyEvent.KEYCODE_MEDIA_NEXT
        || k == KeyEvent.KEYCODE_MEDIA_PREVIOUS;
  }

  @Override
  public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (isTriggerKey(keyCode)) {
      if (event.getRepeatCount() == 0 && getBridge() != null && getBridge().getWebView() != null) {
        getBridge().getWebView().evaluateJavascript(
            "window.dispatchEvent(new CustomEvent('guestbook:hwkey'))", null);
      }
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  @Override
  public boolean onKeyUp(int keyCode, KeyEvent event) {
    if (isTriggerKey(keyCode)) return true;
    return super.onKeyUp(keyCode, event);
  }
}
JAVA

echo "== Mengganti ikon aplikasi"
for d in android/app/src/main/res/mipmap-*dpi; do
  cp icons/icon-512.png "$d/ic_launcher.png"
  cp icons/icon-512.png "$d/ic_launcher_round.png"
  cp icons/icon-512.png "$d/ic_launcher_foreground.png" 2>/dev/null || true
done
rm -rf android/app/src/main/res/mipmap-anydpi-v26

if [ -n "${VERSION_CODE:-}" ]; then
  sed -i "s/versionCode [0-9]\+/versionCode ${VERSION_CODE}/" android/app/build.gradle
fi
echo "== Selesai. Jalankan: cd android && ./gradlew assembleDebug"
