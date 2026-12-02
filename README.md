# Kedi Saati

Android masaüstü saati: solda canlı siyah kedi, sağda dijital saat.
Oda ışığı sönünce kedi uykuya dalar, ekran kısılır, saat loş kehribar renge döner.
Işık açılınca kedi uyanır ve beklemeye döner.

## Telefona kurma

1. Android Studio'yu aç → **Open** → bu `KediSaati` klasörünü seç.
2. İlk açılışta Gradle eşitlemesi biter, bekle (internet gerekir).
3. Telefonda **Geliştirici seçenekleri → USB hata ayıklama**'yı aç, USB ile bağla.
4. Üstteki yeşil ▶ (Run) düğmesine bas. Uygulama "Kedi Saati" adıyla kurulur.

APK dosyası istersen: **Build → Generate App Bundles or APKs → Generate APKs**.
Çıkan dosya: `app/build/outputs/apk/debug/app-debug.apk`.

## Nasıl çalışır

- Telefon yatay tutulur. Kedi solda, saat sağdadır.
- **Işık sensörü** odanın ne kadar aydınlık olduğunu okur:
  - 6 lux altına inip 3 sn orada kalırsa → karanlık (kedi uyur).
  - 15 lux üstüne çıkıp 1,5 sn kalırsa → aydınlık (kedi uyanır).
  - Kedi, oynayan klip bitince yeni duruma geçer (en fazla ~6 sn gecikme).
- Telefonda ışık sensörü yoksa 23:00–07:00 arası gece sayılır.
- Beklerken 45–120 saniyede bir göz kırpar ya da saate bakar.
  Her saat başı bir kez saate bakar.
- Gece 00:00–06:00 arası ışık açılıp uyandırılırsa bir kez "gece huysuzluğu" yapar.
- Ekran hiç kapanmaz. Şarja takılı kullanman önerilir.

## Test jestleri

- **Çift dokun:** ışık modunu değiştirir → zorla karanlık → zorla aydınlık → otomatik.
- **Uzun bas:** sensörün o anki lux değerini ve eşikleri gösterir.

## Ayarlar (koddan)

| Ne | Dosya | Değişken |
|---|---|---|
| Karanlık / aydınlık eşikleri, bekleme süreleri | `IsikIzleyici.java` | `KARANLIK_LUX`, `AYDINLIK_LUX`, `KARARMA_SURESI_MS`, `AYDINLANMA_SURESI_MS` |
| Gece ekran parlaklığı | `MainActivity.java` | `GECE_PARLAKLIK` (0–1) |
| Saat renkleri | `MainActivity.java` | `GUNDUZ_RENK`, `GECE_RENK` |
| Varyasyon sıklığı, gece saatleri | `KediYonetmen.java` | `VARYASYON_MIN_MS`, `VARYASYON_MAX_MS`, `GECE_*` |

Odanda kedi gereksiz yere uyuyor ya da uyanmıyorsa uzun basıp lux değerine bak,
eşikleri ona göre değiştir.

## Klipler

`app/src/main/res/raw/` içinde, sessiz, 1280×720, 24 fps, arka planı saf siyah:

| Dosya | Kaynak klip |
|---|---|
| bekleme.mp4 | 01_bekleme |
| uykuya_gecis.mp4 | 02_uykuya_gecis |
| uyku_dongusu.mp4 | 03_uyku_dongusu |
| uyanma.mp4 | 04_uyanma |
| goz_kirpma.mp4 | 05_goz_kirpma |
| saate_bakis.mp4 | 06_saate_bakis |
| gece_huysuzlugu.mp4 | 07_gece_huysuzlugu |
