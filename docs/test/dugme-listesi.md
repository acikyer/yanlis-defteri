# Düğme listesi

Uygulamadaki dokunulabilen her öğe ve dokununca görülmesi gereken sonuç. Liste hem insan hem test okur:

- `Etiket`, ekrandaki yazı ya da ekran okuyucu adıdır. `{...}` değişen kısımdır.
- Ekranda olup bu listede olmayan dokunulabilir öğe testi düşürür.
- Her kod en az bir testte `@Covers("KOD")` ile geçer. Teslim koşusunda testsiz kod kalmaz.
- Hiçbir düğme sessiz kalamaz: ekran, durum ya da açılan sistem penceresi değişir veya neden olmadığı yazılır.

## Ortak alt menü

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| GEZ-01 | Ana ekran | Ana ekran açılır, sekme seçili görünür |
| GEZ-02 | Defter | Defter açılır, sekme seçili görünür |
| GEZ-03 | Soru ekle | Fotoğraf seçme açılır |
| GEZ-04 | Konular | Konu haritası açılır, sekme seçili görünür |
| GEZ-05 | A4 | A4 hazırlama açılır, sekme seçili görünür |

## Ana ekran

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| ANA-01 | Karekod oku | Karekod okuma açılır |
| ANA-02 | Ayarlar | Ayarlar açılır |
| ANA-03 | Fotoğraf çek | Çekim ekranı açılır; kamera izni yoksa önce izin istenir |
| ANA-04 | Galeri | Fotoğraf seçme açılır |
| ANA-05 | {n} fotoğraf işleniyor | İşleniyor ekranı açılır; sıra boşken bu satır görünmez |
| ANA-06 | Bugün tekrar edilecek | Kart modu bugünün sorularıyla açılır; bekleyen yoksa satır bunu yazar ve dokunulmaz |
| ANA-07 | {konu} konusunda bu ay {n}. yanlış | O konunun soruları açılır |
| ANA-08 | A4 hazırla | A4 hazırlama açılır |
| ANA-09 | Süreli deneme | Deneme kurma açılır; yarım deneme varsa o deneme sürer |
| ANA-10 | {n} soru hazır | Sonuçlar açılır; kontrol bekleyen soru yokken görünmez |
| ANA-11 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |
| ANA-12 | Yedekten geri yükle | Defter bozulduysa çıkan uyarıda görünür, yedek seçme açılır |
| ANA-13 | Kopyayı sil | Bozuk defterin saklanan kopyası için onay sorulur |
| ANA-14 | Sil | Onay penceresinde: kopya silinir, uyarı kalkar |
| ANA-15 | Vazgeç | Onay kapanır, kopya durur |

## Çekim

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| CEK-01 | Kapat | Geldiği ekrana döner; çekilen sorular kaybolmaz |
| CEK-02 | Flaş | Flaş durumu değişir ve durum okunur |
| CEK-03 | Fotoğraf çek | Fotoğraf sıraya girer, "{n} soru çekildi" sayısı bir artar, kamera açık kalır |
| CEK-04 | Bitti | İşleniyor ekranı açılır; hiç çekim yoksa geri döner |
| CEK-05 | Ayarları aç | Kamera izni kalıcı reddedilince görünür, telefonun uygulama ayarını açar |
| CEK-06 | İzin ver | Kamera izni istenir |
| CEK-07 | Yeniden dene | Sıraya eklenemeyen fotoğraf yeniden eklenir; kapatma onayında da aynı işi yapar |
| CEK-08 | Yine de kapat | Eklenemeyen fotoğraf bırakılır, geldiği ekrana döner |

## Fotoğraf seçme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| EKL-01 | Geri | Geldiği ekrana döner |
| EKL-02 | PDF’ten al | Sistemin dosya seçicisi açılır; PDF seçilince sayfaları gelir |
| EKL-03 | Kamerayı aç | Çekim açılır |
| EKL-04 | Fotoğraf {n} | Fotoğraf seçilir ve sıra numarası alır; ikinci dokunuş seçimi kaldırır, numaralar yeniden dizilir |
| EKL-05 | {n} fotoğrafı işle | Seçilenler sıraya girer, İşleniyor açılır; seçim yokken pasiftir |
| EKL-06 | İzin ver | Fotoğraf izni istenir |
| EKL-07 | Ayarları aç | İzin kalıcı reddedilince görünür, telefonun uygulama ayarını açar |
| EKL-08 | Sistem galerisinden seç | Android fotoğraf seçicisi açılır, seçilenler sıraya girebilir |
| EKL-09 | Başka fotoğraf seç | Kısmi izinde görünür, izin verilen fotoğraflar yeniden seçilir |
| EKL-10 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## PDF’ten soru alma

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| PDF-01 | Geri | Fotoğraf seçmeye döner |
| PDF-02 | Sayfa {n} | Sayfa seçilir, ikinci dokunuş kaldırır |
| PDF-03 | {n} sayfadaki soruları ayır | Seçili sayfalar kırpma ekranına ya da işlem sırasına gider; seçim yokken pasiftir |
| PDF-04 | Başka PDF seç | Dosya seçici açılır, yeni PDF’in sayfaları gelir |

## Paylaşımla gelenler

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| PAY-01 | Geri | Ana ekrana döner, fotoğraflar sıraya girmez |
| PAY-02 | Kendisi bulsun | Dersi yapay zekâ seçer |
| PAY-03 | {ders} | Gelen soruların dersi bu olur, tek ders seçili kalır |
| PAY-04 | {n} fotoğrafı işle | Fotoğraflar sıraya girer, İşleniyor açılır |

## İşleniyor

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| ISL-01 | Geri | Ana ekrana döner, işlem sürer |
| ISL-02 | Sıraya fotoğraf ekle | Fotoğraf seçme açılır, yeni fotoğraflar sıranın sonuna girer |
| ISL-03 | Fotoğraf {n} | Hazır olan sonuçlara, yeniden çekilmesi gereken nedenine götürür; dokunulabilir değilse düğme gibi görünmez |
| ISL-04 | Sonuçları gör | Hepsi bitince görünür, Sonuçlar açılır |
| ISL-05 | Yeniden dene | İşlenemeyen fotoğraf yeniden sıraya girer |
| ISL-06 | İnternet yok, {n} soru etiket bekliyor | İnternet yokken ekranı açılır |
| ISL-07 | Ayarları aç | Bildirim kapalıyken işlem sürerken görünür, uygulamanın bildirim ayarını açar |
| ISL-08 | Yapay zekâ ayarı kabul edilmedi, Ayarlar'dan adres, anahtar ve modeli kontrol et | İnternet varken yapay zekâ ayarı reddedildiyse görünür, bekleyen sorular açılır |
| ISL-09 | Yapay zekâ sunucusu yanıt vermiyor, yeniden denenecek | İnternet varken sunucu yanıt vermediyse görünür, bekleyen sorular açılır |
| ISL-10 | Yeniden dene | Eklenemeyen fotoğraf şeridinde: eklenemeyen fotoğraflar yeniden sıraya eklenir |
| ISL-11 | Sil | Eklenemeyen fotoğraf şeridinde: silme onayı sorulur |
| ISL-12 | Sil | Onay penceresinde: eklenemeyen fotoğraflar telefondan silinir, şerit kalkar |
| ISL-13 | Vazgeç | Onay kapanır, eklenemeyen fotoğraflar ve şerit durur |
| ISL-14 | Yapay zekâ yanıtı okunamadı, Ayarlar'dan modeli kontrol et | İnternet varken yanıt okunamadıysa görünür, bekleyen sorular açılır |
| ISL-15 | Yapay zekâ sunucusuna ulaşılamadı, bağlantını ve adresi kontrol et | İnternet varken sunucuya ulaşılamadıysa görünür, bekleyen sorular açılır |

## İnternet yokken

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| CEV-01 | Geri | Ana ekrana döner |
| CEV-02 | Elle etiketle | Ders ve konu seçme açılır, seçim bekleyen soruya yazılır |
| CEV-03 | Soru çek | Çekim açılır |

## Bildirim

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| BIL-01 | {n} soru hazır | Bildirime dokununca Sonuçlar açılır |
| BIL-02 | Bugün {n} soru tekrar bekliyor | Bildirime dokununca kart modu açılır |
| BIL-03 | Fotoğraflar işleniyor | Süren işlem bildirimine dokununca İşleniyor ekranı açılır |

## Widget

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| WID-01 | Bugünkü tekrar | Kart modu açılır |
| WID-02 | Soru çek | Çekim açılır |

## Sonuçlar

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| SON-01 | Geri | Ana ekrana döner, sonuçlar taslak kalır |
| SON-02 | Soru {n}, {konu} | O sorunun düzeltme ekranı açılır |
| SON-03 | {n} soru defterde zaten var | Aynı soru ekranı açılır |
| SON-04 | Yeniden çek | Çekim açılır; yeni çekim eski fotoğrafın yerine geçer |
| SON-05 | Yine de kaydet | Fotoğraf yeniden işlenir ve düşük kalite işaretiyle hazır sorulara eklenir |
| SON-06 | {n} soruyu deftere kaydet | Sorular deftere girer, Defter açılır; ikinci dokunuş kopya oluşturmaz |
| SON-07 | Soruları elle ayır | Olmayan fotoğraf için soruları ayır ekranı açılır |
| SON-08 | Yine de ekle | Aynı soru varken sorulan onayda bütün sorular deftere girer |
| SON-09 | Vazgeç | Onay kapanır, hiçbir soru kaydedilmez |
| SON-10 | Yeniden dene | İşlenemeyen fotoğraf yeniden sıraya girer; okuma hatasında bilgiler yeniden okunur |
| SON-11 | Fotoğrafı sil | Onay sorulur |
| SON-12 | Sil | Onay penceresinde: fotoğraf sonuçlardan çıkar |
| SON-13 | {n} soru iki kez eklendi | Aynı soru ekranı açılır |
| SON-14 | {n} soru zaten eklenmiş | Aynı soru ekranı açılır |

## Düzeltme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| DUZ-01 | Geri | Sonuçlara ya da soruya döner |
| DUZ-02 | Orijinale dön | Gölge, netlik ve kalem ayarları kalkar; çerçeve ve 90° dönüş kalır |
| DUZ-03 | Önce ve sonra | Çizgi sürüklenince önceki ve sonraki hal açılıp kapanır |
| DUZ-04 | Kırp | Soruları ayır ekranı açılır |
| DUZ-05 | Döndür | Görüntü döner ve ayarı görünür |
| DUZ-06 | Gölge | Gölge ayarı görünür, düğme seçili olur |
| DUZ-07 | Netlik | Netlik ayarı görünür, düğme seçili olur |
| DUZ-08 | Kalem izi | Kalem izi ayarı görünür, düğme seçili olur |
| DUZ-09 | {araç} ayarı | Sürgü değişince görüntü yeni ayarla çizilir |
| DUZ-15 | Renkli kalemi sil | Anahtar açılınca renkli kalem izi silinir, kapanınca geri gelir |
| DUZ-10 | Tamam | Düzeltme kaydedilir, soru bilgisi açılır |
| DUZ-11 | 90° döndür | Görüntü çeyrek tur döner |
| DUZ-12 | Otomatik düzeltmeyi geri getir | Orijinal görünürken çıkar, otomatik düzeltme geri gelir |
| DUZ-13 | Kaydetmeden çık | Onay penceresinde: değişiklikler atılır, geldiği ekrana döner |
| DUZ-14 | Düzeltmeye devam et | Onay kapanır, değişiklikler durur |
| DUZ-16 | Yeniden dene | Fotoğraf okunamayınca görünür, fotoğraf yeniden okunur |
| DUZ-17 | Yeniden dene | Önizleme hatasında görünür, önizleme yeniden hazırlanır |

## Kırpma ve soruları ayırma

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KIR-01 | Kapat | Değişiklik kaydedilmeden düzeltmeye döner |
| KIR-02 | Geri al | Son çerçeve değişikliği geri alınır; değişiklik yokken pasiftir |
| KIR-03 | {n}. çerçeve | Çerçeve seçilir; köşesi sürüklenince boyu değişir, görüntünün dışına çıkmaz |
| KIR-04 | Çerçeve ekle | Yeni çerçeve gelir ve seçilir, sayı bir artar |
| KIR-05 | Çerçeveyi sil | Seçili çerçeve silinir, sayı bir azalır; tek çerçeve kalınca pasiftir |
| KIR-06 | {n} soruyu ayrı ayrı kes | Çerçeve sayısı kadar ayrı soru oluşur, Sonuçlar açılır |
| KIR-07 | 1 soruyu kes | Tek çerçevede görünür, tek soru oluşur |
| KIR-08 | Sil ve kes | Kayıtlı soru silinecekse sorulur; onaylanınca eski soru yerine yeni kesimler gelir |
| KIR-09 | Vazgeç | Onay kapanır, kayıtlı soru durur |
| KIR-10 | Kaydetmeden çık | Onay penceresinde: çerçeve değişiklikleri atılır, ekrandan çıkılır |
| KIR-11 | Düzeltmeye devam et | Onay kapanır, çerçeveler durur |
| KIR-12 | Yeniden dene | Fotoğraf okunamayınca görünür, fotoğraf yeniden okunur |

## Aynı soru uyarısı

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| AYN-01 | Geri | Sonuçlara döner, karar verilmemiş sayılır |
| AYN-02 | Yenisini ekleme | Henüz kaydedilmemiş yeni soru sonuçlardan çıkar, defterdeki değişmez; soru defterdeyse onay sorulur |
| AYN-03 | Farklı soru, ikisi de kalsın | Uyarı kalkar, iki soru da kalır |
| AYN-04 | Yeniden dene | Okuma hatasında görünür, iki soru yeniden okunur |
| AYN-05 | Sil | Onay penceresinde: kayıtlı soru çözümü ve tekrar geçmişiyle silinir, deftere dönülür |
| AYN-06 | Vazgeç | Onay kapanır, hiçbir şey silinmez |

## Soru bilgisi

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| SOR-01 | Geri | Geldiği ekrana döner |
| SOR-02 | Paylaş | Android paylaşma penceresi sorunun görseliyle açılır |
| SOR-03 | Ders | Ders ve konu seçme açılır |
| SOR-04 | Konu | Ders ve konu seçme açılır |
| SOR-05 | Soru tipi | Ders ve konu seçme açılır |
| SOR-06 | Zorluk | Ders ve konu seçme açılır; değer değişince "Kontrol et" kalkar |
| SOR-07 | Kitap | Kitap ve test girme açılır |
| SOR-08 | Test | Kitap ve test girme açılır |
| SOR-09 | Soru no | Kitap ve test girme açılır |
| SOR-10 | {hata nedeni} | Neden seçilir; aynı nedene yeniden dokununca seçim kalkar |
| SOR-11 | Öğretmene sor | Soru öğretmene sor listesine girer, düğme seçili olur; ikinci dokunuş çıkarır |
| SOR-12 | Çözümü ekle | Çözüm fotoğrafı çekilir ve sorunun arkasında saklanır |
| SOR-13 | Kaydet | Bilgiler kaydolur, geldiği ekrana döner; uygulama kapanıp açılınca durur |
| SOR-14 | Soruyu sil | Onay sorulur, onaylanınca soru defterden çıkar |
| SOR-15 | Fotoğraf çek | Çözüm penceresinden çekim açılır, çekilen çözüm soruya bağlanır |
| SOR-16 | Galeriden seç | Çözüm penceresinden görsel seçici açılır, seçilen çözüm soruya bağlanır |
| SOR-17 | Çözümü gör | Çözüm fotoğrafı açılır |
| SOR-18 | Çözümü değiştir | Yeni çözüm eskisinin yerine geçer |
| SOR-19 | Çözümü sil | Onay sorulur, onaylanınca çözüm kalkar, soru durur |
| SOR-20 | Sil | Onay penceresinde: sorulan şey silinir |
| SOR-21 | Vazgeç | Onay kapanır, hiçbir şey silinmez |
| SOR-22 | Kaydetmeden çık | Değişiklikler atılır, geldiği ekrana döner |
| SOR-23 | Yeniden dene | Okuma hatasında bilgiler yeniden okunur; eklenemeyen çözüm yeniden eklenir |
| SOR-24 | Görseli düzelt | Soru görseline dokununca düzeltme ekranı açılır |
| SOR-25 | Bu soru defterde zaten var | İnternetsiz kaydedilen soru sonradan defterdekine benzerse görünür, Aynı soru ekranı açılır |

## Ders ve konu seçme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| DER-01 | Geri | Seçim uygulanmadan döner |
| DER-02 | {ders} | Ders seçilir, konu listesi o dersin konularına geçer |
| DER-03 | {konu} | Konu seçilir, tek konu seçili kalır |
| DER-04 | {n} konunun hepsini göster | Dersin bütün konuları görünür |
| DER-05 | {soru tipi} | Tip seçilir |
| DER-06 | {zorluk} | Zorluk seçilir |
| DER-07 | Tamam | Seçimler soru bilgisinde görünür |

## Kitap ve test girme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KIT-01 | Geri | Seçim uygulanmadan döner |
| KIT-02 | {kitap} | Kitap seçilir; seçili kitaba yeniden dokununca seçim kalkar |
| KIT-03 | Yeni kitap ekle | Kitap adı sorulur, eklenen kitap seçili gelir |
| KIT-04 | Test | Klavye açılır, yazılan değer kalır |
| KIT-05 | Soru no | Klavye açılır, yazılan değer kalır |
| KIT-06 | Tamam | Değerler soru bilgisinde görünür; boş bırakılabilir; kitap ve test sonraki soruda hazır gelir |
| KIT-07 | Kitap adı | Klavye açılır, yazılan ad kalır |
| KIT-08 | Ekle | Kitap eklenir ve seçilir; ad boşken pasiftir, aynı ad ikinci kez eklenmez |
| KIT-09 | Vazgeç | Pencere kapanır, kitap eklenmez |

## Defter

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| DEF-01 | Ara | Arama açılır, klavye hazırdır |
| DEF-02 | Süz | Süzme açılır |
| DEF-03 | Öğretmene sor listesi | Öğretmene sor açılır |
| DEF-04 | Tümü | Bütün sorular görünür |
| DEF-05 | {ders} {n} | Yalnız o dersin soruları görünür, sayı listedeki soru sayısıdır |
| DEF-06 | {soru} | Soru bilgisi açılır |
| DEF-07 | {soru} seç | Soru seçilir, alt şeritte "{n} soru seçili" yazar; son seçim kalkınca şerit gider |
| DEF-08 | Etiketle | Toplu etiketleme seçili sorularla açılır |
| DEF-09 | A4 yap | A4 hazırlama seçili sorularla açılır |
| DEF-10 | Süzmeyi temizle | Süzgeç açıkken görünür, bütün soruları geri getirir |
| DEF-11 | Geniş | Sorular geniş ve okunur görünür |
| DEF-12 | Sık liste | Sorular küçük satırlarla görünür |
| DEF-13 | Kapat | Seçim kalkar, seçim çubuğu gider |
| DEF-14 | Tümünü seç | Görünen bütün sorular seçilir, sayı güncellenir |
| DEF-15 | Tekrar dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Süzme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| SUZ-01 | Geri | Süzgeç değişmeden deftere döner |
| SUZ-02 | Temizle | Bütün seçimler kalkar, sayı defterin tamamı olur |
| SUZ-03 | {ders} | Ders seçilir, düğmedeki soru sayısı güncellenir |
| SUZ-04 | Konu | Konu seçme açılır, seçilen konular satırda görünür |
| SUZ-05 | Kitap | Kitap seçme açılır, seçilen kitap satırda görünür |
| SUZ-06 | Test | Test seçme açılır, seçilen test satırda görünür |
| SUZ-07 | {tarih aralığı} | Aralık seçilir, tek aralık seçili kalır |
| SUZ-08 | Tarih seç | Tarih aralığı penceresi açılır, seçilen aralık uygulanır |
| SUZ-09 | {hata nedeni} | Neden seçilir, birden çok neden birlikte seçilebilir |
| SUZ-10 | {n} soruyu göster | Defter yalnız eşleşen sorularla açılır; sayı düğmedekiyle aynıdır |
| SUZ-11 | Tekrar dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Alttan açılan seçim sayfası

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| SEC-01 | {seçenek} | Seçenek seçilir ve seçili görünür |
| SEC-02 | Tamam | Seçimler geldiği ekranda görünür, sayfa kapanır |

## Tarih aralığı penceresi

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| TAR-01 | Uygula | Seçilen aralık uygulanır, pencere kapanır |
| TAR-02 | Vazgeç | Aralık değişmeden pencere kapanır |
| TAR-03 | {gün} | Gün seçilir; ikinci gün aralığın sonu olur |

## Arama

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| ARA-01 | Geri | Deftere döner |
| ARA-02 | Defterde ara | Yazdıkça ders, konu, kitap, test ve hata nedeninde arar; İ/ı ve büyük küçük harf fark etmez |
| ARA-03 | {soru} | Soru bilgisi açılır |
| ARA-04 | Tekrar dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Toplu etiketleme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| TOP-01 | Geri | Hiçbir soru değişmeden deftere döner |
| TOP-02 | {ders} | Ders seçilir |
| TOP-03 | Kitap | Kitap seçme sayfası alttan açılır, seçim satırda görünür |
| TOP-04 | Test | Test seçme sayfası alttan açılır, seçim satırda görünür |
| TOP-05 | {hata nedeni} | Neden seçilir |
| TOP-06 | {n} soruya uygula | Yalnız dokunulan alanlar seçili sorulara yazılır, diğer alanlar aynı kalır |
| TOP-07 | Konu | Ders seçilince görünür, o dersin konuları alttan açılır |
| TOP-08 | Kitap adı yaz | Kitap sayfasında: yazılan ad kalır, Tamam ile satırda görünür |
| TOP-09 | Test adı ya da numarası yaz | Test sayfasında: yazılan değer kalır, Tamam ile satırda görünür |
| TOP-10 | Tekrar dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Öğretmene sor

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| OGR-01 | Geri | Deftere döner |
| OGR-02 | {soru} | Soru bilgisi açılır |
| OGR-03 | Soruldu | Soru listeden çıkar, defterde kalır, sayı bir azalır |
| OGR-04 | {n} soruyu PDF yapıp gönder | Önizleme bu sorularla açılır |
| OGR-05 | Geri al | "Soruldu" denen soru listeye geri gelir |
| OGR-06 | Tekrar dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## A4 hazırlama

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KAG-01 | Başlık, tarih ve logo | Kâğıt ayarları açılır |
| KAG-02 | İki sütun | Düzen seçilir, önizleme iki sütun olur |
| KAG-03 | Çözüm boşluklu | Düzen seçilir, her sorunun altında çözüm alanı olur |
| KAG-04 | Kesilebilir | Düzen seçilir, kesme çizgileri basılır |
| KAG-05 | Soru ekle | Defterden soru seçmeye götürür, seçilenler sıraya eklenir |
| KAG-06 | {soru}, boyutu değiştir | Sorunun boyu sıradaki boya geçer, yazısı değişir |
| KAG-07 | {soru}, sürükle | Sürüklenince sıra değişir, numaralar yeniden dizilir |
| KAG-08 | {soru}, çıkar | Soru kâğıttan çıkar, defterde kalır |
| KAG-09 | Karekod ekle | Karekod açılıp kapanır, PDF’e yansır |
| KAG-10 | Önizle | Önizleme açılır; soru yokken pasiftir |
| KAG-11 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Kâğıt ayarları

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| AYK-01 | Geri | Kaydedilmeden A4 hazırlamaya döner |
| AYK-02 | Başlık | Yazılan başlık örnekte ve PDF’te görünür |
| AYK-03 | Değiştir | Görsel seçici açılır, seçilen logo örnekte görünür |
| AYK-04 | Tarih | Tarih açılıp kapanır, PDF’e yansır |
| AYK-05 | Ad soyad alanı | Alan açılıp kapanır, PDF’e yansır |
| AYK-06 | Sayfa numarası | Numara açılıp kapanır, PDF’e yansır |
| AYK-07 | Soru altında kitap ve test | Künye açılıp kapanır, PDF’e yansır |
| AYK-08 | Azalt | Boşluk azalır, en alt değerde pasiftir |
| AYK-09 | Artır | Boşluk artar, en üst değerde pasiftir |
| AYK-10 | Kaydet | Ayarlar kalıcı olur, A4 hazırlamaya döner |
| AYK-11 | Kaldır | Logo varken görünür, logo örnekten ve PDF’ten çıkar |
| AYK-12 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Önizleme ve gönderme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| ONI-01 | Geri | A4 hazırlamaya döner, sıra ve ayarlar durur |
| ONI-02 | WhatsApp’la gönder | WhatsApp PDF ile açılır; kurulu değilse genel paylaşma penceresi açılır |
| ONI-03 | Yazdır | Android yazdırma ekranı A4 PDF ile açılır |
| ONI-04 | PDF | PDF kaydedilir, nereye kaydedildiği yazılır |
| ONI-05 | Görsel | Her sayfa 2480 × 3508 görsel olarak kaydedilir, nereye kaydedildiği yazılır |
| ONI-06 | Gri baskı | Önizleme gri görünür, ikinci dokunuş renkliye döner |
| ONI-07 | Yeniden dene | Hatada görünür, önizleme yeniden hazırlanır |
| ONI-08 | İzin ver | Depolama izni istenir |
| ONI-09 | Ayarları aç | İzin kalıcı reddedilince görünür, telefonun uygulama ayarını açar |

## Kart modu

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KAR-01 | Kapat | Ana ekrana döner, işaretlenenler kayıtlı kalır |
| KAR-02 | Çözüm fotoğrafı | Kartın arkası açılır; çözüm fotoğrafı yoksa düğme görünmez |
| KAR-03 | Çözemedim | Soru yarına alınır, sıradaki kart gelir, ilerleme artar; sola kaydırmak aynı işi yapar |
| KAR-04 | Çözdüm | Soru bir üst aralığa geçer, sıradaki kart gelir, ilerleme artar; sağa kaydırmak aynı işi yapar |
| KAR-05 | Devam et | Oturum bitince bekleyen tekrar varsa yeni kartlar gelir |
| KAR-06 | Ana ekrana dön | Oturum bitince ya da tekrar yokken görünür, ana ekran açılır |
| KAR-07 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Kartın arkası

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| ARK-01 | Kapat | Ana ekrana döner |
| ARK-02 | Soruya dön | Kartın önü görünür |
| ARK-03 | Çözemedim | Önyüzdekiyle aynı sonuç |
| ARK-04 | Çözdüm | Önyüzdekiyle aynı sonuç |

## Süreli deneme kurma

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| DEK-01 | Geri | Ana ekrana döner |
| DEK-02 | {ders} | Ders seçilir, "Defterde {n} var" güncellenir |
| DEK-03 | Azalt | Soru sayısı ya da süre azalır, en alt değerde pasiftir |
| DEK-04 | Artır | Soru sayısı defterdekini geçmez; süre artar |
| DEK-05 | Denemeyi başlat | Deneme seçilen sayı ve süreyle başlar; derste soru yokken pasiftir |
| DEK-06 | Yeniden dene | Okuma hatasında görünür, defterdeki soru sayısı yeniden okunur |

## Süreli deneme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| DEN-01 | Bitir | Onay sorulur, onaylanınca işaretleme açılır |
| DEN-02 | Önceki | Önceki soru gelir, ilk soruda pasiftir |
| DEN-03 | Sonraki soru | Sonraki soru gelir; son soruda pasiftir |
| DEN-04 | {n}. soru | O soru gelir |
| DEN-05 | Denemeyi bitir | Bitirme onayında: işaretleme açılır |
| DEN-06 | Devam et | Onay kapanır, süre işlemeyi sürdürür |
| DEN-07 | Kaydetmeden çık | Geri hareketinde sorulur; yarım deneme silinir, ana ekran açılır |
| DEN-08 | Yeniden dene | Deneme açılamayınca görünür, yarım deneme yeniden açılır |

## Deneme sonrası işaretleme

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| ISR-01 | {n}. soru çözemedim | İşaret konur, sayaç güncellenir; karşı işaret kalkar |
| ISR-02 | {n}. soru çözdüm | İşaret konur, sayaç güncellenir; karşı işaret kalkar |
| ISR-03 | Sonucu kaydet | Sonuç tekrar takvimine ve konu haritasına işlenir; işaretsiz soru varsa kaç soru kaldığı söylenir |
| ISR-04 | Kaydetmeden çık | Geri hareketinde sorulur; deneme silinir, tekrar takvimi değişmez |
| ISR-05 | Devam et | Onay kapanır, işaretler durur |

## Konu haritası

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KON-01 | Liste olarak gör | Yanlış konular listesi açılır |
| KON-02 | Kitaplar | Kitaplar sekmesi açılır |
| KON-03 | {ders} | O dersin konuları görünür |
| KON-04 | {konu} | Defter yalnız o konunun sorularıyla açılır; kayıt yoksa "Kayıt yok" yazar ve dokunulmaz |
| KON-05 | Tekrar dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Yanlış konular

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| YAN-01 | Geri | Konu haritasına döner |
| YAN-02 | {konu} | Defter o konunun sorularıyla açılır |
| YAN-03 | Tekrar dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Kitaplar

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KTP-01 | Konular | Konu haritası sekmesi açılır |
| KTP-02 | {kitap} | Defter o kitabın sorularıyla açılır |
| KTP-03 | Test {n} | Defter o kitap ve testin sorularıyla açılır |
| KTP-04 | {n} testin hepsini göster | Kitabın kalan testleri görünür; 5 ve daha az testte düğme yoktur |

## Eski karneler

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KRL-01 | Geri | Ayarlara döner |
| KRL-02 | {hafta} | O haftanın karnesi açılır |
| KRL-03 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Haftalık karne

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KRN-01 | Geri | Eski karnelere döner |
| KRN-02 | PDF olarak paylaş | Paylaşma penceresi karne PDF’iyle açılır |
| KRN-03 | {konu} | Defter o konunun sorularıyla açılır |
| KRN-04 | Karneyi PDF yap | PDF kaydedilir, nereye kaydedildiği yazılır |
| KRN-05 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |

## Karekod okuma

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| KRK-01 | Kapat | Ana ekrana döner |
| KRK-02 | Flaş | Flaş durumu değişir ve durum okunur |
| KRK-03 | Çözülemedi | Bulunan soru yarına alınır, okuma yeniden başlar |
| KRK-04 | Çözüldü | Bulunan soru bir üst aralığa geçer, okuma yeniden başlar |
| KRK-05 | {soru} | Soru bilgisi açılır; dokunulabilir değilse düğme gibi görünmez |
| KRK-06 | Vazgeç | Bulunan soru işaretlenmeden kapanır, okuma sürer |
| KRK-07 | İzin ver | Kamera izni istenir |
| KRK-08 | Ayarları aç | İzin kalıcı reddedilince görünür, telefonun uygulama ayarını açar |
| KRK-09 | Yeniden dene | Kamera açılamayınca görünür, kamera yeniden açılır |

## Ayarlar

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| AYR-01 | Geri | Ana ekrana döner |
| AYR-02 | API adresi | Yazılan değer kalıcıdır |
| AYR-03 | API anahtarı | Yazılan değer gizli görünür, kalıcıdır, kayıt günlüğüne ve yedeğe girmez |
| AYR-04 | Model | Yazılan değer kalıcıdır |
| AYR-05 | Dene | "Bağlantı çalışıyor" ya da nedeni yazan hata görünür; deneme sürerken ikinci istek gitmez |
| AYR-06 | A4 düzeni | Kâğıt ayarları açılır |
| AYR-07 | Tekrar hedefi | Tekrar hedefi ayarı açılır |
| AYR-08 | Haftalık karneler | Eski karneler açılır |
| AYR-09 | Yedek al | Kaydetme yeri seçilir, dosya oluşur, son yedek tarihi güncellenir |
| AYR-10 | Yedekten geri yükle | Dosya seçilir, onay sorulur, defter yedekteki haline döner; bozuk dosyada defter değişmez |
| AYR-11 | Telefona uy | Görünüm telefonun temasına uyar, seçim kalıcıdır |
| AYR-12 | Açık | Açık tema hemen uygulanır, seçim kalıcıdır |
| AYR-13 | Koyu | Koyu tema hemen uygulanır, seçim kalıcıdır |
| AYR-14 | Yeniden dene | Okuma hatasında görünür, bilgiler yeniden okunur |
| AYR-15 | İptal | Yedek alma durur, yarım dosya kalmaz |
| AYR-16 | Geri yükle | Geri yükleme onayında: defter yedekteki haline döner |
| AYR-17 | Vazgeç | Onay kapanır, defter değişmez |
| AYR-18 | Tamam | Sonuç penceresi kapanır |

## Tekrar hedefi ve bildirim

| Kod | Etiket | Beklenen sonuç |
|---|---|---|
| TEK-01 | Geri | Kaydedilmeden ayarlara döner |
| TEK-02 | Azalt | Günlük hedef azalır, en alt değerde pasiftir |
| TEK-03 | Artır | Günlük hedef artar, en üst değerde pasiftir |
| TEK-04 | Günlük bildirim | Bildirim açılıp kapanır; izin yoksa istenir |
| TEK-05 | Saat | Saat seçici açılır, seçilen saat satırda görünür |
| TEK-06 | Kaydet | Hedef ana ekranda ve widget’ta görünür, bildirim yeni saate kurulur |
| TEK-07 | Ayarları aç | Bildirim izni reddedilince görünür, telefonun uygulama ayarını açar |
| TEK-08 | Tamam | Saat penceresinde: seçilen saat satırda görünür |
| TEK-09 | Vazgeç | Saat değişmeden pencere kapanır |
