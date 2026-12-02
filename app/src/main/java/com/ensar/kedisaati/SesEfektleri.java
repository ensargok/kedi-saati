package com.ensar.kedisaati;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.Map;

/**
 * Kliplere eşlik eden kısa ses efektleri. Oda karanlıkken (uyku) hiç ses çalmaz.
 * Kedi sesleri: Kerzoven, "Cat Purr & Meow", OpenGameArt, CC0.
 * Hava ve diğer efektler: uygulama için sentezlendi.
 */
public class SesEfektleri {

    /** Bir efekt: ses, klip başından gecikme (ms), ses düzeyi (0..1), süre (ms). */
    private static class Efekt {
        final int ses; final int gecikme; final float duzey; final int sure;
        Efekt(int ses, int gecikme, float duzey, int sure) {
            this.ses = ses; this.gecikme = gecikme; this.duzey = duzey; this.sure = sure;
        }
    }

    public static float GENEL_DUZEY = 0.7f;

    private final SoundPool havuz;
    private final Map<Integer, Integer> yuklu = new HashMap<>();
    private final Map<Klip, Efekt[]> plan = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SesIzleyici mikrofon;
    private boolean acik = true;

    public SesEfektleri(Context ctx, SesIzleyici mikrofon) {
        this.mikrofon = mikrofon;
        havuz = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        int[] hepsi = {R.raw.sfx_softmew, R.raw.sfx_mewpurr, R.raw.sfx_mewpurr2, R.raw.sfx_mewfood,
                R.raw.sfx_mirlama, R.raw.sfx_yagmur, R.raw.sfx_gok, R.raw.sfx_ruzgar, R.raw.sfx_soguk,
                R.raw.sfx_vantilator, R.raw.sfx_sis, R.raw.sfx_kelebek, R.raw.sfx_fare, R.raw.sfx_hapsirik};
        for (int r : hepsi) yuklu.put(r, havuz.load(ctx, r, 1));

        plan.put(Klip.UYANMA, new Efekt[]{new Efekt(R.raw.sfx_softmew, 2600, 0.8f, 2500)});
        plan.put(Klip.GOZ_KIRPMA, new Efekt[]{new Efekt(R.raw.sfx_mewpurr, 1800, 0.6f, 1500)});
        plan.put(Klip.GECE_HUYSUZLUGU, new Efekt[]{new Efekt(R.raw.sfx_mewfood, 3200, 0.8f, 1200)});
        plan.put(Klip.KELEBEK, new Efekt[]{new Efekt(R.raw.sfx_kelebek, 700, 0.8f, 3000)});
        plan.put(Klip.FARE, new Efekt[]{new Efekt(R.raw.sfx_fare, 600, 0.55f, 3000)});
        plan.put(Klip.ORTAYA_YURUME, new Efekt[]{new Efekt(R.raw.sfx_mewpurr2, 4600, 0.8f, 2500)});
        plan.put(Klip.HAVA_YAGMURLU, new Efekt[]{new Efekt(R.raw.sfx_yagmur, 0, 0.9f, 6000)});
        plan.put(Klip.HAVA_GOK_GURULTULU, new Efekt[]{new Efekt(R.raw.sfx_gok, 0, 1f, 5000),
                new Efekt(R.raw.sfx_mewfood, 1400, 0.6f, 1200)});
        plan.put(Klip.HAVA_RUZGARLI, new Efekt[]{new Efekt(R.raw.sfx_ruzgar, 0, 0.9f, 6000)});
        plan.put(Klip.HAVA_SOGUK, new Efekt[]{new Efekt(R.raw.sfx_soguk, 0, 0.9f, 6000)});
        plan.put(Klip.HAVA_COK_SICAK, new Efekt[]{new Efekt(R.raw.sfx_vantilator, 600, 0.9f, 5400)});
        plan.put(Klip.HAVA_SISLI, new Efekt[]{new Efekt(R.raw.sfx_sis, 0, 1f, 6000)});
        plan.put(Klip.HAVA_KARLI, new Efekt[]{new Efekt(R.raw.sfx_kelebek, 300, 0.35f, 3000),
                new Efekt(R.raw.sfx_hapsirik, 3600, 0.9f, 1200)});
        plan.put(Klip.HAVA_GUNESLI, new Efekt[]{new Efekt(R.raw.sfx_mewpurr, 2300, 0.8f, 1500),
                new Efekt(R.raw.sfx_mirlama, 3500, 0.5f, 2500)});
        plan.put(Klip.KULAKLIK_TAK, new Efekt[]{new Efekt(R.raw.sfx_mewfood, 700, 0.9f, 1200)});
        plan.put(Klip.KULAKLIK_CIKAR, new Efekt[]{new Efekt(R.raw.sfx_mewpurr, 3200, 0.7f, 1500)});
    }

    public void acik(boolean a) {
        acik = a;
        if (!a) durdur();
    }

    public boolean acik() { return acik; }

    /** Klip başladığında çağrılır. karanlik ise hiçbir şey çalmaz. */
    public void klipBasladi(Klip klip, boolean karanlik) {
        if (!acik || karanlik) return;
        Efekt[] e = plan.get(klip);
        if (e == null) return;
        for (Efekt ef : e) {
            handler.postDelayed(() -> cal(ef), ef.gecikme);
        }
    }

    private void cal(Efekt ef) {
        Integer id = yuklu.get(ef.ses);
        if (id == null || !acik) return;
        float v = ef.duzey * GENEL_DUZEY;
        int akis = havuz.play(id, v, v, 1, 0, 1f);
        if (akis != 0 && mikrofon != null) mikrofon.sustur(ef.sure + 700);
    }

    public void durdur() {
        handler.removeCallbacksAndMessages(null);
        havuz.autoPause();
    }

    public void devam() { havuz.autoResume(); }

    public void birak() {
        durdur();
        havuz.release();
    }
}
