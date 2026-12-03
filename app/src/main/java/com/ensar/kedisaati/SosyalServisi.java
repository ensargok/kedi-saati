package com.ensar.kedisaati;

import android.content.Context;
import android.content.SharedPreferences;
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

/**
 * "Tarihin Sıfır Noktası" takipçi sayıları.
 *  - YouTube: resmi YouTube Data API (ayarlardan girilen API anahtarıyla). Sayı YouTube'da 3 haneye yuvarlanır.
 *  - Instagram: resmi bir servis yok; Instagram'ın herkese açık profil adresinden okunur.
 *    Instagram bazen engeller; o zaman en son bilinen sayı gösterilir.
 *  - Facebook: otomatik okunamaz; ayarlardan elle girilir.
 * Son bilinen değerler kaydedilir, uygulama yeniden açılınca hemen görünür.
 */
public class SosyalServisi {

    static final String YOUTUBE_KULLANICI = "@tarihinsifirnoktasitr";
    static final String INSTAGRAM_KULLANICI = "tarihinsifirnoktasitr";
    static final String KANAL_ADI = "Tarihin Sıfır Noktası";

    private static final String DOSYA = "kedi_sosyal";
    private static final long YENILEME_MS = 30 * 60_000L;

    private final Context ctx;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean calisiyor;

    public long youtube = -1, instagram = -1;
    public long youtubeZamani, instagramZamani;

    private final Runnable yenile = new Runnable() {
        @Override public void run() {
            if (!calisiyor) return;
            new Thread(SosyalServisi.this::indir, "sosyal").start();
            handler.postDelayed(this, YENILEME_MS);
        }
    };

    public SosyalServisi(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        SharedPreferences p = this.ctx.getSharedPreferences(DOSYA, Context.MODE_PRIVATE);
        youtube = p.getLong("yt", -1);
        instagram = p.getLong("ig", -1);
        youtubeZamani = p.getLong("yt_t", 0);
        instagramZamani = p.getLong("ig_t", 0);
    }

    /** Facebook takipçi sayısı (ayarlardan elle), yoksa -1. */
    public long facebook() { return Ayarlar.facebookTakipci(ctx); }

    public boolean gosterilecekVeriVar() { return youtube >= 0 || instagram >= 0 || facebook() >= 0; }

    public void baslat() { calisiyor = true; handler.removeCallbacks(yenile); handler.post(yenile); }

    public void durdur() { calisiyor = false; handler.removeCallbacksAndMessages(null); }

    /** Ayarlar değişince hemen yenile. */
    public void simdiYenile() { if (calisiyor) new Thread(this::indir, "sosyal").start(); }

    private void indir() {
        String anahtar = Ayarlar.youtubeAnahtari(ctx);
        if (!anahtar.isEmpty()) {
            try {
                String js = FinansServisi.oku("https://www.googleapis.com/youtube/v3/channels?part=statistics&forHandle="
                        + java.net.URLEncoder.encode(YOUTUBE_KULLANICI, "UTF-8") + "&key=" + anahtar);
                JSONArray items = new JSONObject(js).optJSONArray("items");
                if (items != null && items.length() > 0) {
                    JSONObject st = items.getJSONObject(0).getJSONObject("statistics");
                    if (!st.optBoolean("hiddenSubscriberCount", false)) {
                        youtube = st.getLong("subscriberCount");
                        youtubeZamani = System.currentTimeMillis();
                    }
                }
            } catch (Exception e) {
                Log.w("KediSaati", "YouTube alınamadı", e);
            }
        }
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(
                    "https://i.instagram.com/api/v1/users/web_profile_info/?username=" + INSTAGRAM_KULLANICI).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setRequestProperty("x-ig-app-id", "936619743392459");
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36");
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String satir;
                while ((satir = r.readLine()) != null) sb.append(satir);
            } finally {
                c.disconnect();
            }
            JSONObject u = new JSONObject(sb.toString()).getJSONObject("data").getJSONObject("user");
            instagram = u.getJSONObject("edge_followed_by").getLong("count");
            instagramZamani = System.currentTimeMillis();
        } catch (Exception e) {
            Log.w("KediSaati", "Instagram alınamadı (son bilinen sayı kullanılacak)", e);
        }
        ctx.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).edit()
                .putLong("yt", youtube).putLong("ig", instagram)
                .putLong("yt_t", youtubeZamani).putLong("ig_t", instagramZamani).apply();
    }

    /** 12345 → "12,3 B", 1234567 → "1,23 Mn", 987 → "987" */
    public static String kisa(long n) {
        if (n < 0) return "—";
        if (n < 10_000) return String.format(java.util.Locale.getDefault(), "%,d", n);
        if (n < 1_000_000) return String.format(java.util.Locale.getDefault(), "%.1f B", n / 1000.0);
        return String.format(java.util.Locale.getDefault(), "%.2f Mn", n / 1_000_000.0);
    }
}
