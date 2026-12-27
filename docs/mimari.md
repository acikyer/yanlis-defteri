# Mimari

Yanlış Defteri, 8. sınıf (LGS) yanlış sorularının fotoğrafını düzelten, etiketleyen ve A4 PDF olarak bastıran bir Android uygulamasıdır. Sunucusu yoktur; bütün kayıtlar telefonda durur.

## Modüller

| Modül | Tür | Görev | Bağımlılık |
|---|---|---|---|
| `core` | saf Kotlin/JVM | modeller, konu listesi, tekrar takvimi, istatistik, A4 yerleşimi, yapay zekâ protokolü ve istemcisi | yok |
| `imaging` | saf Kotlin/JVM | OpenCV ile görüntü ölçme, düzleştirme, temizleme | `core` |
| `data` | Android kitaplığı | Room, ayarlar, dosya deposu, yedek | `core` |
| `app` | Android uygulaması | Compose ekranları, kamera, iş sırası, PDF, bildirim, widget | hepsi |

- `imaging` masaüstü JVM'inde `org.openpnp:opencv` ile test edilir, telefonda `org.opencv:opencv` 4.x çalışır. Yalnız iki sürümde de bulunan `org.opencv.core/imgproc/photo/calib3d/features2d` API'si kullanılır.
- Bağımlılıklar elle kurulan `AppContainer` ile verilir; DI kitaplığı yoktur.
- Durum: Room `Flow` -> `ViewModel` `StateFlow` -> Compose. Compose fonksiyonları veri alıp olay döner.
- Paket kökü `com.yanlisdefteri`; uygulama kimliği `com.yanlisdefteri.app`.

## Ana akış

1. Kamera, galeri, PDF sayfası veya "Paylaş" ile gelen her görsel `ImportService` üzerinden uygulama klasörüne kopyalanır ve `photos` tablosuna `QUEUED` yazılır.
2. `ProcessingWorker` (WorkManager, tekil iş, ön plan bildirimi) sıradaki fotoğrafı alır. İş yarıda kesilirse `PROCESSING` kalan kayıt yeniden sıraya döner; üç denemede işlenemeyen fotoğraf `FAILED` olur.
3. Fotoğraf ölçülür, yönü bulunur. Yapay zekâ bağlıysa küçültülmüş kopya gönderilir; soru kutuları, etiketler ve düzeltme komutları döner.
4. `CommandValidator` komutları sınırlar. Araç, komutları tam çözünürlükteki fotoğrafa uygular. Sonuç için en çok bir kontrol turu yapılır.
5. Her soru için `questions` kaydı oluşur (`DRAFT`). Bağlantı yoksa standart düzeltme uygulanır, kayıt doğrudan deftere geçer ve etiket `PENDING` kalır; bağlantı gelince `LabelWorker` doldurur. Yanıt geldiği hâlde soruyla eşleşme yoksa kayıt `DRAFT` kalır ve etiketi `LabelWorker` doldurur. Kayıttan sonra defterdeki benzer soru işaretlenir. Bunun için her sorunun görsel özeti `question_features` tablosunda ayrı durur (soru silinince silinir, yedeğe Base64 metin olarak girer).
6. Kullanıcı sonuçları görür, düzeltir, deftere kaydeder (`SAVED`).

## Durumlar

- Fotoğraf: `QUEUED -> PROCESSING -> DONE | RETAKE | FAILED`. `RETAKE` nedeni kayıtta durur; "Yine de kaydet" fotoğrafı zorla işler, soru `lowQuality` olur.
- Soru: `DRAFT -> SAVED`. Etiket: `PENDING | DONE | OFF | FAILED`.
- Tekrar: aralıklar 1, 3, 7, 14, 30 gün. Çözülünce bir üst aralık, çözülemeyince 1 gün. Üst üste 3 çözümde "öğrenildi" sayılır; öğrenilen soru 14. ve 30. gün kontrolleri için gelmeye devam eder, çözülemezse öğrenildi durumu kalkar.

## Gizlilik

- API adresi, anahtar ve model yalnız ayarlardan girilir; kodda varsayılan adres yoktur. Anahtar Android Keystore ile şifrelenir, yedeğe ve kayıt günlüğüne girmez.
- Test görselleri kodla üretilir; gerçek kitap sayfası depoya konmaz.

## Testler

- `core` ve `imaging`: JVM birim testleri.
- `data`: Robolectric testleri.
- `app`: ekran testleri `app/src/sharedTest` altındadır; aynı test hem Robolectric'te hem GitHub'daki sanal Android'de koşar. İşlem hattının akış testleri `app/src/test` altındadır; gerçek OpenCV ve WorkManager ile uçtan uca testi, kamera, izin, bildirim ve güncelleme testleri yalnız `androidTest` altındadır.
- Yapay zekâ testlerde `MockWebServer` ile taklit edilir.
