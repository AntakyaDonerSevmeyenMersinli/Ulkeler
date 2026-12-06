package com.lacking.ulkeler.model;

/** Yonetim sekilleri. authority: 0 = ozgurlukcu, 1 = otoriter. */
public enum GovernmentType {
    DEMOKRASI("Demokrasi", "Başkan", 0.15f),
    CUMHURIYET("Cumhuriyet", "Cumhurbaşkanı", 0.35f),
    KRALLIK("Krallık", "Kral", 0.70f),
    TEOKRASI("Teokrasi", "Dini Lider", 0.80f),
    TEK_PARTI("Tek Parti Rejimi", "Genel Sekreter", 0.85f),
    ASKERI_JUNTA("Askeri Cunta", "Cunta Lideri", 0.95f);

    public final String displayName;
    public final String leaderTitle;
    public final float defaultAuthority;

    GovernmentType(String displayName, String leaderTitle, float defaultAuthority) {
        this.displayName = displayName;
        this.leaderTitle = leaderTitle;
        this.defaultAuthority = defaultAuthority;
    }
}
