# Uçtan uca akışlar

Her akış sanal telefonda, örnek veri ve sahte yapay zekâ sunucusuyla koşar. Test `@Covers("KOD")` ile bağlanır.

| Kod | Akış | Beklenen sonuç |
|---|---|---|
| AKIS-01 | Temiz kurulumda ilk açılış | Boş defter anlatılır, her sekme açılır, hiçbir ekran çökmez ya da boş kalmaz |
| AKIS-02 | Ayarlara adres, anahtar ve model gir, "Dene" | Bağlantı çalışıyor yazar; sunucuya doğru anahtar ve model gider |
| AKIS-03 | 3 fotoğraf seç, işle, kontrol et, kaydet | 3 soru doğru ders ve konuyla defterde |
| AKIS-04 | 20 fotoğraf seç, iş sürerken 2 fotoğraf daha ekle | 22 fotoğraf sırayla biter, yeniler sona girer, tek bitiş bildirimi gelir |
| AKIS-05 | İş sürerken uygulamayı öldür, yeniden aç | Sıra kaldığı yerden sürer; eksik ya da çift soru olmaz |
| AKIS-06 | Bir sayfada üç soru | Üç ayrı soru oluşur, hepsi ayrı etiketlenir |
| AKIS-07 | Bulanık ve kesik fotoğraf | Neden yazılır; "Yine de kaydet" düşük kalite işaretler ve PDF öncesi hatırlatır |
| AKIS-08 | İnternetsiz çekim, sonra bağlantı | Soru hemen kaydolur; bağlantı gelince etiket kendiliğinden dolar, elle girilen etiket ezilmez |
| AKIS-09 | Sunucu 401, 500, geç yanıt ve bozuk JSON verir | Uygulama çökmez, neden yazılır, fotoğraf kaybolmaz, sonradan yeniden denenir |
| AKIS-10 | Yapay zekâ sınır dışı komut ve listede olmayan konu döner | Sınır dışı düzey sınıra çekilir, geçersiz komut atılır, konu “Kontrol et” olarak kalır |
| AKIS-11 | Başka uygulamadan 1 ve 3 görsel paylaş | Paylaşımla gelenler açılır, işlenince defterde görünür |
| AKIS-12 | PDF’ten iki sayfa seç | Sayfalardaki sorular ayrı ayrı gelir |
| AKIS-13 | Aynı fotoğrafı iki kez ekle | Uyarı çıkar; "Yenisini ekleme" ve "ikisi de kalsın" doğru çalışır |
| AKIS-14 | Düzeltme yap, kaydet, orijinale dön | Orijinal bozulmaz, ayarlar yeniden açılınca durur |
| AKIS-15 | Süz, ara, toplu seç, etiketle | Yalnız seçilen sorular ve dokunulan alanlar değişir |
| AKIS-16 | Defterden seç, sırala, boyut değiştir, PDF al | PDF A4’tür; soru sayısı, sıra, başlık ve tarih doğrudur; soru bölünmez |
| AKIS-17 | Üç düzenin PDF’i, karekod açık ve kapalı | Her düzen kendi kurallarına uyar; karekod PDF’ten okunur ve doğru soruyu verir |
| AKIS-18 | 20 soruluk PDF | En çok 10 MB; üretim sırasında uygulama donmaz |
| AKIS-19 | PDF’i paylaş, WhatsApp’a gönder, yazdır | Doğru dosya, tür ve okuma izniyle sistem ekranı açılır |
| AKIS-20 | Kartlarda çöz ve çözeme | Aralıklar 1, 3, 7, 14, 30 gün; çözemeyince 1 gün; üst üste 3 çözümde öğrenildi |
| AKIS-21 | Süreli denemeyi başlat, arka plana al, süreyi bitir | Süre doğru işler, bitince işaretleme açılır, sonuç haritaya yansır |
| AKIS-22 | Aynı konudan bir ayda 5 yanlış | Ana ekranda uyarı doğru konu ve sayıyla çıkar |
| AKIS-23 | Konu haritası renkleri | 3 ve üstü, 1-2, hepsi öğrenildi ve kayıt yok durumları doğru görünür |
| AKIS-24 | Öğretmene sor işaretle, PDF yap, "Soruldu" de | PDF yalnız listedekileri içerir; sorulan listeden çıkar |
| AKIS-25 | Haftalık karne | Yeni yanlış, çözülen, en zayıf üç konu ve haftalık fark örnek veriyle birebir tutar |
| AKIS-26 | Yedek al, veriyi sil, geri yükle | Sorular, görseller, etiketler ve tekrar durumu aynı gelir; anahtar dosyada yoktur |
| AKIS-27 | Bozuk ve yarım yedek dosyası | Hata söylenir, defter değişmez |
| AKIS-28 | Kamera ve bildirim iznini reddet | Uygulama çalışmaya devam eder, izni nereden açacağını söyler |
| AKIS-29 | Ekranı döndür, koyu temaya geç, yazıyı %200 yap | Girilen bilgi kaybolmaz, düğmeler görünür ve dokunulabilir kalır |
| AKIS-30 | Telefonu yeniden başlat | Günlük bildirim yeniden kurulur, bekleyen iş sürer |
| AKIS-31 | Eski sürümün üstüne yeni sürüm kur | Defter ve ayarlar durur |
| AKIS-32 | Her ekranda Android geri hareketi | Bir önceki ekrana döner, ana ekranda uygulamadan çıkar |
| AKIS-33 | Rastgele 5000 dokunuş | Çökme ve donma olmaz |
| AKIS-34 | İşlem bitince gelen bildirime ve widget’a dokun | Uygulama kapalıyken de doğru ekran açılır |
