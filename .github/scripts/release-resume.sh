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

# Sıra ekranındaki biten fotoğraf sayısı.
queue_done() {
  python3 -I - "$out/ui.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as tree
previous = ""
for node in tree.parse(sys.argv[1]).iter("node"):
    for label in (node.get("text"), node.get("content-desc")):
        if not label:
            continue
        found = re.search(r"(?:(\d+)\D*)?/ %s bitti" % sys.argv[2], label)
        if found:
            done = found.group(1) or previous
            if done.isdigit():
                print(done)
                sys.exit(0)
        previous = label
sys.exit(1)
PY
}

# $1 fotoğraflık partide en az $2 tanesi beklemiyorsa öldürmenin kanıt değeri yoktur.
require_unfinished() {
  wait_node 'Fotoğraflar işleniyor' > /dev/null || fail "İş kesilemeden bitti ya da sıra ekranı açılmadı"
  done_before=$(queue_done "$1") || fail "Sıra ekranında '/ $1 bitti' okunamadı"
  [ "$done_before" -le $(($1 - $2)) ] || fail "İş neredeyse bitti ($done_before/$1); kesinti kanıtlanamaz"
  echo "Kesintiden önce biten: $done_before/$1"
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
  if find_node '[0-9]+ fotoğraf işleniyor' > /dev/null; then fail "$1 soru hazırken sıra hâlâ sürüyor"; fi
  tap "$1 soru hazır"
  wait_node "$1 soruyu deftere kaydet" > /dev/null || fail "Sonuçlar'da tam $1 soru yok"
  if find_node '.*(iki kez eklendi|zaten var|zaten eklenmiş).*' > /dev/null; then fail "Çift soru uyarısı var"; fi
  tap "$1 soruyu deftere kaydet"
  total=$((total + $1))
  wait_node "$total soru" > /dev/null || fail "Kayıttan sonra defterde $total soru yok"
  start_app
  tap 'Defter'
  wait_node "$total soru" > /dev/null || fail "Yeniden açılışta defterde $total soru yok"
}

echo "AKIS-05: iş sürerken zorla durdurulur."
adb logcat -c
submit_batch 6
require_unfinished 6 2
adb shell am force-stop "$app"
if adb shell pidof "$app"; then fail "Uygulama durdurulamadı"; fi
open_app
finish_batch 6
require_no_crash force-stop

echo "AKIS-05: iş sürerken süreç sistem gibi öldürülür."
# 'am kill' ön plan hizmeti olan süreci öldürmez; bu yüzden süreç doğrudan SIGKILL alır.
submit_batch 6
require_unfinished 6 2
adb shell input keyevent KEYCODE_HOME
pid=$(adb shell pidof "$app") || fail "Öldürülecek süreç yok"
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
  read -r h m s <<< "$(adb shell date '+%H %M %S')"
  echo $(((18 * 3600 - (10#$h * 3600 + 10#$m * 60 + 10#$s) + 86400) % 86400))
}

reminder_scheduled() {
  local expected
  expected=$(seconds_to_reminder)
  adb shell dumpsys jobscheduler "$app" > "$out/jobs.txt"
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
require_unfinished 8 4
adb reboot
adb wait-for-device
booted=
for _ in $(seq 1 180); do
  if [ "$(adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ]; then
    booted=1
    break
  fi
  sleep 2
done
[ -n "$booted" ] || fail "Telefon yeniden açılmadı"
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
unlocked=
for _ in $(seq 1 60); do
  if adb shell dumpsys user | grep -q RUNNING_UNLOCKED; then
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
adb logcat -G 16M
open_app
finish_batch 8
