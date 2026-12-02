package com.ensar.kedisaati;

/** Uygulamadaki klipler ve her birinin hangi pozda başlayıp bittiği. */
public enum Klip {
    // Temel döngü (kedi solda)
    BEKLEME(R.raw.bekleme, Poz.OTURMA, Poz.OTURMA),
    UYKUYA_GECIS(R.raw.uykuya_gecis, Poz.OTURMA, Poz.UYKU),
    UYKU(R.raw.uyku_dongusu, Poz.UYKU, Poz.UYKU),
    UYANMA(R.raw.uyanma, Poz.UYKU, Poz.OTURMA),

    // Beklerken ara sıra
    GOZ_KIRPMA(R.raw.goz_kirpma, Poz.OTURMA, Poz.OTURMA),
    SAATE_BAKIS(R.raw.saate_bakis, Poz.OTURMA, Poz.OTURMA),
    GECE_HUYSUZLUGU(R.raw.gece_huysuzlugu, Poz.OTURMA, Poz.OTURMA),
    KELEBEK(R.raw.kelebek, Poz.OTURMA, Poz.OTURMA),
    FARE(R.raw.fare, Poz.OTURMA, Poz.OTURMA),

    // Hava sahnesi: ortaya yürü, tepki ver, yerine dön
    ORTAYA_YURUME(R.raw.ortaya_yurume, Poz.OTURMA, Poz.MERKEZ),
    YERINE_DONUS(R.raw.yerine_donus, Poz.MERKEZ, Poz.OTURMA),
    HAVA_SOGUK(R.raw.hava_soguk, Poz.MERKEZ, Poz.MERKEZ),
    HAVA_KARLI(R.raw.hava_karli, Poz.MERKEZ, Poz.MERKEZ),
    HAVA_YAGMURLU(R.raw.hava_yagmurlu, Poz.MERKEZ, Poz.MERKEZ),
    HAVA_GOK_GURULTULU(R.raw.hava_gok_gurultulu, Poz.MERKEZ, Poz.MERKEZ),
    HAVA_RUZGARLI(R.raw.hava_ruzgarli, Poz.MERKEZ, Poz.MERKEZ),
    HAVA_COK_SICAK(R.raw.hava_cok_sicak, Poz.MERKEZ, Poz.MERKEZ),
    HAVA_SISLI(R.raw.hava_sisli, Poz.MERKEZ, Poz.MERKEZ),
    HAVA_GUNESLI(R.raw.hava_gunesli, Poz.MERKEZ, Poz.MERKEZ),

    // Gürültü
    KULAKLIK_TAK(R.raw.kulaklik_tak, Poz.OTURMA, Poz.KULAKLIK),
    KULAKLIK_DONGU(R.raw.kulaklik_dongu, Poz.KULAKLIK, Poz.KULAKLIK),
    KULAKLIK_CIKAR(R.raw.kulaklik_cikar, Poz.KULAKLIK, Poz.OTURMA);

    public enum Poz { OTURMA, MERKEZ, UYKU, KULAKLIK }

    public final int resId;
    public final Poz baslangic;
    public final Poz bitis;

    Klip(int resId, Poz baslangic, Poz bitis) {
        this.resId = resId;
        this.baslangic = baslangic;
        this.bitis = bitis;
    }

    public boolean havaTepkisi() { return name().startsWith("HAVA_"); }
}
