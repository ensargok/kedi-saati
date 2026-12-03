package com.ensar.kedisaati;

import android.Manifest;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Paint;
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
import android.view.ViewGroup;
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
 * Kedi Saati: solda canlı kedi, sağda büyük LED saat ve Kozlu hava durumu.
 *
 * - Oda kararınca kedi uyur, ekran kısılır.
 * - 5 dakikada bir hava sahnesi: saat küçülüp sol üste gider, kedi ortaya yürür,
 *   yarının havasına göre tepki verir, altta büyük yazıyla tahmin görünür.
 * - Oda gürültülü olursa kedi sinirlenip kulaklık takar.
 *
 * Test jestleri: çift dokun → ışık modu (otomatik / karanlık / aydınlık),
 * uzun bas → sensör değerleri, üç parmakla dokun → hava sahnesini hemen başlat.
 */
public class MainActivity extends Activity {

    // Görünüm ayarları
    // LED rengi ayarlardan gelir; gece rengi onun loş hali
    static int LED_GUNDUZ = Color.rgb(0xFF, 0xB5, 0x4A);
    static int LED_GECE = Color.rgb(0x8A, 0x4A, 0x1E);
    private static final int YAZI_GUNDUZ = Color.rgb(0xE9, 0xDC, 0xC6);
    private static final int YAZI_GECE = Color.rgb(0x6B, 0x5A, 0x45);
    private static final float GECE_PARLAKLIK = 0.05f;
    private static final float SAAT_ALANI_BASLANGIC = 0.47f;
    private static final int MIKROFON_IZNI = 7;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout kok;
    private FrameLayout videoKap;

    // Büyük saat bloğu
    private LinearLayout anaBlok;
    private TextView saatHayalet, saatYazi, tarihYazi, dereceYazi, havaYazi, yarinYazi;
    private HavaIkonu havaIkonu;
    private View ayirici;

    // Köşe saat (hava sahnesinde)
    private LinearLayout koseBlok;
    private TextView koseHayalet, koseSaat, koseHava;

    // Hava sahnesi yazısı
    // Hava sahnesi: kedinin solunda durum, sağında sıcaklık
    private LinearLayout mesajBlok, sagBlok;
    private TextView mesajUst, mesajBaslik, mesajAlt, sicaklikBuyuk, sicaklikAlt;
    private float solGenislik, sagGenislik, sahneVh;
    private Typeface ortaYazi;

    private Typeface led;
    private VideoMotoru motor;
    private KediYonetmen yonetmen;
    private IsikIzleyici isik;
    private SesIzleyici ses;
    private HavaServisi hava;
    private FinansServisi finans;
    private SosyalServisi sosyal;
    private View bilgiIcerik;
    private float olayGenislik;
    private boolean olayBuyukModu;
    private android.widget.ImageView ayarDugmesi;

    // Saatli olaylar: gece yarısı sayımı ve mesajlar (saat alanında gösterilir)
    private LinearLayout olayBlok;
    private TextView geriSayimYazi, olayBaslik, olayAlt;
    private boolean olayAcik;
    private int geceModu; // 0 yok, 1 geri sayım, 2 kutlama
    private final Runnable olayKapat = this::olayGizle;
    private int enCokParmak;

    private SimpleDateFormat saatBicimi, tarihBicimi;
    private String sonSaatMetni = "";
    private float renkOrani = 0f; // 0 gündüz, 1 gece
    private ValueAnimator renkAnimasyonu;
    private boolean sahnede;
    private int ekranW, ekranH;

    private final Runnable saatTik = new Runnable() {
        @Override public void run() {
            saatiGuncelle();
            long simdi = System.currentTimeMillis();
            handler.postDelayed(this, 1000 - (simdi % 1000) + 5);
        }
    };

    private final Runnable motoruBaslat = () -> motor.baslat(yonetmen.ilkKlip());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Ayarlar.yukle(this);
        led = getResources().getFont(R.font.dseg7_bold);
        Typeface ince = Typeface.create("sans-serif-light", Typeface.NORMAL);
        Typeface orta = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        kok = new FrameLayout(this);
        kok.setBackgroundColor(Color.BLACK);

        videoKap = new FrameLayout(this);
        TextureView a = new TextureView(this);
        TextureView b = new TextureView(this);
        videoKap.addView(a, new FrameLayout.LayoutParams(-1, -1));
        videoKap.addView(b, new FrameLayout.LayoutParams(-1, -1));
        kok.addView(videoKap, new FrameLayout.LayoutParams(0, 0));

        // --- büyük saat bloğu ---
        anaBlok = new LinearLayout(this);
        anaBlok.setOrientation(LinearLayout.VERTICAL);
        anaBlok.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout saatCerceve = new FrameLayout(this);
        saatHayalet = ledYazi("88:88");
        saatYazi = ledYazi("--:--");
        saatCerceve.addView(saatHayalet, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        saatCerceve.addView(saatYazi, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        anaBlok.addView(saatCerceve, new LinearLayout.LayoutParams(-2, -2));

        tarihYazi = yazi(ince);
        anaBlok.addView(tarihYazi, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout havaSatiri = new LinearLayout(this);
        havaSatiri.setOrientation(LinearLayout.HORIZONTAL);
        havaSatiri.setGravity(Gravity.CENTER_VERTICAL);
        havaIkonu = new HavaIkonu(this);
        dereceYazi = ledYazi("--°");
        ayirici = new View(this);
        havaYazi = yazi(ince);
        havaYazi.setMaxLines(2);
        havaSatiri.addView(havaIkonu);
        havaSatiri.addView(dereceYazi);
        havaSatiri.addView(ayirici);
        havaSatiri.addView(havaYazi);
        anaBlok.addView(havaSatiri, new LinearLayout.LayoutParams(-2, -2));

        yarinYazi = yazi(ince);
        anaBlok.addView(yarinYazi, new LinearLayout.LayoutParams(-2, -2));
        kok.addView(anaBlok, new FrameLayout.LayoutParams(-2, -2));

        // --- köşe saat ---
        koseBlok = new LinearLayout(this);
        koseBlok.setOrientation(LinearLayout.HORIZONTAL);
        koseBlok.setGravity(Gravity.BOTTOM);
        FrameLayout koseCerceve = new FrameLayout(this);
        koseHayalet = ledYazi("88:88");
        koseSaat = ledYazi("--:--");
        koseCerceve.addView(koseHayalet, new FrameLayout.LayoutParams(-2, -2));
        koseCerceve.addView(koseSaat, new FrameLayout.LayoutParams(-2, -2));
        koseBlok.addView(koseCerceve);
        koseHava = yazi(ince);
        koseHava.setMaxLines(2);
        koseBlok.addView(koseHava);
        koseBlok.setAlpha(0f);
        kok.addView(koseBlok, new FrameLayout.LayoutParams(-2, -2));

        // --- hava sahnesi: solda durum, sağda sıcaklık ---
        ortaYazi = orta;
        mesajBlok = new LinearLayout(this);
        mesajBlok.setOrientation(LinearLayout.VERTICAL);
        mesajBlok.setGravity(Gravity.CENTER);
        mesajUst = yazi(ince);
        mesajUst.setGravity(Gravity.CENTER);
        mesajBaslik = yazi(orta);
        mesajBaslik.setTextColor(Color.WHITE);
        mesajBaslik.setGravity(Gravity.CENTER);
        mesajAlt = yazi(ince);
        mesajAlt.setGravity(Gravity.CENTER);
        mesajAlt.setMaxLines(2);
        mesajBlok.addView(mesajUst, new LinearLayout.LayoutParams(-1, -2));
        mesajBlok.addView(mesajBaslik, new LinearLayout.LayoutParams(-1, -2));
        mesajBlok.addView(mesajAlt, new LinearLayout.LayoutParams(-1, -2));
        mesajBlok.setAlpha(0f);
        kok.addView(mesajBlok, new FrameLayout.LayoutParams(0, 0));

        sagBlok = new LinearLayout(this);
        sagBlok.setOrientation(LinearLayout.VERTICAL);
        sagBlok.setGravity(Gravity.CENTER);
        sicaklikBuyuk = ledYazi("--°");
        sicaklikBuyuk.setGravity(Gravity.CENTER);
        sicaklikAlt = yazi(ince);
        sicaklikAlt.setGravity(Gravity.CENTER);
        sagBlok.addView(sicaklikBuyuk, new LinearLayout.LayoutParams(-1, -2));
        sagBlok.addView(sicaklikAlt, new LinearLayout.LayoutParams(-1, -2));
        sagBlok.setAlpha(0f);
        kok.addView(sagBlok, new FrameLayout.LayoutParams(0, 0));

        // --- ayar simgesi (sol üst) ---
        ayarDugmesi = new android.widget.ImageView(this);
        ayarDugmesi.setImageResource(R.drawable.ic_ayar);
        ayarDugmesi.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        ayarDugmesi.setAlpha(0.45f);
        ayarDugmesi.setContentDescription("Ayarlar");
        ayarDugmesi.setOnClickListener(v -> Ayarlar.goster(this, ses, isik,
                () -> { tamEkran(); sosyal.simdiYenile(); }, () -> renkOraniUygula(renkOrani),
                () -> { yonetmen.suOneAl(); Toast.makeText(this, "Kedi bir sonraki klipten sonra su içecek", Toast.LENGTH_SHORT).show(); }));
        kok.addView(ayarDugmesi, new FrameLayout.LayoutParams(0, 0));

        // --- saatli olay yazıları (geri sayım, günaydın, kahve, mama) ---
        olayBlok = new LinearLayout(this);
        olayBlok.setOrientation(LinearLayout.VERTICAL);
        olayBlok.setGravity(Gravity.CENTER);
        geriSayimYazi = ledYazi("10");
        geriSayimYazi.setGravity(Gravity.CENTER);
        olayBaslik = yazi(orta);
        olayBaslik.setTextColor(Color.WHITE);
        olayBaslik.setGravity(Gravity.CENTER);
        olayBaslik.setMaxLines(2);
        olayAlt = yazi(ince);
        olayAlt.setGravity(Gravity.CENTER);
        olayAlt.setMaxLines(2);
        olayBlok.addView(geriSayimYazi, new LinearLayout.LayoutParams(-1, -2));
        olayBlok.addView(olayBaslik, new LinearLayout.LayoutParams(-1, -2));
        olayBlok.addView(olayAlt, new LinearLayout.LayoutParams(-1, -2));
        olayBlok.setAlpha(0f);
        kok.addView(olayBlok, new FrameLayout.LayoutParams(0, 0));

        kok.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> {
            if (r - l != or - ol || bt - t != ob - ot) yerlestir(r - l, bt - t);
        });
        setContentView(kok);

        isik = new IsikIzleyici(this, k -> gorunumuAyarla(k, true));
        ses = new SesIzleyici(g -> { /* kedi, oynayan klip bitince tepki verir */ });
        hava = new HavaServisi(this::havaGuncelle);
        finans = new FinansServisi();
        sosyal = new SosyalServisi(this);
        yonetmen = new KediYonetmen(new KediYonetmen.Durum() {
            @Override public boolean karanlik() { return isik.karanlik(); }
            @Override public boolean gurultulu() { return ses.gurultulu(); }
            @Override public Klip havaTepkisi() {
                HavaServisi.Durum d = hava.son();
                return d != null ? d.tepki() : null;
            }
            @Override public boolean veriVar(KediYonetmen.Gosterim g) {
                switch (g) {
                    case DOVIZ: return finans.son() != null;
                    case HAFTALIK: return hava.son() != null && hava.son().gunler.length >= 5;
                    case SOSYAL: return sosyal.gosterilecekVeriVar();
                    default: return true;
                }
            }
            @Override public long gunDogumu() { HavaServisi.Durum d = hava.son(); return d != null ? d.gunDogumu : 0; }
            @Override public long gunBatimi() { HavaServisi.Durum d = hava.son(); return d != null ? d.gunBatimi : 0; }
        });
        motor = new VideoMotoru(this, a, b, new VideoMotoru.Secici() {
            @Override public Klip siradaki(Klip simdiki) { return yonetmen.siradaki(simdiki); }
            @Override public void basladi(Klip klip) { yonetmen.basladi(klip); klipBasladi(klip); }
            @Override public Klip hatadanSonra() { return yonetmen.guvenliKlip(); }
        });

        jestleriKur();
        renkOraniUygula(0f);
    }

    private TextView ledYazi(String metin) {
        TextView t = new TextView(this);
        t.setTypeface(led);
        t.setText(metin);
        t.setIncludeFontPadding(false);
        t.setMaxLines(1);
        return t;
    }

    private TextView yazi(Typeface tf) {
        TextView t = new TextView(this);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        t.setMaxLines(1);
        return t;
    }

    @Override
    protected void onResume() {
        super.onResume();
        tamEkran();
        Locale yerel = Locale.getDefault();
        saatBicimi = new SimpleDateFormat(DateFormat.is24HourFormat(this) ? "HH:mm" : "hh:mm", yerel);
        tarihBicimi = new SimpleDateFormat("EEEE, d MMMM", yerel);
        sonSaatMetni = "";
        handler.post(saatTik);

        isik.baslat();
        hava.baslat();
        finans.baslat();
        sosyal.baslat();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            ses.baslat();
        } else {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIKROFON_IZNI);
        }
        gorunumuAyarla(isik.karanlik(), false);
        if (hava.son() != null) havaGuncelle(hava.son());
        handler.postDelayed(motoruBaslat, 400);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(saatTik);
        handler.removeCallbacks(motoruBaslat);
        motor.durdur();
        isik.durdur();
        ses.durdur();
        hava.durdur();
        finans.durdur();
        sosyal.durdur();
        sahnedenCik(false);
    }

    @Override
    public void onRequestPermissionsResult(int kod, String[] izinler, int[] sonuclar) {
        super.onRequestPermissionsResult(kod, izinler, sonuclar);
        if (kod == MIKROFON_IZNI && sonuclar.length > 0 && sonuclar[0] == PackageManager.PERMISSION_GRANTED) {
            ses.baslat();
        } else if (kod == MIKROFON_IZNI) {
            Toast.makeText(this, "Mikrofon izni yok: gürültü tepkisi kapalı", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) tamEkran();
    }

    // ---------------------------------------------------------------- yerleşim

    private void yerlestir(int W, int H) {
        if (W <= 0 || H <= 0) return;
        ekranW = W;
        ekranH = H;
        int vw, vh, vy;
        if ((long) W * 9 >= (long) H * 16) {
            vh = H; vw = Math.round(H * 16f / 9f); vy = 0;
        } else {
            vw = W; vh = Math.round(W * 9f / 16f); vy = (H - vh) / 2;
        }
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(vw, vh);
        vlp.topMargin = vy;
        videoKap.setLayoutParams(vlp);

        // Büyük saat: kedinin sağındaki alanı doldursun.
        int sol = Math.round(vw * SAAT_ALANI_BASLANGIC);
        int sagBosluk = Math.round(W * 0.04f);
        int genislik = Math.max(1, W - sagBosluk - sol);
        float saatBoyu = ledBoyu("88:88", genislik * 0.96f, vh * 0.30f);
        for (TextView t : new TextView[]{saatHayalet, saatYazi}) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, saatBoyu);
        saatYazi.setLetterSpacing(0.02f);
        saatHayalet.setLetterSpacing(0.02f);

        tarihYazi.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.05f);
        tarihYazi.setPadding(0, Math.round(vh * 0.03f), 0, 0);

        float havaBoyu = vh * 0.042f;
        dereceYazi.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.10f);
        havaYazi.setTextSize(TypedValue.COMPLEX_UNIT_PX, havaBoyu);
        havaYazi.setLineSpacing(0, 1.15f);
        int ikon = Math.round(vh * 0.12f);
        havaIkonu.setLayoutParams(new LinearLayout.LayoutParams(ikon, ikon));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
        dlp.leftMargin = Math.round(vh * 0.02f);
        dereceYazi.setLayoutParams(dlp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Math.max(2, Math.round(vh * 0.002f)), Math.round(vh * 0.10f));
        alp.leftMargin = alp.rightMargin = Math.round(vh * 0.03f);
        ayirici.setLayoutParams(alp);
        ((LinearLayout) havaIkonu.getParent()).setPadding(0, Math.round(vh * 0.04f), 0, 0);
        yarinYazi.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.038f);
        yarinYazi.setPadding(0, Math.round(vh * 0.025f), 0, 0);

        FrameLayout.LayoutParams alp2 = new FrameLayout.LayoutParams(genislik, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp2.leftMargin = sol;
        alp2.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        alp2.topMargin = Math.round(vh * 0.04f);
        anaBlok.setLayoutParams(alp2);

        // Olay yazıları da saatin yerinde
        FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(genislik, vh);
        olp.leftMargin = sol;
        olp.topMargin = vy;
        olayBlok.setLayoutParams(olp);
        olayGenislik = genislik;
        olayBlok.setPadding(0, Math.round(vh * 0.08f), 0, 0);
        geriSayimYazi.setTextSize(TypedValue.COMPLEX_UNIT_PX, ledBoyu("88", genislik * 0.6f, vh * 0.42f));
        olayBaslik.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(vh * 0.13f, genislik / 7.5f));
        olayAlt.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.05f);
        olayAlt.setPadding(0, Math.round(vh * 0.025f), 0, 0);

        // Köşe saat
        float koseBoyu = vh * 0.11f;
        koseHayalet.setTextSize(TypedValue.COMPLEX_UNIT_PX, koseBoyu);
        koseSaat.setTextSize(TypedValue.COMPLEX_UNIT_PX, koseBoyu);
        koseHava.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.032f);
        koseHava.setLineSpacing(0, 1.15f);
        koseHava.setPadding(Math.round(vh * 0.025f), 0, 0, Math.round(vh * 0.005f));
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(-2, -2);
        klp.leftMargin = Math.round(vh * 0.06f);
        klp.topMargin = vy + Math.round(vh * 0.05f);
        koseBlok.setLayoutParams(klp);

        // Ayar simgesi: sol üst köşe, rahat dokunulacak boyutta
        int ayarBoyu = Math.max(Math.round(48 * getResources().getDisplayMetrics().density), Math.round(vh * 0.075f));
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(ayarBoyu, ayarBoyu);
        glp.leftMargin = Math.round(vh * 0.025f);
        glp.topMargin = vy + Math.round(vh * 0.025f);
        ayarDugmesi.setLayoutParams(glp);
        int ic = Math.round(ayarBoyu * 0.2f);
        ayarDugmesi.setPadding(ic, ic, ic, ic);

        // Hava sahnesi: kedi ortadayken (video genişliğinin %60'ı) solunda ve sağında
        float kediX = vw * 0.60f, kediYari = vw * 0.20f, kenar = W * 0.03f;
        int solX = Math.round(kenar);
        solGenislik = Math.max(1, kediX - kediYari - kenar);
        int sagX = Math.round(kediX + kediYari);
        sagGenislik = Math.max(1, W - kenar - sagX);
        sahneVh = vh;
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(Math.round(solGenislik), vh);
        slp.leftMargin = solX;
        slp.topMargin = vy;
        mesajBlok.setLayoutParams(slp);
        mesajBlok.setPadding(0, Math.round(vh * 0.10f), 0, 0);
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(Math.round(sagGenislik), vh);
        rlp.leftMargin = sagX;
        rlp.topMargin = vy;
        sagBlok.setLayoutParams(rlp);
        sagBlok.setPadding(0, Math.round(vh * 0.10f), 0, 0);
        mesajUst.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.07f);
        mesajAlt.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.045f);
        mesajAlt.setPadding(0, Math.round(vh * 0.02f), 0, 0);
        sicaklikAlt.setTextSize(TypedValue.COMPLEX_UNIT_PX, vh * 0.045f);
        sicaklikAlt.setPadding(0, Math.round(vh * 0.025f), 0, 0);

        renkOraniUygula(renkOrani);
    }

    /** LED fontunda metin verilen genişliğe sığacak en büyük boyut (üst sınırla). */
    private float ledBoyu(String metin, float genislik, float ustSinir) {
        Paint p = new Paint();
        p.setTypeface(led);
        p.setTextSize(100);
        p.setLetterSpacing(0.02f);
        float w = p.measureText(metin);
        return Math.min(ustSinir, 100f * genislik / Math.max(1, w));
    }

    private void saatiGuncelle() {
        if (saatBicimi == null) return;
        Date simdi = new Date();
        String metin = saatBicimi.format(simdi);
        if (!metin.equals(sonSaatMetni)) {
            sonSaatMetni = metin;
            saatYazi.setText(metin);
            koseSaat.setText(metin);
            String tarih = tarihBicimi.format(simdi);
            tarihYazi.setText(tarih.substring(0, 1).toUpperCase(Locale.getDefault()) + tarih.substring(1));
        }
        geceYarisiKontrol();
    }

    /** Her saatin son 10 saniyesinde büyük geri sayım, saat başında 30 sn kutlama yazısı (kedi uyanıkken). */
    private void geceYarisiKontrol() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int dk = c.get(java.util.Calendar.MINUTE), sn = c.get(java.util.Calendar.SECOND);
        int kalan = 3600 - (dk * 60 + sn);
        if (isik.karanlik()) {
            if (geceModu != 0) { geceModu = 0; olayGizle(); }
            return;
        }
        if (kalan <= 10) {
            olayStiliniSifirla();
            geceModu = 1;
            geriSayimYazi.setVisibility(View.VISIBLE);
            olayBaslik.setVisibility(View.GONE);
            olayAlt.setVisibility(View.VISIBLE);
            geriSayimYazi.setText(String.valueOf(kalan));
            int sonraki = (c.get(java.util.Calendar.HOUR_OF_DAY) + 1) % 24;
            olayAlt.setText(sonraki == 0 ? "Gece yarısına" : String.format(Locale.getDefault(), "Saat %02d:00'a", sonraki));
            olayAc();
        } else if (dk == 0 && sn < 30) {
            if (geceModu != 2) {
                geceModu = 2;
                int saat = c.get(java.util.Calendar.HOUR_OF_DAY);
                boolean yilbasi = saat == 0 && c.get(java.util.Calendar.DAY_OF_YEAR) == 1;
                String baslik = yilbasi ? "Mutlu yıllar " + c.get(java.util.Calendar.YEAR) + "!"
                        : saat == 0 ? "Yeni gün başladı!"
                        : String.format(Locale.getDefault(), "Saat %02d:00!", saat);
                olayYazilari(baslik, yilbasi ? "🎉 🎄 🎉" : "🎉 🎉 🎉");
            }
            olayAc();
        } else if (geceModu != 0) {
            geceModu = 0;
            olayGizle();
        }
    }

    private void olayYazilari(String baslik, String alt) {
        olayStiliniSifirla();
        if (bilgiIcerik != null) { olayBlok.removeView(bilgiIcerik); bilgiIcerik = null; }
        geriSayimYazi.setVisibility(View.GONE);
        olayBaslik.setVisibility(View.VISIBLE);
        olayAlt.setVisibility(alt == null ? View.GONE : View.VISIBLE);
        olayBaslik.setText(baslik);
        if (alt != null) olayAlt.setText(alt);
    }

    /** Saatin yerinde bir mesaj göster; sure < 0 ise kapatılana kadar kalır. */
    private void olayGoster(String baslik, String alt, long sure) {
        if (geceModu != 0) return;
        olayYazilari(baslik, alt);
        olayAc();
        handler.removeCallbacks(olayKapat);
        if (sure > 0) handler.postDelayed(olayKapat, sure);
    }

    // --------------------------------------------------- bilgi panelleri

    private static final SimpleDateFormat SAAT_DK = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private void gosterimGoster(KediYonetmen.Gosterim g) {
        HavaServisi.Durum h = hava.son();
        switch (g) {
            case GUN_BATIMI:
                olayGoster("Gün battı 🌅", h != null && h.yarinGunDogumu > 0
                        ? "Yarın gün doğumu " + SAAT_DK.format(new Date(h.yarinGunDogumu)) : null, 10_000);
                break;
            case GUN_DOGUMU:
                olayGoster("Günaydın, gün doğdu ☀️", h != null && h.gunBatimi > 0
                        ? "Gün batımı " + SAAT_DK.format(new Date(h.gunBatimi)) : null, 10_000);
                break;
            case SU:
                // Sarı, kocaman, iki satır: kedi su içerken sağda durur
                buyukOlayGoster("Su içme\nvakti 💧", "Bir bardak su iç", SU_SARISI, 14_000);
                break;
            case DOVIZ: bilgiGoster(dovizPaneli(), 13_000); break;
            case HAFTALIK: bilgiGoster(haftalikPanel(), 13_000); break;
            case SOSYAL: bilgiGoster(sosyalPaneli(), 13_000); break;
        }
    }

    private static final int SU_SARISI = Color.rgb(0xFF, 0xD2, 0x3F);

    /** Renkli ve alana sığabilecek en büyük boyutta mesaj (ör. su hatırlatıcısı). */
    private void buyukOlayGoster(String baslik, String alt, int renk, long sure) {
        if (geceModu != 0) return;
        olayGoster(baslik, alt, sure);
        Paint p = new Paint();
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(100);
        float enGenis = 1;
        for (String satir : baslik.split("\n")) enGenis = Math.max(enGenis, p.measureText(satir));
        float boyut = Math.min(sahneVh * 0.22f, 100f * olayGenislik * 0.92f / enGenis);
        olayBaslik.setTextSize(TypedValue.COMPLEX_UNIT_PX, boyut);
        olayBaslik.setLineSpacing(0, 0.92f);
        olayBaslik.setTextColor(renk);
        olayBaslik.setShadowLayer(boyut * 0.08f, 0, 0, Color.argb(120, Color.red(renk), Color.green(renk), Color.blue(renk)));
        olayAlt.setTextColor(renk);
        olayAlt.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.06f);
        olayBuyukModu = true;
    }

    /** buyukOlayGoster'in değiştirdiği yazı stilini normale döndürür. */
    private void olayStiliniSifirla() {
        if (!olayBuyukModu) return;
        olayBuyukModu = false;
        olayBaslik.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(sahneVh * 0.13f, olayGenislik / 7.5f));
        olayBaslik.setLineSpacing(0, 1f);
        olayBaslik.setTextColor(Color.WHITE);
        olayBaslik.setShadowLayer(0, 0, 0, 0);
        olayAlt.setTextColor(yaziRengi());
        olayAlt.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.05f);
    }

    private void bilgiGoster(View icerik, long sure) {
        if (geceModu != 0 || icerik == null) return;
        if (bilgiIcerik != null) olayBlok.removeView(bilgiIcerik);
        olayStiliniSifirla();
        geriSayimYazi.setVisibility(View.GONE);
        olayBaslik.setVisibility(View.GONE);
        olayAlt.setVisibility(View.GONE);
        bilgiIcerik = icerik;
        olayBlok.addView(icerik, new LinearLayout.LayoutParams(-1, -2));
        olayAc();
        handler.removeCallbacks(olayKapat);
        handler.postDelayed(olayKapat, sure);
    }

    private TextView panelBaslik(String metin) {
        TextView t = yazi(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setText(metin);
        t.setGravity(Gravity.CENTER);
        t.setTextColor((Integer) new ArgbEvaluator().evaluate(renkOrani, YAZI_GUNDUZ, YAZI_GECE));
        t.setAlpha(0.8f);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.05f);
        t.setPadding(0, 0, 0, Math.round(sahneVh * 0.035f));
        return t;
    }

    private int ledRengi() { return (Integer) new ArgbEvaluator().evaluate(renkOrani, LED_GUNDUZ, LED_GECE); }
    private int yaziRengi() { return (Integer) new ArgbEvaluator().evaluate(renkOrani, YAZI_GUNDUZ, YAZI_GECE); }

    /** Etiket solda, LED değer sağda, isteğe bağlı küçük not (değişim) en sağda. */
    private View satir(String etiket, String deger, String not, int notRengi) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Math.round(sahneVh * 0.012f), 0, Math.round(sahneVh * 0.012f));
        TextView e = yazi(Typeface.create("sans-serif-light", Typeface.NORMAL));
        e.setText(etiket);
        e.setTextColor(yaziRengi());
        e.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.055f);
        r.addView(e, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = ledYazi(deger);
        v.setTextColor(ledRengi());
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.075f);
        v.setShadowLayer(sahneVh * 0.006f, 0, 0, Color.argb(120, Color.red(ledRengi()), Color.green(ledRengi()), Color.blue(ledRengi())));
        r.addView(v, new LinearLayout.LayoutParams(-2, -2));
        TextView n = yazi(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        n.setText(not == null ? "" : not);
        n.setTextColor(notRengi);
        n.setGravity(Gravity.END);
        n.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.04f);
        r.addView(n, new LinearLayout.LayoutParams(Math.round(olayGenislik * 0.17f), -2));
        return r;
    }

    private View dovizPaneli() {
        FinansServisi.Durum f = finans.son();
        if (f == null) return null;
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(Math.round(olayGenislik * 0.06f), 0, Math.round(olayGenislik * 0.04f), 0);
        p.addView(panelBaslik("Piyasalar" + (f.guncelleme.isEmpty() ? "" : " · " + f.guncelleme)));
        for (FinansServisi.Kur k : new FinansServisi.Kur[]{f.altin, f.dolar, f.euro}) {
            if (k == null) continue;
            String deger = String.format(Locale.getDefault(), k.satis >= 1000 ? "%,.0f" : "%.2f", k.satis);
            int renk = k.degisim == null ? Color.TRANSPARENT : k.dustu() ? Color.rgb(0xFF, 0x6B, 0x6B) : Color.rgb(0x6B, 0xE0, 0x8A);
            String not = k.degisim == null ? null : (k.dustu() ? "▼ " : "▲ ") + k.degisim.replace("-", "");
            p.addView(satir(k.ad, deger + " ₺", not, renk));
        }
        return p;
    }

    private View sosyalPaneli() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(Math.round(olayGenislik * 0.06f), 0, Math.round(olayGenislik * 0.04f), 0);
        p.addView(panelBaslik(SosyalServisi.KANAL_ADI));
        int bos = Color.TRANSPARENT;
        if (sosyal.youtube >= 0) p.addView(satir("YouTube", SosyalServisi.kisa(sosyal.youtube), "abone", yaziRengi()));
        if (sosyal.instagram >= 0) p.addView(satir("Instagram", SosyalServisi.kisa(sosyal.instagram), "takipçi", yaziRengi()));
        long fb = sosyal.facebook();
        if (fb >= 0) p.addView(satir("Facebook", SosyalServisi.kisa(fb), "takipçi", yaziRengi()));
        return p.getChildCount() > 1 ? p : null;
    }

    private View haftalikPanel() {
        HavaServisi.Durum h = hava.son();
        if (h == null || h.gunler.length == 0) return null;
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.addView(panelBaslik(HavaServisi.YER + " · " + h.gunler.length + " günlük hava"));
        LinearLayout sira = new LinearLayout(this);
        sira.setOrientation(LinearLayout.HORIZONTAL);
        SimpleDateFormat gunAdi = new SimpleDateFormat("EEE", Locale.getDefault());
        int ikon = Math.round(Math.min(sahneVh * 0.10f, olayGenislik / h.gunler.length * 0.7f));
        for (int i = 0; i < h.gunler.length; i++) {
            LinearLayout k = new LinearLayout(this);
            k.setOrientation(LinearLayout.VERTICAL);
            k.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView ad = yazi(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            ad.setText(i == 0 ? "Bugün" : gunAdi.format(new Date(h.gunler[i])));
            ad.setTextColor(yaziRengi());
            ad.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.036f);
            k.addView(ad);
            HavaIkonu hi = new HavaIkonu(this);
            hi.tur(HavaServisi.tur(h.gunKod[i]));
            hi.renk(yaziRengi());
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ikon, ikon);
            ilp.topMargin = ilp.bottomMargin = Math.round(sahneVh * 0.012f);
            k.addView(hi, ilp);
            TextView mx = ledYazi(Math.round(h.gunMax[i]) + "°");
            mx.setTextColor(ledRengi());
            mx.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.05f);
            k.addView(mx);
            TextView mn = yazi(Typeface.create("sans-serif-light", Typeface.NORMAL));
            mn.setText(Math.round(h.gunMin[i]) + "°");
            mn.setTextColor(yaziRengi());
            mn.setAlpha(0.7f);
            mn.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * 0.036f);
            k.addView(mn);
            sira.addView(k, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        p.addView(sira);
        return p;
    }

    private void olayAc() {
        if (olayAcik) return;
        olayAcik = true;
        if (!sahnede) anaBlok.animate().alpha(0f).setStartDelay(0).setDuration(500).start();
        olayBlok.animate().alpha(1f).setStartDelay(0).setDuration(500).start();
    }

    private void olayGizle() {
        if (!olayAcik) return;
        olayAcik = false;
        handler.removeCallbacks(olayKapat);
        olayBlok.animate().alpha(0f).setStartDelay(0).setDuration(600).start();
        if (!sahnede) anaBlok.animate().alpha(1f).setStartDelay(300).setDuration(600).start();
    }

    // ------------------------------------------------------------- hava durumu

    private void havaGuncelle(HavaServisi.Durum d) {
        havaIkonu.tur(d.tur());
        dereceYazi.setText(Math.round(d.sicaklik) + "°");
        havaYazi.setText(HavaServisi.YER + "\n" + d.durumMetni() + " · Rüzgâr " + Math.round(d.ruzgar) + " km/s");
        yarinYazi.setText(d.yarinKisa() + (d.gunBatimi > 0 ? "  ·  🌅 " + SAAT_DK.format(new Date(d.gunBatimi)) : ""));
        koseHava.setText(HavaServisi.YER + " " + Math.round(d.sicaklik) + "°\n" + d.durumMetni());
    }

    // -------------------------------------------------------------- sahneler

    private void klipBasladi(Klip klip) {
        if (klip == Klip.ORTAYA_YURUME) {
            sahneyeGir();
            if (yonetmen.sevmeSahnesinde()) {
                sagBlok.setAlpha(0f);
                solYazilari(null, "Benimle ilgilen 🥺", "Ekranı aşağı yukarı okşa");
                mesajBlok.animate().alpha(1f).setStartDelay(2500).setDuration(700).start();
            }
        } else if (klip == Klip.SEVILME) {
            solYazilari(null, "Mırrr… 😻", "Çok güzel, devam et");
        } else if (klip == Klip.SIRT_USTU) {
            solYazilari(null, "Seni çok seviyorum 💕", null);
            for (int i = 0; i < 6; i++) {
                final int k = i;
                handler.postDelayed(() -> kalpUcur(ekranW * (0.45f + 0.03f * (k % 3)), ekranH * 0.55f), 400L * i);
            }
        } else if (klip == Klip.DARILMA) {
            solYazilari(null, "Hıh… 😿", "Benimle ilgilenmedin");
        } else if (klip == Klip.ILGI_BEKLE) {
            if (mesajBaslik.getText().length() == 0) solYazilari(null, "Benimle ilgilen 🥺", "Ekranı aşağı yukarı okşa");
        } else if (klip.havaTepkisi()) {
            HavaServisi.Durum d = hava.son();
            if (d != null) sahneYazilari(d);
            mesajBlok.animate().alpha(1f).setStartDelay(300).setDuration(700).start();
            sagBlok.animate().alpha(1f).setStartDelay(600).setDuration(700).start();
        } else if (klip == Klip.YERINE_DONUS) {
            sahnedenCik(true);
        } else if (sahnede && klip.baslangic == Klip.Poz.OTURMA) {
            sahnedenCik(true); // güvenlik: sahne bir şekilde yarıda kaldıysa
        }
        KediYonetmen.Gosterim g = yonetmen.gosterimAl();
        if (g != null) gosterimGoster(g);
        switch (klip) {
            case SABAH_GERINME: olayGoster("Günaydın!", tarihYazi.getText().toString(), 9000); break;
            case KAHVE: olayGoster("Kahve molası ☕", "Bir kahve iç, biraz dinlen", 10000); break;
            case MAMA_AL: olayGoster("Acıktım…", "Mama saati! 🍽", -1); break;
            case MAMA_BIRAK: handler.postDelayed(olayKapat, 2500); break;
            default: break;
        }
    }

    /** Kedinin solu: "Yarın / Yağmurlu / not"; sağı: büyük sıcaklık. Yazılar alana sığacak kadar büyük. */
    private void sahneYazilari(HavaServisi.Durum d) {
        String baslik = d.yarinKisaBaslik();
        mesajUst.setText("Yarın " + HavaServisi.YER + "'da");
        mesajBaslik.setText(baslik);
        mesajAlt.setText(d.yarinNot());
        Paint p = new Paint();
        p.setTypeface(ortaYazi);
        p.setTextSize(100);
        String enUzun = baslik;
        for (String k : baslik.split(" ")) if (p.measureText(k) > p.measureText(enUzun)) enUzun = k;
        boolean ikiSatir = p.measureText(baslik) * (sahneVh * 0.17f / 100f) > solGenislik * 0.95f && baslik.contains(" ");
        mesajBaslik.setMaxLines(ikiSatir ? 2 : 1);
        mesajBaslik.setText(ikiSatir ? baslik.replace(" ", "\n") : baslik);
        float olcu = p.measureText(ikiSatir ? enUzun : baslik);
        mesajBaslik.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(sahneVh * 0.17f, 100f * solGenislik * 0.95f / Math.max(1, olcu)));
        mesajBaslik.setLineSpacing(0, 0.95f);

        String derece = Math.round(d.yarinMax) + "°";
        sicaklikBuyuk.setText(derece);
        sicaklikBuyuk.setTextSize(TypedValue.COMPLEX_UNIT_PX, ledBoyu("88°", sagGenislik * 0.9f, sahneVh * 0.24f));
        sicaklikAlt.setText("en düşük " + Math.round(d.yarinMin) + "°");
    }

    /** Kedinin solundaki büyük yazı (sevme bölümü). */
    private void solYazilari(String ust, String baslik, String alt) {
        mesajUst.setVisibility(ust == null ? View.GONE : View.VISIBLE);
        if (ust != null) mesajUst.setText(ust);
        mesajAlt.setVisibility(alt == null ? View.GONE : View.VISIBLE);
        if (alt != null) mesajAlt.setText(alt);
        Paint p = new Paint();
        p.setTypeface(ortaYazi);
        p.setTextSize(100);
        String[] kelimeler = baslik.split(" ");
        boolean ikiSatir = p.measureText(baslik) * (sahneVh * 0.14f / 100f) > solGenislik * 0.95f && kelimeler.length > 1;
        String metin = baslik;
        if (ikiSatir) {
            int orta = kelimeler.length / 2;
            metin = String.join(" ", java.util.Arrays.copyOfRange(kelimeler, 0, orta)) + "\n"
                    + String.join(" ", java.util.Arrays.copyOfRange(kelimeler, orta, kelimeler.length));
        }
        float enGenis = 1;
        for (String satir : metin.split("\n")) enGenis = Math.max(enGenis, p.measureText(satir));
        mesajBaslik.setMaxLines(2);
        mesajBaslik.setText(metin);
        mesajBaslik.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(sahneVh * 0.14f, 100f * solGenislik * 0.95f / enGenis));
    }

    /** Okşanınca parmağın olduğu yerden yukarı süzülen kalp. */
    private void kalpUcur(float x, float y) {
        TextView k = new TextView(this);
        k.setText(Math.random() < 0.5 ? "❤" : "💕");
        k.setTextColor(Color.rgb(0xFF, 0x5C, 0x8A));
        k.setTextSize(TypedValue.COMPLEX_UNIT_PX, sahneVh * (0.06f + (float) Math.random() * 0.04f));
        kok.addView(k, new FrameLayout.LayoutParams(-2, -2));
        k.setX(x - sahneVh * 0.04f);
        k.setY(y - sahneVh * 0.04f);
        k.animate().translationYBy(-sahneVh * 0.35f).translationXBy((float) (Math.random() - 0.5) * sahneVh * 0.15f)
                .alpha(0f).scaleX(1.4f).scaleY(1.4f).setDuration(1400)
                .withEndAction(() -> kok.removeView(k)).start();
    }

    private float okSurukleme;

    private void sahneyeGir() {
        if (sahnede || isik.karanlik()) return;
        sahnede = true;
        // Büyük saat küçülerek sol üst köşeye kayar, köşe saat belirir.
        float hedefX = koseBlok.getLeft() + koseBlok.getWidth() / 2f;
        float hedefY = koseBlok.getTop() + koseBlok.getHeight() / 2f;
        float merkezX = anaBlok.getLeft() + anaBlok.getWidth() / 2f;
        float merkezY = anaBlok.getTop() + anaBlok.getHeight() / 2f;
        anaBlok.animate().translationX(hedefX - merkezX).translationY(hedefY - merkezY)
                .scaleX(0.3f).scaleY(0.3f).alpha(0f).setStartDelay(0).setDuration(1200).start();
        koseBlok.animate().alpha(1f).setStartDelay(900).setDuration(600).start();
        ayarDugmesi.animate().alpha(0f).setStartDelay(0).setDuration(400).start();
    }

    private void sahnedenCik(boolean animasyonlu) {
        if (!sahnede && anaBlok.getAlpha() == 1f) return;
        sahnede = false;
        long sure = animasyonlu ? 1000 : 0;
        mesajBlok.animate().alpha(0f).setStartDelay(0).setDuration(sure / 2)
                .withEndAction(() -> { mesajBaslik.setText(""); mesajUst.setVisibility(View.VISIBLE); mesajAlt.setVisibility(View.VISIBLE); }).start();
        sagBlok.animate().alpha(0f).setStartDelay(0).setDuration(sure / 2).start();
        koseBlok.animate().alpha(0f).setStartDelay(animasyonlu ? 2500 : 0).setDuration(sure / 2).start();
        ayarDugmesi.animate().alpha(renkOrani > 0.5f ? 0.2f : 0.45f).setStartDelay(animasyonlu ? 2800 : 0).setDuration(sure).start();
        anaBlok.animate().translationX(0).translationY(0).scaleX(1f).scaleY(1f).alpha(olayAcik ? 0f : 1f)
                .setStartDelay(animasyonlu ? 2800 : 0).setDuration(sure).start();
    }

    // ------------------------------------------------------------ gece/gündüz

    private void gorunumuAyarla(boolean karanlik, boolean animasyonlu) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = karanlik ? GECE_PARLAKLIK : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(lp);
        float hedef = karanlik ? 1f : 0f;
        if (renkAnimasyonu != null) renkAnimasyonu.cancel();
        if (!animasyonlu) { renkOraniUygula(hedef); return; }
        renkAnimasyonu = ValueAnimator.ofFloat(renkOrani, hedef);
        renkAnimasyonu.setDuration(1500);
        renkAnimasyonu.addUpdateListener(an -> renkOraniUygula((Float) an.getAnimatedValue()));
        renkAnimasyonu.start();
    }

    private void renkOraniUygula(float oran) {
        renkOrani = oran;
        ArgbEvaluator e = new ArgbEvaluator();
        int ledRenk = (Integer) e.evaluate(oran, LED_GUNDUZ, LED_GECE);
        int yaziRenk = (Integer) e.evaluate(oran, YAZI_GUNDUZ, YAZI_GECE);
        int hayalet = Color.argb(18, Color.red(ledRenk), Color.green(ledRenk), Color.blue(ledRenk));
        int parilti = Color.argb(oran > 0.5f ? 60 : 140, Color.red(ledRenk), Color.green(ledRenk), Color.blue(ledRenk));

        for (TextView t : new TextView[]{saatYazi, koseSaat, dereceYazi, sicaklikBuyuk, geriSayimYazi}) {
            t.setTextColor(ledRenk);
            t.setShadowLayer(Math.max(4f, t.getTextSize() * 0.07f), 0, 0, parilti);
        }
        saatHayalet.setTextColor(hayalet);
        koseHayalet.setTextColor(hayalet);
        for (TextView t : new TextView[]{tarihYazi, havaYazi, yarinYazi, koseHava, mesajAlt, mesajUst, sicaklikAlt, olayAlt}) t.setTextColor(yaziRenk);
        tarihYazi.setAlpha(0.8f);
        yarinYazi.setAlpha(0.75f);
        havaIkonu.renk(yaziRenk);
        if (!sahnede && ayarDugmesi.animate() != null) ayarDugmesi.setAlpha(oran > 0.5f ? 0.2f : 0.45f);
        ayirici.setBackgroundColor(Color.argb(46, Color.red(yaziRenk), Color.green(yaziRenk), Color.blue(yaziRenk)));
    }

    // ------------------------------------------------------------------ jestler

    private void jestleriKur() {
        final GestureDetector algilayici = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { okSurukleme = 0; return true; }

            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (isik.karanlik() || Math.abs(dy) < Math.abs(dx)) return false;
                okSurukleme += Math.abs(dy);
                if (okSurukleme < ekranH * 0.12f) return true;
                okSurukleme = 0;
                if (yonetmen.sevmeSahnesinde()) {
                    yonetmen.oksandi();
                    kalpUcur(e2.getX(), e2.getY());
                    if (!mesajBaslik.getText().toString().startsWith("Mırrr") && !mesajBaslik.getText().toString().startsWith("Seni"))
                        solYazilari(null, "Mırrr… 😻", "Çok güzel, devam et");
                } else {
                    yonetmen.sevmeIste();
                    kalpUcur(e2.getX(), e2.getY());
                }
                return true;
            }

            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                yonetmen.dokunuldu();
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                IsikIzleyici.Mod yeni;
                String mesaj;
                switch (isik.mod()) {
                    case OTOMATIK: yeni = IsikIzleyici.Mod.ZORLA_KARANLIK; mesaj = "Test: ışık kapalı sayılıyor"; break;
                    case ZORLA_KARANLIK: yeni = IsikIzleyici.Mod.ZORLA_AYDINLIK; mesaj = "Test: ışık açık sayılıyor"; break;
                    default: yeni = IsikIzleyici.Mod.OTOMATIK; mesaj = "Işık: otomatik (sensör)"; break;
                }
                isik.modAyarla(yeni);
                gorunumuAyarla(isik.karanlik(), true);
                Toast.makeText(MainActivity.this, mesaj, Toast.LENGTH_SHORT).show();
                return true;
            }

            @Override public void onLongPress(MotionEvent e) {
                StringBuilder sb = new StringBuilder();
                if (!isik.sensorVar()) sb.append("Işık sensörü yok (23–07 gece)");
                else sb.append(String.format(Locale.getDefault(), "Işık: %.1f lux (karanlık ≤ %.1f, aydınlık ≥ %.1f)",
                        Math.max(0, isik.sonLux()), IsikIzleyici.KARANLIK_LUX, IsikIzleyici.AYDINLIK_LUX));
                float db = ses.sonDb();
                sb.append(db < 0 ? "\nSes: ölçülmüyor (mikrofon izni?)"
                        : String.format(Locale.getDefault(), "\nSes: ~%.0f dB · oda tabanı %.0f · kulaklık > %.0f",
                        db, ses.taban(), ses.taban() + SesIzleyici.TETIK_FARK_DB));
                HavaServisi.Durum d = hava.son();
                sb.append(d == null ? "\nHava: henüz alınamadı" : "\n" + d.yarinBaslik());
                Toast.makeText(MainActivity.this, sb.toString(), Toast.LENGTH_LONG).show();
            }
        });
        kok.setOnTouchListener((v, ev) -> {
            int eylem = ev.getActionMasked();
            if (eylem == MotionEvent.ACTION_DOWN) enCokParmak = 1;
            enCokParmak = Math.max(enCokParmak, ev.getPointerCount());
            if (eylem == MotionEvent.ACTION_POINTER_DOWN && ev.getPointerCount() == 3) {
                yonetmen.havaSahnesiniOneAl();
                Toast.makeText(this, "Hava sahnesi sıradaki klipten sonra", Toast.LENGTH_SHORT).show();
                return true;
            }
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
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }
}
