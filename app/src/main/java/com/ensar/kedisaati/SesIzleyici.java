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
 * Telefon mikrofonları gerçek desibeli tam ölçmez; KALIBRASYON değeri dBFS'i yaklaşık
 * dB SPL'ye çevirir. Uzun basınca ekranda görünen değere göre ESIK_DB'yi ayarla.
 */
public class SesIzleyici {

    public interface Dinleyici { void gurultuDegisti(boolean gurultulu); }

    static float ESIK_DB = 55f;               // bunun üstü "gürültü"
    static final float KALIBRASYON = 90f;     // dBFS + bu = yaklaşık dB
    static final long GURULTU_SURESI_MS = 1500;   // eşik üstünde bu kadar kalırsa sinirlenir
    static final long SESSIZLIK_SURESI_MS = 10_000; // eşiğin 5 dB altında bu kadar kalırsa sakinleşir

    private final Dinleyici dinleyici;
    private final Handler ana = new Handler(Looper.getMainLooper());
    private volatile boolean calisiyor;
    private Thread is;
    private volatile float sonDb = -1;
    private boolean gurultulu;
    private long esikZamani = -1;

    public SesIzleyici(Dinleyici dinleyici) { this.dinleyici = dinleyici; }

    public float sonDb() { return sonDb; }
    public boolean gurultulu() { return gurultulu; }

    @SuppressLint("MissingPermission") // izin MainActivity'de kontrol ediliyor
    public void baslat() {
        if (calisiyor) return;
        calisiyor = true;
        is = new Thread(() -> {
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
                if (n <= 0) continue;
                double top = 0;
                for (int i = 0; i < n; i++) top += (double) tampon[i] * tampon[i];
                double rms = Math.sqrt(top / n);
                float db = (float) (20 * Math.log10(Math.max(rms, 1) / 32768.0) + KALIBRASYON);
                yumusak = ilk ? db : yumusak * 0.6f + db * 0.4f;
                ilk = false;
                sonDb = yumusak;
                final float d = yumusak;
                ana.post(() -> degerlendir(d));
            }
            try { kayit.stop(); } catch (Exception ignored) { }
            kayit.release();
        }, "ses");
        is.start();
    }

    public void durdur() {
        calisiyor = false;
        is = null;
        esikZamani = -1;
        if (gurultulu) {
            gurultulu = false;
            dinleyici.gurultuDegisti(false);
        }
    }

    private void degerlendir(float db) {
        if (!calisiyor) return;
        long simdi = SystemClock.elapsedRealtime();
        boolean asildi = gurultulu ? db < ESIK_DB - 5 : db >= ESIK_DB;
        if (!asildi) { esikZamani = -1; return; }
        if (esikZamani < 0) esikZamani = simdi;
        long gerekli = gurultulu ? SESSIZLIK_SURESI_MS : GURULTU_SURESI_MS;
        if (simdi - esikZamani >= gerekli) {
            gurultulu = !gurultulu;
            esikZamani = -1;
            dinleyici.gurultuDegisti(gurultulu);
        }
    }
}
