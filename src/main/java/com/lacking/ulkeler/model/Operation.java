package com.lacking.ulkeler.model;

/** Savas sirasinda bir koye duzenlenen saldiri operasyonu. Oyun dunyasinda askerlerle gorsellestirilir. */
public final class Operation {
    public final int id;
    public final String attacker;
    public final String defender;
    public final long village;
    public int stepsLeft;

    public Operation(int id, String attacker, String defender, long village, int stepsLeft) {
        this.id = id;
        this.attacker = attacker;
        this.defender = defender;
        this.village = village;
        this.stepsLeft = stepsLeft;
    }
}
