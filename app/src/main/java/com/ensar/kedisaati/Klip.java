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
    YUMAK(R.raw.yumak, Poz.OTURMA, Poz.OTURMA),
    LAZER(R.raw.lazer, Poz.OTURMA, Poz.OTURMA),
    SAATE_PATI(R.raw.saate_pati, Poz.OTURMA, Poz.OTURMA),
    KUTU(R.raw.kutu, Poz.OTURMA, Poz.OTURMA),
    EKRAN_TIK(R.raw.ekran_tik, Poz.OTURMA, Poz.OTURMA),
    TEMIZLENME(R.raw.temizlenme, Poz.OTURMA, Poz.OTURMA),
    KULAK_KASIMA(R.raw.kulak_kasima, Poz.OTURMA, Poz.OTURMA),
    UYUKLAMA(R.raw.uyuklama, Poz.OTURMA, Poz.OTURMA),
    MAMA_KABI(R.raw.mama_kabi, Poz.OTURMA, Poz.OTURMA),
    BALON(R.raw.balon, Poz.OTURMA, Poz.OTURMA),
    KUS(R.raw.kus, Poz.OTURMA, Poz.OTURMA),
    HEDIYE(R.raw.hediye, Poz.OTURMA, Poz.OTURMA),
    KALP(R.raw.kalp, Poz.OTURMA, Poz.OTURMA),          // takipçi sayıları
    GAZETE(R.raw.gazete, Poz.OTURMA, Poz.OTURMA),      // döviz
    SU_ICME(R.raw.su_icme, Poz.OTURMA, Poz.OTURMA),    // su hatırlatıcısı
    RUYA(R.raw.ruya, Poz.UYKU, Poz.UYKU),              // uykuda rüya

    // Saatli sahneler
    SABAH_GERINME(R.raw.sabah_gerinme, Poz.OTURMA, Poz.OTURMA),
    KAHVE(R.raw.kahve, Poz.OTURMA, Poz.OTURMA),
    SAPKA_TAK(R.raw.sapka_tak, Poz.OTURMA, Poz.SAPKA),
    SAPKA_DONGU(R.raw.sapka_dongu, Poz.SAPKA, Poz.SAPKA),
    SAPKA_CIKAR(R.raw.sapka_cikar, Poz.SAPKA, Poz.OTURMA),
    MAMA_AL(R.raw.mama_al, Poz.OTURMA, Poz.ACLIK),
    MAMA_BEKLE(R.raw.mama_bekle, Poz.ACLIK, Poz.ACLIK),
    MAMA_BIRAK(R.raw.mama_birak, Poz.ACLIK, Poz.OTURMA),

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

    // Sevme bölümü (kedi ortada)
    ILGI_BEKLE(R.raw.ilgi_bekle, Poz.MERKEZ, Poz.MERKEZ),
    SEVILME(R.raw.sevilme, Poz.MERKEZ, Poz.MERKEZ),
    SIRT_USTU(R.raw.sirt_ustu, Poz.MERKEZ, Poz.MERKEZ),
    DARILMA(R.raw.darilma, Poz.MERKEZ, Poz.MERKEZ),

    // Gürültü
    KULAKLIK_TAK(R.raw.kulaklik_tak, Poz.OTURMA, Poz.KULAKLIK),
    KULAKLIK_DONGU(R.raw.kulaklik_dongu, Poz.KULAKLIK, Poz.KULAKLIK),
    KULAKLIK_CIKAR(R.raw.kulaklik_cikar, Poz.KULAKLIK, Poz.OTURMA);

    public enum Poz { OTURMA, MERKEZ, UYKU, KULAKLIK, SAPKA, ACLIK }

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
