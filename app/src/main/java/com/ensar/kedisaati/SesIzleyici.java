package com.ensar.kedisaati;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Mikrofondan oda ses seviyesini ölçer. Ses kaydedilmez, sadece anlık seviye hesaplanır.
 *
 * Telefon mikrofonları desibeli farklı ölçer; bu yüzden sabit eşik yerine odanın
 * kendi sessizlik seviyesi (taban) sürekli öğrenilir:
 *  - Ses tabanın TETIK_FARK_DB üstüne çıkıp GURULTU_SURESI_MS kalırsa → gürültü.
 *  - Ses tabanın SAKIN_FARK_DB üstünün altına inip SESSIZLIK_SURESI_MS kalırsa → sessiz.
 * Gerekirse ölçüm geçici olarak durdurulabilir ({@link #sustur}).
 */
public class SesIzleyici {

    public interface Dinleyici { void gurultuDegisti(boolean gurultulu); }

    static float TETIK_FARK_DB = 15f;          // tabanın bu kadar üstü = gürültü (düşük = daha hassas)
    static final float SAKIN_FARK_DB = 5f;
    static final float KALIBRASYON = 90f;      // dBFS + bu ≈ dB (gösterim için)
    static final long GURULTU_SURESI_MS = 1000;
    static final long SESSIZLIK_SURESI_MS = 5000;
    static final long VERI_YOK_MS = 3000;      // mikrofon susarsa sessiz say

    private final Dinleyici dinleyici;
    private final Handler ana = new Handler(Looper.getMainLooper());
    private volatile boolean calisiyor;
    private volatile float sonDb = -1;
    private float taban = -1;
    private boolean gurultulu;
    private long esikZamani = -1;
    private long sonVeri;
    private long susturBitis;
    private int ilkOkumaSayisi;

    private final Runnable bekci = new Runnable() {
        @Override public void run() {
            if (!calisiyor) return;
            long simdi = SystemClock.elapsedRealtime();
            if (gurultulu && simdi - sonVeri > VERI_YOK_MS && simdi > susturBitis) degis(false);
            ana.postDelayed(this, 500);
        }
    };

    public SesIzleyici(Dinleyici dinleyici) { this.dinleyici = dinleyici; }

    public float sonDb() { return sonDb; }
    public float taban() { return taban; }
    public boolean gurultulu() { return gurultulu; }

    /** Uygulamanın kendi sesi çalarken ölçümü bir süre yok say. */
    public void sustur(long ms) {
        susturBitis = Math.max(susturBitis, SystemClock.elapsedRealtime() + ms);
        esikZamani = -1;
    }

    @SuppressLint("MissingPermission") // izin MainActivity'de kontrol ediliyor
    public void baslat() {
        if (calisiyor) return;
        calisiyor = true;
        sonVeri = SystemClock.elapsedRealtime();
        ana.post(bekci);
        new Thread(() -> {
            int oran = 16000;
            int min = AudioRecord.getMinBufferSize(oran, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioRecord kayit;
            try {
                kayit = new AudioRecord(MediaRecorder.AudioSource.MIC, oran,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, oran));
                if (kayit.getState() != AudioRecord.STATE_INITIALIZED) { kayit.release(); calisiyor = false; return; }
                kayit.startRecording();
            } catch (Exception e) {
                Log.w("KediSaati", "Mikrofon açılamadı", e);
                calisiyor = false;
                return;
            }
            short[] tampon = new short[oran / 10]; // 100 ms
            float yumusak = 0;
            boolean ilk = true;
            while (calisiyor) {
                int n = kayit.read(tampon, 0, tampon.length);
                if (n <= 0) { SystemClock.sleep(50); continue; }
                double top = 0;
                for (int i = 0; i < n; i++) top += (double) tampon[i] * tampon[i];
                double rms = Math.sqrt(top / n);
                float db = (float) (20 * Math.log10(Math.max(rms, 1) / 32768.0) + KALIBRASYON);
                yumusak = ilk ? db : yumusak * 0.5f + db * 0.5f;
                ilk = false;
                final float d = yumusak;
                ana.post(() -> degerlendir(d));
            }
            try { kayit.stop(); } catch (Exception ignored) { }
            kayit.release();
        }, "ses").start();
    }

    public void durdur() {
        calisiyor = false;
        ana.removeCallbacksAndMessages(null);
        esikZamani = -1;
        if (gurultulu) degis(false);
    }

    private void degerlendir(float db) {
        if (!calisiyor) return;
        long simdi = SystemClock.elapsedRealtime();
        sonVeri = simdi;
        sonDb = db;
        if (simdi < susturBitis) return;

        // Tabanı öğren: aşağı hızlı, yukarı çok yavaş iner/çıkar. Gürültü sırasında güncelleme.
        if (taban < 0 || ilkOkumaSayisi < 20) {
            taban = taban < 0 ? db : Math.min(taban, db) * 0.7f + db * 0.3f;
            ilkOkumaSayisi++;
            return;
        }
        if (!gurultulu) {
            if (db < taban) taban += (db - taban) * 0.15f;
            else taban += (db - taban) * 0.003f;
        } else {
            // Uzun süren sabit ses (TV gibi) ~1 dk içinde odanın normal sesi sayılır.
            taban += (db - taban) * 0.0025f;
        }

        boolean asildi = gurultulu ? db < taban + SAKIN_FARK_DB : db >= taban + TETIK_FARK_DB;
        if (!asildi) { esikZamani = -1; return; }
        if (esikZamani < 0) esikZamani = simdi;
        long gerekli = gurultulu ? SESSIZLIK_SURESI_MS : GURULTU_SURESI_MS;
        if (simdi - esikZamani >= gerekli) degis(!gurultulu);
    }

    private void degis(boolean yeni) {
        gurultulu = yeni;
        esikZamani = -1;
        dinleyici.gurultuDegisti(yeni);
    }
}
