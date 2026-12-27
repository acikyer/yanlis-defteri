# shellcheck shell=bash
# AKIS-05 ve AKIS-30: release-emulator.sh bunu kaynak olarak okur; yardımcılar ve değişkenler oradandır.
set -euo pipefail

photos=$out/photos
mkdir -p "$photos"
python3 -I "$(dirname "$0")/synthetic-questions.py" "$photos" 20
next_photo=1
total=1

# $1 adet yeni sayfayı galeriden sıraya verir; iş hemen sürdüğü için son dokunuştan sonra beklenmez.
submit_batch() {
  local i found x y
  for i in $(seq "$next_photo" $((next_photo + $1 - 1))); do
    push_photo "$photos/soru-$(printf '%02d' "$i").png"
  done
  next_photo=$((next_photo + $1))
  start_app
  tap 'Soru ekle'
  for i in $(seq 1 "$1"); do tap "Fotoğraf $i" scroll; done
  found=$(wait_node "$1 fotoğrafı işle") || fail "$1 fotoğraf seçilemedi"
  read -r x y _ <<< "$found"
  adb shell input tap "$x" "$y"
}

# Yayın APK'sı debuggable değildir; veritabanı userdebug imajın 'su'suyla kopyalanır.
pull_db() {
  local names name dir=$out/db source=/data/data/$app/databases
  rm -rf "$dir"
  mkdir -p "$dir"
  names=$(adb shell su 0 ls "$source") || fail "Veritabanı klasörü okunamadı"
  names=$(tr -d '\r' <<< "$names")
  for name in notebook.db notebook.db-wal notebook.db-shm; do
    if grep -qx "$name" <<< "$names"; then
      adb exec-out su 0 cat "$source/$name" > "$dir/$name" || fail "$name kopyalanamadı"
    fi
  done
  [ -s "$dir/notebook.db" ] || fail "Veritabanı kopyalanamadı"
}

# Süreç ölü ya da dondurulmuşken: $1 fotoğraflık son parti eksiksiz alınmış ve henüz bitmemiş olmalı.
require_unfinished() {
  pull_db
  python3 -I - "$out/db/notebook.db" "$1" $((total + $1)) <<'PY' || fail "Kesintinin bitmemiş işe denk geldiği kanıtlanamadı"
import sqlite3, sys
db = sqlite3.connect(sys.argv[1])
size, expected = int(sys.argv[2]), int(sys.argv[3])
photos = db.execute("SELECT COUNT(*) FROM photos").fetchone()[0]
states = [row[0] for row in db.execute(
    "SELECT state FROM photos WHERE batchId = (SELECT batchId FROM photos ORDER BY position DESC LIMIT 1)")]
unfinished = sum(state in ("QUEUED", "PROCESSING") for state in states)
print(f"Kesinti anında: {photos}/{expected} fotoğraf, son partide {unfinished}/{len(states)} bitmemiş {states}")
sys.exit(0 if photos == expected and len(states) == size and unfinished >= 1 else 1)
PY
}

# Defterde eksik ya da çift kayıt olmamalı: her fotoğraftan tam bir kayıtlı soru.
require_exact_records() {
  adb shell am force-stop "$app"
  pull_db
  python3 -I - "$out/db/notebook.db" "$total" <<'PY' || fail "Veritabanında tam $total fotoğraf ve soru yok"
import sqlite3, sys
db = sqlite3.connect(sys.argv[1])
expected = int(sys.argv[2])
photos = db.execute("SELECT COUNT(*), COALESCE(SUM(state = 'DONE'), 0) FROM photos").fetchone()
questions = db.execute(
    "SELECT COUNT(*), COUNT(DISTINCT photoId), COALESCE(SUM(status = 'SAVED'), 0) FROM questions").fetchone()
print(f"Fotoğraf (toplam, biten): {photos}; soru (toplam, ayrı fotoğraf, kayıtlı): {questions}; beklenen {expected}")
sys.exit(0 if photos == (expected,) * 2 and questions == (expected,) * 3 else 1)
PY
}

# Süreç dondurulur: okunan veritabanı ile ardından gelen kesinti arasında iş ilerleyemez.
freeze_app() {
  local status
  pid=$(adb shell pidof "$app") || fail "Dondurulacak süreç yok"
  adb shell su 0 kill -STOP "$pid" || fail "Süreç dondurulamadı"
  status=$(adb shell su 0 cat "/proc/$pid/status") || fail "Süreç durumu okunamadı"
  grep -qE '^State:[[:space:]]+T' <<< "$status" || fail "Süreç $pid dondurulmadı"
}

boot_id() {
  adb shell cat /proc/sys/kernel/random/boot_id 2> /dev/null | tr -d '\r'
}

# Zorla durdurmadan ana ekranı açar.
open_app() {
  adb shell am start -W -f 0x10008000 -n "$app/.MainActivity" > "$out/start.txt"
  grep -q '^Status: ok' "$out/start.txt" || fail "Uygulama açılmadı"
}

require_no_crash() {
  adb logcat -d > "$out/logcat-$1.txt"
  if grep -qE "ANR in $app|Process: $app" "$out/logcat-$1.txt"; then fail "$1: çökme ya da donma"; fi
}

# Tam $1 taslak beklenir: eksikse süre dolar, fazlaysa yazı hiç eşleşmez.
finish_batch() {
  wait_node "$1 soru hazır" '' 180 > /dev/null || fail "Tam $1 soru hazır olmadı (eksik, fazla ya da takılan iş)"
  require_absent '[0-9]+ fotoğraf işleniyor' "$1 soru hazırken sıra hâlâ sürüyor"
  tap "$1 soru hazır"
  wait_node "$1 soruyu deftere kaydet" > /dev/null || fail "Sonuçlar'da tam $1 soru yok"
  require_absent '.*(iki kez eklendi|zaten var|zaten eklenmiş).*' "Çift soru uyarısı var"
  tap "$1 soruyu deftere kaydet"
  total=$((total + $1))
  wait_node "$total soru" > /dev/null || fail "Kayıttan sonra defterde $total soru yok"
  start_app
  tap 'Defter'
  wait_node "$total soru" > /dev/null || fail "Yeniden açılışta defterde $total soru yok"
  require_exact_records
}

# İş kesilmeden önce sıraya alınmış olmalı.
wait_queue() {
  wait_node 'Fotoğraflar işleniyor' > /dev/null || fail "İş kesilemeden bitti ya da sıra ekranı açılmadı"
}

echo "AKIS-05: iş sürerken zorla durdurulur."
adb logcat -c
submit_batch 6
wait_queue
adb shell am force-stop "$app"
if adb shell pidof "$app"; then fail "Uygulama durdurulamadı"; fi
require_unfinished 6
open_app
finish_batch 6
require_no_crash force-stop

echo "AKIS-05: iş sürerken süreç sistem gibi öldürülür."
# 'am kill' ön plan hizmeti olan süreci öldürmez; bu yüzden süreç doğrudan SIGKILL alır.
submit_batch 6
wait_queue
adb shell input keyevent KEYCODE_HOME
freeze_app
require_unfinished 6
adb shell su 0 kill -9 "$pid" || fail "Süreç öldürülemedi"
sleep 1
now_pid=$(adb shell pidof "$app" || true)
[ "$now_pid" != "$pid" ] || fail "Süreç $pid hâlâ yaşıyor"
open_app
finish_batch 6
require_no_crash kill

# Günlük bildirim işi: gecikmesi cihazın bir sonraki 18.00'ine denk gelen JobScheduler işi.
seconds_to_reminder() {
  local h m s
  # adb bağımsız değişkenleri boşlukla birleştirir; biçimde boşluk olursa tarih bölünür.
  IFS=: read -r h m s <<< "$(adb shell date +%H:%M:%S | tr -d '\r')"
  echo $(((18 * 3600 - (10#$h * 3600 + 10#$m * 60 + 10#$s) + 86400) % 86400))
}

reminder_scheduled() {
  local expected
  expected=$(seconds_to_reminder)
  adb shell dumpsys jobscheduler "$app" > "$out/jobs.txt" || fail "JobScheduler dökümü alınamadı"
  python3 -I - "$out/jobs.txt" "$app" "$expected" <<'PY'
import re, sys
text, app, expected = open(sys.argv[1], errors="replace").read(), sys.argv[2], int(sys.argv[3])
units = {"d": 86400, "h": 3600, "m": 60, "s": 1, "ms": 0.001}
for block in re.split(r"(?m)^(?=\s*JOB )", text):
    header = block.lstrip().split("\n", 1)[0]
    latency = re.search(r"Minimum latency: \+(\S+)", block)
    if not (header.startswith("JOB ") and app + "/" in header and latency):
        continue
    seconds = sum(int(n) * units[u] for n, u in re.findall(r"(\d+)(ms|d|h|m|s)", latency.group(1)))
    # Gecikme kurulduğu anda ölçülür; kontrol en çok on dakika sonradır.
    if -30 <= seconds - expected <= 600:
        sys.exit(0)
sys.exit(1)
PY
}

wait_reminder() {
  for _ in $(seq 1 "$1"); do
    if reminder_scheduled; then return 0; fi
    sleep 2
  done
  return 1
}

toggle_reminder() {
  start_app
  tap 'Ayarlar'
  tap 'Tekrar hedefi' scroll
  tap 'Günlük bildirim' scroll
  tap 'Kaydet'
  sleep 3
}

echo "AKIS-30: günlük bildirim ekrandan kapatılıp açılır, sonra iş sürerken telefon yeniden başlatılır."
# 18.00 çok yakınsa iş sınama sırasında koşar; saat dilimi kaydırılır.
if [ "$(seconds_to_reminder)" -lt 1800 ]; then
  adb shell cmd alarm set-timezone Etc/GMT-3
  [ "$(seconds_to_reminder)" -ge 1800 ] || adb shell cmd alarm set-timezone Etc/GMT+3
fi
toggle_reminder
for _ in $(seq 1 15); do
  reminder_scheduled || break
  sleep 2
done
if reminder_scheduled; then fail "Bildirim kapatılınca işi kalkmadı; bildirim işi ayırt edilemiyor"; fi
toggle_reminder
wait_reminder 15 || fail "Bildirim açılınca işi kurulmadı"

submit_batch 8
wait_queue
freeze_app
require_no_crash before-reboot
require_unfinished 8
old_boot=$(boot_id) || fail "Açılış kimliği okunamadı"
[ -n "$old_boot" ] || fail "Açılış kimliği boş"
adb reboot
booted=
for _ in $(seq 1 180); do
  adb wait-for-device
  # Kapanmakta olan eski açılış da boot_completed=1 der; yalnız yeni kimlik sayılır.
  new_boot=$(boot_id) || new_boot=
  if [ -n "$new_boot" ] && [ "$new_boot" != "$old_boot" ] &&
    [ "$(adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ]; then
    booted=1
    break
  fi
  sleep 2
done
[ -n "$booted" ] || fail "Telefon yeniden açılmadı"
adb logcat -G 16M
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
unlocked=
for _ in $(seq 1 60); do
  users=$(adb shell dumpsys user) || users=
  if grep -q RUNNING_UNLOCKED <<< "$users"; then
    unlocked=1
    break
  fi
  sleep 2
done
[ -n "$unlocked" ] || fail "Kullanıcı kilidi açılmadı"

# Uygulama açılmadan: bildirim işi yeniden kurulmalı ve parti bitip sonuç bildirimi gelmeli.
wait_reminder 120 || fail "Yeniden başlatmadan sonra günlük bildirim kurulmadı"
finished=
for _ in $(seq 1 150); do
  adb shell dumpsys notification --noredact > "$out/notifications.txt"
  if grep -qE "android\.title=.*\(8 soru hazır\)" "$out/notifications.txt"; then
    finished=1
    break
  fi
  sleep 2
done
[ -n "$finished" ] || fail "Uygulama açılmadan bekleyen iş bitmedi (8 soru hazır bildirimi yok)"
activities=$(adb shell dumpsys activity activities)
if grep -qE "ResumedActivity.*$app/" <<< "$activities"; then fail "Uygulama ekranı açılmış; kanıt geçersiz"; fi
require_no_crash reboot

# Açılış ayarları yeniden başlatmada sıfırlanabilir.
adb shell am force-stop com.google.android.apps.nexuslauncher || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
open_app
finish_batch 8
require_no_crash after-reboot
