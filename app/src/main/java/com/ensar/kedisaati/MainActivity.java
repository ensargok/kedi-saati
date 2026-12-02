package com.ensar.kedisaati;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Kedi Saati: solda canlı kedi, sağda dijital saat.
 * Oda kararınca kedi uyur, ekran kısılır; ışık açılınca uyanır.
 *
 * Test için: ekrana çift dokun → ışık modu değişir (otomatik / zorla karanlık /
 * zorla aydınlık). Uzun bas → ışık sensörünün okuduğu değeri gösterir.
 */
public class MainActivity extends Activity {

    // Görünüm ayarları — istersen değiştir.
    private static final int GUNDUZ_RENK = Color.rgb(0xEC, 0xE6, 0xDA);   // sıcak beyaz
    private static final int GECE_RENK = Color.rgb(0x7A, 0x5A, 0x30);     // loş kehribar
    private static final float GECE_PARLAKLIK = 0.05f;   // 0..1, karanlıkta ekran parlaklığı
    private static final float SAAT_ALANI_BASLANGIC = 0.47f; // video genişliğinin yüzdesi

    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout kok;
    private FrameLayout videoKap;
    private LinearLayout saatKutusu;
    private TextView saatYazi;
    private TextView tarihYazi;

    private VideoMotoru motor;
    private KediYonetmen yonetmen;
    private IsikIzleyici isik;

    private SimpleDateFormat saatBicimi;
    private SimpleDateFormat tarihBicimi;
    private String sonSaatMetni = "";
    private int simdikiRenk = GUNDUZ_RENK;
    private ValueAnimator renkAnimasyonu;

    private final Runnable saatTik = new Runnable() {
        @Override public void run() {
            saatiGuncelle();
            long simdi = System.currentTimeMillis();
            handler.postDelayed(this, 1000 - (simdi % 1000) + 5);
        }
    };

    private final Runnable motoruBaslat = () -> motor.baslat(yonetmen.ilkKlip(isik.karanlik()));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        kok = new FrameLayout(this);
        kok.setBackgroundColor(Color.BLACK);

        videoKap = new FrameLayout(this);
        TextureView a = new TextureView(this);
        TextureView b = new TextureView(this);
        videoKap.addView(a, new FrameLayout.LayoutParams(-1, -1));
        videoKap.addView(b, new FrameLayout.LayoutParams(-1, -1));
        kok.addView(videoKap, new FrameLayout.LayoutParams(0, 0));

        saatKutusu = new LinearLayout(this);
        saatKutusu.setOrientation(LinearLayout.VERTICAL);
        saatKutusu.setGravity(Gravity.CENTER);

        Typeface ince = Typeface.create("sans-serif-thin", Typeface.NORMAL);
        Typeface hafif = Typeface.create("sans-serif-light", Typeface.NORMAL);

        saatYazi = new TextView(this);
        saatYazi.setTypeface(ince);
        saatYazi.setGravity(Gravity.CENTER);
        saatYazi.setMaxLines(1);
        saatYazi.setIncludeFontPadding(false);
        saatYazi.setFontFeatureSettings("tnum");
        saatYazi.setLetterSpacing(-0.02f);

        tarihYazi = new TextView(this);
        tarihYazi.setTypeface(hafif);
        tarihYazi.setGravity(Gravity.CENTER);
        tarihYazi.setMaxLines(1);
        tarihYazi.setLetterSpacing(0.04f);

        saatKutusu.addView(saatYazi);
        saatKutusu.addView(tarihYazi);
        kok.addView(saatKutusu, new FrameLayout.LayoutParams(0, 0));

        kok.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> {
            if (r - l != or - ol || bt - t != ob - ot) yerlestir(r - l, bt - t);
        });

        setContentView(kok);

        yonetmen = new KediYonetmen();
        isik = new IsikIzleyici(this, this::karanlikDegisti);
        motor = new VideoMotoru(this, a, b, new VideoMotoru.Secici() {
            @Override public Klip siradaki(Klip simdiki) { return yonetmen.siradaki(simdiki, isik.karanlik()); }
            @Override public void basladi(Klip klip) { yonetmen.basladi(klip); }
            @Override public Klip hatadanSonra() { return yonetmen.ilkKlip(isik.karanlik()); }
        });

        jestleriKur();
        renkUygula(GUNDUZ_RENK);
    }

    @Override
    protected void onResume() {
        super.onResume();
        tamEkran();
        Locale yerel = Locale.getDefault();
        saatBicimi = new SimpleDateFormat(DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm", yerel);
        tarihBicimi = new SimpleDateFormat("EEEE, d MMMM", yerel);
        sonSaatMetni = "";
        handler.post(saatTik);

        isik.baslat();
        gorunumuAyarla(isik.karanlik(), false);
        // İlk sensör okumasının gelmesi için kısa bekle, sonra doğru pozdan başla.
        handler.postDelayed(motoruBaslat, 400);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(saatTik);
        handler.removeCallbacks(motoruBaslat);
        motor.durdur();
        isik.durdur();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) tamEkran();
    }

    // ---------------------------------------------------------------- yerleşim

    private void yerlestir(int W, int H) {
        if (W <= 0 || H <= 0) return;
        int vw, vh, vx, vy;
        if ((long) W * 9 >= (long) H * 16) {
            // Ekran 16:9'dan geniş: video yüksekliğe sığar, sola yaslanır; sağ taraf saate kalır.
            vh = H;
            vw = Math.round(H * 16f / 9f);
            vx = 0;
            vy = 0;
        } else {
            // Ekran daha dar (tablet): video genişliğe sığar, dikeyde ortalanır.
            vw = W;
            vh = Math.round(W * 9f / 16f);
            vx = 0;
            vy = (H - vh) / 2;
        }
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(vw, vh);
        vlp.leftMargin = vx;
        vlp.topMargin = vy;
        videoKap.setLayoutParams(vlp);

        int sol = vx + Math.round(vw * SAAT_ALANI_BASLANGIC);
        int sagBosluk = Math.round(W * 0.04f);
        int genislik = Math.max(1, W - sagBosluk - sol);

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(genislik, vh);
        slp.leftMargin = sol;
        slp.topMargin = vy;
        saatKutusu.setLayoutParams(slp);
        // Saat bloğunun ortası, kedinin gövde ortasıyla (video yüksekliğinin ~%55'i) hizalı.
        saatKutusu.setPadding(0, Math.round(vh * 0.10f), 0, 0);

        int saatYukseklik = Math.round(vh * 0.30f);
        saatYazi.setLayoutParams(new LinearLayout.LayoutParams(genislik, saatYukseklik));
        saatYazi.setAutoSizeTextTypeUniformWithConfiguration(
                12, Math.max(13, Math.round(vh * 0.30f)), 1, TypedValue.COMPLEX_UNIT_PX);

        tarihYazi.setLayoutParams(new LinearLayout.LayoutParams(genislik, LinearLayout.LayoutParams.WRAP_CONTENT));
        tarihYazi.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.05f);
        tarihYazi.setPadding(0, Math.round(vh * 0.01f), 0, 0);
        renkUygula(simdikiRenk);
    }

    private void saatiGuncelle() {
        if (saatBicimi == null) return;
        Date simdi = new Date();
        String metin = saatBicimi.format(simdi);
        if (!metin.equals(sonSaatMetni)) {
            sonSaatMetni = metin;
            saatYazi.setText(metin);
            String tarih = tarihBicimi.format(simdi);
            tarihYazi.setText(tarih.substring(0, 1).toUpperCase(Locale.getDefault()) + tarih.substring(1));
        }
    }

    // ------------------------------------------------------------ gece/gündüz

    private void karanlikDegisti(boolean karanlik) {
        gorunumuAyarla(karanlik, true);
        // Kedi, oynayan klip bitince yeni duruma geçer (en fazla ~6 sn).
    }

    private void gorunumuAyarla(boolean karanlik, boolean animasyonlu) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = karanlik ? GECE_PARLAKLIK : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(lp);

        int hedef = karanlik ? GECE_RENK : GUNDUZ_RENK;
        tarihYazi.animate().alpha(karanlik ? 0.55f : 0.8f).setDuration(animasyonlu ? 1500 : 0).start();
        if (renkAnimasyonu != null) renkAnimasyonu.cancel();
        if (!animasyonlu) { renkUygula(hedef); return; }
        renkAnimasyonu = ValueAnimator.ofObject(new ArgbEvaluator(), simdikiRenk, hedef);
        renkAnimasyonu.setDuration(1500);
        renkAnimasyonu.addUpdateListener(an -> renkUygula((Integer) an.getAnimatedValue()));
        renkAnimasyonu.start();
    }

    private void renkUygula(int renk) {
        simdikiRenk = renk;
        saatYazi.setTextColor(renk);
        tarihYazi.setTextColor(renk);
        // Kedinin tüylerindeki kenar ışığına benzer hafif bir parıltı.
        int parilti = Color.argb(70, Color.red(renk), Color.green(renk), Color.blue(renk));
        float yaricap = Math.max(4f, saatYazi.getTextSize() * 0.08f);
        saatYazi.setShadowLayer(yaricap, 0, 0, parilti);
    }

    // ------------------------------------------------------------------ jestler

    private void jestleriKur() {
        final GestureDetector algilayici = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onDoubleTap(MotionEvent e) {
                IsikIzleyici.Mod yeni;
                String mesaj;
                switch (isik.mod()) {
                    case OTOMATIK:
                        yeni = IsikIzleyici.Mod.ZORLA_KARANLIK; mesaj = "Test: ışık kapalı sayılıyor"; break;
                    case ZORLA_KARANLIK:
                        yeni = IsikIzleyici.Mod.ZORLA_AYDINLIK; mesaj = "Test: ışık açık sayılıyor"; break;
                    default:
                        yeni = IsikIzleyici.Mod.OTOMATIK; mesaj = "Işık: otomatik (sensör)"; break;
                }
                isik.modAyarla(yeni);
                gorunumuAyarla(isik.karanlik(), true);
                Toast.makeText(MainActivity.this, mesaj, Toast.LENGTH_SHORT).show();
                return true;
            }

            @Override public void onLongPress(MotionEvent e) {
                String mesaj;
                if (!isik.sensorVar()) {
                    mesaj = "Işık sensörü yok: 23:00–07:00 arası gece sayılıyor";
                } else {
                    float lux = isik.sonLux();
                    mesaj = String.format(Locale.getDefault(),
                            "Işık: %s lux  (karanlık ≤ %.0f, aydınlık ≥ %.0f)\nŞu an: %s",
                            lux < 0 ? "?" : String.format(Locale.getDefault(), "%.1f", lux),
                            IsikIzleyici.KARANLIK_LUX, IsikIzleyici.AYDINLIK_LUX,
                            isik.karanlik() ? "karanlık" : "aydınlık");
                }
                Toast.makeText(MainActivity.this, mesaj, Toast.LENGTH_LONG).show();
            }
        });
        kok.setOnTouchListener((v, ev) -> {
            boolean sonuc = algilayici.onTouchEvent(ev);
            if (ev.getAction() == MotionEvent.ACTION_UP) v.performClick();
            return sonuc;
        });
    }

    // --------------------------------------------------------------- tam ekran

    @SuppressWarnings("deprecation")
    private void tamEkran() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }
}
