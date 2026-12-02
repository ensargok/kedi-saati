package com.ensar.kedisaati;

/** Uygulamadaki yedi klip ve her birinin hangi pozda başlayıp bittiği. */
public enum Klip {
    BEKLEME(R.raw.bekleme, Poz.OTURMA, Poz.OTURMA),
    UYKUYA_GECIS(R.raw.uykuya_gecis, Poz.OTURMA, Poz.UYKU),
    UYKU(R.raw.uyku_dongusu, Poz.UYKU, Poz.UYKU),
    UYANMA(R.raw.uyanma, Poz.UYKU, Poz.OTURMA),
    GOZ_KIRPMA(R.raw.goz_kirpma, Poz.OTURMA, Poz.OTURMA),
    SAATE_BAKIS(R.raw.saate_bakis, Poz.OTURMA, Poz.OTURMA),
    GECE_HUYSUZLUGU(R.raw.gece_huysuzlugu, Poz.OTURMA, Poz.OTURMA);

    public enum Poz { OTURMA, UYKU }

    public final int resId;
    public final Poz baslangic;
    public final Poz bitis;

    Klip(int resId, Poz baslangic, Poz bitis) {
        this.resId = resId;
        this.baslangic = baslangic;
        this.bitis = bitis;
    }
}
