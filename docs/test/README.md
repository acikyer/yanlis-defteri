# Uçtan uca test altyapısı

Amaç: hiçbir şey yapmayan düğme kalmaması. `dugme-listesi.md` ekrandaki her dokunulabilir öğeyi, `akislar.md` uçtan uca akışları sayar. Her satırın `Kod` değeri en az bir testte geçmelidir. Sanal telefonun deneyemediği maddeler `gercek-telefon-listesi.md` içindedir ve elle yapılır.

## Nerede ne var

| Yer | İçerik | Nerede koşar |
|---|---|---|
| `app/src/sharedTest/.../testing` | `Covers`, liste okuyucu, `ScreenAuditor`, `DeadButtonProbe`, `FakeAiServer`, `SampleImages`, `SampleNotebook`, `QrDecoder` | JVM (Robolectric) ve telefon |
| `app/src/androidTest/.../testing` | `PdfInspector`, `SamplePdf`, `SampleFiles`, sistem yardımcıları (`system/`) | yalnız telefon |
| `app/src/test/.../catalog` | kapsam denetimi (`CatalogTest`) | yalnız JVM |

Ekran testi mümkünse `sharedTest` altına yazılır; böylece emülatörsüz de koşar.

## Ekran testi bağlamak

```kotlin
@Test
@Covers("AYR-01")
fun backReturnsToHome() {
    // Düğmeye bas ve listedeki "Beklenen sonuç"u doğrula.
}
```

Yalnız `@Ignore` olmayan `@Test` işlevlerindeki (ve böyle test içeren sınıflardaki) kodlar sayılır.

`@Covers` yalnız test o satırın beklenen sonucunu gerçekten doğruluyorsa yazılır. Kodlar düz yazı verilir (sabit ya da değişken okunmaz). Listede olmayan kod testi düşürür.

## ScreenAuditor: listede olmayan, adsız, küçük, ekran dışı öğe

```kotlin
ScreenAuditor(
    compose,
    sections = listOf("Ana ekran", "Ortak alt menü"),
    expected = listOf("GEZ-01", "GEZ-05"),
    values = mapOf("konu" to topicNames),
).audit()
```

- Bölüm adları `dugme-listesi.md` başlıklarıdır.
- `expected`, o durumda görülmesi şart olan kodlardır; boş ya da hâlâ yüklenen ekran böylece geçemez.
- `values`, yer tutucuların alabileceği değerlerdir. Bölümdeki `{n}` dışındaki her yer tutucuya değer verilmeden denetim başlamaz. Ders için `Subject.entries` içindeki `displayName` ve `shortName` kullanılır. `{n}` kendiliğinden sayıdır.
- Öğenin bütün adı (birden çok yazı varsa virgülle birleşik hali) listeyle eşleşmelidir. Başlık ve alt yazı taşıyan satırlarda tek parçayla eşleşme, kod kod `fragmentCodes = setOf("...")` ile açılır.
- Kaydırılan ve tembel listeler, iç içe olanlar ve sonraki sayfalardakiler dahil sonuna kadar gezilir.
- Dönen `unseen`, ekranın o durumunda görünmeyen satırlardır; beklenen satırlar testte ayrıca doğrulanır.
- Dokunma alanı 48dp ölçülür: tıklanabilirde yerleşimde ayrılan yer ile dokunuş sınırının küçüğü, sürgü ve yazı alanında ayrılan yer.
- Onay penceresinin düğmeleri listede yoksa pencere açıkken denetim düşer.

## DeadButtonProbe: basınca hiçbir şey yapmayan düğme

```kotlin
val reset = compose.setResettableContent { SettingsScreen(state, onEvent) }
DeadButtonProbe(compose, open = reset, allowed = mapOf("Ana ekran" to "Açık sekmeye yeniden basmak bir şey değiştirmez")).probe()
```

- `open` ekranı her seferinde ilk haline döndürür. Etkinlik testinde ekrana yeniden gitmek de olur.
- Basmadan önce ekran aynı süre boyunca dokunulmadan izlenir. Kendiliğinden değişen öğeler (geri sayım, ilerleme) tepki sayılmaz; dokunmadan öğe eklenip siliniyorsa "ekran durağan değil" hatası verilir, `open` ekranı yüklenmiş halde bırakmalıdır.
- Basılacak düğmesi olmayan ekran hatadır; bilerek boş ekran için `allowEmpty = true`.
- Tepki görülünce ekran yeniden açılıp en az aynı süre dokunmadan izlenir; aynı değişiklik yine oluyorsa basış baştan denenir ve pencerenin tamamındaki değişiklikler toplanır. Hepsi dokunmadan da oluyorsa düğme sessiz sayılır.
- Yeniden açılan ekran, basılan koşudaki açılıştan farklıysa "ekran durağan değil" hatası verilir (örneğin ilk açılışta geç gelip sonra hazır duran veri). `open` her seferinde aynı ekranı vermelidir; basışın kalıcı yazdığı veri de sıfırlanmalıdır.
- Dokunuş, içindeki ya da üstüne çizilen dokunulabilir öğelerin örtmediği bir noktaya yapılır; öyle nokta yoksa "üstü kapalı" hatası verilir. İki kenarı da 96dp'den büyük öğede (karartılmış arka plan, büyük kart) tepki gelmezse kenar ortaları da denenir; dokunulamayan bir yüzey ortayı kapatmış olabilir.
- Basış her zaman dokunuştur; ekran okuyucu eylemi (`OnClick`) çağrılmaz. Yalnız o eylemle çalışan düğme sessiz sayılır.
- Sürgüde değer öbür uca çekilir; hiçbir şey değişmiyorsa sürgü ölü sayılır.
- `allowed` kalıbındaki `{n}` dışındaki yer tutucular `values` ile verilir; hiçbir düğmeye uymayan kalıp testi düşürür.
- Değişiklik sayılanlar: görünen yazı, seçim, durum, odak, kaydırma, yerleşim, açılan pencere, gönderilen niyet, öndeki etkinlik ve uygulama, ayrıca genişlet, daralt ve kapat erişilebilirlik eylemlerinin eklenip kalkması (alt sayfa tutamağına ilk dokunuş yalnız bunları değiştirebilir).
- Yalnız renk ya da çizim değişiyorsa ekran okuyucu da bunu göremez: öğeye `selected` ya da `stateDescription` eklenir.
- `Toast`, pano ve titreşim görülmez; gerekirse nedeniyle `allowed` listesine yazılır.
- Etkin olmayan düğmeye basılmaz; pasif olma koşulu ayrı testte doğrulanır.
- Telefonda dış uygulama açan düğmeler için `IntentsRule` ve `IntentStubs.blockExternal()` kurulur.

Ekranların tamamını yoklayan `e2e/DeadButtonE2eTest` yalnız JVM'de koşar (`app/src/test`): her basışta ekran yeniden açılıp izlendiği için emülatörde çok uzun sürer. Telefonda tek küçük yoklama (`DeadButtonSmokeE2eTest`) kalır. Henüz olmayan ekran için verilen muafiyet, rotası gezinmeye kaydedilince testi düşürür.

Uzun listeli yoklayıcı testleri (`ProbeLongListTest`) de yalnız JVM'dedir: cihaza özgü bir şey doğrulamaz, onlarca basışla telefonda dakikalar sürer. Kısa bekleme süreli testler süreyi `reactionWindow()` ile alır (Robolectric 100 ms, telefon 1,5 sn).

## Ekran halleri (AKIS-29)

Denetim sınıfları `app/src/test/.../e2e/display` altında yatay (`Landscape*`), %200 yazı (`LargeText*`) ve koyu tema (`Dark*`) ile yeniden koşar.

| Bölümler (`dugme-listesi.md`) | Üç halde denetleyen taban sınıf | Girdi koruma testi |
|---|---|---|
| Ortak alt menü, Ana ekran (bozuk defter uyarısı dahil) | `HomeAudit`, `CorruptNoticeE2e` | girdi yok |
| Çekim, Fotoğraf seçme, PDF, Paylaşım | `CameraAudit`, `GalleryAudit`, `PdfAudit`, `SharedPhotosAudit` | `CaptureSurvival` (çekim sayacı ve gönderilemeyen çekim uyarısı dahil) |
| İşleniyor, İnternet yokken | `QueueAudit`, `OfflineQueueAudit` | girdi yok |
| Sonuçlar, Aynı soru | `ResultsAudit` | girdi yok |
| Düzeltme, Kırpma | `EditAudit`, `CropAudit` | `CorrectionSurvival` (dönüş, araç sürgüleri, kalem seçimi, çerçeveler) |
| Soru bilgisi, Ders ve konu, Kitap ve test | `InfoAudit` | `InputSurvival` (test ve soru no dahil) |
| Defter, Süzme, Arama, Toplu etiket, Öğretmene sor, seçim sayfası, tarih penceresi | `ScreenAuditE2e`, `OverlayAuditE2e`, `OverlayAudit` | `InputSurvival` (toplu etiketteki kitap ve test adı dahil) |
| A4, Kâğıt ayarları, Önizleme | `PaperAuditE2e` | `InputSurvival` |
| Kart modu ve arkası, deneme kurma, deneme, işaretleme (onaylar dahil) | `ReviewAuditE2e` | `InputSurvival` |
| Konu haritası, Yanlış konular, Kitaplar | `TopicsAuditE2e` | girdi yok |
| Ayarlar, karneler, yedek pencereleri | `SettingsScreensE2e`, `BackupDialogAudit` | `InputSurvival` (adres, model, yazılan anahtar) |
| Tekrar hedefi | `ReviewGoalE2e` (saat penceresinde yalnız düğmelerin görünmesi) | `InputSurvival` (açık saat penceresinde seçilen saat dahil) |
| Karekod okuma | `ScanE2eTest.audit*`, `ScanLandscapeTest` | girdi yok |
| Bildirim, Widget | uygulanmaz: görünümü ve döndürmeyi sistem ya da başlatıcı çizer | girdi yok |

Depolama izni düğmeleri (`ONI-08`, `ONI-09`) Android 9 kipinde `StoragePermissionDisplayTest` ile üç halde denetlenir.

Yazılan API anahtarı ekran yeniden kurulunca ViewModel'de durur. Kayıtlı anahtar ise bilerek alana geri yüklenmez.

## Sahte yapay zekâ

```kotlin
FakeAiServer().use { server ->
    server.enqueue(AiReply(AiMode.UNAUTHORIZED), AiReply(AiMode.OK))
    // Ayarlara server.baseUrl, FakeAiServer.KEY ve FakeAiServer.MODEL yazılır.
    server.enqueueCheck(AiReply(answer = FakeAiAnswer.buildCheck(ok = false)))
    // server.requests: yol, Authorization başlığı, model, görsel sayısı, istek türü.
}
```

Kipler: `OK`, `FENCED`, `MALFORMED`, `UNAUTHORIZED`, `RATE_LIMITED`, `SERVER_ERROR`, `DELAYED`, `DISCONNECT`, `OUT_OF_RANGE`. İç yanıtın alan adları yalnız `FakeAiAnswer` içindedir.

İstek türü yönergeden anlaşılır. Kontrol turu yalnız `enqueueCheck` sırasını ve `checkFallback` yedeğini tüketir; analiz, bağlantı denemesi ve model listesi `enqueue` sırasını ve `fallback` yedeğini kullanır. `answer` verilmezse türe uyan yanıt döner (analiz, kontrol ya da bağlantı denemesi için "Kırmızı"). Düz HTTP yalnız debug sürümünde ve yalnız `127.0.0.1`/`localhost` için açıktır.

## Örnek veri

- `SampleImages.write(SamplePage.BLURRED, file)`: uydurma sorulardan 3000×4000 JPEG (tek soru, üç soru, eğik, gölgeli, bulanık, sağı kesik, el kapatmış, birebir kopya, EXIF ile yan).
- `SampleFiles(context)`: görsel ve 3 sayfalık PDF'i MediaStore'a yazar, paylaşım niyeti kurar (Android 10+).
- `SampleNotebook()`: sabit saatle 48 soruluk defter; veritabanını bununla doldur.
- `SeededApp`: bu defteri (`@Seeded(Seed.EMPTY/SMALL/FULL)`) etkinlik açılmadan uygulamanın gerçek veri katmanına yazar; `e2e/AppE2eTest` gerçek `MainActivity` ile kullanır.
- `PdfInspector`: sayfa sayısı, punto boyutu (A4 595×842), sayfa görseli ve karekodlar.

## Sistem yardımcıları (telefon)

`PermissionDialog`, `ShareSheet`, `NotificationShade`, `IntentStubs` ve `DeviceStateRule` (uçak kipi, Wi-Fi, döndürme, koyu tema, yazı boyutu; test bitince eski haline döner).

Cihaz testleri Test Orchestrator ile koşar; uygulama verisi ve izinler her testte sıfırlanır. CI'a çıkacak dosyalar test deposuna (`PlatformTestStorageRegistry`) yazılır, uygulama klasörü testler arasında silinir.

## Çalıştırma

```sh
./gradlew :app:testDebugUnitTest            # JVM testleri ve kapsam raporu
./gradlew connectedDebugAndroidTest         # telefon ya da emülatör testleri
./gradlew :app:testDebugUnitTest -PcatalogStrict=true   # testsiz kod kalırsa düşer
```

Kapsam raporu `app/build/reports/catalog/coverage.md` dosyasındadır; CI özetine de yazılır. Sıkı kip teslim koşusunda kullanılır.

Yayın APK'sı `Monkey` iş akışında sınanır: eski sürümün üstüne kurulumda defterdeki sorunun, görselinin ve ayarların durması (`AKIS-31`), iş sürerken zorla durdurma ve süreç öldürme (`AKIS-05`), yeniden başlatma (`AKIS-30`) ile 5000 rastgele dokunuş (`AKIS-33`). `main`'e her push'ta CI çağırır, GitHub'da elle de başlatılır. Eski sürüm son `v*` etiketinden, etiket yoksa aynı commit'ten derlenir. İş akışındaki `# Covers: KOD` satırı yalnız `ci.yml` o dosyayı çağırdığı sürece sayılır.

`AKIS-05` ve `AKIS-30` adımları `.github/scripts/release-resume.sh` içindedir; soru sayfalarını `synthetic-questions.py` uydurur. İş kesilmeden bittiyse adım düşer. Yeniden başlatmada uygulama açılmadan iki şey aranır: günlük bildirimin `JobScheduler` işi (gecikmesi bir sonraki 18.00'e denk gelen) ve sonuç bildirimi.
