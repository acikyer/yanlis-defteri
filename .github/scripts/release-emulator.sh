#!/usr/bin/env bash
# Yayın APK'sı debuggable değildir: durum yalnız ekrandan okunur ve yazılır.
set -euo pipefail

old_apk=$1
new_apk=$2
out=$3
app=com.yanlisdefteri.app
mkdir -p "$out"

fail() {
  echo "::error::$1" >&2
  adb exec-out screencap -p > "$out/screen.png" || true
  adb logcat -d > "$out/logcat-fail.txt" || true
  exit 1
}

# Yazısı ya da erişilebilirlik adı verilen düzenli ifadeye tümüyle uyan ilk öğe: "x y yazı".
find_node() {
  adb shell rm -f /sdcard/ui.xml
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || return 2
  adb exec-out cat /sdcard/ui.xml > "$out/ui.xml" || return 2
  python3 -I - "$out/ui.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as tree
try:
    screen = tree.parse(sys.argv[1])
except tree.ParseError:
    sys.exit(2)
for node in screen.iter("node"):
    for label in (node.get("text"), node.get("content-desc")):
        if label and re.fullmatch(sys.argv[2], label):
            left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
            print((left + right) // 2, (top + bottom) // 2, label)
            sys.exit(0)
sys.exit(1)
PY
}

# Bulunana kadar bekler; "scroll" verilirse her denemede sayfayı kaydırır. Üçüncü değer deneme sayısıdır.
wait_node() {
  local found
  for _ in $(seq 1 "${3:-30}"); do
    if found=$(find_node "$1"); then
      echo "$found"
      return 0
    fi
    if [ "${2:-}" = scroll ]; then adb shell input swipe 540 1800 540 900 300; else sleep 1; fi
  done
  return 1
}

# "Yok" demek için ekran okunabilmiş olmalı: find_node 1 yok, 2 döküm alınamadı.
require_absent() {
  local status
  for _ in $(seq 1 10); do
    status=0
    find_node "$1" > /dev/null || status=$?
    case $status in
      0) fail "$2" ;;
      1) return 0 ;;
    esac
    sleep 1
  done
  fail "Ekran okunamadı: $1"
}

tap() {
  local found x y
  found=$(wait_node "$1" "${2:-}") || fail "Ekranda bulunamadı: $1"
  read -r x y _ <<< "$found"
  adb shell input tap "$x" "$y"
  sleep 1
}

goal_row() {
  local found
  found=$(wait_node 'Günde [0-9]+ soru, bildirim .+' scroll) || fail "Tekrar hedefi satırı görünmedi"
  cut -d' ' -f3- <<< "$found"
}

# Uydurma soru sayfası telefonun galerisine konur.
push_photo() {
  local source=${1:-$(dirname "$0")/akis31-soru.jpg}
  local name
  name=$(basename "$source")
  adb push "$source" "/sdcard/Pictures/$name"
  # Tarama çağrısı düşse de dosya kendiliğinden dizine girebilir; sonuç aşağıda sorgulanır.
  adb shell content call --uri content://media --method scan_file --arg "/storage/emulated/0/Pictures/$name" ||
    echo "Tarama çağrısı başarısız"
  local rows
  for _ in $(seq 1 30); do
    rows=$(adb shell content query --uri content://media/external/images/media --projection _display_name)
    if grep -qF "$name" <<< "$rows"; then return 0; fi
    sleep 1
  done
  fail "Deneme fotoğrafı galeriye eklenmedi: $name"
}

# Yapay zekâ ayarlı değilken soru Sonuçlar'da taslak olur ve elle kaydedilir.
add_question() {
  push_photo
  tap 'Soru ekle'
  tap 'Fotoğraf 1'
  tap '1 fotoğrafı işle'
  wait_node 'Sonuçları gör' '' 120 > /dev/null || fail "Fotoğraf işlenmedi"
  tap 'Sonuçları gör'
  tap '1 soruyu deftere kaydet'
  wait_node '1 soru' > /dev/null || fail "Soru deftere kaydedilmedi"
}

# "Soru görseli" adı yalnız görsel dosyadan çözülüp çizilince vardır.
require_question() {
  tap 'Defter'
  wait_node '1 soru' > /dev/null || fail "Defterde 1 soru yok"
  wait_node 'Soru görseli' > /dev/null || fail "Sorunun görseli gösterilmiyor"
}

start_app() {
  adb shell am force-stop "$app"
  adb shell am start -W -n "$app/.MainActivity" > "$out/start.txt"
  grep -q '^Status: ok' "$out/start.txt" || fail "Uygulama açılmadı"
}

require_version() {
  local info
  info=$(adb shell dumpsys package "$app")
  grep -qE "versionCode=$1( |$)" <<< "$info" || fail "Kurulu sürüm $1 değil"
  if grep -qE 'flags=\[.* DEBUGGABLE ' <<< "$info"; then fail "Kurulan APK yayın sürümü değil (debuggable)"; fi
}

require_alive() {
  local first second
  first=$(adb shell pidof "$app") || fail "Uygulama süreci yok"
  sleep 5
  second=$(adb shell pidof "$app") || fail "Uygulama süreci öldü"
  [ "$first" = "$second" ] || fail "Uygulama süreci yeniden başladı"
}

# Sistem hata penceresi gizlenir; çökme ve donma monkey çıktısından ve logcat'ten yakalanır.
adb shell settings put global hide_error_dialogs 1
adb shell am force-stop com.google.android.apps.nexuslauncher || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb logcat -G 16M
adb logcat -c

echo "AKIS-31: sürüm 1 kurulur, bir soru eklenir ve günlük hedef ekrandan değiştirilir."
adb install "$old_apk"
require_version 1
# İzin penceresi "Kaydet" akışını bölmesin.
adb shell pm grant "$app" android.permission.POST_NOTIFICATIONS
adb shell pm grant "$app" android.permission.READ_MEDIA_IMAGES
start_app
add_question
start_app
require_question
start_app
tap 'Ayarlar'
tap 'Tekrar hedefi' scroll
wait_node '10 soru' > /dev/null || fail "Başlangıç hedefi 10 değil"
tap 'Artır'
tap 'Artır'
tap 'Artır'
tap 'Kaydet'
# Kaydetmenin bittiği, ekran yeniden açılınca okunan değerden anlaşılır.
sleep 3
start_app
tap 'Ayarlar'
before=$(goal_row)
case "$before" in 'Günde 13 soru,'*) ;; *) fail "Hedef kaydedilmedi: $before" ;; esac

echo "Sürüm 2 üstüne kurulur."
adb install -r "$new_apk"
require_version 2
start_app
require_alive
require_question
start_app
tap 'Ayarlar'
after=$(goal_row)
[ "$after" = "$before" ] || fail "Ayar korunmadı: '$before' -> '$after'"
adb logcat -d > "$out/logcat-upgrade.txt"
if grep -qE "ANR in $app|Process: $app" "$out/logcat-upgrade.txt"; then fail "Güncelleme sırasında çökme ya da donma"; fi

# shellcheck source=release-resume.sh
. "$(dirname "$0")/release-resume.sh"

echo "AKIS-33: yayın APK'sında 5000 rastgele dokunuş."
adb logcat -c
status=0
adb shell monkey -p "$app" --pct-syskeys 0 --throttle 100 -s 42 -v 5000 > "$out/monkey.txt" 2>&1 || status=$?
adb logcat -d > "$out/logcat.txt"
tail -20 "$out/monkey.txt"
[ "$status" -eq 0 ] || fail "monkey $status koduyla bitti"
grep -q "Events injected: 5000" "$out/monkey.txt" || fail "5000 olay gönderilmedi"
if grep -qE "// (CRASH|NOT RESPONDING): $app" "$out/monkey.txt"; then fail "monkey çökme ya da donma bildirdi"; fi
if grep -qE "ANR in $app|Process: $app" "$out/logcat.txt"; then fail "logcat'te çökme ya da donma var"; fi
