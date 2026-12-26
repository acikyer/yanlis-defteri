# Yanlış Defteri

Yanlış yapılan soruların fotoğrafını düzenleyip A4 PDF olarak bastıran Android uygulaması (8. sınıf, LGS). Yapım aşamasında: şu an iskelet, tasarım sistemi ve boş ana ekran var.

## Derleme

JDK 21 ve Android SDK (platform 37.2, build-tools 36.0.0) gerekir.

```sh
./gradlew :app:assembleDebug
./gradlew detekt ktlintCheck test :app:lintDebug
./gradlew connectedDebugAndroidTest   # bağlı cihaz veya sanal cihaz ister
```

İmzalı sürüm için `KEYSTORE_FILE` ve `KEYSTORE_PASSWORD` ortam değişkenleri verilir (alias `yanlisdefteri`); yoksa `assembleRelease` imzasız APK üretir. Sürüm APK'sı yalnız ARM içindir, `-PextraAbi=x86_64` ile genişletilir.

Yapı için [docs/mimari.md](docs/mimari.md).

## Gizlilik

Sunucu yoktur, kayıtlar telefonda durur ve Android yedeğine girmez. Yapay zekâ servisinin adresi ve anahtarı uygulamanın ayarlarından girilir, bu depoda yer almaz. Yapay zekâ bağlandığında soru fotoğrafının küçültülmüş hâli o adrese gönderilir.

## Lisanslar

Lexend yazı tipi SIL Open Font License 1.1 ile dağıtılır: [lexend-OFL.txt](app/src/main/assets/licenses/lexend-OFL.txt).
