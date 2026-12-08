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
    /** Baskent yapi surumu: 0 = eski duz platform, 2 = yeni zengin baskent */
    public int structVersion = 0;
    /** Toplam nufus (siviller + askerler). Asker olunce azalir, adimlarla yavasca artar. */
    public int population = 4000;
    /** Su an cagrilabilecek asker sayisi (yedek). Her yeni asker bir tane harcar. */
    public int manpower = 20;
    /** Asker yetistirme ilerlemesi (esige ulasinca +1 asker). */
    public float recruitProgress = 0f;
    /** Toplam verilen kayip (bilgi amacli). */
    public int casualties = 0;
    /** > 0 ise lider yok; bu kadar adim sonra yeni lider gelir. */
    public int leaderVacant = 0;
    /** Bu ulkeyi destekleyen ulke ("" = yok) */
    public String sponsor = "";
    public int lastWarEndStep = -100;
    /** Toplum refah seviyesi 0..100 */
    public int welfare = 55;
    /** Gecici refah/istikrar etkisi (kitlik, salgin vb.); her adimda sonuyor. */
    public int eventMod = 0;
    /** Mevcut liderin kac adimdir basta oldugu. */
    public int leaderTerm = 0;
    /** Son darbe adimi (arka arkaya darbeyi onlemek icin). */
    public int lastCoup = -100;
    /** Guc zehirlenmesi: savas kazanildikca artar; yuksekse ulke cokme egilimine girer (0..200). */
    public int hubris = 0;
    /** Vahset sicili: koy yikimi, katliam, saldirgan savaslar. Cokus siddetini ve diplomatik tepkiyi arttirir. */
    public int atrocity = 0;
    /** Resmi savas olusu (bilgi / propaganda). */
    public int warDead = 0;
    public boolean collapsing = false;
    /** Lider bir oyuncuysa uuid'si. */
    public String leaderPlayer = "";
    /** Bir sonraki secim adimi (cumhuriyet/demokrasi); 0 = ayarlanmadi. */
    public int nextElection = 0;
    public final List<Candidate> candidates = new ArrayList<>();
    /** Kahramanlar: {isim, neden, adim} */
    public final List<String[]> heroes = new ArrayList<>();
    /** Kara liste: ulke id'leri ve "org:N" */
    public final Set<String> blacklist = new LinkedHashSet<>();
    /** Kabine/yonetim kadrosu: {unvan, isim} */
    public final List<String[]> cabinet = new ArrayList<>();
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
        this.population = 3000 + military * 40;
        this.manpower = 24 + military / 4;
    }

    public int maxManpower() {
        return Math.max(12, population / 40);
    }

    public int populationCap() {
        return 8000 + villages.size() * 2000;
    }

    /** Baskentteki garnizon hedefi (oyuncu yakinda iken). */
    public int capitalGarrison() {
        return Math.min(22, 8 + military / 9);
    }

    public int villageGarrison() {
        return Math.min(8, 2 + military / 30);
    }

    public int capitalY() {
        return capY == 0 ? 70 : capY;
    }

    public boolean isRepublic() {
        return gov == GovernmentType.CUMHURIYET || gov == GovernmentType.DEMOKRASI;
    }

    public String leaderLine() {
        if (leaderVacant > 0) return gov.leaderTitle + " makamı boş (geçiş süreci)";
        return gov.leaderTitle + " " + leader;
    }
}
