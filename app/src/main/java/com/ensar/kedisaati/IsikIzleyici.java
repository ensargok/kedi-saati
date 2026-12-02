package com.ensar.kedisaati;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;

import java.util.Calendar;

/**
 * Oda ışığını izler ve "karanlık mı" kararını verir.
 *
 * Titremeyi önlemek için iki eşik ve bekleme süresi vardır: ışık KARANLIK_LUX
 * altına inip KARARMA_SURESI_MS boyunca orada kalırsa karanlık, AYDINLIK_LUX
 * üstüne çıkıp AYDINLANMA_SURESI_MS boyunca kalırsa aydınlık sayılır.
 *
 * Telefonda ışık sensörü yoksa 23:00–07:00 arası karanlık kabul edilir.
 * Elle zorlama (test için) otomatiği geçersiz kılar.
 */
public class IsikIzleyici implements SensorEventListener {

    public interface Dinleyici { void karanlikDegisti(boolean karanlik); }

    public enum Mod { OTOMATIK, ZORLA_KARANLIK, ZORLA_AYDINLIK }

    // Gerekirse bu değerleri kendi odana göre ayarla.
    static final float KARANLIK_LUX = 1.5f;
    static final float AYDINLIK_LUX = 4f;
    static final long KARARMA_SURESI_MS = 3000;
    static final long AYDINLANMA_SURESI_MS = 1500;
    static final int YEDEK_GECE_BASLANGIC = 23;
    static final int YEDEK_GECE_BITIS = 7;

    private final SensorManager sensorYoneticisi;
    private final Sensor isikSensoru;
    private final Dinleyici dinleyici;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Mod mod = Mod.OTOMATIK;
    private boolean sensorKaranlik = false;
    private boolean bildirilen = false;
    private long esikGecisZamani = -1;
    private float sonLux = -1;

    private final Runnable yedekKontrol = new Runnable() {
        @Override public void run() {
            sensorKaranlik = yedekSaatKaranlik();
            yayinla();
            handler.postDelayed(this, 30_000);
        }
    };

    public IsikIzleyici(Context context, Dinleyici dinleyici) {
        this.sensorYoneticisi = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        this.isikSensoru = sensorYoneticisi != null ? sensorYoneticisi.getDefaultSensor(Sensor.TYPE_LIGHT) : null;
        this.dinleyici = dinleyici;
        // İlk değer: sensör yoksa saate göre, varsa ilk okumaya kadar aydınlık.
        this.sensorKaranlik = isikSensoru == null && yedekSaatKaranlik();
        this.bildirilen = karanlik();
    }

    public boolean sensorVar() { return isikSensoru != null; }

    public float sonLux() { return sonLux; }

    public void baslat() {
        sonLux = -1;
        esikGecisZamani = -1;
        if (isikSensoru != null) {
            sensorYoneticisi.registerListener(this, isikSensoru, SensorManager.SENSOR_DELAY_NORMAL);
        } else {
            handler.post(yedekKontrol);
        }
    }

    public void durdur() {
        if (isikSensoru != null) sensorYoneticisi.unregisterListener(this);
        handler.removeCallbacksAndMessages(null);
    }

    public void modAyarla(Mod yeni) {
        mod = yeni;
        yayinla();
    }

    public Mod mod() { return mod; }

    public boolean karanlik() {
        switch (mod) {
            case ZORLA_KARANLIK: return true;
            case ZORLA_AYDINLIK: return false;
            default: return sensorKaranlik;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float lux = event.values[0];
        boolean ilkOkuma = sonLux < 0;
        sonLux = lux;
        long simdi = System.currentTimeMillis();

        if (ilkOkuma) {
            // Uygulama açılırken beklemeden mevcut duruma geç.
            sensorKaranlik = lux <= KARANLIK_LUX;
            yayinla();
            return;
        }

        boolean hedefYon;           // eşiği aşarsak varacağımız durum
        boolean esikAsildi;
        if (sensorKaranlik) {
            hedefYon = false;
            esikAsildi = lux >= AYDINLIK_LUX;
        } else {
            hedefYon = true;
            esikAsildi = lux <= KARANLIK_LUX;
        }

        if (!esikAsildi) {
            esikGecisZamani = -1;
            return;
        }
        if (esikGecisZamani < 0) esikGecisZamani = simdi;
        long gerekli = hedefYon ? KARARMA_SURESI_MS : AYDINLANMA_SURESI_MS;
        if (simdi - esikGecisZamani >= gerekli) {
            sensorKaranlik = hedefYon;
            esikGecisZamani = -1;
            yayinla();
        } else {
            // Sensör yalnızca değer değişince olay gönderir; sabit karanlıkta
            // süre dolunca yeniden kontrol edebilmek için zamanlayıcı kur.
            handler.removeCallbacks(sureKontrol);
            handler.postDelayed(sureKontrol, gerekli - (simdi - esikGecisZamani) + 50);
        }
    }

    private final Runnable sureKontrol = new Runnable() {
        @Override public void run() {
            if (esikGecisZamani < 0 || sonLux < 0) return;
            boolean hedefYon = !sensorKaranlik;
            boolean hala = hedefYon ? sonLux <= KARANLIK_LUX : sonLux >= AYDINLIK_LUX;
            long gerekli = hedefYon ? KARARMA_SURESI_MS : AYDINLANMA_SURESI_MS;
            if (hala && System.currentTimeMillis() - esikGecisZamani >= gerekli) {
                sensorKaranlik = hedefYon;
                esikGecisZamani = -1;
                yayinla();
            }
        }
    };

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    private void yayinla() {
        boolean k = karanlik();
        if (k != bildirilen) {
            bildirilen = k;
            dinleyici.karanlikDegisti(k);
        }
    }

    private static boolean yedekSaatKaranlik() {
        int saat = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return saat >= YEDEK_GECE_BASLANGIC || saat < YEDEK_GECE_BITIS;
    }
}
