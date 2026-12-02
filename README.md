# Kedi Saati

Android masaüstü saati: solda canlı siyah kedi, sağda büyük kehribar LED saat ve Kozlu hava durumu.

## Neler yapar

- **Gece:** Oda karardığında (≈1,5 lux altı) kedi uykuya dalar, ekran %5 parlaklığa iner, saat loş kehribara döner. Işık açılınca (≈4 lux üstü) kedi uyanır.
- **Hava sahnesi (her dakika):** Saat küçülüp sol üst köşeye gider. Kedi ekranın ortasına yürür ve **yarının** Kozlu havasına göre tepki verir. Altta büyük yazıyla tahmin çıkar ("Yarın Kozlu'da yağmur var").
  | Yarın | Kedinin tepkisi |
  |---|---|
  | Gök gürültülü | İrkilip başını patileriyle örter, tek gözle bakar |
  | Karlı | Kar tanesini izler, burnuna konunca hapşırır |
  | Yağmurlu / çiseleme | Damlaları yakalamaya çalışır, ıslak patisini silkeler |
  | Sisli | Sisin içinden önce gözleri görünür, havayı koklar |
  | Rüzgârlı (≥35 km/s) | Bıyıkları savrulur, kuyruğunu patisinin altına sıkıştırır |
  | Soğuk (en düşük ≤5°) | Tüyleri kabarır, titrer, kuyruğunu ayaklarına sarar |
  | Çok sıcak (en yüksek ≥30°) | Yere yayılır, vantilatörün önünde serinler |
  | Diğer | Keyifle gerinir |
- **Gürültü:** Oda sesi ≈55 dB'yi 1,5 sn geçerse kedi sinirlenip kulaklık takar; 10 sn sessizlik olunca çıkarır. Ses kaydedilmez, sadece seviye ölçülür.
- **Boş anlar:** 40–100 sn'de bir göz kırpar, saate bakar, etrafında kelebekler uçar ya da önünden fare geçer. Her saat başı saate bakar. Gece 00–06 arası uyandırılırsa huysuzlanır.

## Test jestleri

- **Çift dokun:** ışık modu → zorla karanlık → zorla aydınlık → otomatik
- **Uzun bas:** ışık (lux), ses (dB) ve yarının tahmini
- **Üç parmakla dokun:** hava sahnesini hemen başlat

## Ayarlar (koddan)

| Ne | Dosya | Değişken |
|---|---|---|
| Işık eşikleri | `IsikIzleyici.java` | `KARANLIK_LUX`, `AYDINLIK_LUX` |
| Ses eşiği, kalibrasyon | `SesIzleyici.java` | `ESIK_DB`, `KALIBRASYON` |
| Hava sahnesi sıklığı | `KediYonetmen.java` | `HAVA_SAHNESI_ARALIK_MS` |
| Konum, tepki eşikleri | `HavaServisi.java` | `ENLEM`, `BOYLAM`, `SOGUK_ESIK`, `SICAK_ESIK`, `RUZGAR_ESIK` |
| Renkler, gece parlaklığı | `MainActivity.java` | `LED_GUNDUZ`, `LED_GECE`, `GECE_PARLAKLIK` |

## Derleme

Depoya her gönderimde GitHub Actions APK'yı derler ve `apk` dalına `KediSaati.apk` olarak koyar.
Elle: Android Studio → Build → Generate APKs.

## Kaynaklar

- Hava durumu: [Open-Meteo](https://open-meteo.com) (ücretsiz, anahtarsız)
- LED saat fontu: DSEG7 Classic, SIL Open Font License (`lisanslar/DSEG-OFL.txt`)
- Kedi animasyonları: Google Flow (Omni 1.2 Flash), ilk/son kare interpolasyonu

## Ses efektleri (2.1)

Kliplere kısa sesler eşlik eder; oda karanlıkken hiç ses çalmaz. **İki parmakla dokun:** efektleri aç/kapat.
Uygulamanın kendi sesi çalarken gürültü ölçümü durur, böylece kedi kendi sesine kulaklık takmaz.

- Kedi sesleri (miyav, mırlama): Kerzoven, [Cat Purr & Meow](https://opengameart.org/content/cat-purr-meow), CC0
- Yağmur, gök gürültüsü, rüzgâr, vantilatör, sis, kelebek, fare, hapşırık: uygulama için sentezlendi

## Gürültü algılama (2.1)

Sabit desibel yerine odanın sessizlik seviyesi (taban) sürekli öğrenilir. Ses tabanın 10 dB üstüne
1 sn çıkarsa kedi kulaklık takar, tabanın 5 dB üstünün altında 5 sn kalınca çıkarır.
Hassasiyet: `SesIzleyici.TETIK_FARK_DB` (küçük = daha hassas).
