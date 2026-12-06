package com.lacking.ulkeler.model;

/** Secim adayi. playerUuid doluysa aday bir oyuncudur. */
public final class Candidate {
    public String name;
    public String party;
    public float authority;
    public String playerUuid = "";
    public float votes;

    public Candidate(String name, String party, float authority) {
        this.name = name;
        this.party = party;
        this.authority = authority;
    }

    public String platform() {
        if (authority < 0.35f) return "özgürlükçü";
        if (authority < 0.65f) return "merkez";
        return "otoriter";
    }
}
