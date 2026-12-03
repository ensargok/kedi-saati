package com.ensar.kedisaati;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;

/**
 * Ayarlar paneli: gürültü (desibel), ışık eşiği, saat rengi ve takipçi ayarları. Değerler kaydedilir.
 *
 * - Ses: kedi, ses odanın sessizlik seviyesinin bu kadar dB üstüne çıkınca kulaklık takar.
 * - Işık: oda bu lux değerinin altına inince kedi uyur; uyanma eşiği otomatik biraz yukarıdadır.
 */
public class Ayarlar {

    private static final String DOSYA = "kedi_ayarlar";
    private static final String SES = "ses_fark_db";
    private static final String ISIK = "karanlik_lux";
    private static final String RENK = "saat_rengi";
    private static final String YT_ANAHTAR = "youtube_anahtar";
    private static final String FB_SAYI = "facebook_takipci";

    public static String youtubeAnahtari(Context c) {
        return c.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).getString(YT_ANAHTAR, "").trim();
    }

    public static long facebookTakipci(Context c) {
        return c.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).getLong(FB_SAYI, -1);
    }

    /** Saat rengi seçenekleri (ad, renk). */
    static final String[] RENK_ADLARI = {"Kehribar", "Kırmızı", "Yeşil", "Mavi", "Beyaz", "Mor", "Pembe"};
    static final int[] RENKLER = {
            Color.rgb(0xFF, 0xB5, 0x4A), Color.rgb(0xFF, 0x4A, 0x3D), Color.rgb(0x4C, 0xFF, 0x7A),
            Color.rgb(0x4A, 0xB8, 0xFF), Color.rgb(0xF2, 0xF2, 0xF2), Color.rgb(0xC7, 0x7D, 0xFF),
            Color.rgb(0xFF, 0x7A, 0xC6)};

    static final float VARSAYILAN_SES = 15f;
    static final float VARSAYILAN_ISIK = 1.5f;

    // Kaydırıcı aralıkları
    private static final int SES_MIN = 5, SES_MAX = 35;          // dB
    private static final float ISIK_ADIM = 0.5f, ISIK_MAX = 30f; // lux

    /** Kayıtlı ayarları sensör sınıflarına uygular. Uygulama açılırken çağrılır. */
    public static void yukle(Context c) {
        SharedPreferences p = c.getSharedPreferences(DOSYA, Context.MODE_PRIVATE);
        sesAyarla(p.getFloat(SES, VARSAYILAN_SES));
        isikAyarla(p.getFloat(ISIK, VARSAYILAN_ISIK));
        renkAyarla(p.getInt(RENK, RENKLER[0]));
    }

    private static void renkAyarla(int renk) {
        MainActivity.LED_GUNDUZ = renk;
        // Gece rengi: aynı rengin loş, biraz sıcak hali
        MainActivity.LED_GECE = Color.rgb(Math.round(Color.red(renk) * 0.55f),
                Math.round(Color.green(renk) * 0.42f), Math.round(Color.blue(renk) * 0.4f));
    }

    private static void sesAyarla(float fark) { SesIzleyici.TETIK_FARK_DB = fark; }

    private static void isikAyarla(float karanlik) {
        IsikIzleyici.KARANLIK_LUX = karanlik;
        IsikIzleyici.AYDINLIK_LUX = Math.max(karanlik + 2.5f, karanlik * 2f);
    }

    private static void kaydet(Context c) {
        c.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).edit()
                .putFloat(SES, SesIzleyici.TETIK_FARK_DB)
                .putFloat(ISIK, IsikIzleyici.KARANLIK_LUX)
                .putInt(RENK, MainActivity.LED_GUNDUZ)
                .apply();
    }

    /** Paneli açar; açıkken anlık ses ve ışık değerleri her yarım saniyede güncellenir. */
    public static void goster(Activity a, SesIzleyici ses, IsikIzleyici isik, Runnable kapaninca, Runnable renkDegisti,
                              Runnable suDene) {
        float dp = a.getResources().getDisplayMetrics().density;
        int yazi = Color.rgb(0xE9, 0xDC, 0xC6);
        int led = Color.rgb(0xFF, 0xB5, 0x4A);

        LinearLayout kok = new LinearLayout(a);
        kok.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(24 * dp);
        kok.setPadding(pad, Math.round(12 * dp), pad, Math.round(8 * dp));

        // --- Ses ---
        TextView sesBaslik = baslik(a, "Ses (desibel)", yazi);
        TextView sesDeger = deger(a, led);
        SeekBar sesCubuk = new SeekBar(a);
        sesCubuk.setMax(SES_MAX - SES_MIN);
        sesCubuk.setProgress(Math.round(SesIzleyici.TETIK_FARK_DB) - SES_MIN);
        TextView sesCanli = aciklama(a, yazi);
        TextView sesNot = aciklama(a, yazi);
        sesNot.setText("Kedi, ses odanın sessizlik seviyesinin bu kadar üstüne çıkınca kulaklık takar. "
                + "Sola: daha hassas · Sağa: daha az hassas");

        // --- Işık ---
        TextView isikBaslik = baslik(a, "Işık seviyesi", yazi);
        isikBaslik.setPadding(0, Math.round(22 * dp), 0, 0);
        TextView isikDeger = deger(a, led);
        SeekBar isikCubuk = new SeekBar(a);
        isikCubuk.setMax(Math.round(ISIK_MAX / ISIK_ADIM));
        isikCubuk.setProgress(Math.round(IsikIzleyici.KARANLIK_LUX / ISIK_ADIM));
        TextView isikCanli = aciklama(a, yazi);
        TextView isikNot = aciklama(a, yazi);
        isikNot.setText("Oda bu değerin altına inince kedi uyur. "
                + "Sola: sadece tam karanlıkta uyur · Sağa: loş ışıkta da uyur");

        // --- Saat rengi ---
        TextView renkBaslik = baslik(a, "Saat rengi", yazi);
        renkBaslik.setPadding(0, Math.round(22 * dp), 0, Math.round(8 * dp));
        LinearLayout renkSatiri = new LinearLayout(a);
        renkSatiri.setOrientation(LinearLayout.HORIZONTAL);
        TextView renkAdi = aciklama(a, yazi);
        View[] kutular = new View[RENKLER.length];
        int kutu = Math.round(36 * dp), bosluk = Math.round(8 * dp);
        Runnable secimiGoster = () -> {
            for (int i = 0; i < RENKLER.length; i++) {
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                g.setColor(RENKLER[i]);
                boolean secili = RENKLER[i] == MainActivity.LED_GUNDUZ;
                g.setStroke(Math.round((secili ? 3 : 1) * dp), secili ? Color.WHITE : Color.argb(80, 255, 255, 255));
                kutular[i].setBackground(g);
                if (secili) renkAdi.setText(RENK_ADLARI[i]);
            }
        };
        for (int i = 0; i < RENKLER.length; i++) {
            View k = new View(a);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(kutu, kutu);
            lp.rightMargin = bosluk;
            k.setLayoutParams(lp);
            k.setContentDescription(RENK_ADLARI[i]);
            final int renk = RENKLER[i];
            k.setOnClickListener(v -> {
                renkAyarla(renk);
                secimiGoster.run();
                if (renkDegisti != null) renkDegisti.run();
            });
            kutular[i] = k;
            renkSatiri.addView(k);
        }
        secimiGoster.run();

        // --- Sosyal medya ---
        TextView sosyalBaslik = baslik(a, "Takipçi sayıları (" + SosyalServisi.KANAL_ADI + ")", yazi);
        sosyalBaslik.setPadding(0, Math.round(22 * dp), 0, Math.round(4 * dp));
        TextView ytEtiket = aciklama(a, yazi);
        ytEtiket.setText("YouTube API anahtarı (console.cloud.google.com → YouTube Data API v3 → Kimlik bilgileri → API anahtarı)");
        android.widget.EditText ytAlan = new android.widget.EditText(a);
        ytAlan.setSingleLine(true);
        ytAlan.setHint("AIza…");
        ytAlan.setTextColor(yazi);
        ytAlan.setHintTextColor(Color.argb(90, 233, 220, 198));
        ytAlan.setText(youtubeAnahtari(a));
        TextView fbEtiket = aciklama(a, yazi);
        fbEtiket.setText("Facebook takipçi sayısı (otomatik okunamıyor, elle gir; boş bırakırsan gösterilmez)");
        android.widget.EditText fbAlan = new android.widget.EditText(a);
        fbAlan.setSingleLine(true);
        fbAlan.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        fbAlan.setTextColor(yazi);
        long fb = facebookTakipci(a);
        if (fb >= 0) fbAlan.setText(String.valueOf(fb));
        TextView igNot = aciklama(a, yazi);
        igNot.setText("Instagram (@" + SosyalServisi.INSTAGRAM_KULLANICI + ") otomatik okunur; Instagram engellerse son bilinen sayı gösterilir.");

        for (View v : new View[]{sesBaslik, sesDeger, sesCubuk, sesCanli, sesNot,
                isikBaslik, isikDeger, isikCubuk, isikCanli, isikNot, renkBaslik, renkSatiri, renkAdi,
                sosyalBaslik, ytEtiket, ytAlan, fbEtiket, fbAlan, igNot}) kok.addView(v);

        // --- Deneme ---
        android.widget.Button suDugme = new android.widget.Button(a);
        suDugme.setText("Su hatırlatıcısını şimdi dene");
        suDugme.setAllCaps(false);
        LinearLayout.LayoutParams sdl = new LinearLayout.LayoutParams(-2, -2);
        sdl.topMargin = Math.round(18 * dp);
        kok.addView(suDugme, sdl);

        Runnable degerleriYaz = () -> {
            sesDeger.setText(String.format(Locale.getDefault(), "+%.0f dB", SesIzleyici.TETIK_FARK_DB));
            isikDeger.setText(String.format(Locale.getDefault(), "%.1f lux altında uyu", IsikIzleyici.KARANLIK_LUX));
        };
        degerleriYaz.run();

        sesCubuk.setOnSeekBarChangeListener(new BasitDinleyici() {
            @Override public void onProgressChanged(SeekBar s, int i, boolean k) {
                sesAyarla(SES_MIN + i); degerleriYaz.run();
            }
        });
        isikCubuk.setOnSeekBarChangeListener(new BasitDinleyici() {
            @Override public void onProgressChanged(SeekBar s, int i, boolean k) {
                isikAyarla(i * ISIK_ADIM); degerleriYaz.run();
            }
        });

        Handler h = new Handler(Looper.getMainLooper());
        Runnable canli = new Runnable() {
            @Override public void run() {
                float db = ses.sonDb(), taban = ses.taban();
                sesCanli.setText(db < 0 ? "Şu an: ölçülmüyor (mikrofon izni?)"
                        : String.format(Locale.getDefault(),
                        "Şu an %.0f dB · oda sessizken %.0f dB → kulaklık %.0f dB üstünde%s",
                        db, taban, taban + SesIzleyici.TETIK_FARK_DB, ses.gurultulu() ? " (takılı)" : ""));
                float lux = isik.sonLux();
                isikCanli.setText(!isik.sensorVar() ? "Bu telefonda ışık sensörü yok (23:00–07:00 gece sayılır)"
                        : String.format(Locale.getDefault(), "Şu an %s lux · %s",
                        lux < 0 ? "?" : String.format(Locale.getDefault(), "%.1f", lux),
                        isik.karanlik() ? "karanlık, kedi uyuyor" : "aydınlık, kedi uyanık"));
                h.postDelayed(this, 500);
            }
        };
        h.post(canli);

        AlertDialog d = new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Ayarlar")
                .setView(kaydirmali(a, kok))
                .setPositiveButton("Tamam", null)
                .setNeutralButton("Varsayılan", null)
                .create();
        suDugme.setOnClickListener(v -> { if (suDene != null) suDene.run(); d.dismiss(); });
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            sesCubuk.setProgress(Math.round(VARSAYILAN_SES) - SES_MIN);
            isikCubuk.setProgress(Math.round(VARSAYILAN_ISIK / ISIK_ADIM));
            renkAyarla(RENKLER[0]);
            secimiGoster.run();
            if (renkDegisti != null) renkDegisti.run();
        }));
        d.setOnDismissListener(x -> {
            h.removeCallbacksAndMessages(null);
            kaydet(a);
            String fbMetin = fbAlan.getText().toString().replaceAll("[^0-9]", "");
            a.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).edit()
                    .putString(YT_ANAHTAR, ytAlan.getText().toString().trim())
                    .putLong(FB_SAYI, fbMetin.isEmpty() ? -1 : Long.parseLong(fbMetin))
                    .apply();
            if (kapaninca != null) kapaninca.run();
        });
        if (d.getWindow() != null) d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        d.show();
    }

    /** Yatay ekranda panel sığmazsa kaydırılabilsin. */
    private static View kaydirmali(Context c, View icerik) {
        android.widget.ScrollView sv = new android.widget.ScrollView(c);
        sv.addView(icerik);
        return sv;
    }

    private static TextView baslik(Context c, String s, int renk) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(renk);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        return t;
    }

    private static TextView deger(Context c, int renk) {
        TextView t = new TextView(c);
        t.setTextColor(renk);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        return t;
    }

    private static TextView aciklama(Context c, int renk) {
        TextView t = new TextView(c);
        t.setTextColor(renk);
        t.setAlpha(0.75f);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        return t;
    }

    private abstract static class BasitDinleyici implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar s) { }
        @Override public void onStopTrackingTouch(SeekBar s) { }
    }
}
