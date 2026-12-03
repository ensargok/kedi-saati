package com.ensar.kedisaati;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Kozlu (Zonguldak) için hava durumunu Open-Meteo'dan alır (ücretsiz, anahtar gerekmez).
 * 15 dakikada bir yeniler.
 */
public class HavaServisi {

    public static final String YER = "Kozlu";
    private static final double ENLEM = 41.44;
    private static final double BOYLAM = 31.75;
    private static final long YENILEME_MS = 15 * 60_000L;

    // Tepki eşikleri
    static final double SOGUK_ESIK = 5;      // °C ve altı
    static final double SICAK_ESIK = 30;     // °C ve üstü
    static final double RUZGAR_ESIK = 35;    // km/s ve üstü (maks.)

    public interface Dinleyici { void havaGeldi(Durum d); }

    public enum Tur { ACIK, PARCALI, BULUTLU, SIS, CISELEME, YAGMUR, KAR, FIRTINA }

    /** Anlık ve yarınki hava. */
    public static class Durum {
        public double sicaklik;
        public int kod;
        public double ruzgar;
        public int yarinKod;
        public double yarinMax, yarinMin, yarinRuzgar;
        /** 7 günlük tahmin (bugün dahil) */
        public long[] gunler = new long[0];   // her günün tarihi (ms)
        public int[] gunKod = new int[0];
        public double[] gunMax = new double[0], gunMin = new double[0];
        /** Bugünün gün doğumu ve batımı (ms), yoksa 0 */
        public long gunDogumu, gunBatimi, yarinGunDogumu;

        public Tur tur() { return HavaServisi.tur(kod); }
        public Tur yarinTur() { return HavaServisi.tur(yarinKod); }

        public String durumMetni() { return metin(kod); }

        /** Hava sahnesinde kedinin vereceği tepki: yarının havasına göre. */
        public Klip tepki() {
            Tur t = yarinTur();
            if (t == Tur.FIRTINA) return Klip.HAVA_GOK_GURULTULU;
            if (t == Tur.KAR) return Klip.HAVA_KARLI;
            if (t == Tur.YAGMUR || t == Tur.CISELEME) return Klip.HAVA_YAGMURLU;
            if (t == Tur.SIS) return Klip.HAVA_SISLI;
            if (yarinRuzgar >= RUZGAR_ESIK) return Klip.HAVA_RUZGARLI;
            if (yarinMin <= SOGUK_ESIK) return Klip.HAVA_SOGUK;
            if (yarinMax >= SICAK_ESIK) return Klip.HAVA_COK_SICAK;
            return Klip.HAVA_GUNESLI;
        }

        public String yarinBaslik() {
            switch (tepki()) {
                case HAVA_GOK_GURULTULU: return "Yarın " + YER + "'da gök gürültülü sağanak var";
                case HAVA_KARLI: return "Yarın " + YER + "'ya kar yağacak";
                case HAVA_YAGMURLU: return yarinTur() == Tur.CISELEME
                        ? "Yarın " + YER + "'da çiseleme var" : "Yarın " + YER + "'da yağmur var";
                case HAVA_SISLI: return "Yarın " + YER + " sisli olacak";
                case HAVA_RUZGARLI: return "Yarın " + YER + "'da sert rüzgâr var";
                case HAVA_SOGUK: return "Yarın " + YER + "'da hava soğuk";
                case HAVA_COK_SICAK: return "Yarın " + YER + "'da hava çok sıcak";
                default:
                    return yarinTur() == Tur.BULUTLU
                            ? "Yarın " + YER + " bulutlu ama sakin" : "Yarın " + YER + "'da hava güzel";
            }
        }

        /** Kedinin solunda büyük yazılacak tek kelimelik durum. */
        public String yarinKisaBaslik() {
            switch (tepki()) {
                case HAVA_GOK_GURULTULU: return "Fırtınalı";
                case HAVA_KARLI: return "Karlı";
                case HAVA_YAGMURLU: return yarinTur() == Tur.CISELEME ? "Çiseleme" : "Yağmurlu";
                case HAVA_SISLI: return "Sisli";
                case HAVA_RUZGARLI: return "Rüzgârlı";
                case HAVA_SOGUK: return "Soğuk";
                case HAVA_COK_SICAK: return "Çok sıcak";
                default:
                    Tur t = yarinTur();
                    return t == Tur.BULUTLU ? "Bulutlu" : t == Tur.PARCALI ? "Parçalı bulutlu" : "Güneşli";
            }
        }

        /** Kedinin solunda, büyük yazının altındaki kısa not. */
        public String yarinNot() {
            switch (tepki()) {
                case HAVA_GOK_GURULTULU: return "Dışarıda uzun kalma";
                case HAVA_KARLI: return "Kalın giyin";
                case HAVA_YAGMURLU: return "Şemsiyeni unutma";
                case HAVA_SISLI: return "Görüş az, dikkatli ol";
                case HAVA_RUZGARLI: return String.format(Locale.getDefault(), "Rüzgâr %d km/s", Math.round(yarinRuzgar));
                case HAVA_SOGUK: return "Sıkı giyin";
                case HAVA_COK_SICAK: return "Bol su iç";
                default: return "Keyifli bir gün";
            }
        }

        public String yarinAlt() {
            String derece = String.format(Locale.getDefault(), "%d° / %d°",
                    Math.round(yarinMax), Math.round(yarinMin));
            String not;
            switch (tepki()) {
                case HAVA_GOK_GURULTULU: not = "Dışarıda uzun kalma"; break;
                case HAVA_KARLI: not = "Kalın giyin, yollar kaygan olabilir"; break;
                case HAVA_YAGMURLU: not = "Şemsiyeni unutma"; break;
                case HAVA_SISLI: not = "Görüş az, dikkatli ol"; break;
                case HAVA_RUZGARLI: not = String.format(Locale.getDefault(), "Rüzgâr %d km/s'ye kadar", Math.round(yarinRuzgar)); break;
                case HAVA_SOGUK: not = "Sıkı giyin"; break;
                case HAVA_COK_SICAK: not = "Bol su iç, gölgede kal"; break;
                default: not = "Keyifli bir gün"; break;
            }
            return derece + "  ·  " + not;
        }

        public String yarinKisa() {
            return String.format(Locale.getDefault(), "Yarın: %s · %d° / %d°",
                    metin(yarinKod).toLowerCase(new Locale("tr", "TR")), Math.round(yarinMax), Math.round(yarinMin));
        }
    }

    private final Dinleyici dinleyici;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile Durum son;
    private boolean calisiyor;

    private final Runnable yenile = new Runnable() {
        @Override public void run() {
            if (!calisiyor) return;
            new Thread(HavaServisi.this::indir, "hava").start();
            handler.postDelayed(this, YENILEME_MS);
        }
    };

    public HavaServisi(Dinleyici dinleyici) { this.dinleyici = dinleyici; }

    public Durum son() { return son; }

    public void baslat() {
        calisiyor = true;
        handler.removeCallbacks(yenile);
        handler.post(yenile);
    }

    public void durdur() {
        calisiyor = false;
        handler.removeCallbacksAndMessages(null);
    }

    private void indir() {
        String adres = String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f"
                        + "&current=temperature_2m,weather_code,wind_speed_10m"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,wind_speed_10m_max,sunrise,sunset"
                        + "&timezone=Europe%%2FIstanbul&forecast_days=7", ENLEM, BOYLAM);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(adres).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String satir;
                while ((satir = r.readLine()) != null) sb.append(satir);
            }
            JSONObject j = new JSONObject(sb.toString());
            JSONObject cur = j.getJSONObject("current");
            JSONObject daily = j.getJSONObject("daily");
            Durum d = new Durum();
            d.sicaklik = cur.getDouble("temperature_2m");
            d.kod = cur.getInt("weather_code");
            d.ruzgar = cur.getDouble("wind_speed_10m");
            JSONArray kod = daily.getJSONArray("weather_code");
            int i = kod.length() > 1 ? 1 : 0;
            d.yarinKod = kod.getInt(i);
            d.yarinMax = daily.getJSONArray("temperature_2m_max").getDouble(i);
            d.yarinMin = daily.getJSONArray("temperature_2m_min").getDouble(i);
            d.yarinRuzgar = daily.getJSONArray("wind_speed_10m_max").getDouble(i);
            int n = kod.length();
            JSONArray zaman = daily.getJSONArray("time");
            JSONArray mx = daily.getJSONArray("temperature_2m_max"), mn = daily.getJSONArray("temperature_2m_min");
            d.gunler = new long[n]; d.gunKod = new int[n]; d.gunMax = new double[n]; d.gunMin = new double[n];
            java.text.SimpleDateFormat gunBicimi = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
            java.text.SimpleDateFormat saatBicimi = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
            for (int g = 0; g < n; g++) {
                d.gunler[g] = gunBicimi.parse(zaman.getString(g)).getTime();
                d.gunKod[g] = kod.getInt(g);
                d.gunMax[g] = mx.getDouble(g);
                d.gunMin[g] = mn.getDouble(g);
            }
            JSONArray dogus = daily.getJSONArray("sunrise"), batis = daily.getJSONArray("sunset");
            d.gunDogumu = saatBicimi.parse(dogus.getString(0)).getTime();
            d.gunBatimi = saatBicimi.parse(batis.getString(0)).getTime();
            if (dogus.length() > 1) d.yarinGunDogumu = saatBicimi.parse(dogus.getString(1)).getTime();
            son = d;
            handler.post(() -> { if (calisiyor) dinleyici.havaGeldi(d); });
        } catch (Exception e) {
            Log.w("KediSaati", "Hava durumu alınamadı", e);
            // 2 dakika sonra bir daha dene
            handler.postDelayed(() -> { if (calisiyor) new Thread(this::indir, "hava").start(); }, 120_000);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    // WMO hava kodları
    static Tur tur(int k) {
        if (k == 0 || k == 1) return Tur.ACIK;
        if (k == 2) return Tur.PARCALI;
        if (k == 3) return Tur.BULUTLU;
        if (k == 45 || k == 48) return Tur.SIS;
        if (k >= 51 && k <= 57) return Tur.CISELEME;
        if ((k >= 61 && k <= 67) || (k >= 80 && k <= 82)) return Tur.YAGMUR;
        if ((k >= 71 && k <= 77) || k == 85 || k == 86) return Tur.KAR;
        if (k >= 95) return Tur.FIRTINA;
        return Tur.BULUTLU;
    }

    static String metin(int k) {
        switch (tur(k)) {
            case ACIK: return k == 0 ? "Açık" : "Az bulutlu";
            case PARCALI: return "Parçalı bulutlu";
            case SIS: return "Sisli";
            case CISELEME: return "Çiseleme";
            case YAGMUR: return k >= 80 ? "Sağanak" : "Yağmurlu";
            case KAR: return "Karlı";
            case FIRTINA: return "Gök gürültülü";
            default: return "Bulutlu";
        }
    }
}
