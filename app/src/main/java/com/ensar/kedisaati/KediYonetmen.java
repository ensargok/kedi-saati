package com.ensar.kedisaati;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Sıradaki klibi seçer. {@link #siradaki} yan etkisizdir; seçilen klip gerçekten
 * oynamaya başlayınca {@link #basladi} çağrılır.
 *
 * Öncelik sırası (kedi oturma pozundayken):
 *  1. Oda karanlık → uykuya geçiş
 *  2. Gürültü var → kulaklık tak
 *  3. Saatli sahneler (kedi uyanıksa): her saat başı şapkalı kutlama, 07:00 sabah gerinmesi,
 *     12:00 mama, 15:00 kahve (bunlar saat başı kutlamasından hemen sonra gelir)
 *  4. Hava sahnesi zamanı (her dakika) → ortaya yürü, tepki ver, yerine dön
 *  5. Ekrana dokunulduysa → göz kırpma
 *  6. Gece uyandırıldıysa → gece huysuzluğu; saat başı → saate bakış
 *  7. Ara sıra → boş an sahneleri (sırayla, karışık)
 *  8. Aksi halde → bekleme
 */
public class KediYonetmen {

    public interface Durum {
        boolean karanlik();
        boolean gurultulu();
        /** Hava sahnesinde oynatılacak tepki; hava bilgisi yoksa null. */
        Klip havaTepkisi();
    }

    static final long HAVA_SAHNESI_ARALIK_MS = 60_000L;
    static final long ILK_HAVA_SAHNESI_MS = 20_000L;
    private static final long VARYASYON_MIN_MS = 12_000;
    private static final long VARYASYON_MAX_MS = 25_000;
    private static final int GECE_BASLANGIC_SAATI = 0;
    private static final int GECE_BITIS_SAATI = 6;

    /** Saatli sahnelerin süreleri ve pencereleri. */
    static final long SAPKA_SURESI_MS = 60_000;   // şapka bir dakika takılı kalır
    static final long MAMA_SURESI_MS = 60_000;    // mama kabıyla bir dakika bekler
    private static final int OLAY_PENCERESI_DK = 5; // uyanıkken bu dakikalar içinde yakalanır

    private static final Klip[] BOS_ANLAR = {
            Klip.KELEBEK, Klip.GOZ_KIRPMA, Klip.FARE, Klip.YUMAK, Klip.SAATE_BAKIS, Klip.LAZER,
            Klip.TEMIZLENME, Klip.SAATE_PATI, Klip.KULAK_KASIMA, Klip.KUTU, Klip.EKRAN_TIK,
            Klip.UYUKLAMA, Klip.MAMA_KABI
    };

    private final Durum durum;
    private final Random rastgele = new Random();
    private final List<Klip> sira = new ArrayList<>();
    private long sonrakiVaryasyonZamani;
    private Klip sonrakiVaryasyon;
    private int sonDuyurulanSaat = -1;
    private long sonrakiHavaZamani;
    private boolean tepkiBekliyor;
    private boolean dokunuldu;

    // Saatli sahneler: her biri günde bir kez (gün = yılın günü)
    private int sapkaSaati = -1, sabahGunu = -1, mamaGunu = -1, kahveGunu = -1;
    private long sapkaBitis, mamaBitis;

    /** Test için değiştirilebilir saat. */
    static java.util.function.LongSupplier SAAT = System::currentTimeMillis;
    private static long simdiMs() { return SAAT.getAsLong(); }
    private static Calendar takvim() { Calendar c = Calendar.getInstance(); c.setTimeInMillis(simdiMs()); return c; }

    public KediYonetmen(Durum durum) {
        this.durum = durum;
        long simdi = simdiMs();
        varyasyonPlanla(simdi);
        sonrakiHavaZamani = simdi + ILK_HAVA_SAHNESI_MS;
    }

    public Klip ilkKlip() { return durum.karanlik() ? Klip.UYKU : Klip.BEKLEME; }

    public Klip guvenliKlip() { return ilkKlip(); }

    /** Test için: hava sahnesi bir sonraki uygun anda başlasın. */
    public void havaSahnesiniOneAl() { sonrakiHavaZamani = 0; }

    /** Ekrana dokunuldu: kedi bir sonraki fırsatta göz kırpsın. */
    public void dokunuldu() { dokunuldu = true; }

    public Klip siradaki(Klip simdiki) {
        boolean karanlik = durum.karanlik();
        boolean gurultu = durum.gurultulu() && !karanlik;
        long simdi = simdiMs();

        switch (simdiki.bitis) {
            case UYKU:
                return karanlik ? Klip.UYKU : Klip.UYANMA;

            case KULAKLIK:
                return gurultu ? Klip.KULAKLIK_DONGU : Klip.KULAKLIK_CIKAR;

            case SAPKA:
                return (karanlik || gurultu || simdi >= sapkaBitis) ? Klip.SAPKA_CIKAR : Klip.SAPKA_DONGU;

            case ACLIK:
                return (karanlik || gurultu || simdi >= mamaBitis) ? Klip.MAMA_BIRAK : Klip.MAMA_BEKLE;

            case MERKEZ: {
                if (karanlik || gurultu || !tepkiBekliyor) return Klip.YERINE_DONUS;
                Klip t = durum.havaTepkisi();
                return t != null ? t : Klip.YERINE_DONUS;
            }

            case OTURMA:
            default: {
                if (karanlik) return Klip.UYKUYA_GECIS;
                if (gurultu) return Klip.KULAKLIK_TAK;

                Klip olay = saatliOlay();
                if (olay != null) return olay;

                if (simdi >= sonrakiHavaZamani && durum.havaTepkisi() != null) return Klip.ORTAYA_YURUME;

                if (dokunuldu) return Klip.GOZ_KIRPMA;

                Calendar takvim = takvim();
                int saat = takvim.get(Calendar.HOUR_OF_DAY);
                if (simdiki == Klip.UYANMA && saat >= GECE_BASLANGIC_SAATI && saat < GECE_BITIS_SAATI)
                    return Klip.GECE_HUYSUZLUGU;
                if (simdiki == Klip.BEKLEME && simdi >= sonrakiVaryasyonZamani) return sonrakiVaryasyon;
                return Klip.BEKLEME;
            }
        }
    }

    /** Şu an tetiklenmesi gereken saatli sahne (yoksa null). */
    private Klip saatliOlay() {
        Calendar c = takvim();
        int saat = c.get(Calendar.HOUR_OF_DAY), dk = c.get(Calendar.MINUTE), sn = c.get(Calendar.SECOND);
        // Her saat başı: xx:59:54'ten itibaren başlat ki şapka tam saat başında otursun.
        boolean saatBasi = (dk == 59 && sn >= 54) || dk < OLAY_PENCERESI_DK;
        if (saatBasi && sapkaSaati != saatBasiAnahtari(c)) return Klip.SAPKA_TAK;
        int gun = c.get(Calendar.DAY_OF_YEAR);
        if (saat == 7 && dk < OLAY_PENCERESI_DK && sabahGunu != gun) return Klip.SABAH_GERINME;
        if (saat == 12 && dk < OLAY_PENCERESI_DK && mamaGunu != gun) return Klip.MAMA_AL;
        if (saat == 15 && dk < OLAY_PENCERESI_DK && kahveGunu != gun) return Klip.KAHVE;
        return null;
    }

    /** Kutlanan saat başı (xx:59'daki tetik bir sonraki saate sayılır). */
    private static int saatBasiAnahtari(Calendar c) {
        Calendar k = (Calendar) c.clone();
        if (k.get(Calendar.MINUTE) == 59) k.add(Calendar.HOUR_OF_DAY, 1);
        return k.get(Calendar.DAY_OF_YEAR) * 24 + k.get(Calendar.HOUR_OF_DAY);
    }

    /** Seçilen klip ekranda oynamaya başladığında çağrılır. */
    public void basladi(Klip klip) {
        long simdi = simdiMs();
        Calendar c = takvim();
        switch (klip) {
            case ORTAYA_YURUME:
                tepkiBekliyor = true;
                break;
            case YERINE_DONUS:
                tepkiBekliyor = false;
                sonrakiHavaZamani = simdi + HAVA_SAHNESI_ARALIK_MS;
                varyasyonPlanla(simdi);
                break;
            case SAPKA_TAK: {
                sapkaSaati = saatBasiAnahtari(c);
                // Şapka saat başından itibaren bir dakika kalsın.
                Calendar gy = (Calendar) c.clone();
                if (gy.get(Calendar.MINUTE) == 59) gy.add(Calendar.HOUR_OF_DAY, 1);
                gy.set(Calendar.MINUTE, 0); gy.set(Calendar.SECOND, 0); gy.set(Calendar.MILLISECOND, 0);
                sapkaBitis = Math.max(gy.getTimeInMillis(), simdi) + SAPKA_SURESI_MS;
                break;
            }
            case MAMA_AL:
                mamaGunu = c.get(Calendar.DAY_OF_YEAR);
                mamaBitis = simdi + MAMA_SURESI_MS;
                break;
            case SABAH_GERINME:
                sabahGunu = c.get(Calendar.DAY_OF_YEAR);
                varyasyonPlanla(simdi);
                break;
            case KAHVE:
                kahveGunu = c.get(Calendar.DAY_OF_YEAR);
                varyasyonPlanla(simdi);
                break;
            case SAPKA_CIKAR: case MAMA_BIRAK:
                sonrakiHavaZamani = Math.max(sonrakiHavaZamani, simdi + 30_000);
                varyasyonPlanla(simdi);
                break;
            case UYANMA:
                sonrakiHavaZamani = simdi + HAVA_SAHNESI_ARALIK_MS;
                varyasyonPlanla(simdi);
                break;
            case UYKUYA_GECIS:
                sonrakiHavaZamani = Math.max(sonrakiHavaZamani, simdi + ILK_HAVA_SAHNESI_MS);
                break;
            case GOZ_KIRPMA:
                dokunuldu = false;
                // fall through
            default:
                if (klip.havaTepkisi()) { tepkiBekliyor = false; break; }
                if (klip == Klip.SAATE_BAKIS && c.get(Calendar.MINUTE) == 0) sonDuyurulanSaat = c.get(Calendar.HOUR_OF_DAY);
                if (klip == sonrakiVaryasyon) { sira.remove(0); varyasyonPlanla(simdi); }
                else if (klip == Klip.GECE_HUYSUZLUGU || klip == Klip.KULAKLIK_CIKAR) varyasyonPlanla(simdi);
        }
    }

    private void varyasyonPlanla(long simdi) {
        sonrakiVaryasyonZamani = simdi + VARYASYON_MIN_MS
                + (long) (rastgele.nextDouble() * (VARYASYON_MAX_MS - VARYASYON_MIN_MS));
        if (sira.isEmpty()) {
            // Her turda bütün boş an sahneleri bir kez, karışık sırayla gelir.
            Collections.addAll(sira, BOS_ANLAR);
            Collections.shuffle(sira, rastgele);
            if (sira.get(0) == sonrakiVaryasyon && sira.size() > 1) Collections.swap(sira, 0, 1);
        }
        sonrakiVaryasyon = sira.get(0);
    }
}
