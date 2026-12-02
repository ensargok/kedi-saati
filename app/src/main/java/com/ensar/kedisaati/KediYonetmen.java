package com.ensar.kedisaati;

import java.util.Calendar;
import java.util.Random;

/**
 * Sıradaki klibi seçer. {@link #siradaki} yan etkisizdir; seçilen klip gerçekten
 * oynamaya başlayınca {@link #basladi} çağrılır.
 *
 * Öncelik sırası (kedi oturma pozundayken):
 *  1. Oda karanlık → uykuya geçiş
 *  2. Gürültü var → kulaklık tak
 *  3. Hava sahnesi zamanı geldi (5 dk'da bir) → ortaya yürü, tepki ver, yerine dön
 *  4. Gece uyandırıldıysa → gece huysuzluğu
 *  5. Saat başı → saate bakış
 *  6. Ara sıra → göz kırpma / saate bakış / kelebek / fare
 *  7. Aksi halde → bekleme
 */
public class KediYonetmen {

    public interface Durum {
        boolean karanlik();
        boolean gurultulu();
        /** Hava sahnesinde oynatılacak tepki; hava bilgisi yoksa null. */
        Klip havaTepkisi();
    }

    static final long HAVA_SAHNESI_ARALIK_MS = 60_000L;      // her dakika
    static final long ILK_HAVA_SAHNESI_MS = 20_000L;
    private static final long VARYASYON_MIN_MS = 12_000;
    private static final long VARYASYON_MAX_MS = 25_000;
    private static final int GECE_BASLANGIC_SAATI = 0;
    private static final int GECE_BITIS_SAATI = 6;

    /** Sırayla döner: kelebek ve fare düzenli gelsin. */
    private static final Klip[] VARYASYONLAR = {
            Klip.KELEBEK, Klip.GOZ_KIRPMA, Klip.FARE, Klip.SAATE_BAKIS
    };
    private int varyasyonSirasi;

    private final Durum durum;
    private final Random rastgele = new Random();
    private long sonrakiVaryasyonZamani;
    private Klip sonrakiVaryasyon;
    private int sonDuyurulanSaat = -1;
    private long sonrakiHavaZamani;
    private boolean tepkiBekliyor;

    public KediYonetmen(Durum durum) {
        this.durum = durum;
        long simdi = System.currentTimeMillis();
        varyasyonPlanla(simdi);
        sonrakiHavaZamani = simdi + ILK_HAVA_SAHNESI_MS;
    }

    public Klip ilkKlip() {
        return durum.karanlik() ? Klip.UYKU : Klip.BEKLEME;
    }

    /** Hata sonrası ya da bilinmeyen durumda güvenli başlangıç. */
    public Klip guvenliKlip() { return ilkKlip(); }

    public Klip siradaki(Klip simdiki) {
        boolean karanlik = durum.karanlik();
        boolean gurultu = durum.gurultulu() && !karanlik;

        switch (simdiki.bitis) {
            case UYKU:
                return karanlik ? Klip.UYKU : Klip.UYANMA;

            case KULAKLIK:
                return gurultu ? Klip.KULAKLIK_DONGU : Klip.KULAKLIK_CIKAR;

            case MERKEZ: {
                if (karanlik || gurultu || !tepkiBekliyor) return Klip.YERINE_DONUS;
                Klip t = durum.havaTepkisi();
                return t != null ? t : Klip.YERINE_DONUS;
            }

            case OTURMA:
            default: {
                if (karanlik) return Klip.UYKUYA_GECIS;
                if (gurultu) return Klip.KULAKLIK_TAK;

                long simdi = System.currentTimeMillis();
                if (simdi >= sonrakiHavaZamani && durum.havaTepkisi() != null) return Klip.ORTAYA_YURUME;

                Calendar takvim = Calendar.getInstance();
                int saat = takvim.get(Calendar.HOUR_OF_DAY);
                if (simdiki == Klip.UYANMA && saat >= GECE_BASLANGIC_SAATI && saat < GECE_BITIS_SAATI)
                    return Klip.GECE_HUYSUZLUGU;
                if (takvim.get(Calendar.MINUTE) == 0 && saat != sonDuyurulanSaat) return Klip.SAATE_BAKIS;
                if (simdiki == Klip.BEKLEME && simdi >= sonrakiVaryasyonZamani) return sonrakiVaryasyon;
                return Klip.BEKLEME;
            }
        }
    }

    /** Test için: hava sahnesi bir sonraki uygun anda başlasın. */
    public void havaSahnesiniOneAl() { sonrakiHavaZamani = 0; }

    /** Seçilen klip ekranda oynamaya başladığında çağrılır. */
    public void basladi(Klip klip) {
        long simdi = System.currentTimeMillis();
        switch (klip) {
            case ORTAYA_YURUME:
                tepkiBekliyor = true;
                break;
            case YERINE_DONUS:
                tepkiBekliyor = false;
                sonrakiHavaZamani = simdi + HAVA_SAHNESI_ARALIK_MS;
                varyasyonPlanla(simdi);
                break;
            case SAATE_BAKIS: {
                if (klip == sonrakiVaryasyon) varyasyonSirasi++;
                Calendar takvim = Calendar.getInstance();
                if (takvim.get(Calendar.MINUTE) == 0) sonDuyurulanSaat = takvim.get(Calendar.HOUR_OF_DAY);
                varyasyonPlanla(simdi);
                break;
            }
            case GOZ_KIRPMA: case KELEBEK: case FARE:
                if (klip == sonrakiVaryasyon) varyasyonSirasi++;
                varyasyonPlanla(simdi);
                break;
            case UYANMA:
                // Uyandıktan sonra hava bildirimi hemen gelmesin.
                sonrakiHavaZamani = simdi + HAVA_SAHNESI_ARALIK_MS;
                varyasyonPlanla(simdi);
                break;
            case GECE_HUYSUZLUGU: case KULAKLIK_CIKAR:
                varyasyonPlanla(simdi);
                break;
            case UYKUYA_GECIS:
                // Uyanınca hava sahnesi hemen gelmesin.
                sonrakiHavaZamani = Math.max(sonrakiHavaZamani, simdi + ILK_HAVA_SAHNESI_MS);
                break;
            default:
                if (klip.havaTepkisi()) tepkiBekliyor = false;
        }
    }

    private void varyasyonPlanla(long simdi) {
        sonrakiVaryasyonZamani = simdi + VARYASYON_MIN_MS
                + (long) (rastgele.nextDouble() * (VARYASYON_MAX_MS - VARYASYON_MIN_MS));
        sonrakiVaryasyon = VARYASYONLAR[varyasyonSirasi % VARYASYONLAR.length];
    }
}
