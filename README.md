# Kedi Saati

Android masaüstü saati: solda canlı siyah kedi, sağda büyük kehribar LED saat ve Kozlu hava durumu.

## Neler yapar

- **Gece:** Oda karardığında (≈1,5 lux altı) kedi uykuya dalar, ekran %5 parlaklığa iner, saat loş kehribara döner. Işık açılınca (≈4 lux üstü) kedi uyanır.
- **Hava sahnesi (her dakika, kedi uyanıkken):** Saat küçülüp sol üst köşeye gider. Kedi ekranın ortasına yürür ve **yarının** Kozlu havasına göre tepki verir. Altta büyük yazıyla tahmin çıkar ("Yarın Kozlu'da yağmur var").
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
- **Gürültü:** Ses odanın sessizlik seviyesinin ayarlanan dB üstüne çıkınca kedi kulaklık takar; en fazla 40 sn takılı kalır, çıkardıktan sonra 3 dk gürültüye tepki vermez. Uzun süren sabit ses (TV gibi) ~1 dk sonra normal sayılır.
- **Boş anlar:** 40–100 sn'de bir göz kırpar, saate bakar, etrafında kelebekler uçar ya da önünden fare geçer. Her saat başı saate bakar. Gece 00–06 arası uyandırılırsa huysuzlanır.

## Sürüm 3.4 — Sevme bölümü

Kedi ~10 dakikada bir (ya da ekranı okşamaya başlayınca hemen) ortaya yürür, "Benimle ilgilen 🥺" der.
Parmağını ekranda aşağı yukarı gezdirdikçe kalpler uçar, kedi gözlerini kapatıp gülümser; ~6 okşamadan sonra
sırt üstü yatıp "Seni çok seviyorum 💕" der. 30 sn içinde sevilmezse "Hıh… 😿" deyip küser ve yerine döner.

## Sürüm 3.1

- **Bilgi panelleri (~2 dk'da bir, sırayla, saatin yerinde):**
  - Döviz: gram altın, dolar, euro ve değişim (kedi gözlüklü gazete okur). Kaynak: Truncgil Finans; yedek: TCMB.
  - 7 günlük Kozlu havası (kedi patisini uzatır).
  - Takipçiler, "Tarihin Sıfır Noktası" (kedi kalp gönderir): YouTube (ayarlara API anahtarı girilince), Instagram (otomatik, engellenirse son bilinen), Facebook (elle).
- **Gün batımı / doğumu:** kedi pencereye bakar, saat yazılır. Ana ekranda gün batımı saati.
- **Su hatırlatıcısı:** 09:30–21:30 arası 2 saatte bir; kedi kabından su içer, sağda sarı ve büyük "Su içme vakti" yazar. Ayarlardan "şimdi dene" ile denenebilir.
- **Yeni boş anlar:** balon, serçe, hediye kutusu. **Uykuda rüya** (~4 dk'da bir).

## Sürüm 3.0

- **Her saat başı:** son 10 saniyede büyük geri sayım; saat başında kedi Noel Baba şapkası takar, konfeti uçar, bir dakika kutlar ("Saat 11:00!", gece yarısı "Yeni gün başladı!", 1 Ocak'ta "Mutlu yıllar!"). Kedi uyurken yapılmaz.
- **07:00** Günaydın ve gerinme · **12:00** ağzında mama kabıyla bir dakika bekler ("Acıktım…") · **15:00** "Kahve molası".
- **Boş anlar (13):** kelebek, fare, yumak, lazer, saate pati, kutu, ekrana tıklama, temizlenme, kulak kaşıma, uyuklama, mama kabı, göz kırpma, saate bakış — her turda hepsi bir kez, karışık sırayla.
- **Dokun:** kedi göz kırpar. **Ayarlar:** saat rengi seçilebilir.

## Ayarlar

Sol üstteki dişli simgesine dokun:
- **Ses (desibel):** kedi, ses odanın sessizlik seviyesinin kaç dB üstüne çıkınca kulaklık taksın (5–35, varsayılan 15).
- **Işık seviyesi:** oda kaç lux'un altına inince kedi uyusun (0–30, varsayılan 1,5). Uyanma eşiği otomatik biraz yukarıdadır.

Panelde anlık ses ve ışık ölçümü görünür; ayarlar kaydedilir.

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

## Gürültü algılama

Sabit desibel yerine odanın sessizlik seviyesi (taban) sürekli öğrenilir. Ses tabanın 15 dB üstüne
1 sn çıkarsa kedi kulaklık takar, tabanın 5 dB üstünün altında 5 sn kalınca çıkarır.
Hassasiyet: `SesIzleyici.TETIK_FARK_DB` (küçük = daha hassas).
