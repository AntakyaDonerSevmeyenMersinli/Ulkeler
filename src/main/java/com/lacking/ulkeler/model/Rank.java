package com.lacking.ulkeler.model;

/** Asker rutbeleri. tier, silah seviyesini belirler (0..4). */
public enum Rank {
    ER("Er", 0, 30f),
    ONBASI("Onbaşı", 0, 32f),
    CAVUS("Çavuş", 1, 36f),
    TEGMEN("Teğmen", 2, 40f),
    YUZBASI("Yüzbaşı", 2, 44f),
    BINBASI("Binbaşı", 3, 50f),
    ALBAY("Albay", 3, 56f),
    GENERAL("General", 4, 70f);

    public final String displayName;
    public final int tier;
    public final float health;

    Rank(String displayName, int tier, float health) {
        this.displayName = displayName;
        this.tier = tier;
        this.health = health;
    }

    public static Rank byOrdinal(int i) {
        Rank[] v = values();
        return v[Math.max(0, Math.min(v.length - 1, i))];
    }
}
