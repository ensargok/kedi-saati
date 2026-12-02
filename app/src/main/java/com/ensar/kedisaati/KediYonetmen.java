package com.ensar.kedisaati;

import java.util.Calendar;
import java.util.Random;

/**
 * Sıradaki klibi seçer. {@link #siradaki} yan etkisizdir (aynı anda birkaç kez
 * çağrılabilir); seçim gerçekten oynamaya başlayınca {@link #basladi} çağrılır.
 *
 * Kurallar:
 *  - Oturma pozunda biten bir klipten sonra oda karanlıksa uykuya geçilir.
 *  - Uyku pozunda biten bir klipten sonra oda hâlâ karanlıksa uyku döngüsü,
 *    aydınlandıysa uyanma oynar.
 *  - Uyanırken oda yeniden karardıysa doğrudan tekrar uykuya geçer.
 *  - Gece 00:00–06:00 arasında uyandırılırsa bir kez "gece huysuzluğu" oynar.
 *  - Her saat başı bir kez saate bakar.
 *  - Beklerken ara sıra (45–120 sn'de bir) göz kırpar veya saate bakar.
 */
public class KediYonetmen {

    private static final long VARYASYON_MIN_MS = 45_000;
    private static final long VARYASYON_MAX_MS = 120_000;
    private static final int GECE_BASLANGIC_SAATI = 0;  // dahil
    private static final int GECE_BITIS_SAATI = 6;      // hariç

    private final Random rastgele = new Random();
    private long sonrakiVaryasyonZamani;
    private Klip sonrakiVaryasyon;
    private int sonDuyurulanSaat = -1;

    public KediYonetmen() {
        varyasyonPlanla(System.currentTimeMillis());
    }

    public Klip ilkKlip(boolean karanlik) {
        return karanlik ? Klip.UYKU : Klip.BEKLEME;
    }

    public Klip siradaki(Klip simdiki, boolean karanlik) {
        long simdi = System.currentTimeMillis();
        Calendar takvim = Calendar.getInstance();
        int saat = takvim.get(Calendar.HOUR_OF_DAY);
        int dakika = takvim.get(Calendar.MINUTE);

        if (simdiki.bitis == Klip.Poz.UYKU) {
            return karanlik ? Klip.UYKU : Klip.UYANMA;
        }

        // Oturma pozunda bitti.
        if (karanlik) return Klip.UYKUYA_GECIS;

        if (simdiki == Klip.UYANMA && geceMi(saat)) return Klip.GECE_HUYSUZLUGU;

        if (dakika == 0 && saat != sonDuyurulanSaat) return Klip.SAATE_BAKIS;

        if (simdiki == Klip.BEKLEME && simdi >= sonrakiVaryasyonZamani) return sonrakiVaryasyon;

        return Klip.BEKLEME;
    }

    /** Seçilen klip ekranda oynamaya başladığında çağrılır. */
    public void basladi(Klip klip) {
        long simdi = System.currentTimeMillis();
        if (klip == Klip.SAATE_BAKIS) {
            Calendar takvim = Calendar.getInstance();
            if (takvim.get(Calendar.MINUTE) == 0) sonDuyurulanSaat = takvim.get(Calendar.HOUR_OF_DAY);
        }
        if (klip == Klip.GOZ_KIRPMA || klip == Klip.SAATE_BAKIS || klip == Klip.GECE_HUYSUZLUGU
                || klip == Klip.UYANMA) {
            varyasyonPlanla(simdi);
        }
    }

    private void varyasyonPlanla(long simdi) {
        long aralik = VARYASYON_MIN_MS
                + (long) (rastgele.nextDouble() * (VARYASYON_MAX_MS - VARYASYON_MIN_MS));
        sonrakiVaryasyonZamani = simdi + aralik;
        // Göz kırpma daha sık, saate bakış daha seyrek.
        sonrakiVaryasyon = rastgele.nextInt(3) == 0 ? Klip.SAATE_BAKIS : Klip.GOZ_KIRPMA;
    }

    private static boolean geceMi(int saat) {
        return saat >= GECE_BASLANGIC_SAATI && saat < GECE_BITIS_SAATI;
    }
}
