package com.ensar.kedisaati;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gram altın, dolar ve euro (TL) fiyatları. 15 dakikada bir yenilenir.
 * Kaynak: Truncgil Finans (finans.truncgil.com/today.json).
 * Yedek: dolar ve euro için TCMB günlük kurları (tcmb.gov.tr/kurlar/today.xml).
 */
public class FinansServisi {

    public static class Kur {
        public final String ad;
        public final double satis;
        public final String degisim; // "%0,13" gibi; yoksa null
        Kur(String ad, double satis, String degisim) { this.ad = ad; this.satis = satis; this.degisim = degisim; }
        public boolean dustu() { return degisim != null && degisim.contains("-"); }
    }

    public static class Durum {
        public Kur altin, dolar, euro;
        public String guncelleme = "";
        public String kaynak = "";
    }

    private static final long YENILEME_MS = 15 * 60_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile Durum son;
    private boolean calisiyor;

    private final Runnable yenile = new Runnable() {
        @Override public void run() {
            if (!calisiyor) return;
            new Thread(FinansServisi.this::indir, "finans").start();
            handler.postDelayed(this, YENILEME_MS);
        }
    };

    public Durum son() { return son; }

    public void baslat() { calisiyor = true; handler.removeCallbacks(yenile); handler.post(yenile); }

    public void durdur() { calisiyor = false; handler.removeCallbacksAndMessages(null); }

    private void indir() {
        try {
            JSONObject j = new JSONObject(oku("https://finans.truncgil.com/today.json"));
            Durum d = new Durum();
            d.altin = kur(j, "gram-altin", "Gram altın");
            d.dolar = kur(j, "USD", "Dolar");
            d.euro = kur(j, "EUR", "Euro");
            String t = j.optString("Update_Date", "");
            d.guncelleme = t.length() >= 16 ? t.substring(11, 16) : t;
            d.kaynak = "Truncgil";
            if (d.dolar != null || d.altin != null) { son = d; return; }
        } catch (Exception e) {
            Log.w("KediSaati", "Truncgil alınamadı", e);
        }
        try {
            // Yedek: TCMB (sadece dolar ve euro, günlük)
            String x = oku("https://www.tcmb.gov.tr/kurlar/today.xml");
            Durum d = new Durum();
            d.dolar = tcmb(x, "USD", "Dolar");
            d.euro = tcmb(x, "EUR", "Euro");
            Matcher m = Pattern.compile("Tarih=\"([^\"]+)\"").matcher(x);
            d.guncelleme = m.find() ? m.group(1) : "";
            d.kaynak = "TCMB";
            if (son != null && son.altin != null) d.altin = son.altin; // eski altın değeri kalsın
            son = d;
        } catch (Exception e) {
            Log.w("KediSaati", "TCMB alınamadı", e);
        }
    }

    private static Kur kur(JSONObject j, String anahtar, String ad) {
        JSONObject o = j.optJSONObject(anahtar);
        if (o == null) return null;
        double satis = sayi(o.optString("Satış", o.optString("Satis", "")));
        if (Double.isNaN(satis)) return null;
        String deg = o.optString("Değişim", o.optString("Degisim", null));
        return new Kur(ad, satis, deg);
    }

    private static Kur tcmb(String xml, String kod, String ad) {
        Matcher m = Pattern.compile("CurrencyCode=\"" + kod + "\"[\\s\\S]*?<ForexSelling>([0-9.]+)</ForexSelling>").matcher(xml);
        return m.find() ? new Kur(ad, Double.parseDouble(m.group(1)), null) : null;
    }

    /** "5.994,53" → 5994.53 */
    private static double sayi(String s) {
        try { return Double.parseDouble(s.replace(".", "").replace(",", ".").trim()); }
        catch (Exception e) { return Double.NaN; }
    }

    static String oku(String adres) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(adres).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(10_000);
        c.setRequestProperty("User-Agent", "KediSaati/3 (Android)");
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String satir;
            while ((satir = r.readLine()) != null) sb.append(satir).append('\n');
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }
}
