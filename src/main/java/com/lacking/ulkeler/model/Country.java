package com.lacking.ulkeler.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Country {
    public final String id;
    public String name;
    public GovernmentType gov;
    public String leader;
    /** 0 ozgurlukcu .. 1 otoriter */
    public float authority;
    /** 0 devletci .. 1 serbest piyasa */
    public float economy;
    public int military;
    public int wealth;
    public int stability;
    public int capX;
    public int capZ;
    /** Baskent platformunun y seviyesi (0 = henuz bilinmiyor) */
    public int capY;
    /** Bayrak/üniforma rengi (DyeColor adi: red, black, ...) */
    public String colorName = "white";
    public boolean capitalBuilt;
    /** Bu ulkeyi destekleyen ulke ("" = yok) */
    public String sponsor = "";
    public int lastWarEndStep = -100;
    public final Set<String> allies = new LinkedHashSet<>();
    public final Map<String, Integer> relations = new LinkedHashMap<>();
    /** Sahip olunan koyler (VillageKey ile paketlenmis) */
    public final List<Long> villages = new ArrayList<>();

    public Country(String id, String name, GovernmentType gov, String leader,
                   float authority, float economy, int military, int capX, int capZ) {
        this.id = id;
        this.name = name;
        this.gov = gov;
        this.leader = leader;
        this.authority = authority;
        this.economy = economy;
        this.military = military;
        this.wealth = 30;
        this.stability = 70;
        this.capX = capX;
        this.capZ = capZ;
    }

    /** Baskentteki garnizon hedefi (oyuncu yakinda iken). */
    public int capitalGarrison() {
        return Math.min(16, 4 + military / 10);
    }

    public int villageGarrison() {
        return Math.min(8, 2 + military / 30);
    }

    public int capitalY() {
        return capY == 0 ? 70 : capY;
    }

    public String leaderLine() {
        return gov.leaderTitle + " " + leader;
    }
}
