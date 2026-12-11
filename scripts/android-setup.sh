#!/usr/bin/env bash
# Dijalankan setelah `npx cap add android`: izin kamera/mikrofon + ikon aplikasi.
set -euo pipefail
M=android/app/src/main/AndroidManifest.xml

# 1) Izin (cegah duplikasi bila dijalankan ulang)
if ! grep -q "android.permission.CAMERA" "$M"; then
  sed -i '/<application/i \
    <uses-permission android:name="android.permission.CAMERA" />\
    <uses-permission android:name="android.permission.RECORD_AUDIO" />\
    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />\
    <uses-feature android:name="android.hardware.camera" android:required="false" />\
    <uses-feature android:name="android.hardware.camera.front" android:required="false" />\
    <uses-feature android:name="android.hardware.microphone" android:required="false" />' "$M"
fi

# 2) Ikon dari icons/icon-512.png (ImageMagick tersedia di runner ubuntu)
RES=android/app/src/main/res
rm -rf "$RES/mipmap-anydpi-v26"
for pair in mdpi:48 hdpi:72 xhdpi:96 xxhdpi:144 xxxhdpi:192; do
  d="${pair%%:*}"; s="${pair##*:}"
  mkdir -p "$RES/mipmap-$d"
  convert icons/icon-512.png -resize ${s}x${s} "$RES/mipmap-$d/ic_launcher.png"
  cp "$RES/mipmap-$d/ic_launcher.png" "$RES/mipmap-$d/ic_launcher_round.png"
  cp "$RES/mipmap-$d/ic_launcher.png" "$RES/mipmap-$d/ic_launcher_foreground.png"
done
echo "Manifest & ikon siap"
