#!/usr/bin/env bash
# Menyalin berkas aplikasi web ke folder www/ (yang dibungkus menjadi APK).
set -euo pipefail
rm -rf www && mkdir -p www
cp index.html admin.html style.css luxury.css admin.css pwa.css \
   db.js app.js fx.js admin.js pwa.js sw.js manifest.webmanifest www/
cp -r fonts icons www/
# Folder assets/ (mis. intro.mp4) ikut dibawa bila ada
[ -d assets ] && cp -r assets www/ || true
echo "www/ siap:"; ls -1 www
