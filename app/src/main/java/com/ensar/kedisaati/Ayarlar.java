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
 * Ayarlar paneli: gürültü (desibel) ve ışık eşiği. Değerler kaydedilir.
 *
 * - Ses: kedi, ses odanın sessizlik seviyesinin bu kadar dB üstüne çıkınca kulaklık takar.
 * - Işık: oda bu lux değerinin altına inince kedi uyur; uyanma eşiği otomatik biraz yukarıdadır.
 */
public class Ayarlar {

    private static final String DOSYA = "kedi_ayarlar";
    private static final String SES = "ses_fark_db";
    private static final String ISIK = "karanlik_lux";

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
                .apply();
    }

    /** Paneli açar; açıkken anlık ses ve ışık değerleri her yarım saniyede güncellenir. */
    public static void goster(Activity a, SesIzleyici ses, IsikIzleyici isik, Runnable kapaninca) {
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

        for (View v : new View[]{sesBaslik, sesDeger, sesCubuk, sesCanli, sesNot,
                isikBaslik, isikDeger, isikCubuk, isikCanli, isikNot}) kok.addView(v);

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
                .setView(kok)
                .setPositiveButton("Tamam", null)
                .setNeutralButton("Varsayılan", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            sesCubuk.setProgress(Math.round(VARSAYILAN_SES) - SES_MIN);
            isikCubuk.setProgress(Math.round(VARSAYILAN_ISIK / ISIK_ADIM));
        }));
        d.setOnDismissListener(x -> {
            h.removeCallbacksAndMessages(null);
            kaydet(a);
            if (kapaninca != null) kapaninca.run();
        });
        if (d.getWindow() != null) d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        d.show();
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
