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

`@Covers` yalnız test o satırın beklenen sonucunu gerçekten doğruluyorsa yazılır. Kodlar düz yazı verilir (sabit ya da değişken okunmaz). Listede olmayan kod testi düşürür.

## ScreenAuditor: listede olmayan, adsız, küçük, ekran dışı öğe

```kotlin
ScreenAuditor(
    compose,
    sections = listOf("Ana ekran", "Ortak alt menü"),
    values = mapOf("konu" to topicNames),
).audit()
```

- Bölüm adları `dugme-listesi.md` başlıklarıdır.
- `values`, yer tutucuların alabileceği değerlerdir. `{ders}`, `{soru}`, `{konu}` gibi yalnız yer tutucudan oluşan satırlar her yazıya uyacağı için değer verilmeden denetim başlamaz. Ders için `Subject.entries` içindeki `displayName` ve `shortName` kullanılır. `{n}` kendiliğinden sayıdır.
- Kaydırılan ve tembel listeler sonuna kadar gezilir.
- Dönen `unseen`, ekranın o durumunda görünmeyen satırlardır; beklenen satırlar testte ayrıca doğrulanır.
- Dokunma alanı 48dp ölçülür: tıklanabilirde yerleşimde ayrılan yer ile dokunuş sınırının küçüğü, sürgü ve yazı alanında ayrılan yer.
- Onay penceresinin düğmeleri listede yoksa pencere açıkken denetim düşer.

## DeadButtonProbe: basınca hiçbir şey yapmayan düğme

```kotlin
val reset = compose.setResettableContent { SettingsScreen(state, onEvent) }
DeadButtonProbe(compose, open = reset, allowed = mapOf("Ana ekran" to "Açık sekmeye yeniden basmak bir şey değiştirmez")).probe()
```

- `open` ekranı her seferinde ilk haline döndürür. Etkinlik testinde ekrana yeniden gitmek de olur.
- Değişiklik sayılanlar: görünen yazı, seçim, durum, odak, kaydırma, yerleşim, açılan pencere, gönderilen niyet, öndeki etkinlik ve uygulama.
- Yalnız renk ya da çizim değişiyorsa ekran okuyucu da bunu göremez: öğeye `selected` ya da `stateDescription` eklenir.
- `Toast`, pano ve titreşim görülmez; gerekirse nedeniyle `allowed` listesine yazılır.
- Etkin olmayan düğmeye basılmaz; pasif olma koşulu ayrı testte doğrulanır.
- Telefonda dış uygulama açan düğmeler için `IntentsRule` ve `IntentStubs.blockExternal()` kurulur.

## Sahte yapay zekâ

```kotlin
FakeAiServer().use { server ->
    server.enqueue(AiReply(AiMode.UNAUTHORIZED), AiReply(AiMode.OK))
    // Ayarlara server.baseUrl, FakeAiServer.KEY ve FakeAiServer.MODEL yazılır.
    // server.requests: yol, Authorization başlığı, model, görsel sayısı.
}
```

Kipler: `OK`, `FENCED`, `MALFORMED`, `UNAUTHORIZED`, `RATE_LIMITED`, `SERVER_ERROR`, `DELAYED`, `DISCONNECT`, `OUT_OF_RANGE`. İç yanıtın alan adları yalnız `FakeAiAnswer` içindedir. Düz HTTP yalnız debug sürümünde ve yalnız `127.0.0.1`/`localhost` için açıktır.

## Örnek veri

- `SampleImages.write(SamplePage.BLURRED, file)`: uydurma sorulardan 3000×4000 JPEG (tek soru, üç soru, eğik, gölgeli, bulanık, sağı kesik, el kapatmış, birebir kopya, EXIF ile yan).
- `SampleFiles(context)`: görsel ve 3 sayfalık PDF'i MediaStore'a yazar, paylaşım niyeti kurar (Android 10+).
- `SampleNotebook()`: sabit saatle 48 soruluk defter; veritabanını bununla doldur.
- `PdfInspector`: sayfa sayısı, punto boyutu (A4 595×842), sayfa görseli ve karekodlar.

## Sistem yardımcıları (telefon)

`PermissionDialog`, `ShareSheet`, `NotificationShade`, `IntentStubs` ve `DeviceStateRule` (uçak kipi, Wi-Fi, döndürme, koyu tema, yazı boyutu; test bitince eski haline döner).

## Çalıştırma

```sh
./gradlew :app:testDebugUnitTest            # JVM testleri ve kapsam raporu
./gradlew connectedDebugAndroidTest         # telefon ya da emülatör testleri
./gradlew :app:testDebugUnitTest -PcatalogStrict=true   # testsiz kod kalırsa düşer
```

Kapsam raporu `app/build/reports/catalog/coverage.md` dosyasındadır; CI özetine de yazılır. Sıkı kip teslim koşusunda kullanılır.

Rastgele dokunuş testi (`AKIS-33`) GitHub'da `Monkey` iş akışından elle başlatılır.
