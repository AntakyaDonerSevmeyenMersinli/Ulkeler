package com.lacking.ulkeler.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bir oyuncunun kayitli durumu: hangi ulke/orguta bagli, itibar puani, gorev, oy, aranma. */
public final class PlayerRec {
    public final String uuid;
    public String name;
    /** Ulke id'si ya da "org:N"; bos = bagimsiz. */
    public String faction = "";
    public int points = 0;
    public int missionsDone = 0;
    public int kills = 0;
    /** Ulke id -> aranma puani. 3 ve ustu: o ulkenin askerleri gordugu yerde saldirir. */
    public final Map<String, Integer> heat = new LinkedHashMap<>();
    public Mission mission = new Mission();
    /** Son oy: "ulkeId@secimAdimi". */
    public String voteKey = "";
    public int voteIdx = -1;

    private static final int[] THRESH = {0, 30, 80, 160, 280, 450, 700, 1000};

    public PlayerRec(String uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public Rank rank() {
        int r = 0;
        for (int i = 0; i < THRESH.length; i++) if (points >= THRESH[i]) r = i;
        return Rank.byOrdinal(r);
    }

    /** Siradaki rutbe icin gereken puan (en ustteyse -1). */
    public int nextThreshold() {
        for (int t : THRESH) if (t > points) return t;
        return -1;
    }

    public int heatOf(String countryId) {
        return heat.getOrDefault(countryId, 0);
    }

    public void addHeat(String countryId, int n) {
        int v = Math.max(0, Math.min(20, heatOf(countryId) + n));
        if (v == 0) heat.remove(countryId);
        else heat.put(countryId, v);
    }

    public boolean member() {
        return !faction.isEmpty();
    }
}
