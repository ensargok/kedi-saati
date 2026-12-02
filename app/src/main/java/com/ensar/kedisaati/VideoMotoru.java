package com.ensar.kedisaati;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;

/**
 * Klipleri arka arkaya, siyah kare göstermeden oynatır.
 *
 * Üst üste iki TextureView vardır. Biri oynarken diğerinde sıradaki klip
 * önceden hazırlanır. Öndeki klip bitince (son karesi ekranda kalır) arkadaki
 * başlatılır ve ilk karesi gelince öne alınır.
 */
public class VideoMotoru {

    private static final String ETIKET = "KediSaati";

    public interface Secici {
        Klip siradaki(Klip simdiki);
        void basladi(Klip klip);
        Klip hatadanSonra();
    }

    private static class Yuva {
        TextureView view;
        Surface surface;
        MediaPlayer mp;
        Klip klip;
        boolean hazir;
        boolean baslatBekliyor;
        boolean gosterBekliyor;
    }

    private final Context ctx;
    private final Secici secici;
    private final Yuva[] yuvalar = { new Yuva(), new Yuva() };
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int on = 0;
    private Klip simdiki;
    private boolean calisiyor;
    private Klip bekleyenIlk;

    public VideoMotoru(Context ctx, TextureView a, TextureView b, Secici secici) {
        this.ctx = ctx.getApplicationContext();
        this.secici = secici;
        yuvaKur(yuvalar[0], a);
        yuvaKur(yuvalar[1], b);
    }

    private void yuvaKur(final Yuva y, TextureView view) {
        y.view = view;
        view.setOpaque(true);
        view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                y.surface = new Surface(st);
                if (calisiyor && bekleyenIlk != null && yuzeylerHazir()) {
                    Klip ilk = bekleyenIlk;
                    bekleyenIlk = null;
                    baslatIc(ilk);
                }
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                birak(y);
                if (y.surface != null) { y.surface.release(); y.surface = null; }
                return true;
            }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
        if (view.isAvailable()) y.surface = new Surface(view.getSurfaceTexture());
    }

    private boolean yuzeylerHazir() {
        return yuvalar[0].surface != null && yuvalar[1].surface != null;
    }

    public Klip simdiki() { return simdiki; }

    public void baslat(Klip ilk) {
        calisiyor = true;
        if (yuzeylerHazir()) baslatIc(ilk);
        else bekleyenIlk = ilk;
    }

    public void durdur() {
        calisiyor = false;
        bekleyenIlk = null;
        handler.removeCallbacksAndMessages(null);
        birak(yuvalar[0]);
        birak(yuvalar[1]);
    }

    private void baslatIc(Klip ilk) {
        birak(yuvalar[0]);
        birak(yuvalar[1]);
        on = 0;
        simdiki = null;
        hazirla(yuvalar[0], ilk, true);
    }

    private void hazirla(final Yuva y, Klip klip, boolean hemenBaslat) {
        birak(y);
        if (y.surface == null) return;
        final MediaPlayer mp = new MediaPlayer();
        y.mp = mp;
        y.klip = klip;
        y.hazir = false;
        y.baslatBekliyor = hemenBaslat;
        y.gosterBekliyor = false;
        try (AssetFileDescriptor afd = ctx.getResources().openRawResourceFd(klip.resId)) {
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
        } catch (Exception e) {
            Log.e(ETIKET, "Klip açılamadı: " + klip, e);
            hata();
            return;
        }
        mp.setSurface(y.surface);
        mp.setVolume(0f, 0f);
        mp.setOnPreparedListener(p -> {
            if (!calisiyor || y.mp != mp) return;
            y.hazir = true;
            if (y.baslatBekliyor) oynat(y);
        });
        mp.setOnInfoListener((p, what, extra) -> {
            if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START && y.mp == mp && y.gosterBekliyor) {
                oneGetir(y);
            }
            return false;
        });
        mp.setOnCompletionListener(p -> {
            if (!calisiyor || y.mp != mp || y != yuvalar[on] || y.gosterBekliyor) return;
            bitti();
        });
        mp.setOnErrorListener((p, what, extra) -> {
            Log.e(ETIKET, "Oynatma hatası " + what + "/" + extra + " klip=" + y.klip);
            if (y.mp == mp) hata();
            return true;
        });
        mp.prepareAsync();
    }

    private void oynat(final Yuva y) {
        y.baslatBekliyor = false;
        y.gosterBekliyor = true;
        y.mp.start();
        final MediaPlayer mp = y.mp;
        // Bazı cihazlar "ilk kare" bilgisini göndermez; kısa bir süre sonra yine de öne al.
        handler.postDelayed(() -> {
            if (calisiyor && y.mp == mp && y.gosterBekliyor) oneGetir(y);
        }, 120);
    }

    private void oneGetir(Yuva y) {
        y.gosterBekliyor = false;
        on = (y == yuvalar[0]) ? 0 : 1;
        y.view.bringToFront();
        View ebeveyn = (View) y.view.getParent();
        if (ebeveyn != null) ebeveyn.invalidate();

        simdiki = y.klip;
        secici.basladi(simdiki);

        // Sıradakini arkada hazırla (bitişte durum değiştiyse yeniden seçilir).
        hazirla(yuvalar[1 - on], secici.siradaki(simdiki), false);
    }

    private void bitti() {
        Klip istenen = secici.siradaki(simdiki);
        Yuva arka = yuvalar[1 - on];
        if (arka.mp != null && arka.klip == istenen) {
            if (arka.hazir) oynat(arka);
            else arka.baslatBekliyor = true;
        } else {
            // Karar değişti (ör. ışık söndü): doğru klibi hazırla, hazır olunca başlasın.
            // Bu sırada öndeki klibin son karesi ekranda kalır.
            hazirla(arka, istenen, true);
        }
    }

    private void hata() {
        handler.removeCallbacksAndMessages(null);
        if (!calisiyor) return;
        handler.postDelayed(() -> {
            if (calisiyor && yuzeylerHazir()) baslatIc(secici.hatadanSonra());
        }, 500);
    }

    private static void birak(Yuva y) {
        if (y.mp != null) {
            try { y.mp.release(); } catch (Exception ignored) { }
            y.mp = null;
        }
        y.klip = null;
        y.hazir = false;
        y.baslatBekliyor = false;
        y.gosterBekliyor = false;
    }
}
